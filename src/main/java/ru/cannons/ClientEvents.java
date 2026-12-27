package ru.cannons;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraft.world.phys.BlockHitResult;

public class ClientEvents {

    @Mod.EventBusSubscriber(modid = Cannons.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static class ModBus {
        @SubscribeEvent
        public static void models(ModelEvent.RegisterAdditional event) {
            for (CannonType type : CannonType.values()) {
                event.register(CannonRenderer.modelId(type, "carriage"));
                event.register(CannonRenderer.modelId(type, "barrel"));
            }
        }

        @SubscribeEvent
        public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerEntityRenderer(Cannons.SHELL.get(), context -> new ThrownItemRenderer<>(context, 2.0F, false));
            event.registerBlockEntityRenderer(Cannons.CANNON_BE.get(), CannonRenderer::new);
        }
    }

    @Mod.EventBusSubscriber(modid = Cannons.ID, value = Dist.CLIENT)
    public static class ForgeBus {
        private static CannonBlockEntity lookedAt() {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level != null && mc.hitResult instanceof BlockHitResult hit
                    && mc.level.getBlockEntity(hit.getBlockPos()) instanceof CannonBlockEntity cannon) {
                return cannon;
            }
            return null;
        }

        // Shift + колесо над пушкой меняет дальность
        @SubscribeEvent
        public static void scroll(InputEvent.MouseScrollingEvent event) {
            Minecraft mc = Minecraft.getInstance();
            CannonBlockEntity cannon = lookedAt();
            if (cannon != null && mc.player != null && mc.screen == null && mc.player.isShiftKeyDown()
                    && event.getScrollDelta() != 0) {
                int steps = event.getScrollDelta() > 0 ? 1 : -1;
                if (Screen.hasControlDown()) {
                    steps *= 5; // Ctrl = крутить в 5 раз быстрее
                }
                Cannons.CHANNEL.sendToServer(new ScrollPacket(cannon.getBlockPos(), steps));
                event.setCanceled(true); // чтобы не переключался слот
            }
        }

        // Пока смотришь на пушку, над хотбаром видны дальность и поворот
        @SubscribeEvent
        public static void tick(TickEvent.ClientTickEvent event) {
            Minecraft mc = Minecraft.getInstance();
            CannonBlockEntity cannon = lookedAt();
            if (event.phase == TickEvent.Phase.END && cannon != null && mc.player != null) {
                int compass = (cannon.getYaw() + 180) % 360; // 0 = север, 90 = восток
                mc.player.displayClientMessage(Component.translatable("message.medievalcannons.info",
                        cannon.getRange(), cannon.type().maxRange, Math.round(cannon.pitch()), compass), true);
            }
        }
    }
}
