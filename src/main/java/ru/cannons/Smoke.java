package ru.cannons;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Облако частиц, видимое издалека (до 512 блоков). */
public final class Smoke {
    public static <T extends ParticleOptions> void send(ServerLevel level, T type, Vec3 at, int count,
                                                        double spread, double speed) {
        for (ServerPlayer player : level.players()) {
            level.sendParticles(player, type, true, at.x, at.y, at.z, count, spread, spread * 0.6, spread, speed);
        }
    }
}
