package ru.cannons;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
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
import net.minecraft.world.phys.HitResult;

public class ClientEvents {

    @Mod.EventBusSubscriber(modid = Cannons.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static class ModBus {
        @SubscribeEvent
        public static void models(ModelEvent.RegisterAdditional event) {
            for (CannonType type : CannonType.values()) {
                event.register(CannonRenderer.modelId(type, "carriage"));
                event.register(CannonRenderer.modelId(type, "barrel"));
                if (type.barrels > 1) {
                    event.register(CannonRenderer.modelId(type, "lever"));
                }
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
        /** На что наведён прицел: пушка и был ли это рычаг. */
        private record Aim(CannonBlockEntity cannon, boolean lever) {
        }

        private static Aim aim() {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null || mc.player == null) {
                return null;
            }
            // прямо по блоку пушки
            if (mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                    && mc.level.getBlockEntity(hit.getBlockPos()) instanceof CannonBlockEntity cannon) {
                return new Aim(cannon, false);
            }
            Vec3 eye = mc.player.getEyePosition();
            Vec3 end = eye.add(mc.player.getViewVector(1.0F).scale(6));
            // то, что ближе (другой блок или существо), перекрывает пушку
            double limit = mc.hitResult != null && mc.hitResult.getType() != HitResult.Type.MISS
                    ? mc.hitResult.getLocation().distanceTo(eye) : 6;
            Aim best = null;
            double bestDistance = Double.MAX_VALUE;
            BlockPos center = mc.player.blockPosition();
            for (BlockPos pos : BlockPos.betweenClosed(center.offset(-10, -4, -10), center.offset(10, 4, 10))) {
                if (!(mc.level.getBlockState(pos).getBlock() instanceof CannonBlock block)
                        || !(mc.level.getBlockEntity(pos) instanceof CannonBlockEntity cannon)) {
                    continue;
                }
                if (block.type.barrels > 1) {
                    Vec3 lever = block.leverPos(pos, cannon);
                    if (new AABB(lever, lever).inflate(0.4, 0.5, 0.4).clip(eye, end).isPresent()) {
                        return new Aim(cannon, true);
                    }
                }
                AABB box = block.hitBox(pos);
                Vec3 point = box.contains(eye) ? eye : box.clip(eye, end).orElse(null);
                if (point != null) {
                    double distance = point.distanceTo(eye);
                    if (distance <= limit && distance < bestDistance) {
                        best = new Aim(cannon, false);
                        bestDistance = distance;
                    }
                }
            }
            return best;
        }

        // ПКМ по рычагу или по большой зоне пушки
        @SubscribeEvent
        public static void use(InputEvent.InteractionKeyMappingTriggered event) {
            if (!event.isUseItem()) {
                return;
            }
            Aim aim = aim();
            if (aim != null) {
                if (event.getHand() == InteractionHand.MAIN_HAND) {
                    Cannons.CHANNEL.sendToServer(new UsePacket(aim.cannon().getBlockPos(), aim.lever()));
                }
                event.setCanceled(true);
                event.setSwingHand(true);
            }
        }

        // Shift + колесо над пушкой меняет дальность
        @SubscribeEvent
        public static void scroll(InputEvent.MouseScrollingEvent event) {
            Minecraft mc = Minecraft.getInstance();
            Aim aim = mc.screen == null && mc.player != null && mc.player.isShiftKeyDown()
                    && event.getScrollDelta() != 0 ? aim() : null;
            if (aim != null) {
                CannonBlockEntity cannon = aim.cannon();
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
            if (event.phase != TickEvent.Phase.END || mc.player == null) {
                return;
            }
            Aim aim = aim();
            if (aim == null) {
                return;
            }
            CannonBlockEntity cannon = aim.cannon();
            if (aim.lever()) {
                mc.player.displayClientMessage(Component.translatable("message.medievalcannons.lever",
                        cannon.getLoaded(), cannon.type().barrels, cannon.getRange()), true);
            } else {
                int compass = (cannon.getYaw() + 180) % 360; // 0 = север, 90 = восток
                Component text = Component.translatable("message.medievalcannons.info",
                        cannon.getRange(), cannon.type().maxRange, Math.round(cannon.pitch()), compass);
                if (cannon.type().barrels > 1) {
                    text = text.copy().append(Component.translatable("message.medievalcannons.loaded",
                            cannon.getLoaded(), cannon.type().barrels));
                }
                mc.player.displayClientMessage(text, true);
            }
        }
    }
}
