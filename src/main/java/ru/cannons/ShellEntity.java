package ru.cannons;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;

public class ShellEntity extends ThrowableItemProjectile {
    public static final double GRAVITY = 0.05;
    private static final TicketType<ChunkPos> TICKET =
            TicketType.create("cannon_shell", Comparator.comparingLong(ChunkPos::toLong), 100);

    private float power = 3.0F;
    private boolean fire = false;
    private int count = 1;

    public ShellEntity(EntityType<? extends ShellEntity> type, Level level) {
        super(type, level);
    }

    public ShellEntity(Level level, double x, double y, double z) {
        super(Cannons.SHELL.get(), x, y, z, level);
    }

    public void setPower(float power, boolean fire, int count) {
        this.power = power;
        this.fire = fire;
        this.count = count;
    }

    @Override
    protected Item getDefaultItem() {
        return Cannons.CANNONBALL.get();
    }

    // Своя физика без сопротивления воздуха, чтобы дальность была точной.
    // super.tick() специально не вызывается.
    @Override
    public void tick() {
        baseTick();

        // Клиент не считает полёт сам, а берёт позицию у сервера
        if (level().isClientSide) {
            level().addParticle(ParticleTypes.LARGE_SMOKE, true, getX(), getY(), getZ(), 0, 0, 0);
            return;
        }
        keepLoaded(position());
        keepLoaded(position().add(getDeltaMovement()));

        Vec3 move = getDeltaMovement().add(0, -GRAVITY / 2, 0);
        setDeltaMovement(move);

        HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
        if (hit.getType() != HitResult.Type.MISS) {
            setPos(hit.getLocation());
            onHit(hit);
            return;
        }

        setPos(position().add(move));
        setDeltaMovement(move.add(0, -GRAVITY / 2, 0));

        if (tickCount > 1200) {
            discard();
        }
    }

    // Временно держим загруженным чанк, чтобы снаряд не завис вдали от игрока
    private void keepLoaded(Vec3 where) {
        ServerLevel server = (ServerLevel) level();
        ChunkPos chunk = new ChunkPos(BlockPos.containing(where));
        server.getChunkSource().addRegionTicket(TICKET, chunk, 2, chunk);
        server.getChunk(chunk.x, chunk.z);
    }

    @Override
    protected void onHit(HitResult hit) {
        if (!level().isClientSide) {
            // TNT = взрыв ломает блоки и ранит всех рядом
            double x = getX(), y = getY(), z = getZ();
            level().explode(this, x, y, z, power, fire, Level.ExplosionInteraction.TNT);
            // адская бомба: остальные взрывы рядом, как связка динамита
            double spread = count >= 20 ? 10 : 5; // у тяжёлой бомбы воронка шире
            for (int i = 1; i < count; i++) {
                level().explode(this, x + (random.nextDouble() - 0.5) * spread,
                        y + (random.nextDouble() - 0.5) * spread * 0.4,
                        z + (random.nextDouble() - 0.5) * spread, power, fire, Level.ExplosionInteraction.TNT);
            }
            // дым от разрыва: чем мощнее снаряд, тем больше облако
            ServerLevel server = (ServerLevel) level();
            Vec3 at = new Vec3(x, y + 1, z);
            boolean heavy = count >= 20;
            if (getItem().getItem() instanceof ShellItem shell && shell.hasBigSmoke()) {
                Smoke.send(server, ParticleTypes.EXPLOSION_EMITTER, at, 2, 1, 0);
                Smoke.send(server, ParticleTypes.FLAME, at, 60, 1, 0.15);
                Smoke.send(server, ParticleTypes.CAMPFIRE_COSY_SMOKE, at, 60, 2.5, 0.02);
                Smoke.send(server, ParticleTypes.LARGE_SMOKE, at, 120, 2, 0.1);
            }
            Smoke.send(server, ParticleTypes.CAMPFIRE_COSY_SMOKE, at, heavy ? 150 : 40, heavy ? 4 : 1.5, 0.02);
            Smoke.send(server, ParticleTypes.LARGE_SMOKE, at, heavy ? 250 : 60, heavy ? 3.5 : 1.2, 0.1);
            discard();
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putFloat("Power", power);
        tag.putBoolean("Fire", fire);
        tag.putInt("Count", count);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        power = tag.getFloat("Power");
        fire = tag.getBoolean("Fire");
        count = tag.getInt("Count");
    }
}
