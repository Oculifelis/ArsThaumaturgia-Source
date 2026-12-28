package com.arsthaumaturgia.summon.stag;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** The Stag with its glowing runes and the star between its antlers, which always faces the viewer. */
final class StagRenderer extends MobRenderer<Stag, StagModel> {
    private static final ResourceLocation GLOW = ArsThaumaturgia.id("textures/entity/familiar_archwood_stag_glow.png");

    StagRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new StagModel(), 0.9F);
        addLayer(new Glow());
    }

    @Override
    public @NotNull ResourceLocation getTextureLocation(@NotNull Stag stag) {
        return Stag.TEXTURE;
    }

    /** It sinks onto its chest and does not tip over. */
    @Override
    protected float getFlipDegrees(@NotNull Stag stag) {
        return 0;
    }

    private final class Glow extends RenderLayer<Stag, StagModel> {
        /** Where the star sits on the texture, in pixels, and how large it is. */
        private static final float U = 64, V = 31, SIZE = 25;

        Glow() {
            super(StagRenderer.this);
        }

        @Override
        public void render(@NotNull PoseStack pose, @NotNull MultiBufferSource buffers, int light, @NotNull Stag stag, float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
            if (stag.isInvisible()) return;
            VertexConsumer out = buffers.getBuffer(RenderType.entityTranslucentEmissive(GLOW));
            getParentModel().renderToBuffer(pose, out, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            if (StagModel.ownEyes(stag)) return;
            pose.pushPose();
            getParentModel().toStar(pose);
            Matrix4f at = pose.last().pose();
            Vector3f middle = at.getTranslation(new Vector3f());
            float half = SIZE / 32 * at.getScale(new Vector3f()).x;
            Matrix4f flat = new Matrix4f().translation(middle).rotate(entityRenderDispatcher.cameraOrientation());
            PoseStack.Pose last = pose.last();
            for (int i = 0; i < 4; i++) {
                int right = i == 1 || i == 2 ? 1 : 0, up = i > 1 ? 1 : 0;
                out.addVertex(flat, (right * 2 - 1) * half, (up * 2 - 1) * half, 0).setColor(-1)
                        .setUv((U + right * SIZE) / 256, (V + (1 - up) * SIZE) / 128)
                        .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(last, 0, 1, 0);
            }
            pose.popPose();
        }
    }
}
