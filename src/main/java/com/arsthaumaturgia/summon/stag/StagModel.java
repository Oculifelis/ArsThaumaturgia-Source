package com.arsthaumaturgia.summon.stag;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;

/** Puts the turns of {@link StagMotion} on the boxes of {@link StagMesh}. */
final class StagModel extends HierarchicalModel<Stag> {
    /** From the trunk to the light between the antlers. */
    private static final String[] TO_STAR = {"mid", "front", "neck", "neck2", "head", "node"};

    private final ModelPart root;
    private final ModelPart[] bones = new ModelPart[StagMotion.BONES.length];
    private final ModelPart[] toStar = new ModelPart[TO_STAR.length];
    private float part;

    StagModel() {
        // The leaves and hides are flat and painted on both sides, so each side draws only from the front.
        super(RenderType::entityCutout);
        root = StagMesh.create().bakeRoot();
        for (int i = 0; i < bones.length; i++) bones[i] = getAnyDescendantWithName(StagMotion.BONES[i]).orElseThrow();
        for (int i = 0; i < toStar.length; i++) toStar[i] = getAnyDescendantWithName(TO_STAR[i]).orElseThrow();
    }

    @Override
    public ModelPart root() {
        return root;
    }

    /** Whether the player looks out of the eyes of its rider. */
    static boolean ownEyes(Stag stag) {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && mc.player.getVehicle() == stag && mc.getCameraEntity() == mc.player && mc.options.getCameraType().isFirstPerson();
    }

    @Override
    public void prepareMobModel(Stag stag, float limbSwing, float limbSwingAmount, float partialTick) {
        part = partialTick;
    }

    @Override
    public void setupAnim(Stag stag, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        StagMotion motion = stag.motion();
        float body = Mth.rotLerp(part, stag.yBodyRotO, stag.yBodyRot), head = Mth.rotLerp(part, stag.yHeadRotO, stag.yHeadRot);
        double size = stag.getScale();
        motion.frame(part, Mth.lerp(part, stag.xo, stag.getX()) / size, Mth.lerp(part, stag.zo, stag.getZ()) / size, body,
                Mth.clamp(Mth.wrapDegrees(head - body), -60, 60), headPitch, ownEyes(stag) ? 1 : 0);
        for (int i = 0; i < bones.length; i++) {
            ModelPart bone = bones[i];
            double[] turn = motion.pose[i];
            bone.resetPose();
            bone.xRot = (float) -turn[0];
            bone.yRot = (float) -turn[1];
            bone.zRot = (float) turn[2];
            bone.x -= (float) turn[3];
            bone.y -= (float) turn[4];
            bone.z += (float) turn[5];
        }
        // The star would hang in the middle of the rider's view.
        toStar[toStar.length - 1].visible = !ownEyes(stag);
    }

    void toStar(PoseStack pose) {
        root.translateAndRotate(pose);
        for (ModelPart bone : toStar) bone.translateAndRotate(pose);
    }
}
