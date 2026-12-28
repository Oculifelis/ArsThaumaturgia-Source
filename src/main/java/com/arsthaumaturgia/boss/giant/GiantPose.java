package com.arsthaumaturgia.boss.giant;

import com.arsthaumaturgia.boss.model.RigPose;
import org.joml.Matrix3f;
import org.joml.Vector3f;

import static com.arsthaumaturgia.boss.model.Moves.*;

/** How the giant moves and how its ink runs. The ink always falls straight down, whatever the body does. Pixels, front at -z. */
public final class GiantPose {
    /** The body over its tail: lean forward, lean to its side, twist, up. The head on top of that. */
    static final int LEAN = 0, TILT = 1, TWIST = 2, UP = 3, NOD = 4, LOOK = 5;
    /** The quill arm: swung forward, out to the side, across. The lower arm, the hand and the quill itself. */
    static final int QUILL_ARM = 6, QUILL_OUT = 7, QUILL_ACROSS = 8, QUILL_FORE = 9, QUILL_TIP = 10, QUILL_SIDE = 11;
    /** The open hand: arm forward, arm out, lower arm, fingers closed. */
    static final int HAND_ARM = 12, HAND_OUT = 13, HAND_FORE = 14, FIST = 15;
    /** How far the books gape and their pages fly, how hard the tail sways, how far the cloak lifts. */
    static final int BOOKS = 16, PAGES = 17, TAIL = 18, CLOAK = 19;
    /** How much of it stands up out of its puddle, how wide the puddle is. */
    static final int STAND = 20, PUDDLE = 21, SHAKE = 22;
    public static final int SIZE = 23;

    static final int NONE = 0, STAB = 1, SWEEP = 2, WRITE = 3, SPILL = 4, TEAR = 5, STABBED = 6, SWEPT = 7, SPAWN = 8, DEATH = 9;
    static final int AFTER_TICKS = 13, SPILL_HIT = 14, SPILL_TICKS = 26, TEAR_HIT = 12, TEAR_TICKS = 24, RISE_TICKS = 44, DEATH_TICKS = 50;
    /** The tip of the nib at rest. */
    static final Vector3f NIB = new Vector3f(-49, 29.6F, -10);

    private static final float SEC = 4, FALL = 420, TALL = 132;

    /** A drop that swells, sags on a thinning strand, snaps and falls. */
    private record Drip(String name, String on, float x, float y, float z, float length, float floor, int turns, float start, float size) {}

    /** A strand that never lets go. */
    private record Hang(String name, String on, float x, float y, float z, float length, float phase) {}

    private record Pour(String name, String on, float x, float y, float z, float phase) {}

