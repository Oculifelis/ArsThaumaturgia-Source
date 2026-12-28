package com.arsthaumaturgia.weapon.giant;

import com.arsthaumaturgia.boss.model.BossRenderer.Skin;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** A thrown page is a small one of the pages the Unwritten Hierophant throws. It turns as it flies and lies flat on what it sticks to. */
final class PageFanPageRenderer extends EntityRenderer<PageFanPage> {
    private static final float SCALE = 0.5F;
    /** From the edge a page hangs by to its middle, in blocks. */
    private static final float MIDDLE = 9.5F / 16;

    private final Skin skin;
    private final int[] pages;

    PageFanPageRenderer(EntityRendererProvider.Context context) {
        super(context);
        skin = new Skin(context.getResourceManager(), "unwritten_hierophant");
        pages = new int[] {skin.bone("pageR"), skin.bone("pageL")};
    }

    @Override
    public void render(PageFanPage page, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        if (page.stuckTo() != null) {
            pose.mulPose(Axis.YP.rotation(Mth.HALF_PI - page.side()));
            pose.translate(0, 0, 0.04);
            pose.mulPose(Axis.ZP.rotationDegrees(page.getId() * 37 % 30 - 15));
        } else {
            float time = page.tickCount + partialTick + page.getId() * 7;
            pose.translate(0, page.getBbHeight() / 2, 0);
            pose.mulPose(Axis.YP.rotationDegrees(time * 31));
            pose.mulPose(Axis.XP.rotationDegrees(25 * Mth.sin(time * 0.35F)));
            pose.mulPose(Axis.ZP.rotationDegrees(20 * Mth.cos(time * 0.27F)));
        }
        pose.scale(SCALE, SCALE, SCALE);
        pose.translate(0, MIDDLE, 0);
        skin.piece(pages[page.getId() & 1], pose, buffers, light);
        pose.popPose();
        super.render(page, yaw, partialTick, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(PageFanPage page) {
        return skin.texture();
    }
}
