package ru.cannons;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class CannonBlock extends BaseEntityBlock {
    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 14, 15);
    private static final double MUZZLE_HEIGHT = 1.2;
    private static final double MUZZLE_FORWARD = 1.2;

    public final CannonType type;

    public CannonBlock(CannonType type, Properties properties) {
        super(properties);
        this.type = type;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CannonBlockEntity(pos, state);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE; // пушку рисует CannonRenderer
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || !(level.getBlockEntity(pos) instanceof CannonBlockEntity cannon)) {
            return InteractionResult.PASS;
        }

        // Shift + ПКМ: повернуть пушку туда, куда смотрит игрок
        if (player.isShiftKeyDown()) {
            if (!level.isClientSide) {
                cannon.setYaw(Math.round(player.getYRot()));
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        ItemStack stack = player.getItemInHand(hand);
        if (!(stack.getItem() instanceof ShellItem shellItem)) {
            if (!level.isClientSide) {
                player.displayClientMessage(Component.translatable("message.medievalcannons.need_shell"), true);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        if (!level.isClientSide && level.getGameTime() >= cannon.readyAt) {
            fire((ServerLevel) level, pos, player, cannon, stack, shellItem);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private void fire(ServerLevel level, BlockPos pos, Player player, CannonBlockEntity cannon,
                      ItemStack stack, ShellItem item) {
        double rad = Math.toRadians(cannon.getYaw());
        double dx = -Math.sin(rad);
        double dz = Math.cos(rad);

        Vec3 muzzle = new Vec3(pos.getX() + 0.5 + dx * MUZZLE_FORWARD,
                pos.getY() + MUZZLE_HEIGHT,
                pos.getZ() + 0.5 + dz * MUZZLE_FORWARD);

        // Выстрел под 45 градусов: скорость подобрана так, чтобы на ровной земле
        // снаряд упал ровно на выбранном расстоянии
        double range = cannon.getRange() - MUZZLE_FORWARD;
        double speed = range * Math.sqrt(ShellEntity.GRAVITY / (range + MUZZLE_HEIGHT));
        double part = speed / Math.sqrt(2.0);

        ShellEntity shell = new ShellEntity(level, muzzle.x, muzzle.y, muzzle.z);
        shell.setOwner(player);
        shell.setItem(stack.copyWithCount(1));
        shell.setPower(item.power * type.power, item.fire);
        shell.setDeltaMovement(dx * part, part, dz * part);
        level.addFreshEntity(shell);

        level.playSound(null, pos, SoundEvents.GENERIC_EXPLODE, SoundSource.BLOCKS, 2.0F, 1.4F);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, muzzle.x, muzzle.y, muzzle.z, 30, 0.2, 0.2, 0.2, 0.05);

        cannon.readyAt = level.getGameTime() + type.reload;
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
    }
}