    private static final Drip[] DRIPS = {
            new Drip("elbowR", "armR", -35, 61, -3, 26, 0, 2, .02F, 6), new Drip("wristR", "foreR", -43, 66, -7, 20, 0, 2, .30F, 5),
            new Drip("armR2", "armR", -25, 70, -8, 20, 0, 1, .65F, 4), new Drip("elbowL", "armL", 35, 61, 1, 26, 0, 2, .55F, 6),
            new Drip("armL2", "armL", 25, 70, -6, 18, 0, 1, .15F, 4), new Drip("foreL2", "foreL", 41, 60, -7, 18, 0, 2, .82F, 4),
            new Drip("palm", "handL", 46, 59.5F, -14, 24, 0, 2, .10F, 5), new Drip("cloakR", "cloak", -10, 53, 11.6F, 22, 0, 2, .78F, 5),
            new Drip("cloakM", "cloak", 1, 53, 11.6F, 26, 0, 1, .25F, 5), new Drip("cloakL", "cloak", 12, 53, 11.6F, 18, 0, 2, .42F, 4),
            new Drip("chestL", "chest", 14, 67, -7, 20, 10, 2, .33F, 5), new Drip("chestR", "chest", -14, 67, -7, 24, 0, 1, .80F, 5),
            new Drip("bookR", "bookR", -31, 85, -13, 24, 0, 2, .42F, 5), new Drip("bookR2", "bookR", -37, 85, 10, 22, 0, 1, .05F, 5),
            new Drip("bookL", "bookL", 33, 85, -13, 24, 0, 2, .90F, 5), new Drip("bookL2", "bookL", 38, 85, 9, 22, 0, 1, .60F, 5),
            new Drip("tip", "tip", -26, 41, -3, 18, 14, 2, .48F, 5), new Drip("tailR", "tail7", -41, 28, -2, 14, 0, 2, .70F, 4),
            new Drip("nib", "quill", -49, 30, -10, 12, 0, 2, .80F, 3)};
    private static final Hang[] HANGS = {
            new Hang("sagA", "tail2", 17.5F, 30, 0, 14, 0), new Hang("sagB", "tail7", -44, 27, -2, 14, 2), new Hang("sagC", "tail6", -35, 13, -4, 5, 4),
            new Hang("sagD", "chest", -7, 67, -8, 15, 1), new Hang("sagE", "armR", -27, 69, -2, 24, 3), new Hang("sagE3", "foreR", -40, 68, -3, 25, 5.1F),
            new Hang("sagF", "armL", 27, 69, 0, 25, 5), new Hang("sagG", "foreL", 43, 60, -11, 16, 2.5F), new Hang("sagH", "cloak", 5, 51.5F, 11.6F, 21, 4.4F),
            new Hang("sagL", "bookR", -37, 86, -11, 28, .4F), new Hang("sagN", "bookL", 37, 86, -8, 29, 3.6F), new Hang("sagO", "tip", -29, 44, -3, 10, 5.5F)};
    private static final Pour[] POURS = {
            new Pour("pourB", "armL", 31, 64, 0, 2.1F), new Pour("pourC", "cloak", 3, 52, 13, 4.2F), new Pour("pourE", "bookR", -36, 84, 8, 3.2F)};
    private static final float[][] CREEPS = {{-9, 90, -11.9F, .1F}, {6, 90, -11.9F, .55F}, {-10, 90, 13.4F, .3F}, {1, 90, 13.4F, .8F}, {11, 90, 13.4F, .55F}};
    private static final float[] SHIFT = {0, .9F, -.5F, .3F};
    private static final float[] POOL_TURN = {0, 1.2F, 2.6F, 3.6F, .3F};

    private GiantPose() {}

