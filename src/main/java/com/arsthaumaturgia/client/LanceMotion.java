package com.arsthaumaturgia.client;

import com.arsthaumaturgia.hooks.FeatureHooks;
import com.arsthaumaturgia.weapon.SourcewoodLanceItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

/**
 * How a player moves the Sourcewood Lance: raised beside the head while it is drawn, driven forward when it is let go,
 * then back to rest. Vanilla snaps between its spear pose and the normal one, and only turns its own trident around in
 * the raised hand, so the whole motion is worked out here for both views.
 */
public final class LanceMotion {
    private static final float DRAW = 8.0F;
    private static final float STAB = 3.0F;
    private static final float HOLD = 2.0F;
    private static final float RECOVER = 8.0F;
    private static final float LOWER = 6.0F;

    private static final float ARM_UP = -172.0F * Mth.DEG_TO_RAD;
    private static final float ARM_OUT = -88.0F * Mth.DEG_TO_RAD;

    private static final Map<LivingEntity, LanceMotion> MOTIONS = new WeakHashMap<>();

    private enum Phase { DRAWING, STABBING, LOWERING }

    private Phase phase = Phase.DRAWING;
    private InteractionHand hand = InteractionHand.MAIN_HAND;
    private float start;
    private float seen;
    private int drawn;
    private boolean thrown;
    // Where the motion stood when the phase began, and where it stands now.
    private float fromUp;
    private float fromOut;
    private float up;
    private float out;
    // The arm as the pose left it, for turning the lance in the hand.
    private float restAngle;
    private float setAngle;
    private float pitch;

    private LanceMotion() {}

    /** The motion a creature is in the middle of, or null when it holds the lance at rest. */
    static LanceMotion of(LivingEntity entity) {
        return MOTIONS.get(entity);
    }

    private static boolean lance(ItemStack stack) {
        return stack.getItem() instanceof SourcewoodLanceItem;
    }

    /** Brings the motion of this creature up to the current frame. */
    private static LanceMotion update(LivingEntity entity, float partialTick) {
        float now = entity.tickCount + partialTick;
        boolean drawing = entity.isUsingItem() && lance(entity.getUseItem());
        LanceMotion motion = MOTIONS.get(entity);
        if (motion != null && (now < motion.seen - 1.0F || now > motion.seen + 20.0F)) {
            MOTIONS.remove(entity);
            motion = null;
        }
        if (motion == null) {
            if (!drawing) return null;
            motion = new LanceMotion();
            motion.start = now - Math.min(entity.getTicksUsingItem() + partialTick, DRAW);
            motion.hand = entity.getUsedItemHand();
            MOTIONS.put(entity, motion);
        }
        motion.seen = now;
        if (drawing) {
            if (motion.phase != Phase.DRAWING || motion.hand != entity.getUsedItemHand()) {
                motion.begin(Phase.DRAWING, now);
                motion.hand = entity.getUsedItemHand();
            }
            motion.drawn = entity.getTicksUsingItem();
            motion.thrown = entity.isShiftKeyDown();
        } else if (motion.phase == Phase.DRAWING) {
            motion.begin(motion.drawn >= SourcewoodLanceItem.DRAW_TICKS - 1 ? Phase.STABBING : Phase.LOWERING, now);
        }
        ItemStack held = entity.getItemInHand(motion.hand);
        boolean following = held.isEmpty() && motion.thrown && motion.phase == Phase.STABBING;
        if (!lance(held) && !following || !motion.advance(now - motion.start)) {
            MOTIONS.remove(entity);
            return null;
        }
        return motion;
    }

    private void begin(Phase next, float now) {
        phase = next;
        start = now;
        fromUp = up;
        fromOut = out;
    }

    /** Works out the pose this long into the phase; false once the motion is over. */
    private boolean advance(float time) {
        switch (phase) {
            case DRAWING -> {
                float t = ease(time / DRAW);
                up = Mth.lerp(t, fromUp, 1.0F);
                out = Mth.lerp(t, fromOut, 0.0F);
            }
            case STABBING -> {
                if (time < STAB + HOLD) {
                    float t = ease(time / STAB);
                    up = Mth.lerp(t, fromUp, 0.0F);
                    out = Mth.lerp(t, fromOut, 1.0F);
                } else {
                    up = 0.0F;
                    out = 1.0F - ease((time - STAB - HOLD) / RECOVER);
                }
                return time < STAB + HOLD + RECOVER;
            }
            case LOWERING -> {
                float t = 1.0F - ease(time / LOWER);
                up = fromUp * t;
                out = fromOut * t;
                return time < LOWER;
            }
        }
        return true;
    }

