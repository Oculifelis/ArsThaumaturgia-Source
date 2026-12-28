package com.arsthaumaturgia;

import com.arsthaumaturgia.weapon.whip.HeldCord;
import com.arsthaumaturgia.weapon.whip.TieThread;
import com.fundamentum.whip.WhipVec;

import java.util.List;
import java.util.Locale;

/** How the thread of a thrown Weaver's Shuttle and the Loom Whip's tie threads lie on the ground. Nothing here needs a world. */
final class ShuttleThreadPhysics {
    private static final int SEGMENTS = 24, STUCK = 160, REST = 120;
    private static final double SLACK = 1.1, PULLED = 1.03, SPEED = 1.6;
    private static final double[][] AIR = {};

    /** The ground at a place, up to a height that may be a half. */
    private interface Ground {
        double height(int x, int z);
    }

    private final List<String> failures;
    /** The worst seen in one throw, in blocks: how deep the thread is in the ground, and how much it moves a tick at rest. */
    double deep, shake, low, stretch;

    private ShuttleThreadPhysics(List<String> failures) {
        this.failures = failures;
    }

    static void run(List<String> failures) {
        new ShuttleThreadPhysics(failures).all();
    }

    private void all() {
        double half = 0.5;
        ground("flat ground", 6, 1.4, 1.2, (x, z) -> 0);
        ground("flat ground, stuck low", 6, 1.4, 0.3, (x, z) -> 0);
        ground("a far throw", 40, 1.4, 1.2, (x, z) -> 0);
        for (double gap : new double[] {1, 2, 3, 4}) ground("a near throw of " + gap, gap, 4, 4, (x, z) -> 0);
        ground("slabs", 7, 1.4, 1.2, (x, z) -> x % 2 == 0 ? half : 0);
        ground("a step down", 8, 2.4, 1.2, (x, z) -> x < 3 ? 1 : 0);
        ground("a step up", 8, 1.4, 2.4, (x, z) -> x < 4 ? 0 : 1);
        ground("a far throw over steps", 36, 1.4, 6.2, (x, z) -> Math.floorDiv(x, 7));
        ground("a pit", 9, 1.4, 1.2, (x, z) -> x > 2 && x < 6 ? -2 : 0);
        ground("a ledge", 9, 5.4, 0.8, (x, z) -> x < 2 ? 4 : 0);
        ground("a hump", 8, 1.4, 1.2, (x, z) -> x == 4 ? 1 : 0);
        HeldCord.Blocks stairs = (x, y, z) -> y == x ? new double[][] {{x, y, z, x + 1, y + half, z + 1}, {x + half, y + half, z, x + 1, y + 1, z + 1}}
                : y < x ? new double[][] {{x, y, z, x + 1, y + 1, z + 1}} : AIR;
        fly("stairs", new WhipVec(0.5, 2, 0.3), new WhipVec(6.5, 8, 0.6), stairs);

        tie("tie in the air", 6, 4, 4, (x, z) -> 0);
        tie("tie, near", 3, 1.2, 1.2, (x, z) -> 0);
        tie("tie, side by side", 1, 1.2, 1.2, (x, z) -> 0);
        tie("tie, flat ground", 10, 1.2, 1.2, (x, z) -> 0);
        tie("tie, small creatures", 8, 0.2, 0.2, (x, z) -> 0);
        tie("tie, far", 30, 1.6, 1.2, (x, z) -> 0);
        tie("tie, slabs", 9, 1.2, 1.2, (x, z) -> x % 2 == 0 ? half : 0);
        tie("tie, a step", 10, 2.2, 1.2, (x, z) -> x < 5 ? 1 : 0);
        tie("tie, a pit", 10, 1.2, 1.2, (x, z) -> x > 2 && x < 7 ? -2 : 0);
        tie("tie, a ledge", 9, 5.2, 1.2, (x, z) -> x < 3 ? 4 : 0);
    }

    /** Two tied creatures: they stand, one walks half the way over, and they stand again. */
    private void tie(String name, double far, double from, double to, Ground ground) {
        HeldCord.Blocks blocks = blocks(ground);
        deep = shake = stretch = 0;
        low = 9;
        WhipVec a = new WhipVec(0.3, from, 0.3), b = new WhipVec(far + 0.5, to, 0.6);
        TieThread thread = new TieThread(a, b, Math.min(1.2, Math.min(from, to)), blocks);
        double sag = 0, spring = 0;
        for (int tick = 1; tick <= 2 * STUCK + 40; tick++) {
            // Over flat ground only: on the others it would walk through the blocks.
            int walked = Math.max(0, Math.min(40, tick - STUCK));
            if (ground.height(1, 0) == 0 && ground.height(5, 0) == 0 && ground.height(8, 0) == 0) b = new WhipVec(far + 0.5 - far / 2 * walked / 40, to, 0.6);
            thread.tick(a, b, blocks);
            if (tick <= 20) for (int i = 0; i <= SEGMENTS; i++) spring = Math.max(spring, thread.cord.points[i].y() - thread.cord.before[i].y());
            look(thread.cord, blocks, tick > REST && tick <= STUCK || tick > STUCK + 40 + REST);
            if (tick == STUCK) sag = (from + to) / 2 - thread.cord.points[TieThread.SEGMENTS / 2].y();
        }
        report(name);
        check(spring < 0.1, "%s: it springs up %.3f blocks a tick when it is first seen", name, spring);
        check(stretch < 1.1, "%s: a piece of it is %.2f times too long", name, stretch);
        if (name.equals("tie in the air")) check(Math.abs(sag / far - 0.19) < 0.03, "%s: it hangs down %.3f of its gap", name, sag / far);
    }