    /** @param windup how long the quill is drawn back, or how long it writes */
    public static void fill(float[] o, int move, float t, float windup, float walk) {
        o[STAND] = 1;
        o[PUDDLE] = 1;
        o[TAIL] = 1 + walk * 2;
        o[LEAN] = 7 * walk;
        o[CLOAK] = 13 * walk;
        o[HAND_ARM] = -8 * walk;
        switch (move) {
            case STAB -> {
                float k = ease(t / (windup * .75F));
                o[LEAN] = -9 * k;
                o[TWIST] = 28 * k;
                o[QUILL_ARM] = -20 * k;
                o[QUILL_FORE] = 30 * k;
                o[QUILL_TIP] = 50 * k;
                o[HAND_ARM] = 26 * k;
                o[HAND_FORE] = 12 * k;
                o[NOD] = 6 * k;
                o[LOOK] = -24 * k;
                o[SHAKE] = .6F * ease((t - windup * .6F) / 3);
            }
            case STABBED -> {
                float k = 1 - ease((t - 5) / 8), hit = ease(t / 1.5F) * k, back = 1 - ease(t / 1.5F);
                o[LEAN] = 24 * hit - 9 * back;
                o[TWIST] = -36 * hit + 28 * back;
                o[QUILL_ARM] = 50 * hit - 20 * back;
                o[QUILL_FORE] = 22 * hit + 30 * back;
                o[QUILL_TIP] = 78 * hit + 50 * back;
                o[HAND_ARM] = -30 * hit + 26 * back;
                o[NOD] = -8 * hit;
                o[LOOK] = 28 * hit - 24 * back;
                o[CLOAK] = 26 * hit;
                o[TAIL] = 1 + hit;
            }
            case SWEEP -> {
                float k = ease(t / (windup * .75F));
                o[LEAN] = -4 * k;
                o[TILT] = -9 * k;
                o[TWIST] = 48 * k;
                o[QUILL_ARM] = 34 * k;
                o[QUILL_OUT] = 46 * k;
                o[QUILL_ACROSS] = 25 * k;
                o[QUILL_FORE] = 14 * k;
                o[QUILL_TIP] = 55 * k;
                o[HAND_OUT] = 20 * k;
                o[HAND_ARM] = 14 * k;
                o[LOOK] = -40 * k;
                o[CLOAK] = 10 * k;
                o[SHAKE] = .6F * ease((t - windup * .6F) / 3);
            }
            case SWEPT -> {
                float k = 1 - ease((t - 5) / 8), hit = ease(t / 4), at = lerp(-1, 1, hit);
                o[LEAN] = (-4 + 18 * hit) * k;
                o[TILT] = 9 * at * k;
                o[TWIST] = -(at < 0 ? 48 : 58) * at * k;
                o[QUILL_ARM] = 44 * k;
                o[QUILL_OUT] = 46 * (1 - hit) * k;
                o[QUILL_ACROSS] = (25 - 65 * hit) * k;
                o[QUILL_FORE] = 14 * k;
                o[QUILL_TIP] = 55 * k;
                o[HAND_OUT] = (20 + 22 * hit) * k;
                o[LOOK] = 40 * at * k;
                o[CLOAK] = 34 * sin(hit * 3.14F) * k;
                o[TAIL] = 1 + 2 * k;
            }
            case WRITE -> {
                float on = ease(t / 8) * (1 - ease((t - windup + 2) / 6)), run = t * .62F;
                o[LEAN] = 3 * on;
                o[NOD] = -9 * on;
                o[LOOK] = (12 + 5 * sin(run * .5F)) * on;
                o[TWIST] = -8 * on;
                o[QUILL_ARM] = (42 + 9 * sin(run * 2)) * on;
                o[QUILL_OUT] = (4 + 12 * sin(run)) * on;
                o[QUILL_FORE] = (26 + 8 * cos(run * 2)) * on;
                o[QUILL_TIP] = (18 + 10 * sin(run * 2 + 1)) * on;
                o[QUILL_SIDE] = 14 * cos(run) * on;
                o[HAND_ARM] = 22 * on;
                o[HAND_FORE] = 14 * on;
                o[BOOKS] = 9 * on;
                o[PAGES] = 1.2F * on;
            }
            case SPILL -> { // scoops its own ink up high and throws it down on tick 14
                o[LEAN] = keys(t, 0, 0, 10, -12, 12, -12, 14, 14, 18, 12, 26, 0);
                o[TWIST] = keys(t, 0, 0, 10, -24, 12, -24, 14, 16, 18, 12, 26, 0);
                o[HAND_ARM] = keys(t, 0, 0, 4, -14, 10, 108, 12, 112, 14, 38, 18, 34, 26, 0);
                o[HAND_FORE] = keys(t, 0, 0, 10, 46, 12, 46, 14, -16, 18, -10, 26, 0);
                o[FIST] = keys(t, 0, 0, 5, 44, 12, 52, 14, -14, 20, -8, 26, 0);
                o[NOD] = keys(t, 0, 0, 10, 9, 12, 9, 14, -10, 26, 0);
                o[CLOAK] = keys(t, 11, 0, 15, 20, 26, 0);
            }
            case TEAR -> { // hunches, then throws both arms wide and its books burst on tick 12
                o[LEAN] = keys(t, 0, 0, 8, 17, 10, 18, 12, -13, 17, -11, 24, 0);
                o[UP] = keys(t, 0, 0, 8, -5, 10, -5, 13, 6, 24, 0);
                o[NOD] = keys(t, 0, 0, 8, -14, 10, -14, 12, 16, 17, 13, 24, 0);
                o[QUILL_ARM] = keys(t, 0, 0, 8, 34, 10, 34, 12, -8, 24, 0);
                o[QUILL_OUT] = keys(t, 0, 0, 8, -12, 10, -12, 12, 50, 17, 46, 24, 0);
                o[HAND_ARM] = keys(t, 0, 0, 8, 34, 10, 34, 12, -8, 24, 0);
                o[HAND_OUT] = keys(t, 0, 0, 8, -14, 10, -14, 12, 54, 17, 50, 24, 0);
                o[FIST] = keys(t, 0, 0, 8, 40, 10, 40, 12, -16, 24, 0);
                o[BOOKS] = keys(t, 0, 0, 8, -8, 10, -10, 12, 34, 18, 26, 24, 0);
                o[PAGES] = keys(t, 0, 0, 6, 1, 12, 4, 18, 2, 24, 0);
                o[CLOAK] = keys(t, 0, 0, 10, -4, 13, 38, 24, 0);
                o[SHAKE] = keys(t, 4, 0, 8, 1.2F, 11, 1.2F, 12, 0);
            }
            case SPAWN -> { // the puddle spreads, then the ink climbs up out of it
                o[STAND] = keys(t, 8, .02F, 30, 1.09F, 36, .97F, 41, 1.01F, 44, 1);
                o[PUDDLE] = keys(t, 0, .05F, 12, 1.35F, 34, 1);
                o[LEAN] = keys(t, 8, 26, 26, 20, 35, -8, 44, 0);
                o[NOD] = keys(t, 8, -34, 26, -30, 36, 10, 44, 0);
                o[QUILL_OUT] = keys(t, 8, -14, 24, -14, 34, 30, 44, 0);
                o[HAND_OUT] = keys(t, 8, -14, 24, -14, 34, 32, 44, 0);
                o[BOOKS] = keys(t, 26, 0, 34, 14, 44, 0);
                o[CLOAK] = keys(t, 24, 0, 33, 24, 44, 0);
                o[TAIL] = keys(t, 0, 3, 44, 1);
                o[SHAKE] = keys(t, 4, 1, 28, 1, 34, 0);
            }
            case DEATH -> { // reaches for its books, loses its shape and runs out into the puddle
                o[LEAN] = keys(t, 0, 0, 7, -15, 18, 12, 40, 30);
                o[TILT] = keys(t, 7, 0, 14, -7, 22, 7, 34, 14);
                o[NOD] = keys(t, 0, 0, 7, 24, 16, -14, 34, -30);
                o[LOOK] = keys(t, 0, 0, 5, -14, 11, 16, 18, 0);
                o[QUILL_ARM] = keys(t, 0, 0, 8, 26, 18, -10);
                o[QUILL_OUT] = keys(t, 0, 0, 8, 44, 24, 8);
                o[QUILL_TIP] = keys(t, 6, 0, 20, -44);
                o[HAND_ARM] = keys(t, 0, 0, 8, 96, 14, 88, 26, 8);
                o[HAND_FORE] = keys(t, 0, 0, 8, 30, 26, -20);
                o[FIST] = keys(t, 0, 0, 8, -14, 24, 50);
                o[BOOKS] = keys(t, 4, 0, 16, 26, 30, 40);
                o[PAGES] = keys(t, 2, 0, 10, 3, 26, 1);
                o[CLOAK] = keys(t, 0, 0, 8, 22, 22, -4);
                o[STAND] = keys(t, 12, 1, 20, .9F, 43, .01F);
                o[PUDDLE] = keys(t, 12, 1, 40, 1.5F, 42, 1.5F, 50, .02F);
                o[SHAKE] = keys(t, 0, 1.8F, 8, .8F, 20, .8F, 40, 0);
            }
            default -> {}
        }
    }

