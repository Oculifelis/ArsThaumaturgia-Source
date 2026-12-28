package com.arsthaumaturgia.boss.model;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import org.joml.Matrix3f;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;

/**
 * The bones and flat quads of one boss, read from {@code assets/ars_thaumaturgia/boss_models}. Units are pixels, 16 to a block,
 * with the front at -z. Knows nothing of the game, so the poses can be checked and drawn outside it.
 */
public final class BossRig {
    /** Corner, one edge, the other edge, normal and the four texture values of each quad. */
    static final int STRIDE = 16;

    static final class Bone {
        String name;
        int parent;
        final Vector3f pivot = new Vector3f();
        final Matrix3f turn = new Matrix3f();
        final Vector3f move = new Vector3f();
        float[] quads;
    }

    final Bone[] bones;
    private final Map<String, Integer> index = new HashMap<>();

    public BossRig(JsonObject json) {
        JsonArray list = json.getAsJsonArray("bones"), size = json.getAsJsonArray("size");
        float tw = size.get(0).getAsFloat(), th = size.get(1).getAsFloat();
        bones = new Bone[list.size()];
        for (int i = 0; i < bones.length; i++) {
            JsonObject o = list.get(i).getAsJsonObject();
            Bone bone = bones[i] = new Bone();
            bone.name = o.get("name").getAsString();
            bone.parent = o.has("parent") ? index(o.get("parent").getAsString()) : -1;
            index.put(bone.name, i);
            float[] p = floats(o.getAsJsonArray("pivot"));
            bone.pivot.set(p[0], p[1], p[2]);
            if (o.has("turn")) {
                float[] t = floats(o.getAsJsonArray("turn"));
                bone.turn.set(t[0], t[3], t[6], t[1], t[4], t[7], t[2], t[5], t[8]);
            }
            if (o.has("move")) {
                float[] m = floats(o.getAsJsonArray("move"));
                bone.move.set(m[0], m[1], m[2]);
            }
            JsonArray quads = o.has("quads") ? o.getAsJsonArray("quads") : new JsonArray();
            bone.quads = new float[quads.size() * STRIDE];
            for (int q = 0; q < quads.size(); q++) {
                float[] in = floats(quads.get(q).getAsJsonArray());
                int at = q * STRIDE;
                System.arraycopy(in, 0, bone.quads, at, 9);
                Vector3f n = new Vector3f(in[6], in[7], in[8]).cross(in[3], in[4], in[5]).normalize();
                bone.quads[at + 9] = n.x;
                bone.quads[at + 10] = n.y;
                bone.quads[at + 11] = n.z;
                bone.quads[at + 12] = in[9] / tw;
                bone.quads[at + 13] = in[10] / th;
                bone.quads[at + 14] = (in[9] + in[11]) / tw;
                bone.quads[at + 15] = (in[10] + in[12]) / th;
            }
        }
    }

    private static float[] floats(JsonArray list) {
        float[] out = new float[list.size()];
        for (int i = 0; i < out.length; i++) out[i] = list.get(i).getAsFloat();
        return out;
    }

    public int index(String name) {
        Integer i = index.get(name);
        if (i == null) throw new IllegalArgumentException("no bone " + name);
        return i;
    }
}
