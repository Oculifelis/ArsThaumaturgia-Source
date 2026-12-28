package com.arsthaumaturgia.boss.giant;

import com.arsthaumaturgia.boss.model.BossRenderer.Skin;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** A flying page is one of the pages that hang from the giant's books. */
final class InkGiantPageRenderer extends EntityRenderer<InkGiantPage> {
    private final Skin skin;
    private final int[] pages;

    InkGiantPageRenderer(EntityRendererProvider.Context context) {
        super(context);
        skin = new Skin(context.getResourceManager(), "unwritten_hierophant");
        pages = new int[] {skin.bone("pageR"), skin.bone("pageL")};
    }

    @Override
    public void render(InkGiantPage page, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        float time = page.tickCount + partialTick + page.getId() * 7;
        pose.pushPose();
        pose.translate(0, page.getBbHeight() / 2, 0);
        pose.mulPose(Axis.YP.rotationDegrees(time * 23));
        pose.mulPose(Axis.XP.rotationDegrees(25 * Mth.sin(time * 0.35F)));
        pose.mulPose(Axis.ZP.rotationDegrees(20 * Mth.cos(time * 0.27F)));
        pose.translate(0, 9.5F / 16, 0);
        skin.piece(pages[page.getId() & 1], pose, buffers, light);
        pose.popPose();
        super.render(page, yaw, partialTick, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(InkGiantPage page) {
        return skin.texture();
    }
}
