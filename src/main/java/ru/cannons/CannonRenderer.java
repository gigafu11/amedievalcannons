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

import java.util.Locale;

/** Рисует модель пушки (models/block/*.json), повёрнутую на нужный угол. */
public class CannonRenderer implements BlockEntityRenderer<CannonBlockEntity> {
    public CannonRenderer(BlockEntityRendererProvider.Context context) {
    }

    public static ResourceLocation modelId(CannonType type) {
        return new ResourceLocation(Cannons.ID, "block/" + type.name().toLowerCase(Locale.ROOT));
    }

    @Override
    public void render(CannonBlockEntity cannon, float partialTick, PoseStack pose, MultiBufferSource buffer,
                       int light, int overlay) {
        BakedModel model = Minecraft.getInstance().getModelManager().getModel(modelId(cannon.type()));

        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-cannon.getYaw()));
        pose.translate(-0.5, 0, -0.5);
        Minecraft.getInstance().getBlockRenderer().getModelRenderer().renderModel(pose.last(),
                buffer.getBuffer(Sheets.solidBlockSheet()), null, model, 1.0F, 1.0F, 1.0F, light, overlay);
        pose.popPose();
    }
}
