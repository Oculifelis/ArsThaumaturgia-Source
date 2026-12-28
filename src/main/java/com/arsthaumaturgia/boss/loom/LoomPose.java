package com.arsthaumaturgia.boss.loom;

import com.arsthaumaturgia.boss.model.RigPose;
import org.joml.Matrix3f;
import org.joml.Vector3f;

import static com.arsthaumaturgia.boss.model.Moves.*;

/** How the loom stands. Its feet are given, and every leg bends to reach them. Pixels, front at -z. */
public final class LoomPose {
    /** The frame: up, back, lean forward, lean to its side, turn. */
    static final int UP = 0, BACK = 1, LEAN = 2, TILT = 3, YAW = 4;
    /** All six feet, and the front two on top of that: up and forward. How far the feet stand out. */
    static final int FEET = 5, FRONT = 6, REACH = 7, SPREAD = 8;
    /** The shuttle's place beside its slow run, how strong that run is, how hard the threads and cloth work. */
    static final int SHUTTLE = 9, CALM = 10, HEDDLE = 11, CLOTH = 12, HORN = 13;
    /** How far it is under the ground, how much of the thread front is left, how bright the eye burns. */
    static final int SINK = 14, THREAD = 15, EYE = 16, SHAKE = 17;
    public static final int SIZE = 18;

    static final int SPAWN = 5, DEATH = 6;
    static final int RISE_TICKS = 44, DEATH_TICKS = 50;
    /** The middle of the woven eye. */
    static final Vector3f EYE_AT = new Vector3f(0, 58, -2);

    private static final Vector3f FRAME = new Vector3f(0, 38, 0);

    private LoomPose() {}

    /** A side is 0 at -x and 1 at +x. A leg is 0 in front to 2 behind. */
    static Vector3f hip(int side, int leg) {
        return new Vector3f(side * 48 - 24, 38, (leg - 1) * 5);
    }

    static Vector3f knee(int side, int leg) {
        return new Vector3f((side * 2 - 1) * (leg == 1 ? 58 : 50), 54, (leg - 1) * 24 + 2);
    }

    /** Where the foot stands at rest. */
    static Vector3f foot(int side, int leg) {
        return new Vector3f((side * 2 - 1) * (leg == 1 ? 76 : 62), 0, (leg - 1) * 40 + 2);
    }

    /** Where the thread of that leg leaves the lower beam at rest. */
    static Vector3f threadTop(int side, int leg) {
        return new Vector3f((side * 2 - 1) * 13, 31, (leg - 1) * 5);
    }

    /** Where it is tied to the shin at rest. */
    static Vector3f threadFoot(int side, int leg) {
        return knee(side, leg).lerp(foot(side, leg), .5F);
    }

