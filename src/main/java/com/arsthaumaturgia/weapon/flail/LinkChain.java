package com.arsthaumaturgia.weapon.flail;

import com.fundamentum.whip.WhipCord;
import com.fundamentum.whip.WhipVec;

/**
 * The Prism Flail's chain as it is drawn. Every joint has its own mass and speed and the links between them are stiff.
 * Nothing pulls the chain straight or toward a resting shape. The server's {@link com.fundamentum.flail.FlailSim}
 * decides the hits, and its head leads this one during a swing.
 */
public final class LinkChain {
    /** One model pixel in blocks, at the size the flail is held. */
    public static final double PIXEL = 0.85 / 16;
    public static final int LINKS = 7;
    public static final double LINK = 4 * PIXEL;
    /** From the eye of the head to its middle. */
    public static final double HEAD = 8 * PIXEL;
    public static final double LENGTH = LINKS * LINK + HEAD;
    public static final double HEAD_RADIUS = 7 * PIXEL;
    public static final double HAFT_RADIUS = 1.8 * PIXEL;
    public static final double LINK_RADIUS = 1.4 * PIXEL;
    public static final double HAFT = 23 * PIXEL;
    public static final double BEND = Math.toRadians(60), HEAD_BEND = Math.toRadians(75);
    /** Steps in one tick, a 240th of a second each. */
    public static final int STEPS = 12;

    private static final double GRAVITY = 20, LINK_DRAG = 1.5, HEAD_DRAG = 0.35, HEAD_MASS = 9;
    /** How hard a swing leads the head, per second. */
    private static final double LEAD = 40;
    private static final double GRIP_ON_BLOCKS = 0.7;
    private static final double JUMP = 4, FASTEST = 60;
    private static final int PASSES = 12, SETTLE_ROUNDS = 40;
    private static final int LAST = LINKS + 1;

    /** The joints now and at the last tick: the staple, the end of each link, then the middle of the head. */
    public final WhipVec[] joints = new WhipVec[LAST + 1], before = new WhipVec[LAST + 1];
    private final WhipVec[] last = new WhipVec[LAST + 1];
    private WhipVec haft;
    private WhipVec lead;

    public LinkChain(WhipVec staple, WhipVec haft) {
        reset(staple, haft);
    }

    /** Hangs the chain straight down, at rest. */
    public void reset(WhipVec staple, WhipVec haft) {
        this.haft = haft;
        lead = null;
        WhipVec p = staple;
        for (int i = 0; i <= LAST; i++) {
            if (i > 0) p = p.addScaled(WhipVec.UP, -length(i));
            joints[i] = before[i] = last[i] = p;
        }
    }

    /** The length of the bar that ends at joint {@code i}. */
    public static double length(int i) {
        return i == LAST ? HEAD : LINK;
    }

    private static double weight(int i) {
        return i == 0 ? 0 : i == LAST ? 1 / HEAD_MASS : 1;
    }

    /**
     * One tick.
     *
     * @param staple where the chain hangs from at the end of the tick
     * @param haftTo the unit direction of the haft, pommel to collar, at the end of the tick
     * @param headTo where a swing leads the head, or null when it hangs free
     * @param solids the blocks, or null for open air
     */
    public void tick(WhipVec staple, WhipVec haftTo, WhipVec headTo, WhipCord.Solids solids, int steps) {
        WhipVec from = joints[0], haftFrom = haft;
        if (from.distanceTo(staple) > JUMP) {
            reset(staple, haftTo);
            return;
        }
        System.arraycopy(joints, 0, before, 0, joints.length);
        WhipVec leadFrom = headTo == null ? null : lead == null ? joints[LAST] : lead;
        double dt = 0.05 / steps;
        for (int s = 1; s <= steps; s++) {
            double t = (double) s / steps;
            haft = haftFrom.lerp(haftTo, t).normalize(haftTo);
            step(from.lerp(staple, t), headTo == null ? null : leadFrom.lerp(headTo, t), solids, dt);
        }
        lead = headTo;
        for (WhipVec joint : joints) {
            if (!joint.finite()) {
                reset(staple, haftTo);
                return;
            }
        }
    }

    private void step(WhipVec staple, WhipVec pull, WhipCord.Solids solids, double dt) {
        for (int i = 1; i <= LAST; i++) {
            WhipVec move = joints[i].sub(last[i]).scale(Math.exp(-(i == LAST ? HEAD_DRAG : LINK_DRAG) * dt));
            double far = move.length();
            if (far > FASTEST * dt) move = move.scale(FASTEST * dt / far);
            last[i] = joints[i];
            joints[i] = joints[i].add(move).addScaled(WhipVec.UP, -GRAVITY * dt * dt);
        }
        joints[0] = last[0] = staple;
        if (pull != null) joints[LAST] = joints[LAST].lerp(pull, 1 - Math.exp(-LEAD * dt));
        for (int pass = 0; pass < PASSES; pass++) {
            for (int i = 1; i < LAST; i++) unfold(i);
            for (int i = 2; i <= LAST; i++) leaveHaft(i);
            for (int i = 1; i < LAST - 1; i++) leaveHead(i);
            if (solids != null) for (int i = 1; i <= LAST; i++) leaveBlocks(i, solids);
            for (int i = 1; i <= LAST; i++) {
                WhipVec d = joints[i].sub(joints[i - 1]);
                spread(i - 1, i, d, length(i));
            }
        }
        settle();
    }