    public static void pose(RigPose r, float[] p, float time, float flinch) {
        pose(r, p, time, flinch, true);
    }

    /** @param plumb whether hanging ink falls straight down. Off only to compare with the model scripts. */
    public static void pose(RigPose r, float[] p, float time, float flinch, boolean plumb) {
        r.rest();
        float t = time / 80, jolt = flinch * sin(flinch * 9), shake = p[SHAKE], stand = Math.max(.01F, p[STAND]), sway = p[TAIL];
        // Rising and running out: half of the way it sinks into the puddle, the rest it slumps.
        float slump = stand < 1 ? .5F + .5F * stand : stand, sunk = TALL * (slump - stand);
        float wide = 1 + .3F * (1 - Math.min(1, stand)), puddle = Math.max(.01F, p[PUDDLE]);
        Matrix3f squash = scale(wide, slump, wide);

        // The last of it soaks away.
        r.move("root", 0, -9 * (1 - ease(puddle * 2)), 0);
        r.move("body", shake * sin(time * 2.7F) * .7F, wave(t, 1.3F, 0) + p[UP] - 54 * (1 - slump) - sunk, jolt * 4);
        r.set("body", squash.mul(rz(wave(t, rad(1.2F), 0) + rad(p[TILT])), new Matrix3f()).mul(ry(rad(p[TWIST]))).mul(rx(rad(-p[LEAN] + jolt * 7))));
        r.set("chest", rx(wave(t, rad(1.3F), .8F) + rad(-p[LEAN] * .4F)).mul(ry(rad(p[TWIST] * .35F))));
        r.set("loin", rx(rad(4) + wave(t, rad(3), 0) + rad(p[LEAN] + p[CLOAK] * .5F)));
        r.set("cloak", rx(-rad(5) + wave(t, rad(2.5F), 1) - rad(p[CLOAK]) + rad(Math.max(0, p[LEAN]) * .8F)));
        r.set("head", ry(wave(t, rad(4), .3F) + rad(p[LOOK] + jolt * 12)).mul(rx(wave(t, rad(1.2F), 1.4F) + rad(p[NOD] + shake * 1.5F * sin(time * 2.2F) + jolt * 14))));

        // The body twists on its tail, so the tail takes the twist back a bit at a time.
        float[][] tail = {{0, 55}, {7, 39}, {9, 22}, {0, 9}, {-16, 6}, {-31, 11}, {-39, 24}, {-38, 37}, {-30, 45}};
        for (int i = 0; i < 8; i++) {
            Matrix3f turn = rz(wave(t, rad(1.7F), -.6F * i - .4F) + (sway - 1) * rad(1.4F) * sin(time * .28F - .6F * i));
            if (i < 3) turn = ry(rad(-p[TWIST] * (i == 0 ? .5F : .25F))).mul(rx(rad(p[LEAN] * (i == 0 ? .8F : .1F)))).mul(rz(rad(-p[TILT] * (i == 0 ? .8F : .1F)))).mul(turn);
            r.set("tail" + (i + 1), turn);
            float g = 1 + wave2(t, .05F, -1.15F * i);
            Matrix3f f = frame(new Vector3f(tail[i + 1][0] - tail[i][0], tail[i + 1][1] - tail[i][1], 0), new Vector3f(0, 0, 1));
            r.set("ink" + (i + 1), new Matrix3f(f).mul(scale(g, 1, g)).mul(f.transpose(new Matrix3f())));
        }
        r.set("tip", rz(wave(t, rad(4), -5) + (sway - 1) * rad(3) * sin(time * .28F - 5)));

        // Books, each with a loose page in front and one at its side.
        for (int k = 0; k < 2; k++) {
            int s = k * 2 - 1;
            String n = k == 0 ? "R" : "L";
            float fly = p[PAGES] * rad(16) * sin(time * 1.3F + k * 2);
            r.set("book" + n, rz(-s * rad(12) + wave(t, rad(1.4F), s) - s * rad(p[BOOKS]) + jolt * .15F));
            r.set("page" + n, rx(wave(t, rad(7), 1.3F * s) + rad(5) + fly + rad(p[BOOKS] * .9F)));
            r.set("leaf" + n, rz(s * rad(10) + wave(t, rad(5), 2) + fly * .8F + s * rad(Math.abs(p[BOOKS]))));
        }

        r.set("armR", rz(wave(t, rad(1.6F), .5F) - rad(p[QUILL_OUT])).mul(ry(rad(p[QUILL_ACROSS]))).mul(rx(rad(p[QUILL_ARM]))));
        r.set("foreR", rx(wave(t, rad(2), .9F) + rad(p[QUILL_FORE])));
        r.set("quill", rz(rad(3) + wave(t, rad(1.5F), 2) + rad(p[QUILL_SIDE])).mul(rx(rad(p[QUILL_TIP] - p[QUILL_ARM] * .7F - p[QUILL_FORE] * .7F))));
        r.set("armL", rz(-wave(t, rad(1.6F), .5F) + rad(p[HAND_OUT])).mul(rx(rad(p[HAND_ARM]))));
        r.set("foreL", rx(wave(t, rad(2.5F), 1.2F) + rad(p[HAND_FORE])));
        r.set("handL", ry((float) Math.atan2(-.62F, .78F)).mul(rx(rad(24) + wave(t, rad(3), 2))));
        for (int i = 0; i < 3; i++) {
            r.set("fing" + i, ry(rad(16 - 16 * i)).mul(rx(rad(14) + wave(t, rad(6), i * .7F) + rad(p[FIST]))));
            r.set("claw" + i, rx(rad(42) + wave(t, rad(5), i * .7F + .5F) + rad(p[FIST] * .8F)));
        }

        for (int i = 0; i < CREEPS.length; i++) {
            float u = frac(t + CREEPS[i][3]), k = u > .97F ? 0 : ease(Math.min(1, (.97F - u) / (i < 2 ? .12F : .1F)));
            r.set("creep" + i, scale(k > 0 ? 1 : 0, Math.max(k, .01F), 1));
            r.move("creep" + i, 0, i < 2 ? -14 * (float) Math.pow(u, 1.6) : -34 * (float) Math.pow(u, 1.4), 0);
            if (k <= 0) r.hide("creep" + i);
        }
        r.set("puddle", scale((1 + wave2(t, .025F, 0)) * puddle, 1, (1 - wave2(t, .025F, 0)) * puddle));
        float[][] pools = {{-34, -13}, {33, -14}, {36, 14}, {-30, 17}, {4, -23}};
        for (int i = 0; i < 5; i++) {
            r.set("pool" + i, ry(POOL_TURN[i]).mul(scale((1 + wave2(t, .06F, i)) * puddle, 1 + wave2(t, .06F, i), (1 + wave2(t, .06F, i)) * puddle)));
            r.move("pool" + i, pools[i][0] * (puddle - 1), 0, pools[i][1] * (puddle - 1));
        }

        for (Hang h : HANGS) hang(r, h, t, slump, plumb);
        for (Drip d : DRIPS) drip(r, d, t, slump, plumb);
        r.solve();
        // What runs on the ground needs to know where its source is by now.
        for (Drip d : DRIPS) if (d.floor == 0 && plumb) {
            Vector3f at = r.at(d.on, d.x, d.y, d.z);
            r.push(d.name + "_ring", at.x - d.x, 0, at.z - d.z);
            r.push(d.name + "_splash", at.x - d.x, 0, at.z - d.z);
        }
        for (Pour q : POURS) pour(r, q, t, slump, wide, plumb ? r.at(q.on, q.x, q.y, q.z) : new Vector3f(q.x, q.y, q.z));
        r.solve();
    }

