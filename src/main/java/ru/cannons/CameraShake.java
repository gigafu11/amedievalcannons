package ru.cannons;

import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Тряска камеры после выстрела, плавно затухает. */
@Mod.EventBusSubscriber(modid = Cannons.ID, value = Dist.CLIENT)
public class CameraShake {
    private static final int DURATION = 16; // тики
    private static float strength = 0;
    private static int left = 0;

    public static void start(float power) {
        strength = power;
        left = DURATION;
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END && left > 0 && !Minecraft.getInstance().isPaused()) {
            left--;
        }
    }

    @SubscribeEvent
    public static void camera(ViewportEvent.ComputeCameraAngles event) {
        if (left <= 0) {
            return;
        }
        double time = DURATION - left + event.getPartialTick();
        double fade = Math.max(0, 1 - time / DURATION);
        double amount = strength * fade * fade;
        event.setPitch(event.getPitch() + (float) (Math.sin(time * 2.9) * amount));
        event.setYaw(event.getYaw() + (float) (Math.sin(time * 2.1 + 1) * amount * 0.6));
        event.setRoll(event.getRoll() + (float) (Math.sin(time * 3.7) * amount * 0.8));
    }
}