    private void ground(String name, double far, double from, double to, Ground ground) {
        fly(name, new WhipVec(0.3, from, 0.3), new WhipVec(far, to, 0.6), blocks(ground));
    }

    private static HeldCord.Blocks blocks(Ground ground) {
        return (x, y, z) -> {
            double top = ground.height(x, z);
            return y >= top ? AIR : new double[][] {{x, y, z, x + 1, Math.min(y + 1, top), z + 1}};
        };
    }

    /** Out, stuck for a while, and home again. */
    private void fly(String name, WhipVec hand, WhipVec stuck, HeldCord.Blocks blocks) {
        deep = shake = stretch = 0;
        low = 9;
        double gap = hand.distanceTo(stuck);
        int out = (int) Math.ceil(gap / SPEED);
        WhipVec[] at = new WhipVec[SEGMENTS + 1];
        for (int i = 0; i <= SEGMENTS; i++) at[i] = hand.lerp(hand.lerp(stuck, 0.1 / gap), i / (double) SEGMENTS);
        HeldCord cord = new HeldCord(at, 0.1 * SLACK / SEGMENTS, 0.1, 0.97);
        for (int tick = 1; tick <= 2 * out + STUCK; tick++) {
            int home = tick - out - STUCK;
            WhipVec ring = hand.lerp(stuck, Math.max(0.02, home > 0 ? 1 - (double) home / out : Math.min(1, (double) tick / out)));
            WhipVec[] pins = new WhipVec[SEGMENTS + 1];
            pins[0] = hand;
            pins[SEGMENTS] = ring;
            cord.span(hand.distanceTo(ring), home > 0 ? PULLED : SLACK);
            cord.tick(pins, 1, blocks);
            look(cord, blocks, home <= 0 && tick > out + REST);
        }
        report(name);
        if (name.startsWith("a near throw")) {
            // A thread a tenth longer than its gap hangs down by about a fifth of it.
            double sag = (hand.y() - low) / gap;
            check(Math.abs(sag - 0.19) < 0.04, "%s: it hangs down %.3f of its gap", name, sag);
            check(stretch < 1.1, "%s: a piece of it is %.2f times too long", name, stretch);
        }
    }

    private void look(HeldCord cord, HeldCord.Blocks blocks, boolean still) {
        for (int i = 0; i <= SEGMENTS; i++) {
            if (still) shake = Math.max(shake, cord.points[i].distanceTo(cord.before[i]));
            if (i == SEGMENTS) break;
            if (still) stretch = Math.max(stretch, cord.points[i].distanceTo(cord.points[i + 1]) / cord.rest);
            for (int k = 0; k <= 16; k++) {
                WhipVec p = cord.points[i].lerp(cord.points[i + 1], k / 16.0);
                deep = Math.max(deep, depth(p, blocks));
                if (still) low = Math.min(low, p.y());
            }
        }
    }

    private void report(String name) {
        check(deep <= 0, "%s: the thread runs %.3f blocks deep in the ground", name, deep);
        check(shake <= 0.01, "%s: the thread moves %.3f blocks a tick at rest", name, shake);
        if (name.startsWith("flat ground") || name.equals("a far throw") || name.equals("tie, flat ground") || name.equals("tie, far")) check(low > 0 && low < 0.1, "%s: the slack thread lies %.3f blocks above the ground", name, low);
    }

    /** How far inside a block a place is. */
    static double depth(WhipVec p, HeldCord.Blocks blocks) {
        double most = 0;
        for (double[] b : blocks.boxes((int) Math.floor(p.x()), (int) Math.floor(p.y()), (int) Math.floor(p.z()))) {
            most = Math.max(most, Math.min(Math.min(Math.min(p.x() - b[0], b[3] - p.x()), Math.min(p.y() - b[1], b[4] - p.y())), Math.min(p.z() - b[2], b[5] - p.z())));
        }
        return most;
    }

    private void check(boolean ok, String text, Object... args) {
        if (!ok) failures.add("loom thread: " + String.format(Locale.ROOT, text, args));
    }
}
