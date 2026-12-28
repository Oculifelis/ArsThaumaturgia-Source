package com.arsthaumaturgia.weapon.whip;

import com.fundamentum.whip.WhipVec;

/** A cord with some of its points held in place, such as a whip looped in the hand or a thread tied at both ends. */
public final class HeldCord {
    private static final double GRAVITY = 20, FASTEST = 160, MOST_STRETCH = 1.02;
    private static final int PASSES = 4;
    /** Half the cord's thickness, and how far apart it is looked at between two points. */
    private static final double RADIUS = 0.04, LOOK = 0.1;
    /** How much speed along a block the cord keeps each step. */
    private static final double SLIDE = 0.7;
    /** How far a cord inside the ground is lifted at most, and how much rather it goes up than to the side. */
    private static final double LIFT = 4, UPWARD = 0.1;
    /** A thread tied at both ends has its whole weight over a gap this wide. */
    private static final double HEAVY = 5;
    /** Steps in one tick. */
    public static final int STEPS = 8;

    /** The blocks a cord can lie on. */
    public interface Blocks {
        /** The boxes of the block here in the world, each as its least x, y and z and then its greatest. Empty when there is none. */
        double[][] boxes(int x, int y, int z);
    }

    public final WhipVec[] points, before;
    private final WhipVec[] last;
    private final int segments;
    private final double stiffness, keep;
    /** The length of one segment. */
    public double rest;
    /** How much of its weight the cord has. A short one with a lot of points needs less, or its own weight draws it out. */
    public double weight = 1;

    public HeldCord(WhipVec[] points, double rest, double stiffness, double keep) {
        segments = points.length - 1;
        this.points = points.clone();
        before = points.clone();
        last = points.clone();
        this.rest = rest;
        this.stiffness = stiffness;
        this.keep = keep;
    }

    /** Fits a thread tied at both ends to the gap it crosses. */
    public void span(double gap, double slack) {
        rest = gap * slack / segments;
        weight = Math.clamp(gap / HEAVY, 0.1, 1);
    }

    /** Puts one point somewhere, at rest. */
    public void set(int i, WhipVec at) {
        points[i] = before[i] = last[i] = at;
    }

    /** Moves the whole cord with no change to its speed. */
    public void shift(WhipVec by) {
        for (int i = 0; i <= segments; i++) {
            points[i] = points[i].add(by);
            before[i] = before[i].add(by);
            last[i] = last[i].add(by);
        }
    }

    /**
     * One tick.
     *
     * @param pins for each point the place that holds it, or null when it is free
     * @param grip how firmly the pins hold, 0 to 1
     */
    public void tick(WhipVec[] pins, double grip) {
        tick(pins, grip, null);
    }

    /** One tick of a cord that lies on blocks where it meets them. With null it goes through them. */
    public void tick(WhipVec[] pins, double grip, Blocks blocks) {
        System.arraycopy(points, 0, before, 0, points.length);
        for (int s = 1; s <= STEPS; s++) step(pins, (double) s / STEPS, grip, 0.05 / STEPS, blocks);
    }

    /** The cord between two ticks, seen from a place. Its ends are where they are drawn now. */
    public WhipVec[] drawn(WhipVec from, WhipVec to, double partial, WhipVec eye) {
        WhipVec[] p = new WhipVec[segments + 1];
        WhipVec a = from.sub(before[0].lerp(points[0], partial)), b = to.sub(before[segments].lerp(points[segments], partial));
        for (int i = 0; i <= segments; i++) {
            p[i] = before[i].lerp(points[i], partial).add(a.lerp(b, i / (double) segments)).sub(eye);
        }
        return p;
    }

    private void step(WhipVec[] pins, double t, double grip, double dt, Blocks blocks) {
        for (int i = 0; i <= segments; i++) {
            WhipVec move = points[i].sub(last[i]).scale(keep);
            double far = move.length();
            if (far > FASTEST * dt) move = move.scale(FASTEST * dt / far);
            last[i] = points[i];
            points[i] = points[i].add(move).addScaled(WhipVec.UP, -GRAVITY * weight * dt * dt);
        }
        WhipVec[] held = new WhipVec[pins.length];
        for (int i = 0; i < pins.length; i++) {
            // The two ends are always held in full. The rest close in as the grip does.
            if (pins[i] != null) held[i] = i == 0 || i == segments || grip >= 1 ? before[i].lerp(pins[i], t) : points[i].lerp(pins[i], grip * grip * 0.3);
        }
        double fold = 2 * rest * (0.1 + 0.9 * stiffness);
        for (int pass = 0; pass < PASSES; pass++) {
            hold(held);
            for (int i = 0; i < segments; i++) pull(i, i + 1, rest, 1, held, false);
            if (stiffness > 0) for (int i = 0; i < segments - 1; i++) pull(i, i + 2, fold, stiffness, held, true);
        }
        hold(held);
        for (int i = 1; i <= segments; i++) {
            if (held[i] != null) continue;
            WhipVec d = points[i].sub(points[i - 1]);
            double length = d.length();
            if (length > rest * MOST_STRETCH) points[i] = points[i - 1].addScaled(d, rest * MOST_STRETCH / length);
        }
        // Last, so that a cord too short to reach around a ledge stretches over it and does not cut through.
        if (blocks != null) leave(held, blocks);
    }

