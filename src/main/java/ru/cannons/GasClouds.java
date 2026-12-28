package ru.cannons;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Все газовые облака мира. Хранятся отдельно от распылителя, поэтому облако
 * не пропадает, даже если игрок ушёл далеко от машины.
 */
@Mod.EventBusSubscriber(modid = Cannons.ID)
public class GasClouds extends SavedData {
    private static final double SPEED = 0.25;        // блоков за тик (5 блоков в секунду)
    private static final int HANG = 2400;            // сколько облако висит после разлёта (2 минуты)
    private static final double MAX_HALF_WIDTH = 150; // ширина на конце до 300 блоков
    private static final DustParticleOptions GREEN =
            new DustParticleOptions(new Vector3f(0.35F, 0.7F, 0.12F), 4.0F);

    private final List<Cloud> clouds = new ArrayList<>();

    private static class Cloud {
        double x, y, z;
        int yaw, range, age;

        double front() {
            return Math.min(range, 4 + age * SPEED);
        }

        /** Чем дальше от машины, тем шире облако. */
        static double halfWidth(double along) {
            return Math.min(MAX_HALF_WIDTH, 2 + along / 450.0 * (MAX_HALF_WIDTH - 2));
        }

        double dirX() {
            return -Math.sin(Math.toRadians(yaw));
        }

        double dirZ() {
            return Math.cos(Math.toRadians(yaw));
        }

        boolean contains(double px, double pz) {
            double dx = px - x;
            double dz = pz - z;
            double along = dx * dirX() + dz * dirZ();
            double side = dx * dirZ() - dz * dirX();
            return along >= 2 && along <= front() && Math.abs(side) <= halfWidth(along);
        }

        AABB bounds() {
            double f = front();
            double w = halfWidth(f);
            double ex = x + dirX() * f;
            double ez = z + dirZ() * f;
            return new AABB(Math.min(x, ex) - w, y - 40, Math.min(z, ez) - w,
                    Math.max(x, ex) + w, y + 40, Math.max(z, ez) + w);
        }
    }

    public static GasClouds get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(GasClouds::load, GasClouds::new, "medievalcannons_gas");
    }

    public void add(ServerLevel level, BlockPos pos, int yaw, int range) {
        Cloud cloud = new Cloud();
        cloud.x = pos.getX() + 0.5;
        cloud.y = pos.getY();
        cloud.z = pos.getZ() + 0.5;
        cloud.yaw = yaw;
        cloud.range = range;
        clouds.add(cloud);
        setDirty();
    }

    private static GasClouds load(CompoundTag tag) {
        GasClouds data = new GasClouds();
        for (Tag entry : tag.getList("Clouds", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) entry;
            Cloud cloud = new Cloud();
            cloud.x = t.getDouble("X");
            cloud.y = t.getDouble("Y");
            cloud.z = t.getDouble("Z");
            cloud.yaw = t.getInt("Yaw");
            cloud.range = t.getInt("Range");
            cloud.age = t.getInt("Age");
            data.clouds.add(cloud);
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (Cloud cloud : clouds) {
            CompoundTag t = new CompoundTag();
            t.putDouble("X", cloud.x);
            t.putDouble("Y", cloud.y);
            t.putDouble("Z", cloud.z);
            t.putInt("Yaw", cloud.yaw);
            t.putInt("Range", cloud.range);
            t.putInt("Age", cloud.age);
            list.add(t);
        }
        tag.put("Clouds", list);
        return tag;
    }

    @SubscribeEvent
    public static void tick(TickEvent.LevelTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.level instanceof ServerLevel level) {
            get(level).update(level);
        }
    }

    private void update(ServerLevel level) {
        if (clouds.isEmpty()) {
            return;
        }
        for (Cloud cloud : clouds) {
            cloud.age++;
            if (cloud.age % 10 == 0) {
                show(level, cloud);
            }
            if (cloud.age % 20 == 0) {
                poison(level, cloud);
            }
        }
        clouds.removeIf(cloud -> cloud.age > cloud.range / SPEED + HANG);
        setDirty();
    }

    private static int surface(ServerLevel level, double x, double z) {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z));
    }

    // Отравление II на 5 минут всем внутри облака, кроме тех, кто в противогазе
    private static void poison(ServerLevel level, Cloud cloud) {
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, cloud.bounds())) {
            if (!victim.isAlive() || !cloud.contains(victim.getX(), victim.getZ())
                    || Math.abs(victim.getY() - surface(level, victim.getX(), victim.getZ())) > 6
                    || victim.getItemBySlot(EquipmentSlot.HEAD).is(Cannons.GAS_MASK.get())) {
                continue;
            }
            MobEffectInstance current = victim.getEffect(MobEffects.POISON);
            if (current == null || current.getAmplifier() < 1 || current.getDuration() < 5800) {
                victim.addEffect(new MobEffectInstance(MobEffects.POISON, 6000, 1));
            }
        }
    }

    // Зелёный дым рисуется только вокруг игроков, иначе игра зависнет
    private static void show(ServerLevel level, Cloud cloud) {
        RandomSource random = level.getRandom();
        double f = cloud.front();
        for (ServerPlayer player : level.players()) {
            for (int i = 0; i < 140; i++) {
                double x = player.getX() + (random.nextDouble() - 0.5) * 70;
                double z = player.getZ() + (random.nextDouble() - 0.5) * 70;
                puff(level, player, cloud, x, z, 3);
            }
            // редкие клубы по всему облаку, чтобы было видно издалека
            for (int i = 0; i < 90; i++) {
                double along = 2 + random.nextDouble() * Math.max(0, f - 2);
                double side = (random.nextDouble() * 2 - 1) * Cloud.halfWidth(along);
                double x = cloud.x + cloud.dirX() * along + cloud.dirZ() * side;
                double z = cloud.z + cloud.dirZ() * along - cloud.dirX() * side;
                if (player.distanceToSqr(x, player.getY(), z) < 250 * 250) {
                    puff(level, player, cloud, x, z, 6);
                }
            }
        }
    }

    private static void puff(ServerLevel level, ServerPlayer player, Cloud cloud, double x, double z, int count) {
        if (cloud.contains(x, z) && level.hasChunk(Mth.floor(x) >> 4, Mth.floor(z) >> 4)) {
            level.sendParticles(player, GREEN, true, x, surface(level, x, z) + 1.2, z, count, 1.5, 0.8, 1.5, 0);
        }
    }
}
