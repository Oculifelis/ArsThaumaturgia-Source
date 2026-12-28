package com.arsthaumaturgia.boss.model;

import org.joml.Matrix3f;
import org.joml.Vector3f;

/** The arithmetic the boss poses share. */
public final class Moves {
    public static final float TAU = (float) (Math.PI * 2);

    private Moves() {}

    public static float rad(float degrees) {
        return (float) Math.toRadians(degrees);
    }

    public static float sin(float a) {
        return (float) Math.sin(a);
    }

    public static float cos(float a) {
        return (float) Math.cos(a);
    }

    public static float clamp(float v) {
        return Math.max(0, Math.min(1, v));
    }

    /** Soft start and soft end. */
    public static float ease(float v) {
        v = clamp(v);
        return v * v * (3 - 2 * v);
    }

    public static float lerp(float a, float b, float k) {
        return a + (b - a) * k;
    }

    /** Shortest way round, in degrees. */
    public static float wrap(float degrees) {
        float d = degrees % 360;
        return d >= 180 ? d - 360 : d < -180 ? d + 360 : d;
    }

    /** A value that runs softly from key to key. Keys are pairs of time and value, in order. */
    public static float keys(float t, float... k) {
        if (t <= k[0]) return k[1];
        for (int i = 2; i < k.length; i += 2) if (t < k[i]) return lerp(k[i - 1], k[i + 1], ease((t - k[i - 2]) / (k[i] - k[i - 2])));
        return k[k.length - 1];
    }

    public static Matrix3f rx(float a) {
        return new Matrix3f().rotationX(a);
    }

    public static Matrix3f ry(float a) {
        return new Matrix3f().rotationY(a);
    }

    public static Matrix3f rz(float a) {
        return new Matrix3f().rotationZ(a);
    }

    public static Matrix3f scale(float x, float y, float z) {
        return new Matrix3f().scaling(x, y, z);
    }

    /** The smallest turn that carries one direction onto another. */
    public static Matrix3f turn(Vector3f from, Vector3f to) {
        return new Matrix3f().rotation(new org.joml.Quaternionf().rotationTo(from, to));
    }

    /** Local up along y, local back near z. */
    public static Matrix3f frame(Vector3f y, Vector3f z) {
        Vector3f up = new Vector3f(y).normalize();
        Vector3f back = new Vector3f(z).sub(new Vector3f(up).mul(z.dot(up)));
        if (back.length() > 1e-3F) back.normalize();
        else back.set(1, 0, 0).cross(up).normalize();
        return new Matrix3f(new Vector3f(up).cross(back), up, back);
    }
}
