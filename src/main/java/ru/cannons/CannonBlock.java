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
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.network.PacketDistributor;

public class CannonBlock extends BaseEntityBlock {
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 16, 16);
    public static final float SCALE = 2.0F;              // размер пушки на земле
    private static final double PIVOT_HEIGHT = 9 / 16.0 * SCALE;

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
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                 BlockEntityType<T> beType) {
        return level.isClientSide
                ? createTickerHelper(beType, Cannons.CANNON_BE.get(), CannonBlockEntity::clientTick)
                : null;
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
        double pitch = Math.toRadians(cannon.pitch());

        // Конец дула: зависит от длины ствола и его наклона
        double barrel = type.muzzle / 16.0 * SCALE + 0.3;
        double forward = barrel * Math.cos(pitch);
        double height = PIVOT_HEIGHT + barrel * Math.sin(pitch);
        Vec3 muzzle = new Vec3(pos.getX() + 0.5 + dx * forward, pos.getY() + height,
                pos.getZ() + 0.5 + dz * forward);

        // Скорость подобрана так, чтобы на ровной земле снаряд упал на выбранном расстоянии
        double range = cannon.getRange() - forward;
        double cos = Math.cos(pitch);
        double speed = range / cos * Math.sqrt(ShellEntity.GRAVITY / (2 * (height + range * Math.tan(pitch))));
        double flat = speed * cos;
        double up = speed * Math.sin(pitch);

        ShellEntity shell = new ShellEntity(level, muzzle.x, muzzle.y, muzzle.z);
        shell.setOwner(player);
        shell.setItem(stack.copyWithCount(1));
        shell.setPower(item.count > 1 ? item.power : item.power * type.power, item.fire, item.count);
        shell.setDeltaMovement(dx * flat, up, dz * flat);
        level.addFreshEntity(shell);

        level.playSound(null, pos, SoundEvents.GENERIC_EXPLODE, SoundSource.BLOCKS, 2.0F, 1.4F);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, muzzle.x, muzzle.y, muzzle.z, 30, 0.2, 0.2, 0.2, 0.05);

        cannon.readyAt = level.getGameTime() + type.reload;
        cannon.markShot();
        // трясёт всех, кто стоит рядом с пушкой
        Cannons.CHANNEL.send(PacketDistributor.NEAR.with(() -> new PacketDistributor.TargetPoint(
                pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 24, level.dimension())),
                new ShakePacket(type.shake()));
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
    }
}
