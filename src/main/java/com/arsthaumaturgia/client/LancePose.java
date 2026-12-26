package com.arsthaumaturgia.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.fml.common.asm.enumextension.EnumProxy;
import net.neoforged.neoforge.client.IArmPoseTransformer;

/** The arm pose that follows {@link LanceMotion}. Added to the vanilla enum by META-INF/enumextensions.json. */
public final class LancePose {
    private static final IArmPoseTransformer FOLLOW = LancePose::apply;

    public static final EnumProxy<HumanoidModel.ArmPose> PARAMS = new EnumProxy<>(HumanoidModel.ArmPose.class, false, FOLLOW);

    private LancePose() {}

    private static void apply(HumanoidModel<?> model, LivingEntity entity, HumanoidArm arm) {
        ModelPart part = arm == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
        LanceMotion motion = LanceMotion.of(entity);
        if (motion == null) {
            part.xRot = part.xRot * 0.5F - (float) (Math.PI / 10);
            part.yRot = 0.0F;
            return;
        }
        motion.poseArm(part, model.head);
    }
}
