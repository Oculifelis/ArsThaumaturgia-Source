package com.arsthaumaturgia.boss.loom;

import com.arsthaumaturgia.boss.ModelBoss;
import com.arsthaumaturgia.boss.model.Moves;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Where the six feet of a loom stand, on the client. A foot stays put until the loom has moved on, then three step at a time. */
final class LoomFeet {
    private static final int FEET = 6, STEP_TICKS = 6;
    private static final double LIFT = 0.8, FAR = 0.75, LOST = 4;

    private final Vec3[] at = new Vec3[FEET], was = new Vec3[FEET], from = new Vec3[FEET];
    /** Ticks into a step, or -1 for a foot on the ground. */
    private final int[] step = new int[FEET];
    private int last;
    private float moving, movingWas, tilt, tiltWas;

    /** Feet 0 to 2 are on one side, 3 to 5 on the other. The outer two of one side go with the middle one of the other. */
    private static int group(int foot) {
        return (foot / 3 + foot % 3) % 2;
    }

    void tick(WalkingLoom loom, boolean stand) {
        Vec3 pace = new Vec3(loom.getX() - loom.xo, 0, loom.getZ() - loom.zo);
        Vec3[] home = new Vec3[FEET];
        double[] off = new double[FEET];
        boolean lost = at[0] == null || stand, stepping = false;
        double[] worst = new double[2];
        for (int i = 0; i < FEET; i++) {
            home[i] = ground(loom, loom.position().add(ModelBoss.turned(ModelBoss.blocks(LoomPose.foot(i / 3, i % 3)), loom.yBodyRot)).add(pace.scale(STEP_TICKS)));
            if (lost) continue;
            off[i] = at[i].distanceTo(home[i]);
            lost = off[i] > LOST;
            stepping |= step[i] >= 0;
            worst[group(i)] = Math.max(worst[group(i)], off[i]);
        }
        movingWas = moving;
        tiltWas = tilt;
        if (lost) {
            for (int i = 0; i < FEET; i++) {
                at[i] = was[i] = home[i];
                step[i] = -1;
            }
            moving = tilt = 0;
            return;
        }
        if (!stepping) {
            // Once it stands still, small slips are put right too.
            double far = pace.lengthSqr() < 1e-5 ? 0.3 : FAR;
            int next = worst[1 - last] > far ? 1 - last : worst[last] > far ? last : -1;
            if (next >= 0) {
                last = next;
                for (int i = 0; i < FEET; i++) {
                    if (group(i) != next || off[i] < 0.15) continue;
                    step[i] = 0;
                    from[i] = at[i];
                }
            }
        }
        float lifted = 0;
        for (int i = 0; i < FEET; i++) {
            was[i] = at[i];
            if (step[i] < 0) continue;
            float k = ++step[i] / (float) STEP_TICKS;
            at[i] = from[i].lerp(home[i], Moves.ease(k)).add(0, LIFT * Mth.sin(k * Mth.PI), 0);
            lifted = Math.max(lifted, Mth.sin(k * Mth.PI));
            if (step[i] >= STEP_TICKS) {
                at[i] = home[i];
                step[i] = -1;
            }
        }
        moving += ((lifted > 0 ? 1 : 0) - moving) * 0.25F;
        tilt += (lifted * (last == 0 ? 1 : -1) - tilt) * 0.5F;
    }

    private static Vec3 ground(WalkingLoom loom, Vec3 at) {
        var hit = loom.level().clip(new ClipContext(at.add(0, 1.8, 0), at.add(0, -1.8, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, loom));
        return hit.getType() == HitResult.Type.MISS || hit.isInside() ? at : hit.getLocation();
    }

    /** The feet as {@link LoomPose#pose} takes them. */
    float[] pixels(Vec3 loom, float yaw, float partialTick) {
        if (at[0] == null) return LoomPose.standing();
        float[] out = new float[FEET * 3];
        for (int i = 0; i < FEET; i++) {
            Vector3f px = ModelBoss.pixels(ModelBoss.turned(was[i].lerp(at[i], partialTick).subtract(loom), -yaw));
            out[i * 3] = px.x;
            out[i * 3 + 1] = px.y;
            out[i * 3 + 2] = px.z;
        }
        return out;
    }

    /** The frame rocks from one set of feet to the other. */
    void rock(float[] pose, float partialTick) {
        float walk = Mth.lerp(partialTick, movingWas, moving), side = Mth.lerp(partialTick, tiltWas, tilt);
        pose[LoomPose.CALM] *= 1 - walk;
        pose[LoomPose.TILT] += side * 3;
        pose[LoomPose.UP] += Math.abs(side) * 2.5F - walk * 1.5F;
        pose[LoomPose.LEAN] += walk * 3;
        pose[LoomPose.CLOTH] -= walk * 6;
    }
}
