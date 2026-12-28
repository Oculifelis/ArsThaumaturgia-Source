package com.arsthaumaturgia.boss.model;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.arsthaumaturgia.boss.ModelBoss;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.io.IOException;
import java.io.UncheckedIOException;

/** Draws a boss from its block model. Texels that glow are drawn a second time at full light. */
public abstract class BossRenderer<E extends ModelBoss> extends EntityRenderer<E> {
    protected final RigPose rig;
    private final Skin skin;

    protected BossRenderer(EntityRendererProvider.Context context, String name, float shadow) {
        super(context);
        skin = new Skin(context.getResourceManager(), name);
        rig = new RigPose(skin.rig);
        shadowRadius = shadow;
    }

    /** Poses the rig for this frame. */
    protected abstract void pose(E boss, float partialTick);

    /** Draws what is not part of the model. The rig is posed, and the origin is at the boss's feet. */
    protected void extras(E boss, float turn, float partialTick, PoseStack pose, MultiBufferSource buffers) {}

    protected float turn(E boss, float partialTick) {
        return Mth.rotLerp(partialTick, boss.yBodyRotO, boss.yBodyRot);
    }

    @Override
    public ResourceLocation getTextureLocation(E boss) {
        return skin.texture;
    }

    @Override
    public void render(E boss, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        float turn = turn(boss, partialTick);
        pose(boss, partialTick);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-turn));
        skin.draw(rig, pose, buffers, light, OverlayTexture.pack(OverlayTexture.NO_WHITE_U, OverlayTexture.v(boss.hurtTime > 0)));
        pose.popPose();
        extras(boss, turn, partialTick, pose, buffers);
        super.render(boss, yaw, partialTick, pose, buffers, light);
    }

    /** A model with its two textures. */
    public static final class Skin {
        final BossRig rig;
        final ResourceLocation texture, glow;
        /** For each bone, which of its quads have a texel that glows. */
        private final boolean[][] glows;

        public Skin(ResourceManager resources, String name) {
            texture = ArsThaumaturgia.id("textures/entity/boss/" + name + ".png");
            glow = ArsThaumaturgia.id("textures/entity/boss/" + name + "_glow.png");
            ResourceLocation model = ArsThaumaturgia.id("boss_models/" + name + ".json");
            try (var in = resources.openAsReader(model); var image = resources.open(glow); NativeImage lit = NativeImage.read(image)) {
                rig = new BossRig((JsonObject) JsonParser.parseReader(in));
                glows = new boolean[rig.bones.length][];
                for (int b = 0; b < glows.length; b++) {
                    float[] q = rig.bones[b].quads;
                    glows[b] = new boolean[q.length / BossRig.STRIDE];
                    for (int i = 0; i < glows[b].length; i++) glows[b][i] = glows(lit, q, i * BossRig.STRIDE);
                }
            } catch (IOException e) {
                throw new UncheckedIOException("Can't read " + model, e);
            }
        }

        public ResourceLocation texture() {
            return texture;
        }

        public int bone(String name) {
            return rig.index(name);
        }

        public Vector3f pivot(int bone) {
            return rig.bones[bone].pivot;
        }

        private static boolean glows(NativeImage lit, float[] q, int at) {
            int w = lit.getWidth(), h = lit.getHeight();
            float u0 = Math.min(q[at + 12], q[at + 14]) * w, u1 = Math.max(q[at + 12], q[at + 14]) * w;
            float v0 = Math.min(q[at + 13], q[at + 15]) * h, v1 = Math.max(q[at + 13], q[at + 15]) * h;
            for (int x = (int) u0; x < u1 && x < w; x++) for (int y = (int) v0; y < v1 && y < h; y++) if (lit.getPixelRGBA(x, y) >>> 24 > 25) return true;
            return false;
        }

        void draw(RigPose rig, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            pose.pushPose();
            mirror(pose);
            VertexConsumer out = buffers.getBuffer(RenderType.entityCutout(texture));
            for (int b = 0; b < rig.world.length; b++) if (!rig.hidden[b]) bone(b, rig.world[b], pose, out, rig.bright[b] ? LightTexture.FULL_BRIGHT : light, overlay, false);
            out = buffers.getBuffer(RenderType.entityTranslucentEmissive(glow));
            for (int b = 0; b < rig.world.length; b++) if (!rig.hidden[b]) bone(b, rig.world[b], pose, out, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, true);
            pose.popPose();
        }

        /** One bone alone, around its own pivot. */
        public void piece(int bone, PoseStack pose, MultiBufferSource buffers, int light) {
            pose.pushPose();
            mirror(pose);
            Vector3f p = pivot(bone);
            bone(bone, new Matrix4f().translation(-p.x, -p.y, -p.z), pose, buffers.getBuffer(RenderType.entityCutout(texture)), light, OverlayTexture.NO_OVERLAY, false);
            pose.popPose();
        }

        /** The models are made as seen from the front, with x to the right. */
        private static void mirror(PoseStack pose) {
            pose.scale(1 / 16F, 1 / 16F, -1 / 16F);
        }

        private void bone(int b, Matrix4f world, PoseStack pose, VertexConsumer out, int light, int overlay, boolean glowing) {
            float[] q = rig.bones[b].quads;
            if (q.length == 0) return;
            Matrix4f m = pose.last().pose().mul(world, new Matrix4f());
            Matrix3f n = pose.last().normal().mul(new Matrix3f(world), new Matrix3f());
            Vector3f c = new Vector3f(), du = new Vector3f(), dv = new Vector3f(), normal = new Vector3f();
            for (int i = 0, at = 0; at < q.length; i++, at += BossRig.STRIDE) {
                if (glowing && !glows[b][i]) continue;
                m.transformPosition(c.set(q[at], q[at + 1], q[at + 2]));
                m.transformDirection(du.set(q[at + 3], q[at + 4], q[at + 5]));
                m.transformDirection(dv.set(q[at + 6], q[at + 7], q[at + 8]));
                n.transform(normal.set(q[at + 9], q[at + 10], q[at + 11]));
                if (normal.lengthSquared() < 1e-12F) continue;
                normal.normalize();
                float u0 = q[at + 12], v0 = q[at + 13], u1 = q[at + 14], v1 = q[at + 15];
                // The mirror turns the winding round.
                out.addVertex(c.x, c.y, c.z, -1, u0, v0, overlay, light, normal.x, normal.y, normal.z);
                out.addVertex(c.x + du.x, c.y + du.y, c.z + du.z, -1, u1, v0, overlay, light, normal.x, normal.y, normal.z);
                out.addVertex(c.x + du.x + dv.x, c.y + du.y + dv.y, c.z + du.z + dv.z, -1, u1, v1, overlay, light, normal.x, normal.y, normal.z);
                out.addVertex(c.x + dv.x, c.y + dv.y, c.z + dv.z, -1, u0, v1, overlay, light, normal.x, normal.y, normal.z);
            }
        }
    }

    protected static float time(Entity e, float partialTick) {
        return e.tickCount + partialTick;
    }
}
