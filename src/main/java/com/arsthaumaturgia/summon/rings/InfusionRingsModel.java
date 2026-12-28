package com.arsthaumaturgia.summon.rings;

import com.arsthaumaturgia.ArsThaumaturgia;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The Infusion Rings, read from {@code models/mesh/infusion_rings.json}. The mesh is in pixels with the floor of the altar
 * at 0. Everything moves on one loop, worked out for each frame.
 */
final class InfusionRingsModel implements ResourceManagerReloadListener {
    static final InfusionRingsModel INSTANCE = new InfusionRingsModel();

    private static final ResourceLocation MESH = ArsThaumaturgia.id("models/mesh/infusion_rings.json");
    private static final RenderType BODY = RenderType.entityCutout(ArsThaumaturgia.id("textures/block/infusion_rings.png"));
    private static final RenderType GLOW = RenderType.entityCutout(ArsThaumaturgia.id("textures/block/infusion_rings_glow.png"));

    /** Ticks for one turn of the outer ring. */
    private static final int LOOP = 96;
    /** Every ring is back where it started after this many loops. */
    private static final int LOOPS = 8;
    private static final float TURN = (float) (Math.PI * 2);
    private static final int CORNERS = 12, NORMAL = 12, U0 = 15, V0 = 16, U1 = 17, V1 = 18, LIT = 19;

    private static final int TRAYS = 4;
    /** Pixels an item takes up in a tray, and the middle of the tray. */
    private static final float ITEM = 9, TRAY_X = -0.3F, TRAY_Y = 53, TRAY_Z = -31.3F;

    private Map<String, float[][]> bones = Map.of();
    private float up = 1;

    private InfusionRingsModel() {}

    /** How far along the motion is, in loops. */
    static float time(Level level, float partialTick) {
        return level == null ? 0 : (level.getGameTime() % (LOOP * LOOPS) + partialTick) / LOOP;
    }

    @Override
    public void onResourceManagerReload(ResourceManager manager) {
        Map<String, float[][]> read = new HashMap<>();
        try (var reader = manager.openAsReader(MESH)) {
            JsonObject json = GsonHelper.parse(reader);
            JsonArray size = json.getAsJsonArray("texture_size");
            float width = size.get(0).getAsFloat(), height = size.get(1).getAsFloat();
            for (var bone : json.getAsJsonObject("bones").entrySet()) {
                JsonArray rows = bone.getValue().getAsJsonArray();
                float[][] quads = new float[rows.size()][];
                for (int i = 0; i < quads.length; i++) quads[i] = quad(rows.get(i).getAsJsonArray(), width, height);
                read.put(bone.getKey(), quads);
            }
        } catch (Exception e) {
            ArsThaumaturgia.LOGGER.error("Could not read {}", MESH, e);
            read = Map.of();
        }
        bones = read;
    }

    private static float[] quad(JsonArray row, float width, float height) {
        float[] quad = new float[LIT + 1];
        for (int i = 0; i < quad.length; i++) quad[i] = row.get(i).getAsFloat();
        quad[U0] /= width;
        quad[U1] /= width;
        quad[V0] /= height;
        quad[V1] /= height;
        return quad;
    }

    /**
     * Draws everything with the pose at the middle of the altar's floor, one unit to a block. The trays carry {@code items}
     * four at a time and change them once a turn. With no items they carry their own crystals. An inventory slot is drawn
     * upside down, so {@code slot} turns the light on the lit pixels round.
     */
    void draw(PoseStack pose, MultiBufferSource buffers, float time, int light, int overlay, List<ItemStack> items, @Nullable Level level, boolean slot) {
        up = slot ? -1 : 1;
        pose.pushPose();
        pose.scale(1 / 16F, 1 / 16F, 1 / 16F);
        boolean crystals = items.isEmpty();
        parts(pose, buffers.getBuffer(BODY), time, light, overlay, false, crystals);
        parts(pose, buffers.getBuffer(GLOW), time, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, true, crystals);
        if (!crystals) items(pose, buffers, time, light, items, level);
        pose.popPose();
    }

