package com.arsthaumaturgia.weapon.whip;

import com.fundamentum.whip.WhipVec;

/** A slack thread the Loom Whip ties between two creatures. It hangs in the air and lies on the ground. */
public final class TieThread {
    public static final int SEGMENTS = 24;
    private static final int LAY = 6;
    /** The thread is a tenth longer than its gap, and hangs down by this much of the gap. */
    private static final double SLACK = 1.1, SAG = 0.19;
    private static final double KEEP = 0.97, STIFFNESS = 0.1, JUMP = 8;

    public final HeldCord cord;

    /** @param low how far the thread hangs down at most when it is first tied */
    public TieThread(WhipVec from, WhipVec to, double low, HeldCord.Blocks blocks) {
        double gap = from.distanceTo(to), sag = Math.min(gap * SAG, low);
        WhipVec[] at = new WhipVec[SEGMENTS + 1];
        for (int i = 0; i <= SEGMENTS; i++) {
            double t = i / (double) SEGMENTS;
            at[i] = from.lerp(to, t).addScaled(WhipVec.UP, -sag * 4 * t * (1 - t));
        }
        cord = new HeldCord(at, gap * SLACK / SEGMENTS, STIFFNESS, KEEP);
        // It comes out of the blocks it starts in before it is first seen, and loses the speed that gave it, or it would spring up.
        for (int k = 0; k < LAY; k++) {
            tick(from, to, blocks);
            for (int i = 0; i <= SEGMENTS; i++) cord.set(i, cord.points[i]);
        }
    }

    /** Whether an end is now so far off that the thread has to start anew. */
    public boolean lost(WhipVec from, WhipVec to) {
        return from.distanceTo(cord.points[0]) > JUMP || to.distanceTo(cord.points[SEGMENTS]) > JUMP;
    }

    public void tick(WhipVec from, WhipVec to, HeldCord.Blocks blocks) {
        WhipVec[] pins = new WhipVec[SEGMENTS + 1];
        pins[0] = from;
        pins[SEGMENTS] = to;
        cord.span(from.distanceTo(to), SLACK);
        cord.tick(pins, 1, blocks);
    }
}