    private static void hang(RigPose r, Hang h, float t, float stand, boolean plumb) {
        float k = 1 + .2F * sin(t * 2 * TAU + h.phase), swing = rad(1.8F) * sin(t * TAU + h.phase);
        Matrix3f sw = rz(swing), low = scale(1, stand, 1);
        r.set(h.name, low.mul(sw, new Matrix3f()).mul(scale(1 / (float) Math.sqrt(k), k, 1 / (float) Math.sqrt(k))));
        r.set(h.name + "_end", low.mul(sw, new Matrix3f()));
        Vector3f off = low.transform(sw.transform(new Vector3f(0, -h.length * (k - 1), 0)));
        r.move(h.name + "_end", off.x, off.y, off.z);
        float u = frac(t * 2 + h.phase / TAU), g = Math.min(1, Math.min(u / .15F, (1 - u) / .08F));
        r.set(h.name + "_bead", low.mul(sw, new Matrix3f()));
        r.set(h.name + "_bead2", scale(Math.max(.01F, g), Math.max(.01F, g), Math.max(.01F, g)));
        r.move(h.name + "_bead2", 0, -(h.length * k) * (float) Math.pow(u, 1.5), 0);
        if (plumb) for (String part : new String[]{"", "_end", "_bead"}) r.plumb(h.name + part);
    }