    /** @param yaw how far to the side it aims, @param pitch how far down, in degrees */
    public static void fill(float[] o, int act, float t, float yaw, float pitch) {
        o[CALM] = 1;
        o[THREAD] = 1;
        o[HEDDLE] = 1;
        switch (act) {
            case 1 -> { // stamp: down on its knees, up, and all six feet land on tick 20
                o[CALM] = 0;
                o[UP] = keys(t, 0, 0, 10, -17, 12, -17, 16, 30, 20, -13, 23, -15, 35, 0);
                o[FEET] = keys(t, 11, 0, 15, 26, 17, 24, 20, 0);
                o[LEAN] = keys(t, 0, 0, 10, 6, 12, 6, 16, -7, 20, 5, 35, 0);
                o[SPREAD] = keys(t, 0, 0, 10, -.06F, 16, -.14F, 20, .1F, 26, .08F, 35, 0);
                o[HORN] = keys(t, 0, 0, 10, 9, 16, -8, 20, 16, 26, -4, 35, 0);
                o[CLOTH] = keys(t, 0, 0, 10, -6, 16, -28, 20, 40, 27, -12, 35, 0);
                o[EYE] = keys(t, 0, 0, 8, 1, 22, 1, 32, 0);
                o[SHAKE] = keys(t, 6, 0, 9, 1, 12, 0, 19, 0, 20, 2, 26, 0);
            }
            case 2 -> { // tie: rears with a racing shuttle, throws on tick 25
                o[YAW] = yaw * ease(t / 12) * (1 - ease((t - 30) / 10));
                o[LEAN] = keys(t, 0, 0, 14, -17, 21, -19, 25, 15 + pitch * .4F, 30, 10 + pitch * .3F, 40, 0);
                o[UP] = keys(t, 0, 0, 14, 7, 21, 8, 25, -5, 40, 0);
                o[BACK] = keys(t, 0, 0, 14, 10, 21, 12, 25, -13, 30, -10, 40, 0);
                o[FRONT] = keys(t, 0, 0, 14, 26, 21, 30, 25, 0);
                o[REACH] = keys(t, 0, 0, 14, 4, 21, 2, 25, 0);
                o[CALM] = 1 - ease(t / 5) * (1 - ease((t - 32) / 8));
                o[SHUTTLE] = keys(t, 0, 0, 3, -11, 7, 11, 10, -11, 13, 11, 16, -11, 19, 11, 21, -11, 25, 0);
                o[HEDDLE] = keys(t, 0, 1, 5, 3.5F, 22, 4.5F, 26, 1);
                o[CLOTH] = keys(t, 0, 0, 14, -12, 21, -14, 26, 34, 32, -10, 40, 0);
                o[HORN] = keys(t, 0, 0, 14, -7, 21, -8, 25, 13, 40, 0);
                o[EYE] = keys(t, 0, 0, 14, 1, 28, 1, 36, 0);
            }
            case 3 -> { // beam: squares up to its mark, the eye fills with light, then it burns from tick 30 to 90
                float on = ease(t / 16) * (1 - ease((t - 84) / 12)), burn = ease((t - 28) / 3) * (1 - ease((t - 88) / 5));
                o[YAW] = yaw * on;
                o[LEAN] = (pitch * .85F - 5 * ease((t - 10) / 14)) * on + 5 * burn;
                o[UP] = -5 * on;
                o[BACK] = keys(t, 10, 0, 26, 7, 30, -2, 33, 4, 88, 4, 96, 0);
                o[SPREAD] = .08F * on;
                o[CALM] = 1 - on;
                o[HEDDLE] = 1 + 2.5F * on;
                o[CLOTH] = -16 * burn;
                o[HORN] = 6 * on;
                o[EYE] = Math.min(1, on * 1.2F);
                o[SHAKE] = keys(t, 14, 0, 28, .7F, 30, 1.1F, 36, .45F, 86, .45F, 90, 0);
            }
            case 4 -> { // weave: sags to its knees and works its shuttle
                float down = ease(t / 9);
                o[UP] = -19 * down + 1.5F * sin(t * TAU / 16) * down;
                o[LEAN] = keys(t, 0, 0, 5, 12, 12, 5);
                o[SPREAD] = .12F * down;
                o[CALM] = 1 - down;
                o[SHUTTLE] = 12 * sin(t * TAU / 14) * down;
                o[HEDDLE] = 1 + 4 * down;
                o[CLOTH] = 5 * sin(t * TAU / 14) * down;
                o[HORN] = -9 * down;
                o[EYE] = .2F * down;
            }
            case SPAWN -> { // grows out of the ground folded up, then stands
                o[SINK] = 145 * (1 - ease(t / 26));
                o[UP] = keys(t, 0, -20, 24, -20, 35, 6, 44, 0);
                o[SPREAD] = keys(t, 0, -.3F, 20, -.3F, 34, .06F, 44, 0);
                o[LEAN] = keys(t, 22, 10, 34, -6, 44, 0);
                o[HORN] = keys(t, 0, -22, 22, -22, 35, 8, 44, 0);
                o[CLOTH] = keys(t, 24, 0, 33, 24, 39, -10, 44, 0);
                o[THREAD] = clamp((t - 24) / 14);
                o[CALM] = ease((t - 34) / 10);
                o[SHUTTLE] = keys(t, 22, 0, 26, -11, 30, 11, 34, -11, 38, 11, 43, 0);
                o[HEDDLE] = keys(t, 24, 0, 30, 3, 44, 1);
                o[EYE] = keys(t, 24, 0, 32, 1, 44, 0);
                o[SHAKE] = keys(t, 0, 1, 20, 1, 26, 0);
            }
            case DEATH -> { // threads let go, it staggers, kneels, topples and goes back to the ground
                o[CALM] = 0;
                o[THREAD] = 1 - clamp((t - 2) / 13);
                o[HEDDLE] = 3 * o[THREAD];
                o[SHUTTLE] = keys(t, 0, 0, 3, 12, 6, -12, 9, 8, 12, 0);
                o[LEAN] = keys(t, 0, 0, 6, -11, 15, 9, 21, 13, 30, 8);
                o[TILT] = keys(t, 4, 0, 10, -5, 17, 6, 22, 6, 31, 27, 34, 24, 37, 26);
                o[UP] = keys(t, 0, 0, 7, 3, 19, -23, 22, -21, 31, -25);
                o[SPREAD] = keys(t, 0, 0, 7, -.05F, 20, .17F, 31, .2F);
                o[HORN] = keys(t, 0, 0, 8, -9, 19, 18, 25, 4, 32, 14);
                o[CLOTH] = keys(t, 0, 0, 7, -18, 16, 22, 25, -6, 33, 14);
                o[EYE] = keys(t, 0, 1, 5, 1, 14, 0);
                o[SHAKE] = keys(t, 0, 1.6F, 9, .6F, 14, 0, 18, 0, 19, 1.6F, 24, 0, 30, 0, 31, 1.4F, 36, 0);
                o[SINK] = 105 * ease((t - 35) / 15);
            }
            default -> {}
        }
    }

