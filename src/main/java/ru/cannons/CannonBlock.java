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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.network.PacketDistributor;

public class CannonBlock extends BaseEntityBlock {
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 16, 16);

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
        if (!level.isClientSide) {
            interact((ServerLevel) level, pos, player, cannon);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** ПКМ по пушке: по самому блоку или по большой зоне вокруг него. */
    public void interact(ServerLevel level, BlockPos pos, Player player, CannonBlockEntity cannon) {
        // Shift + ПКМ: повернуть пушку туда, куда смотрит игрок
        if (player.isShiftKeyDown()) {
            cannon.setYaw(Math.round(player.getYRot()));
            return;
        }

        ItemStack stack = player.getMainHandItem();

        // Мортира: по корпусу только заряжаем, стреляет рычаг
        if (type.barrels > 1) {
            load(level, pos, player, cannon, stack);
            return;
        }

        if (type == CannonType.GAS_SPRAYER) {
            spray(level, pos, player, cannon, stack);
            return;
        }

        if (!accepts(stack)) {
            message(player, "need_shell");
            return;
        }

        if (level.getGameTime() >= cannon.readyAt) {
            fire(level, pos, player, cannon, stack, 0);
            effects(level, pos, cannon);
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
        }
    }

    /** Выпускает облако газа в сторону, куда повёрнут распылитель. */
    private void spray(ServerLevel level, BlockPos pos, Player player, CannonBlockEntity cannon, ItemStack stack) {
        if (!stack.is(Cannons.GAS_CANISTER.get())) {
            message(player, "need_gas");
            return;
        }
        if (level.getGameTime() < cannon.readyAt) {
            message(player, "reloading");
            return;
        }
        GasClouds.get(level).add(level, pos, cannon.getYaw(), cannon.getRange());
        level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 4.0F, 0.5F);
        cannon.readyAt = level.getGameTime() + type.reload;
        cannon.markShot();
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
    }

    /** У каждого окопного орудия свой снаряд, у средневековых пушек общие. */
    private boolean accepts(ItemStack stack) {
        if (type == CannonType.TRENCH_MORTAR) {
            return stack.is(Cannons.MORTAR_BOMB.get());
        }
        if (type == CannonType.TRENCH_GUN) {
            return stack.is(Cannons.TRENCH_SHELL.get());
        }
        return stack.getItem() instanceof ShellItem && !stack.is(Cannons.HEAVY_BOMB.get())
                && !stack.is(Cannons.MORTAR_BOMB.get()) && !stack.is(Cannons.TRENCH_SHELL.get());
    }

    public AABB hitBox(BlockPos pos) {
        double r = type.hitRadius();
        return new AABB(pos.getX() + 0.5 - r, pos.getY(), pos.getZ() + 0.5 - r,
                pos.getX() + 0.5 + r, pos.getY() + type.hitHeight(), pos.getZ() + 0.5 + r);
    }

    /** Заряжает сразу столько бомб, сколько есть в руке (до трёх). */
    private void load(ServerLevel level, BlockPos pos, Player player, CannonBlockEntity cannon, ItemStack stack) {
        int free = type.barrels - cannon.getLoaded();
        if (free <= 0) {
            message(player, "pull_lever");
        } else if (!stack.is(Cannons.HEAVY_BOMB.get())) {
            message(player, "need_heavy");
        } else {
            int amount = player.getAbilities().instabuild ? free : Math.min(free, stack.getCount());
            cannon.setLoaded(cannon.getLoaded() + amount);
            if (!player.getAbilities().instabuild) {
                stack.shrink(amount);
            }
            level.playSound(null, pos, SoundEvents.ANVIL_PLACE, SoundSource.BLOCKS, 1.0F, 0.6F);
        }
    }

    /** Клик по рычагу: с бомбой в руке зарядить, иначе залп. */
    public void useLever(ServerLevel level, BlockPos pos, Player player, CannonBlockEntity cannon) {
        ItemStack stack = player.getMainHandItem();
        if (cannon.getLoaded() < type.barrels && stack.is(Cannons.HEAVY_BOMB.get())) {
            load(level, pos, player, cannon, stack);
            return;
        }
        if (level.getGameTime() < cannon.readyAt) {
            message(player, "reloading");
            return;
        }
        if (cannon.getLoaded() == 0) {
            message(player, "need_heavy");
            return;
        }
        level.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 2.0F, 0.6F);
        ItemStack bomb = new ItemStack(Cannons.HEAVY_BOMB.get());
        for (int i = 0; i < cannon.getLoaded(); i++) {
            // стреляют только заряженные стволы
            fire(level, pos, player, cannon, bomb, i - 1);
        }
        cannon.setLoaded(0);
        effects(level, pos, cannon);
    }

    /** Где в мире находится рычаг мортиры (сзади лафета). */
    public Vec3 leverPos(BlockPos pos, CannonBlockEntity cannon) {
        double rad = Math.toRadians(cannon.getYaw());
        double back = 12 / 16.0 * type.scale;
        return new Vec3(pos.getX() + 0.5 + Math.sin(rad) * back, pos.getY() + 1.65,
                pos.getZ() + 0.5 - Math.cos(rad) * back);
    }

    private static void message(Player player, String key) {
        player.displayClientMessage(Component.translatable("message.medievalcannons." + key), true);
    }

    // Заряженные бомбы выпадают, если пушку сломали
    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof CannonBlockEntity cannon
                && cannon.getLoaded() > 0) {
            popResource(level, pos, new ItemStack(Cannons.HEAVY_BOMB.get(), cannon.getLoaded()));
        }
        super.onRemove(state, level, pos, newState, moving);
    }

    /** Точка на конце дула; side: -1 левый ствол, 0 средний, 1 правый. */
    private Vec3 muzzle(BlockPos pos, CannonBlockEntity cannon, int side) {
        double rad = Math.toRadians(cannon.getYaw());
        double dx = -Math.sin(rad);
        double dz = Math.cos(rad);
        double pitch = Math.toRadians(cannon.pitch());
        double barrel = type.muzzle / 16.0 * type.scale + 0.3;
        double forward = barrel * Math.cos(pitch);
        double offset = side * 6 / 16.0 * type.scale;
        return new Vec3(pos.getX() + 0.5 + dx * forward + dz * offset,
                pos.getY() + 9 / 16.0 * type.scale + barrel * Math.sin(pitch),
                pos.getZ() + 0.5 + dz * forward - dx * offset);
    }

    private void fire(ServerLevel level, BlockPos pos, Player player, CannonBlockEntity cannon,
                      ItemStack stack, int side) {
        ShellItem item = (ShellItem) stack.getItem();
        double rad = Math.toRadians(cannon.getYaw() + side);
        double dx = -Math.sin(rad);
        double dz = Math.cos(rad);
        double pitch = Math.toRadians(cannon.pitch());
        Vec3 muzzle = muzzle(pos, cannon, side);

        // Скорость подобрана так, чтобы на ровной земле снаряд упал на выбранном расстоянии
        double forward = (type.muzzle / 16.0 * type.scale + 0.3) * Math.cos(pitch);
        double height = muzzle.y - pos.getY();
        double range = Math.max(1, cannon.getRange() - forward);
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

        // густой пороховой дым из дула, который долго не рассеивается
        boolean heavy = type.barrels > 1;
        Smoke.send(level, ParticleTypes.CAMPFIRE_COSY_SMOKE, muzzle, heavy ? 60 : type.trench() ? 30 : 25, heavy ? 1.6 : 0.6, 0.02);
        Smoke.send(level, ParticleTypes.LARGE_SMOKE, muzzle, heavy ? 150 : type.trench() ? 80 : 60, heavy ? 1.2 : 0.4, 0.08);
        Smoke.send(level, ParticleTypes.CLOUD, muzzle, heavy ? 40 : 12, heavy ? 0.8 : 0.3, 0.12);
        if (type.bigEffects()) {
            // струя огня из ствола
            double size = type.barrels > 1 ? 1.0 : 0.45; // у окопных орудий пламя меньше
            for (int i = 0; i < 12; i++) {
                double d = i * 0.35 * size;
                level.sendParticles(ParticleTypes.FLAME, muzzle.x + dx * Math.cos(pitch) * d,
                        muzzle.y + Math.sin(pitch) * d, muzzle.z + dz * Math.cos(pitch) * d,
                        (int) (14 * size), 0.05 + d * 0.08, 0.05 + d * 0.08, 0.05 + d * 0.08, 0.04);
            }
            level.sendParticles(ParticleTypes.LAVA, muzzle.x, muzzle.y, muzzle.z, (int) (8 * size), 0.3 * size, 0.3 * size, 0.3 * size, 0);
            level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, muzzle.x, muzzle.y, muzzle.z, 1, 0, 0, 0, 0);
        }
    }

    /** Звук, перезарядка, откат и тряска: один раз на залп. */
    private void effects(ServerLevel level, BlockPos pos, CannonBlockEntity cannon) {
        boolean big = type.bigEffects();
        if (big) {
            level.playSound(null, pos, SoundEvents.GENERIC_EXPLODE, SoundSource.BLOCKS, type.trench() ? 5.0F : 10.0F, type.trench() ? 0.8F : 0.5F);
            level.playSound(null, pos, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.BLOCKS, type.trench() ? 3.0F : 8.0F, type.trench() ? 1.2F : 0.6F);
        } else {
            level.playSound(null, pos, SoundEvents.GENERIC_EXPLODE, SoundSource.BLOCKS, 2.0F, 1.4F);
        }
        cannon.readyAt = level.getGameTime() + type.reload;
        cannon.markShot();
        // трясёт всех, кто стоит рядом с пушкой
        Cannons.CHANNEL.send(PacketDistributor.NEAR.with(() -> new PacketDistributor.TargetPoint(
                pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, big ? 64 : 24, level.dimension())),
                new ShakePacket(type.shake()));
    }
}