    /** Moves two joints along the line between them, the lighter one more, until they are {@code wanted} apart. */
    private void spread(int a, int b, WhipVec d, double wanted) {
        double len = d.length();
        if (len < 1.0E-9) return;
        double wa = weight(a), wb = weight(b), off = (len - wanted) / (len * (wa + wb));
        joints[a] = joints[a].addScaled(d, off * wa);
        joints[b] = joints[b].addScaled(d, -off * wb);
    }

    private static double limit(int joint) {
        return joint == LAST - 1 ? HEAD_BEND : BEND;
    }

    /** Opens the bend at joint {@code i} when it is sharper than two rings allow. */
    private void unfold(int i) {
        double a = length(i), b = length(i + 1);
        double least = Math.sqrt(a * a + b * b + 2 * a * b * Math.cos(limit(i)));
        WhipVec d = joints[i + 1].sub(joints[i - 1]);
        if (d.length() < least) spread(i - 1, i + 1, d, least);
    }

    private void leaveHaft(int i) {
        WhipVec free = clearOfHaft(i, joints[i]);
        if (free != null) joints[i] = free;
    }

    /** The nearest place outside the haft for joint {@code i}, or null when {@code at} is outside already. */
    private WhipVec clearOfHaft(int i, WhipVec at) {
        double clear = HAFT_RADIUS + (i == LAST ? HEAD_RADIUS : LINK_RADIUS);
        WhipVec off = at.sub(joints[0]);
        double along = Math.max(-HAFT, Math.min(0, off.dot(haft)));
        WhipVec out = off.addScaled(haft, -along);
        double far = out.length();
        return far >= clear ? null : at.addScaled(out.normalize(LinkFrames.square(haft)), clear - far);
    }

    /** {@code d}, turned toward {@code along} until the angle between them is no more than {@code most}. */
    private static WhipVec withinBend(WhipVec along, WhipVec d, double most) {
        double cos = along.dot(d);
        if (cos >= Math.cos(most)) return d;
        WhipVec out = d.addScaled(along, -cos).normalize(LinkFrames.square(along));
        return along.scale(Math.cos(most)).addScaled(out, Math.sin(most));
    }

    private void leaveHead(int i) {
        double clear = HEAD - 0.5 * PIXEL;
        WhipVec d = joints[LAST].sub(joints[i]);
        if (d.length() < clear) spread(i, LAST, d, clear);
    }

    private void leaveBlocks(int i, WhipCord.Solids solids) {
        double r = i == LAST ? HEAD_RADIUS : LINK_RADIUS;
        WhipVec p = joints[i];
        int x1 = floor(p.x() + r), y1 = floor(p.y() + r), z1 = floor(p.z() + r);
        for (int x = floor(p.x() - r); x <= x1; x++) for (int y = floor(p.y() - r); y <= y1; y++) for (int z = floor(p.z() - r); z <= z1; z++) {
            double[] box = solids.box(x, y, z);
            if (box != null) leaveBox(i, r, box);
        }
    }

    private void leaveBox(int i, double r, double[] box) {
        WhipVec p = joints[i];
        double[] out = {box[0] - r - p.x(), box[1] - r - p.y(), box[2] - r - p.z(), box[3] + r - p.x(), box[4] + r - p.y(), box[5] + r - p.z()};
        int face = 0;
        for (int f = 0; f < 6; f++) {
            if (f < 3 ? out[f] >= 0 : out[f] <= 0) return;
            if (Math.abs(out[f]) < Math.abs(out[face])) face = f;
        }
        int axis = face % 3;
        WhipVec normal = new WhipVec(axis == 0 ? 1 : 0, axis == 1 ? 1 : 0, axis == 2 ? 1 : 0);
        WhipVec free = p.addScaled(normal, out[face]);
        WhipVec slide = p.sub(last[i]);
        slide = slide.addScaled(normal, -slide.dot(normal));
        joints[i] = free;
        // No speed is left into the face, and some is lost along it.
        last[i] = free.addScaled(slide, -GRIP_ON_BLOCKS);
    }

    /** Last, from the staple outward: every link is its own length again and no bend is past its limit. */
    private void settle() {
        WhipVec along = null;
        for (int i = 1; i <= LAST; i++) {
            WhipVec d = joints[i].sub(joints[i - 1]).normalize(along == null ? new WhipVec(0, -1, 0) : along);
            // The way out of the haft can ask for a sharper bend, so both are looked at in turn.
            for (int round = 0; along != null && round < SETTLE_ROUNDS; round++) {
                WhipVec free = clearOfHaft(i, joints[i - 1].addScaled(d, length(i)));
                if (round > 0 && free == null) break;
                if (free != null) d = free.sub(joints[i - 1]).normalize(d);
                d = withinBend(along, d, limit(i - 1));
            }
            joints[i] = joints[i - 1].addScaled(d, length(i));
            along = d;
        }
    }

    /** The bend at joint {@code i}, in radians. */
    public double bend(int i) {
        WhipVec a = joints[i].sub(joints[i - 1]).normalize(), b = joints[i + 1].sub(joints[i]).normalize();
        return Math.acos(Math.max(-1, Math.min(1, a.dot(b))));
    }

    private static int floor(double v) {
        return (int) Math.floor(v);
    }
}
