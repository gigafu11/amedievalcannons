package ru.cannons;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public class ShellEntity extends ThrowableItemProjectile {
    public static final double GRAVITY = 0.05;

    private float power = 3.0F;
    private boolean fire = false;

    public ShellEntity(EntityType<? extends ShellEntity> type, Level level) {
        super(type, level);
    }

    public ShellEntity(Level level, double x, double y, double z) {
        super(Cannons.SHELL.get(), x, y, z, level);
    }

    public void setPower(float power, boolean fire) {
        this.power = power;
        this.fire = fire;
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

        Vec3 move = getDeltaMovement().add(0, -GRAVITY / 2, 0);
        setDeltaMovement(move);

        HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
        if (hit.getType() != HitResult.Type.MISS) {
            setPos(hit.getLocation());
            if (!level().isClientSide) {
                onHit(hit);
            }
            return;
        }

        setPos(position().add(move));
        setDeltaMovement(move.add(0, -GRAVITY / 2, 0));

        if (level().isClientSide) {
            level().addParticle(ParticleTypes.SMOKE, getX(), getY(), getZ(), 0, 0, 0);
        } else if (tickCount > 400) {
            discard();
        }
    }

    @Override
    protected void onHit(HitResult hit) {
        if (!level().isClientSide) {
            // TNT = взрыв ломает блоки и ранит всех рядом
            level().explode(this, getX(), getY(), getZ(), power, fire, Level.ExplosionInteraction.TNT);
            discard();
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putFloat("Power", power);
        tag.putBoolean("Fire", fire);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        power = tag.getFloat("Power");
        fire = tag.getBoolean("Fire");
    }
}