    private static void drip(RigPose r, Drip d, float t, float stand, boolean plumb) {
        float turn = SEC / d.turns, s = frac(t * d.turns + d.start) * turn, a = .34F * turn, c = .62F * turn, half = d.size / 2;
        float grow = ease(s / a), sag = Math.min(1, Math.max(0, (s - a) / (c - a))), down = d.length * (float) Math.pow(sag, 2.2);
        float v0 = 2.2F * d.length / (c - a), after = s - c, high = d.y - d.floor - half;
        float fall = (-v0 + (float) Math.sqrt(v0 * v0 + 2 * FALL * (high - d.length))) / FALL;
        boolean falling = after > 0, gone = after > fall;
        if (falling) down = d.length + v0 * after + .5F * FALL * after * after;
        float k = gone ? 0 : .25F + .75F * grow, st = 1 + (falling ? .3F * Math.min(1, after / .15F) : .25F * sag);
        String drop = d.name + "_drop", tail = d.name + "_tail", strand = d.name + "_strand";
        r.set(drop, scale(k / (float) Math.sqrt(st), k * st, k / (float) Math.sqrt(st)));
        r.move(drop, 0, (1.5F * (1 - grow) - down) * stand, 0);
        r.set(tail, scale(1, after < .03F ? 1 : Math.max(.45F, 1.9F - 6 * after), 1));
        float length = falling ? Math.max(0, d.length * .5F * (1 - after / .16F)) + 1.6F * (float) Math.exp(-after * 7) * Math.abs(sin(after * 16)) : Math.max(0, down - half);
        float thin = length > .1F ? falling ? .9F : 1.5F - sag : 0;
        r.set(strand, scale(thin, (length + 1) / 12 * stand, thin));
        if (gone) r.hide(drop);
        if (thin == 0) r.hide(strand);
        if (plumb) {
            r.plumb(drop);
            r.plumb(strand);
        }
        if (d.floor != 0) return;
        float since = s - c - fall, u = (since < 0 ? since + turn : since) / .5F, ring = u >= 1 ? 0 : .3F + .9F * (float) Math.pow(u, .6);
        r.set(d.name + "_ring", scale(ring, 1, ring));
        float crown = u >= .7F ? 0 : sin(u / .7F * (float) Math.PI), wide = crown > 0 ? .6F + .7F * Math.min(u, 1) : 0;
        r.set(d.name + "_splash", scale(wide, crown, wide));
        if (ring == 0) r.hide(d.name + "_ring");
        if (crown <= 0) r.hide(d.name + "_splash");
    }

