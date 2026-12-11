package com.arsthaumaturgia.client;

import com.arsthaumaturgia.client.gen.SourcestoneBulwarkLayer;
import com.arsthaumaturgia.critter.SourcestoneBulwark;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Sourcestone Bulwark: painted box model, code-driven idle, walk and strike, and glowing mortar while it is fed. */
public class SourcestoneBulwarkRenderer extends MobRenderer<SourcestoneBulwark, SourcestoneBulwarkRenderer.Model> {
    public SourcestoneBulwarkRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new Model(SourcestoneBulwarkLayer.create().bakeRoot()), 1.0F);
        addLayer(new Glow(this));
    }

    @Override
    public ResourceLocation getTextureLocation(SourcestoneBulwark entity) {
        return SourcestoneBulwark.TEXTURE;
    }

    /** Mortar, eyes, chest gem and the Source in the back jar glow while the ward is fed; dark when it starves. */
    static final class Glow extends RenderLayer<SourcestoneBulwark, Model> {
        Glow(RenderLayerParent<SourcestoneBulwark, Model> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, SourcestoneBulwark entity, float limbSwing,
                           float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
            if (!entity.isFed() || entity.isInvisible()) return;
            getParentModel().renderToBuffer(pose, buffers.getBuffer(RenderType.eyes(SourcestoneBulwark.GLOW)), 0xF000F0, OverlayTexture.NO_OVERLAY);
        }
    }

    public static class Model extends HierarchicalModel<SourcestoneBulwark> {
        private final ModelPart root;
        private final ModelPart body;
        private final ModelPart head;
        private final ModelPart rightArm;
        private final ModelPart leftArm;
        private final ModelPart rightLeg;
        private final ModelPart leftLeg;

        public Model(ModelPart bakedRoot) {
            this.root = bakedRoot.getChild("root");
            this.body = root.getChild("body");
            this.head = body.getChild("head");
            this.rightArm = body.getChild("right_arm");
            this.leftArm = body.getChild("left_arm");
            this.rightLeg = root.getChild("right_leg");
            this.leftLeg = root.getChild("left_leg");
        }

        @Override
        public ModelPart root() {
            return root;
        }

        @Override
        public void setupAnim(SourcestoneBulwark entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
            root.getAllParts().forEach(ModelPart::resetPose);
            head.yRot = netHeadYaw * Mth.DEG_TO_RAD * 0.7F;
            head.xRot = headPitch * Mth.DEG_TO_RAD * 0.7F;

            // idle: slow heavy breath, shoulders settling, arms drifting a little out of phase
            float breath = Mth.sin(ageInTicks * 0.06F);
            body.y += breath * 0.35F;
            head.y -= breath * 0.15F;
            rightArm.zRot = 0.06F + Mth.sin(ageInTicks * 0.05F) * 0.03F;
            leftArm.zRot = -0.06F - Mth.sin(ageInTicks * 0.05F + 1.3F) * 0.03F;
            rightArm.xRot = Mth.sin(ageInTicks * 0.045F) * 0.03F;
            leftArm.xRot = Mth.sin(ageInTicks * 0.045F + 2.0F) * 0.03F;

            // walk: short ponderous stride, weight rolling from foot to foot, arms swinging against the legs
            float amt = Math.min(limbSwingAmount, 1.0F);
            float stride = Mth.cos(limbSwing * 0.55F);
            rightLeg.xRot = stride * 0.85F * amt;
            leftLeg.xRot = -stride * 0.85F * amt;
            rightArm.xRot += -stride * 0.6F * amt;
            leftArm.xRot += stride * 0.6F * amt;
            body.zRot = stride * 0.05F * amt;
            body.yRot = stride * 0.06F * amt;
            body.y += Math.abs(Mth.sin(limbSwing * 0.55F)) * -0.8F * amt;

            // strike: both fists come down
            int atk = entity.attackAnim();
            if (atk > 0) {
                float f = atk - (ageInTicks - (int) ageInTicks);
                float wave = Mth.abs((f % 10.0F) - 5.0F) / 5.0F;
                float lift = -2.0F + 1.5F * wave;
                rightArm.xRot = lift;
                leftArm.xRot = lift;
            }
        }
    }
}
