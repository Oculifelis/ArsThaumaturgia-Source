package com.arsthaumaturgia.weapon.flail;

import com.fundamentum.whip.WhipVec;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.joml.Matrix3f;
import org.joml.Quaternionf;

/** Draws one baked model per link. A link model lies along y, middle at 8 8 8, with its wide side along x. */
public final class LinkModels {
    private LinkModels() {}

    public static RenderType sheet() {
        return Sheets.cutoutBlockSheet();
    }

    /**
     * @param middle where the model's middle goes, seen from the camera
     * @param along  the link's unit direction, away from the hand
     * @param side   its unit side vector
     * @param width  scale across the link
     * @param length scale along the link
     */
    public static void draw(PoseStack pose, VertexConsumer buffer, ModelResourceLocation model, WhipVec middle, WhipVec along, WhipVec side,
            float width, float length, int light) {
        Minecraft mc = Minecraft.getInstance();
        WhipVec face = side.cross(along);
        pose.pushPose();
        pose.translate(middle.x(), middle.y(), middle.z());
        pose.mulPose(new Quaternionf().setFromNormalized(new Matrix3f(
                (float) side.x(), (float) side.y(), (float) side.z(),
                (float) along.x(), (float) along.y(), (float) along.z(),
                (float) face.x(), (float) face.y(), (float) face.z())));
        pose.scale(width, length, width);
        pose.translate(-0.5F, -0.5F, -0.5F);
        // No render type: a model built from parts gives nothing when asked for one without a block.
        mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(), buffer, null, mc.getModelManager().getModel(model),
                1, 1, 1, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
        pose.popPose();
    }
}
