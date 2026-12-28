package com.arsthaumaturgia.weapon.spare;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** An archwood thorn that shoots up out of the ground and sinks back into it. */
final class LanceThornRenderer extends EntityRenderer<LanceThorn> {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(ArsThaumaturgia.id("lance_thorn"), "main");
    private static final ResourceLocation TEXTURE = ArsThaumaturgia.id("textures/entity/lance_thorn.png");
    private static final float RISE = 3, SINK = 6, DEPTH = 1.6F;

    private final ModelPart thorn;

    LanceThornRenderer(EntityRendererProvider.Context context) {
        super(context);
        thorn = context.bakeLayer(LAYER);
    }

    @Override
    public void render(LanceThorn entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        float age = entity.tickCount + partialTick;
        float up = Mth.clamp(Math.min(age / RISE, (LanceThorn.LIFE - age) / SINK), 0, 1);
        up = 1 - (1 - up) * (1 - up);
        if (up > 0) {
            pose.pushPose();
            pose.translate(0, (up - 1) * DEPTH, 0);
            // Each thorn of a line stands its own way round.
            pose.mulPose(Axis.YP.rotationDegrees(entity.getId() * 137 % 360));
            pose.scale(-1, -1, 1);
            thorn.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), light, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
        super.render(entity, yaw, partialTick, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(LanceThorn entity) {
        return TEXTURE;
    }
}