    private void parts(PoseStack pose, VertexConsumer out, float t, int light, int overlay, boolean glow, boolean crystals) {
        pose.translate(0, wave(t, 1.2F, 0), 0);

        pose.pushPose();
        turn(pose, 42, 0, new Quaternionf().rotateY(-TURN * t));
        quads("outer", pose, out, light, overlay, glow);
        for (int i = 0; i < TRAYS; i++) {
            pose.pushPose();
            turn(pose, 42, 0, new Quaternionf().rotateY(-TURN * i / TRAYS));
            quads("tray" + i, pose, out, light, overlay, glow);
            if (crystals) {
                pose.translate(0, lift(t, i), 0);
                quads("item" + i, pose, out, light, overlay, glow);
            }
            pose.popPose();
        }
        pose.popPose();

        pose.pushPose();
        turn(pose, 42, 0, new Quaternionf().rotateY(TURN * t).rotateZ(-radians(24)).rotateY(-TURN / 8 * t));
        quads("inner", pose, out, light, overlay, glow);
        pose.popPose();

        pose.pushPose();
        turn(pose, 75, wave(t, 1, 1.6F), new Quaternionf().rotateY(radians(30) - wave(t, radians(14), 0)));
        quads("eye", pose, out, light, overlay, glow);
        pose.popPose();

        pose.pushPose();
        turn(pose, 73, 0, new Quaternionf().rotateZ(radians(14)).rotateY(TURN / 4 * t));
        quads("halo", pose, out, light, overlay, glow);
        pose.popPose();

        pose.translate(0, -wave(t, 1.2F, 0), 0);
    }

    private static void items(PoseStack pose, MultiBufferSource buffers, float t, int light, List<ItemStack> items, @Nullable Level level) {
        int pages = Mth.positiveCeilDiv(items.size(), TRAYS);
        int first = (int) t % pages * TRAYS;
        float part = Mth.frac(t);
        float size = pages == 1 ? ITEM : ITEM * Mth.clamp(Math.min(part, 1 - part) * 12, 0.01F, 1);
        for (int i = 0; i < TRAYS && first + i < items.size(); i++) {
            pose.pushPose();
            pose.translate(0, wave(t, 1.2F, 0), 0);
            turn(pose, 42, 0, new Quaternionf().rotateY(-TURN * t - TURN * i / TRAYS));
            pose.translate(TRAY_X, TRAY_Y + lift(t, i), TRAY_Z);
            pose.scale(size, size, size);
            Minecraft.getInstance().getItemRenderer().renderStatic(items.get(first + i), ItemDisplayContext.FIXED, light,
                    OverlayTexture.NO_OVERLAY, pose, buffers, level, i);
            pose.popPose();
        }
    }

    private static float lift(float t, int tray) {
        return 1.5F + wave(t, 0.7F, TURN * tray / TRAYS);
    }

    private static void turn(PoseStack pose, float pivot, float lift, Quaternionf turn) {
        pose.translate(0, pivot + lift, 0);
        pose.mulPose(turn);
        pose.translate(0, -pivot, 0);
    }

    private static float wave(float t, float size, float phase) {
        return size * (float) Math.sin(TURN * t + phase);
    }

    private static float radians(float degrees) {
        return degrees * TURN / 360;
    }

    private void quads(String bone, PoseStack pose, VertexConsumer out, int light, int overlay, boolean glow) {
        PoseStack.Pose at = pose.last();
        for (float[] q : bones.getOrDefault(bone, new float[0][])) {
            if (glow && q[LIT] == 0) continue;
            for (int i = 0; i < CORNERS; i += 3) {
                out.addVertex(at, q[i], q[i + 1], q[i + 2]).setColor(-1)
                        .setUv(i == 3 || i == 6 ? q[U1] : q[U0], i >= 6 ? q[V1] : q[V0])
                        .setOverlay(overlay).setLight(light);
                // Lit pixels keep one brightness on every side, so they get a normal that points straight up.
                if (glow) out.setNormal(0, up, 0);
                else out.setNormal(at, q[NORMAL], q[NORMAL + 1], q[NORMAL + 2]);
            }
        }
    }

    static float partialTick() {
        return Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
    }
}
