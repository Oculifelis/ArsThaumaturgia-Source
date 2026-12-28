package com.arsthaumaturgia.weapon.flail;

import com.fundamentum.whip.WhipVec;

/**
 * Which way each link of a chain faces. A side vector is carried down from the handle, turned by the smallest turn at
 * every joint, and every second link gets a quarter turn. The world's up is never used, so no link flips as the chain
 * passes overhead.
 */
public final class LinkFrames {
    private LinkFrames() {}

    /**
     * @param joints the chain, handle first
     * @param axis   the unit direction of the handle
     * @param side   a unit vector square to the handle
     * @return one unit side vector for each link, square to that link
     */
    public static WhipVec[] sides(WhipVec[] joints, WhipVec axis, WhipVec side) {
        return sides(joints, axis, side, true);
    }

    /** As {@link #sides(WhipVec[], WhipVec, WhipVec)}. Without {@code crossed} no link gets the quarter turn. */
    public static WhipVec[] sides(WhipVec[] joints, WhipVec axis, WhipVec side, boolean crossed) {
        WhipVec[] out = new WhipVec[joints.length - 1];
        WhipVec along = axis, carried = side;
        for (int i = 0; i < out.length; i++) {
            WhipVec next = joints[i + 1].sub(joints[i]).normalize(along);
            carried = turn(carried, along, next);
            along = next;
            out[i] = !crossed || (i & 1) == 0 ? carried : along.cross(carried);
        }
        return out;
    }

    /** {@code v} turned the way that takes {@code from} to {@code to} by the shortest path, kept square to {@code to}. */
    public static WhipVec turn(WhipVec v, WhipVec from, WhipVec to) {
        double cos = from.dot(to);
        WhipVec turned = v;
        if (cos > -0.9999) {
            WhipVec axis = from.cross(to);
            turned = v.scale(cos).add(axis.cross(v)).add(axis.scale(axis.dot(v) / (1 + cos)));
        }
        return turned.addScaled(to, -turned.dot(to)).normalize(square(to));
    }

    /** Any unit vector square to {@code v}. */
    public static WhipVec square(WhipVec v) {
        return v.cross(Math.abs(v.y()) < 0.9 ? WhipVec.UP : new WhipVec(1, 0, 0)).normalize(new WhipVec(0, 0, 1));
    }
}