    private static float ease(float t) {
        t = Mth.clamp(t, 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }

    /** How far the lance has turned from resting in the hand to pointing where the holder looks. */
    private float aim() {
        return Math.min(1.0F, up + out);
    }

    // Third person

    /** Gives the player the lance pose while it is in use. Runs after vanilla has chosen its poses for the frame. */
    public static void onRenderPlayer(RenderPlayerEvent.Pre event) {
        if (!(event.getEntity() instanceof LivingEntity entity)) return;
        LanceMotion motion = update(entity, event.getPartialTick());
        if (motion == null) return;
        // Without the hook that turns the lance it would point backward, so it just stays down.
        HumanoidModel.ArmPose pose = FeatureHooks.ok("LanceTurnMixin") ? LancePose.PARAMS.getValue() : HumanoidModel.ArmPose.ITEM;
        PlayerModel<?> model = event.getRenderer().getModel();
        if (motion.arm(entity) == HumanoidArm.RIGHT) model.rightArmPose = pose;
        else model.leftArmPose = pose;
    }

    private HumanoidArm arm(LivingEntity entity) {
        return hand == InteractionHand.MAIN_HAND ? entity.getMainArm() : entity.getMainArm().getOpposite();
    }

    void poseArm(ModelPart part, ModelPart head) {
        restAngle = part.xRot * 0.5F - (float) (Math.PI / 10);
        pitch = Mth.clamp(head.xRot, -1.4F, 1.4F);
        setAngle = restAngle * (1.0F - aim()) + up * (ARM_UP + pitch * 0.6F) + out * (ARM_OUT + pitch);
        part.xRot = setAngle;
        part.yRot = head.yRot * aim();
    }

    /** Turns the lance about the fist so its tip stays ahead of the holder whatever the arm does. */
    public static void turnInHand(LivingEntity entity, ItemStack stack, HumanoidArm arm, HumanoidModel<?> model, PoseStack pose) {
        if (!lance(stack)) return;
        LanceMotion motion = MOTIONS.get(entity);
        if (motion == null || motion.arm(entity) != arm) return;
        float angle = (arm == HumanoidArm.RIGHT ? model.rightArm : model.leftArm).xRot;
        // Crouching and breathing move the arm a little more after the pose is set.
        float tip = Mth.lerp(motion.aim(), motion.restAngle + angle - motion.setAngle, motion.pitch);
        pose.translate(0.0F, 0.0F, GRIP);
        pose.mulPose(Axis.XP.rotation(angle - tip));
        pose.translate(0.0F, 0.0F, -GRIP);
    }

    private static final float GRIP = 1.25F / 16.0F;

    // First person

    /** Moves the lance in the player's own view. */
    public static final IClientItemExtensions FIRST_PERSON = new IClientItemExtensions() {
        @Override
        public boolean applyForgeHandTransform(PoseStack pose, LocalPlayer player, HumanoidArm arm, ItemStack stack, float partialTick,
                float equip, float swing) {
            LanceMotion motion = update(player, partialTick);
            if (motion == null || motion.arm(player) != arm) return false;
            motion.poseView(pose, arm == HumanoidArm.RIGHT ? 1 : -1, player.getTicksUsingItem() + partialTick, equip, swing);
            return true;
        }
    };

    private void poseView(PoseStack pose, int side, float ticks, float equip, float swing) {
        float root = Mth.sqrt(swing);
        pose.translate(side * -0.4F * Mth.sin(root * Mth.PI), 0.2F * Mth.sin(root * Mth.TWO_PI), -0.2F * Mth.sin(swing * Mth.PI));
        float rest = 1.0F - aim();
        float x = 0.56F * rest + 0.52F * up + 0.36F * out;
        float y = -0.52F * rest - 0.30F * up - 0.34F * out;
        float z = -0.72F * rest - 0.42F * up - 1.15F * out;
        if (phase == Phase.DRAWING && ticks > DRAW) y += Mth.sin(ticks * 1.3F) * 0.003F;
        pose.translate(side * x, y - 0.6F * equip, z);
        float turn = Mth.sin(swing * swing * Mth.PI);
        float dip = Mth.sin(root * Mth.PI);
        pose.mulPose(Axis.YP.rotationDegrees(side * -20.0F * turn));
        pose.mulPose(Axis.ZP.rotationDegrees(side * -20.0F * dip));
        pose.mulPose(Axis.XP.rotationDegrees(-80.0F * dip));
        // The lance leans in so its tip ends near the crosshair.
        pose.mulPose(Axis.YP.rotationDegrees(side * (9.0F * up + 11.0F * out)));
        pose.mulPose(Axis.XP.rotationDegrees(-80.0F * up - 78.0F * out));
    }
}
