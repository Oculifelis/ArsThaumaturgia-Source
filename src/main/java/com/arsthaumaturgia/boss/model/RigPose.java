package com.arsthaumaturgia.boss.model;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.Arrays;

/** Where every bone of a {@link BossRig} is right now. A pose starts from rest, then turns and moves bones, then is solved. */
public final class RigPose {
    public final BossRig rig;
    private final Matrix3f[] turn;
    private final Vector3f[] move;
    final Matrix4f[] world;
    final boolean[] hidden, bright;
    private final boolean[] plumb;

    public RigPose(BossRig rig) {
        this.rig = rig;
        int n = rig.bones.length;
        turn = new Matrix3f[n];
        move = new Vector3f[n];
        world = new Matrix4f[n];
        hidden = new boolean[n];
        bright = new boolean[n];
        plumb = new boolean[n];
        for (int i = 0; i < n; i++) {
            turn[i] = new Matrix3f();
            move[i] = new Vector3f();
            world[i] = new Matrix4f();
        }
        rest();
    }

    public void rest() {
        for (int i = 0; i < turn.length; i++) {
            turn[i].set(rig.bones[i].turn);
            move[i].set(rig.bones[i].move);
        }
        Arrays.fill(hidden, false);
        Arrays.fill(bright, false);
        Arrays.fill(plumb, false);
    }

    /** Replaces the bone's turn. */
    public void set(String bone, Matrix3f to) {
        turn[rig.index(bone)].set(to);
    }

    /** Turns the bone further, in its own axes. */
    public void add(String bone, Matrix3f by) {
        turn[rig.index(bone)].mul(by);
    }

    public void move(String bone, float x, float y, float z) {
        move[rig.index(bone)].set(x, y, z);
    }

    public void push(String bone, float x, float y, float z) {
        move[rig.index(bone)].add(x, y, z);
    }

    public void hide(String bone) {
        hidden[rig.index(bone)] = true;
    }

    /** Shows the bone at full light. */
    public void shine(String bone) {
        bright[rig.index(bone)] = true;
    }

    /** The bone goes along with what it hangs on, but keeps upright. */
    public void plumb(String bone) {
        plumb[rig.index(bone)] = true;
    }

    /** Works out where the bones are from what they hang on. */
    public void solve() {
        solve(0, world.length);
    }

    public void solve(int from, int to) {
        for (int i = from; i < to; i++) {
            BossRig.Bone bone = rig.bones[i];
            Matrix4f w = world[i];
            if (bone.parent < 0) w.identity();
            else {
                w.set(world[bone.parent]);
                hidden[i] |= hidden[bone.parent];
                bright[i] |= bright[bone.parent];
            }
            Vector3f p = bone.pivot, m = move[i];
            if (plumb[i]) {
                Vector3f at = w.transformPosition(new Vector3f(p));
                w.translation(at.x - p.x, at.y - p.y, at.z - p.z);
            }
            w.translate(p.x + m.x, p.y + m.y, p.z + m.z).mul(new Matrix4f(turn[i])).translate(-p.x, -p.y, -p.z);
        }
    }

    public int count() {
        return world.length;
    }

    public String name(int bone) {
        return rig.bones[bone].name;
    }

    public boolean hidden(int bone) {
        return hidden[bone];
    }

    public Matrix4f world(int bone) {
        return world[bone];
    }

    public Matrix4f world(String bone) {
        return world[rig.index(bone)];
    }

    /** Where a point given at rest is now. */
    public Vector3f at(String bone, float x, float y, float z) {
        return world(bone).transformPosition(new Vector3f(x, y, z));
    }

    /** Moves a solved bone and everything on it. */
    public void after(String bone, Matrix4f change) {
        int top = rig.index(bone);
        boolean[] in = new boolean[world.length];
        in[top] = true;
        for (int i = top; i < world.length; i++) {
            if (i > top && rig.bones[i].parent >= 0) in[i] = in[rig.bones[i].parent];
            if (in[i]) world[i].set(new Matrix4f(change).mul(world[i]));
        }
    }

    /** Puts a solved bone, but nothing that hangs on it, somewhere else. */
    public void put(String bone, Matrix4f at) {
        world(bone).set(at);
    }
}