    /** Ink that runs without a break from the body into the puddle. */
    private static void pour(RigPose r, Pour q, float t, float stand, float wide, Vector3f top) {
        float was = q.y - 6, high = Math.max(1, top.y - 6 * Math.min(1, stand)), long_ = high / was, dx = top.x - q.x, dz = top.z - q.z;
        for (int i = 0; i < 4; i++) {
            float down = (i + .5F) / 4, g = 1 + wave2(t, .13F, q.phase - 1.5F * i), near = (1 - down) * (1 - down);
            r.set(q.name + "_" + i, scale(g, long_, g));
            r.move(q.name + "_" + i, SHIFT[i] + wave(t, .7F, q.phase - 1.1F * i) + dx * near, top.y - high * down - (q.y - was * down), wave(t, .4F, q.phase - i) + dz * near);
        }
        float g = 1 + wave2(t, .08F, q.phase + 2);
        r.set(q.name + "_f", scale(g * wide, Math.min(1, Math.max(.01F, top.y / 20)), g * wide));
        for (int i = 0; i < 2; i++) {
            float u = frac(t * 2 + q.phase / TAU + i * .5F), s = Math.max(.01F, Math.min(1, Math.min(u / .2F, (1 - u) / .12F))), down = (float) Math.pow(u, 1.4), near = (1 - down) * (1 - down);
            r.set(q.name + "_b" + i, scale(s, s * long_, s));
            r.move(q.name + "_b" + i, dx * near, top.y - 12 * long_ - (q.y - 14) * long_ * down - (q.y - 12), dz * near);
        }
    }

    private static float wave(float t, float size, float phase) {
        return size * sin(t * TAU + phase);
    }

    private static float wave2(float t, float size, float phase) {
        return size * sin(t * 2 * TAU + phase);
    }

    private static float frac(float v) {
        return v - (float) Math.floor(v);
    }
}