    /** Moves the cord out of the blocks: first its points, then the stretches between them. */
    private void leave(WhipVec[] held, Blocks blocks) {
        for (int i = 0; i <= segments; i++) {
            if (held[i] != null) continue;
            WhipVec out = wayOut(points[i], blocks);
            if (out != null) push(i, out);
        }
        for (int i = 0; i < segments; i++) {
            int looks = (int) Math.ceil(points[i].distanceTo(points[i + 1]) / LOOK);
            for (int k = 1; k < looks; k++) {
                double b = (double) k / looks, a = 1 - b;
                WhipVec out = wayOut(points[i].lerp(points[i + 1], b), blocks);
                if (out == null) continue;
                // Both ends give way, the nearer one more. An end that is held leaves it all to the other.
                double wa = held[i] != null ? 0 : a, wb = held[i + 1] != null ? 0 : b, sum = wa * a + wb * b;
                if (sum < 0.1) continue;
                if (wa > 0) push(i, out.scale(wa / sum));
                if (wb > 0) push(i + 1, out.scale(wb / sum));
            }
        }
    }

    /** Moves a point out of a block. No speed is left toward or away from it, and some is lost along it. */
    private void push(int i, WhipVec out) {
        WhipVec normal = out.normalize(WhipVec.UP), slide = points[i].sub(last[i]);
        points[i] = points[i].add(out);
        last[i] = points[i].addScaled(slide.addScaled(normal, -slide.dot(normal)), -SLIDE);
    }

    /** The shortest way from here to open air, up rather than to the side, or null when this is open air or there is none near. */
    private static WhipVec wayOut(WhipVec p, Blocks blocks) {
        double[] box = around(p, RADIUS, blocks);
        if (box == null) return null;
        WhipVec best = nearest(p, box, RADIUS, UPWARD, RADIUS, blocks);
        if (best != null) return best;
        double up = box[4] + RADIUS - p.y();
        while (up < LIFT) {
            double[] above = around(p.addScaled(WhipVec.UP, up), RADIUS, blocks);
            if (above == null) return new WhipVec(0, up, 0);
            up = above[4] + RADIUS - p.y();
        }
        return null;
    }

    /**
     * The shortest way out through one side of a box, or null when every side is blocked.
     *
     * @param upward how much of its length the way up counts for
     * @param clear  how far from every other block it has to end
     */
    static WhipVec nearest(WhipVec p, double[] box, double radius, double upward, double clear, Blocks blocks) {
        WhipVec best = null;
        double least = Double.MAX_VALUE;
        for (int face = 0; face < 6; face++) {
            int axis = face % 3;
            double at = axis == 0 ? p.x() : axis == 1 ? p.y() : p.z();
            double far = (face < 3 ? box[face] - radius : box[face] + radius) - at;
            double cost = Math.abs(far) * (face == 4 ? upward : 1);
            if (cost >= least) continue;
            WhipVec out = new WhipVec(axis == 0 ? far : 0, axis == 1 ? far : 0, axis == 2 ? far : 0);
            // The seam between two blocks is no way out.
            if (around(p.add(out), clear, blocks) != null) continue;
            best = out;
            least = cost;
        }
        return best;
    }

    /** A box the cord is in when it runs through here, or null. */
    static double[] around(WhipVec p, double radius, Blocks blocks) {
        // A hair less than the full thickness, so a cord that lies on a block is not in it.
        double r = radius - 1.0E-6;
        int x1 = floor(p.x() + r), y1 = floor(p.y() + r), z1 = floor(p.z() + r);
        for (int x = floor(p.x() - r); x <= x1; x++) for (int y = floor(p.y() - r); y <= y1; y++) for (int z = floor(p.z() - r); z <= z1; z++) {
            for (double[] b : blocks.boxes(x, y, z)) {
                if (p.x() > b[0] - r && p.y() > b[1] - r && p.z() > b[2] - r && p.x() < b[3] + r && p.y() < b[4] + r && p.z() < b[5] + r) return b;
            }
        }
        return null;
    }

    private static int floor(double v) {
        return (int) Math.floor(v);
    }

    private void hold(WhipVec[] held) {
        for (int i = 0; i < held.length; i++) if (held[i] != null) points[i] = last[i] = held[i];
    }

    private void pull(int a, int b, double wanted, double part, WhipVec[] held, boolean onlyApart) {
        WhipVec d = points[b].sub(points[a]);
        double length = d.length();
        if (length < 1.0E-9 || onlyApart && length >= wanted) return;
        double wa = held[a] != null ? 0 : 1, wb = held[b] != null ? 0 : 1;
        if (wa + wb == 0) return;
        double off = part * (length - wanted) / (length * (wa + wb));
        points[a] = points[a].addScaled(d, off * wa);
        points[b] = points[b].addScaled(d, -off * wb);
    }
}
