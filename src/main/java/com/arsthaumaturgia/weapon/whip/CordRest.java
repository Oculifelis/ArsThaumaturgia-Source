package com.arsthaumaturgia.weapon.whip;

import com.fundamentum.whip.WhipVec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;

/** How a drawn cord with some thickness lies on blocks, and the light it is seen in. */
public final class CordRest {
    /** Half the thickness of a link and of the end piece's body, and how far that piece reaches past the cord. */
    public static final double LINK = 1.5 / 16, TIP = 3 / 16.0, TIP_REACH = 12 / 16.0;
    private static final int PUSHES = 6, TURNS = 3;
    /** A push that clears every block at once may be this many times longer than one that does not. */
    private static final double CORNER = 3;
    /** How far a point is moved at most. One that is deeper in is left where it is. */
    private static final double MOST = 1.5;
    /** The most a link is moved off an edge it cuts through. */
    private static final double EDGE = 0.25;

    private CordRest() {}

    /** Some points along a cord, evenly spread. What it starts short of {@code root} fades out along it. */
    public static WhipVec[] along(WhipVec[] cord, int points, WhipVec root) {
        WhipVec gap = root.sub(cord[0]);
        WhipVec[] p = new WhipVec[points];
        for (int i = 0; i < points; i++) {
            double t = i / (double) (points - 1), at = t * (cord.length - 1);
            int k = Math.min((int) at, cord.length - 2);
            p[i] = cord[k].lerp(cord[k + 1], at - k).addScaled(gap, (1 - t) * (1 - t));
        }
        return p;
    }

    /** Lifts a cord until its links and its end piece lie on the blocks. The two points at the hand stay. */
    public static void lift(WhipVec[] p, WhipVec eye, HeldCord.Blocks blocks) {
        for (int i = 2; i < p.length; i++) p[i] = clear(p[i].add(eye), i == p.length - 1 ? TIP : LINK, blocks);
        // A link with both its ends in the open can still cut through an edge.
        for (int i = 2; i < p.length - 1; i++) {
            WhipVec middle = p[i].lerp(p[i + 1], 0.5), out = clear(middle, LINK, blocks).sub(middle);
            if (out.length() > EDGE) continue;
            p[i] = p[i].add(out);
            p[i + 1] = p[i + 1].add(out);
        }
        for (int i = 2; i < p.length; i++) p[i] = p[i].sub(eye);
    }

    /**
     * Turns the end piece until its far end is out of the blocks too.
     *
     * @param at    where the cord ends
     * @param along the piece's unit direction
     * @param side  a unit vector square to it, for a piece that stands straight on the block
     */
    public static WhipVec tip(WhipVec at, WhipVec along, WhipVec side, double reach, HeldCord.Blocks blocks) {
        for (int turn = 0; turn < TURNS; turn++) {
            WhipVec end = at.addScaled(along, reach), out = clear(end, TIP, blocks).sub(end);
            double far = out.length();
            if (far < 1.0E-6) break;
            WhipVec normal = out.scale(1 / far);
            double rise = Math.min(1, along.dot(normal) + far / reach);
            WhipVec flat = along.addScaled(normal, -along.dot(normal)).normalize(side.addScaled(normal, -side.dot(normal)).normalize(side));
            along = flat.scale(Math.sqrt(1 - rise * rise)).addScaled(normal, rise);
        }
        return along;
    }

    /** Whether something this thick would touch a block here. */
    public static boolean touches(WhipVec at, double radius, HeldCord.Blocks blocks) {
        return HeldCord.around(at, radius, blocks) != null;
    }

    /** Whether any part of a cord would touch a block. */
    public static boolean lies(WhipVec[] p, HeldCord.Blocks blocks) {
        for (int i = 2; i < p.length; i++) if (touches(p[i], i == p.length - 1 ? TIP : LINK, blocks)) return true;
        return false;
    }

    /** The nearest place where something this thick is out of the blocks. */
    private static WhipVec clear(WhipVec from, double radius, HeldCord.Blocks blocks) {
        WhipVec p = from;
        for (int push = 0; push < PUSHES; push++) {
            double[] box = HeldCord.around(p, radius, blocks);
            if (box == null) return p.distanceTo(from) > MOST ? from : p;
            WhipVec out = HeldCord.nearest(p, box, radius, 1, radius, blocks), part = HeldCord.nearest(p, box, radius, 1, 0, blocks);
            // In a corner no one short push is enough, so this one only has to end outside the blocks.
            if (out == null || part != null && part.length() * CORNER < out.length()) out = part;
            p = p.add(out != null ? out : new WhipVec(0, box[4] + radius - p.y(), 0));
        }
        return from;
    }

    /** The light at a place, packed for drawing. A place inside a solid block has the light of its brightest side. */
    public static int light(BlockAndTintGetter level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.emissiveRendering(level, pos)) return 15 << 20 | 15 << 4;
        int sky = level.getBrightness(LightLayer.SKY, pos), block = level.getBrightness(LightLayer.BLOCK, pos);
        if (state.getLightBlock(level, pos) >= 15) {
            for (Direction way : Direction.values()) {
                BlockPos beside = pos.relative(way);
                sky = Math.max(sky, level.getBrightness(LightLayer.SKY, beside));
                block = Math.max(block, level.getBrightness(LightLayer.BLOCK, beside));
            }
        }
        return sky << 20 | Math.max(block, state.getLightEmission(level, pos)) << 4;
    }
}