    /**
     * @param feet where each foot stands, x y z, first the three at -x, then the three at +x
     * @param flinch 0 to 1, how fresh the last hit is
     */
    public static void pose(RigPose r, float[] p, float[] feet, float time, float flinch) {
        r.rest();
        float t = time / 60, calm = p[CALM], jolt = flinch * sin(flinch * 9), shake = p[SHAKE];
        r.move("root", 0, -p[SINK], 0);
        Vector3f off = new Vector3f(shake * .8F * sin(time * 2.9F), wave(t, 1.3F, 0) + p[UP], p[BACK] + jolt * 4);
        Matrix3f lean = ry(rad(p[YAW])).mul(rx(rad(-p[LEAN] + jolt * 5))).mul(rz(rad(p[TILT] + shake * .9F * sin(time * 2.3F) + jolt * 3)));
        r.set("frame", lean);
        r.move("frame", off.x, off.y, off.z);
        for (int s = 0; s < 2; s++) {
            int side = s * 2 - 1;
            r.set("horn" + s, rz(rad(-side * p[HORN]) - side * wave(t, rad(1.6F), .4F) + jolt * .12F));
        }
        r.set("cloth", rx(wave(t, rad(5), 1) + rad(p[CLOTH] + jolt * 20)));
        r.set("cloth2", rx(-wave(t, rad(5), 1) + rad(p[CLOTH] * .7F + jolt * 20)));
        r.move("shuttle", wave(t, 7, 0) * calm + p[SHUTTLE], 0, 0);
        for (int i = 0; i < 9; i++) {
            // Every other thread opens the other way, as the shuttle goes through. They let go from the middle outward.
            float gone = clamp((1 - p[THREAD]) * 3 - Math.abs(i - 4) * .5F);
            r.set("strand" + i, rx((i % 2 == 0 ? 1 : -1) * rad(1.6F) * p[HEDDLE] * sin(time * (p[HEDDLE] > 2 ? .45F : TAU / 30))).scale(1, Math.max(.01F, 1 - gone), 1));
            if (gone >= 1) r.hide("strand" + i);
        }
        for (int s = 0; s < 2; s++) for (int j = 0; j < 3; j++) {
            Vector3f h = hip(s, j), k = knee(s, j), f = foot(s, j);
            int at = (s * 3 + j) * 3;
            Vector3f f2 = new Vector3f(feet[at], feet[at + 1], feet[at + 2]);
            f2.x *= 1 + p[SPREAD];
            f2.z *= 1 + p[SPREAD];
            f2.y += p[FEET];
            if (j == 0) f2.add(0, p[FRONT] * (1 + .12F * sin(time * .9F + s * 2)), -p[REACH]);
            if (s == 1 && j == 0) {
                float up = Math.max(0, sin(t * TAU - .6F));
                f2.add(0, up * up * 7 * calm, -up * up * 2.8F * calm);
            }
            Vector3f h2 = lean.transform(new Vector3f(h).sub(FRAME)).add(FRAME).add(off);
            float a = h.distance(k), b = k.distance(f);
            Vector3f d = new Vector3f(f2).sub(h2);
            float l = Math.min(d.length(), (a + b) * .999F);
            d.normalize();
            f2.set(h2).add(new Vector3f(d).mul(l));
            float x = (a * a - b * b + l * l) / (2 * l);
            Vector3f up = new Vector3f(0, 1, 0).sub(new Vector3f(d).mul(d.y));
            up.normalize();
            Vector3f k2 = new Vector3f(h2).add(d.mul(x)).add(up.mul((float) Math.sqrt(Math.max(0, a * a - x * x))));
            Matrix3f thigh = turn(lean.transform(new Vector3f(k).sub(h)).normalize(), new Vector3f(k2).sub(h2).normalize()).mul(lean);
            Matrix3f shin = turn(new Vector3f(f).sub(k).normalize(), new Vector3f(f2).sub(k2).normalize());
            r.set("thigh" + s + j, lean.transpose(new Matrix3f()).mul(thigh));
            r.set("shin" + s + j, thigh.transpose(new Matrix3f()).mul(shin));
        }
        r.solve();
    }

    /** The six feet at rest, in the order {@link #pose} takes them. */
    public static float[] standing() {
        float[] out = new float[18];
        for (int i = 0; i < 6; i++) {
            Vector3f f = foot(i / 3, i % 3);
            out[i * 3] = f.x;
            out[i * 3 + 1] = f.y;
            out[i * 3 + 2] = f.z;
        }
        return out;
    }

    private static float wave(float t, float size, float phase) {
        return size * sin(t * TAU + phase);
    }
}
