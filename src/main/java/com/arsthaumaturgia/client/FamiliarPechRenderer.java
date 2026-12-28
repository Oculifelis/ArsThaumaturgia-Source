package com.arsthaumaturgia.client;

import com.arsthaumaturgia.critter.FamiliarPech;
import com.leclowndu93150.thaumaturge.client.model.entity.PechModel;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Draws the Pech familiar with the Thaumaturge Pech model at familiar size. */
public class FamiliarPechRenderer extends MobRenderer<FamiliarPech, FamiliarPechRenderer.Model> {
    public FamiliarPechRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new Model(PechModel.createLayer().bakeRoot()), 0.3F);
        // renderers are made again on every resource reload, so this also brings the texture back after a reload without its source
        Minecraft.getInstance().getTextureManager().register(FamiliarPech.TEXTURE, new PechFamiliarTexture());
    }

    @Override
    public ResourceLocation getTextureLocation(FamiliarPech entity) {
        return FamiliarPech.TEXTURE;
    }

    @Override
    protected void scale(FamiliarPech entity, PoseStack pose, float partialTick) {
        pose.scale(0.6F, 0.6F, 0.6F);
    }

    public static class Model extends HierarchicalModel<FamiliarPech> {
        private final PechModel pech;

        public Model(ModelPart root) {
            this.pech = new PechModel(root);
        }

        @Override
        public ModelPart root() {
            return pech.root();
        }

        @Override
        public void setupAnim(FamiliarPech entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
            root().getAllParts().forEach(ModelPart::resetPose);
            pech.head.yRot = netHeadYaw * Mth.DEG_TO_RAD;
            pech.head.xRot = headPitch * Mth.DEG_TO_RAD;
            float swing = Mth.cos(limbSwing * 0.6662F) * 1.4F * limbSwingAmount;
            pech.rightLeg.xRot = swing;
            pech.leftLeg.xRot = -swing;
            pech.rightArm.xRot = -swing * 0.8F;
            pech.leftArm.xRot = swing * 0.8F;
            pech.pack.yRot = Mth.sin(ageInTicks * 0.05F) * 0.05F;
        }
    }
}
