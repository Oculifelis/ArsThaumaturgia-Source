package com.arsthaumaturgia.boss.loom;

import com.arsthaumaturgia.boss.ModelBoss;
import com.arsthaumaturgia.boss.model.BossRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Draws the loom, and its glowing threads, tie and beam as ribbons that face the camera. */
final class WalkingLoomRenderer extends BossRenderer<WalkingLoom> {
    private static final int VIOLET = 0xB56BFF;
    private static final int WHITE = 0xFFFFFF;
    /** Lengths a thread is drawn in, so it can swing. */
    private static final int LENGTHS = 8;

    private float[] numbers = new float[LoomPose.SIZE];

    WalkingLoomRenderer(EntityRendererProvider.Context context) {
        super(context, "auric_loom_warden", 3);
    }

    @Override
    protected void pose(WalkingLoom loom, float partialTick) {
        numbers = loom.pose(partialTick);
        loom.feet.rock(numbers, partialTick);
        LoomPose.pose(rig, numbers, loom.feet.pixels(loom.getPosition(partialTick), turn(loom, partialTick), partialTick), time(loom, partialTick), loom.flinch(partialTick));
    }

    private Vec3 at(String bone, Vector3f rest, float turn) {
        return ModelBoss.turned(ModelBoss.blocks(rig.at(bone, rest.x, rest.y, rest.z)), turn);
    }

    @Override
    protected void extras(WalkingLoom loom, float turn, float partialTick, PoseStack pose, MultiBufferSource buffers) {
        Vec3 camera = entityRenderDispatcher.camera.getPosition().subtract(loom.getPosition(partialTick));
        float time = time(loom, partialTick);
        Matrix4f matrix = pose.last().pose();
        VertexConsumer out = buffers.getBuffer(RenderType.lightning());

        // Threads that are being woven can't be cut yet, so they stay dim until the loom walks again.
        float glow = loom.act() == WalkingLoom.Act.WEAVE ? 0.3F : 0.85F;
        for (int t = 0; t < WalkingLoom.THREADS; t++) {
            float spun = loom.spun(t, partialTick);
            if (spun <= 0) continue;
            int side = WalkingLoom.side(t), leg = WalkingLoom.leg(t);
            Vec3 top = at("frame", LoomPose.threadTop(side, leg), turn), foot = at("shin" + side + leg, LoomPose.threadFoot(side, leg), turn);
            Vec3 last = foot;
            for (int i = 1; i <= LENGTHS; i++) {
                float k = i / (float) LENGTHS;
                // Tied at both ends, it hums in between. A cut one whips about as it runs back to the leg.
                float swing = Mth.sin(k * spun * Mth.PI) * 0.09F + (1 - spun) * k * 0.7F;
                Vec3 next = foot.lerp(top, k * spun).add(0, swing * Mth.sin(time * 0.55F + k * 7 + t) - Mth.sin(k * spun * Mth.PI) * 0.12F, swing * Mth.cos(time * 0.4F + k * 5 + t * 2));
                // A brighter spot runs along it to the leg.
                float spark = Math.max(0, 1 - Math.abs(Mth.frac(1 - time / 34 + t * 0.37F) - k) * 5);
                glowing(out, matrix, camera, last, next, 0.12F + 0.07F * spark, glow * (0.75F + 0.25F * spark));
                last = next;
            }
        }

        Vec3 eye = at("cloth", LoomPose.EYE_AT, turn);
        eye(out, matrix, eye, turn, numbers[LoomPose.EYE], time);
        if (loom.isDeadOrDying()) return;
        float ticks = loom.actTicks() + partialTick;
        Vec3 end = loom.eyeCentre().subtract(loom.position()).add(loom.aim(partialTick));
        switch (loom.act()) {
            case TIE -> {
                if (ticks < WalkingLoom.TIE_HIT) ribbon(out, matrix, camera, eye, end, 0.03F, VIOLET, 0.25F + 0.4F * ticks / WalkingLoom.TIE_HIT);
                else glowing(out, matrix, camera, eye, end, 0.12F, 1 - (ticks - WalkingLoom.TIE_HIT) / (WalkingLoom.TIE_END + 1 - WalkingLoom.TIE_HIT));
            }
            case BEAM -> {
                if (ticks < WalkingLoom.BEAM_START) ribbon(out, matrix, camera, eye, end, 0.05F, VIOLET, 0.15F + 0.4F * ticks / WalkingLoom.BEAM_START);
                else glowing(out, matrix, camera, eye, end, 0.4F + 0.05F * Mth.sin(time * 1.3F), 0.9F);
            }
            default -> {}
        }
    }

    /** Light gathers in the woven eye before it is used. */
    private void eye(VertexConsumer out, Matrix4f matrix, Vec3 at, float turn, float light, float time) {
        if (light <= 0.02F) return;
        Vec3 right = ModelBoss.turned(new Vec3(1, 0, 0), turn), up = new Vec3(0, 1, 0), front = at.add(ModelBoss.turned(new Vec3(0, 0, 0.12), turn));
        for (int i = 0; i < 3; i++) {
            double half = (0.5 - i * 0.14) * (0.6 + 0.4 * light) + 0.03 * Mth.sin(time * 0.8F + i);
            int color = (int) (Mth.clamp(light, 0, 1) * (40 + 50 * i)) << 24 | (i == 2 ? WHITE : VIOLET);
            Vec3 x = right.scale(half), y = up.scale(half * 0.7), z = front.add(ModelBoss.turned(new Vec3(0, 0, 0.02 * i), turn));
            quad(out, matrix, color, z.subtract(x).subtract(y), z.add(x).subtract(y), z.add(x).add(y), z.subtract(x).add(y));
            quad(out, matrix, color, z.subtract(x).add(y), z.add(x).add(y), z.add(x).subtract(y), z.subtract(x).subtract(y));
        }
    }

    private static void glowing(VertexConsumer out, Matrix4f matrix, Vec3 camera, Vec3 from, Vec3 to, float half, float alpha) {
        ribbon(out, matrix, camera, from, to, half, VIOLET, alpha * 0.35F);
        ribbon(out, matrix, camera, from, to, half * 0.6F, VIOLET, alpha * 0.6F);
        ribbon(out, matrix, camera, from, to, half * 0.25F, WHITE, alpha);
    }

    private static void ribbon(VertexConsumer out, Matrix4f matrix, Vec3 camera, Vec3 from, Vec3 to, float half, int rgb, float alpha) {
        Vec3 side = to.subtract(from).cross(camera.subtract(from.lerp(to, 0.5)));
        if (alpha <= 0 || side.lengthSqr() < 1e-6) return;
        side = side.normalize().scale(half);
        int color = (int) (Mth.clamp(alpha, 0, 1) * 255) << 24 | rgb;
        // Both windings, so the ribbon shows from either side.
        quad(out, matrix, color, from.add(side), from.subtract(side), to.subtract(side), to.add(side));
        quad(out, matrix, color, to.add(side), to.subtract(side), from.subtract(side), from.add(side));
    }

    private static void quad(VertexConsumer out, Matrix4f matrix, int color, Vec3... corners) {
        for (Vec3 c : corners) out.addVertex(matrix, (float) c.x, (float) c.y, (float) c.z).setColor(color);
    }
}
