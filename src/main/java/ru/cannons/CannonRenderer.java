package ru.cannons;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.Locale;

/** Рисует модель пушки (models/block/*.json), повёрнутую на нужный угол. */
public class CannonRenderer implements BlockEntityRenderer<CannonBlockEntity> {
    public CannonRenderer(BlockEntityRendererProvider.Context context) {
    }

    public static ResourceLocation modelId(CannonType type, String part) {
        return new ResourceLocation(Cannons.ID, "block/" + type.name().toLowerCase(Locale.ROOT) + "_" + part);
    }

    @Override
    public void render(CannonBlockEntity cannon, float partialTick, PoseStack pose, MultiBufferSource buffer,
                       int light, int overlay) {
        float yaw = Mth.rotLerp(partialTick, cannon.lastYaw, cannon.shownYaw);
        float pitch = Mth.lerp(partialTick, cannon.lastPitch, cannon.shownPitch);

        // откат ствола после выстрела
        float age = cannon.getLevel().getGameTime() - cannon.getShotTime() + partialTick;
        float recoil = age >= 0 && age < 12 ? (1 - age / 12) * 4 / 16F : 0;

        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-yaw));
        float size = cannon.type().scale;
        pose.scale(size, size, size);
        pose.translate(-0.5, 0, -0.5);
        draw(modelId(cannon.type(), "carriage"), pose, buffer, light, overlay);

        // рычаг мортиры откидывается назад при залпе
        if (cannon.type().barrels > 1) {
            float pull = age >= 0 && age < 20 ? 1 - age / 20 : 0;
            pose.pushPose();
            pose.translate(0.5, 2 / 16F, -4 / 16F);
            pose.mulPose(Axis.XP.rotationDegrees(25 - 60 * pull));
            pose.translate(-0.5, -2 / 16F, 4 / 16F);
            draw(modelId(cannon.type(), "lever"), pose, buffer, light, overlay);
            pose.popPose();
        }

        // ствол качается вокруг оси на лафете
        pose.translate(0.5, 9 / 16F, 0.5);
        pose.mulPose(Axis.XP.rotationDegrees(-pitch));
        pose.translate(-0.5, -9 / 16F, -0.5 - recoil);
        draw(modelId(cannon.type(), "barrel"), pose, buffer, light, overlay);
        pose.popPose();
    }

    private void draw(ResourceLocation id, PoseStack pose, MultiBufferSource buffer, int light, int overlay) {
        BakedModel model = Minecraft.getInstance().getModelManager().getModel(id);
        Minecraft.getInstance().getBlockRenderer().getModelRenderer().renderModel(pose.last(),
                buffer.getBuffer(Sheets.solidBlockSheet()), null, model, 1.0F, 1.0F, 1.0F, light, overlay);
    }
}
