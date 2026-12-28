package com.arsthaumaturgia.boss.serpent;

import com.arsthaumaturgia.boss.ModelBoss;
import com.arsthaumaturgia.boss.serpent.SerpentFight.Slither;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** One crawl from an old spot to a new one. The server picks it, and both sides lay the same {@link SerpentTrack} from it. */
final class SerpentWay {
    private static final int TRIES = 24;
    /** Half the width of ground the body needs, and how far out from the middle the coil lies. */
    private static final double SIDE = 0.6, RING = 2.6;
    /** No way leads closer past a player than this, and no coil ends closer to one than this. */
    private static final double PAST = 1.8, CLOSEST = 4;

    final Vec3 from, to;
    /** Which way the old coil is turned. */
    final float coil;
    /** Pixels a tick. */
    private final float speed;
    private final int[] ground;
    final SerpentTrack track;
    final int ticks;

    private SerpentWay(Vec3 from, Vec3 to, float coil, float speed, int[] ground, SerpentTrack track) {
        this.from = from;
        this.to = to;
        this.coil = coil;
        this.speed = speed;
        this.ground = ground;
        this.track = track;
        track.ground(ground);
        ticks = track.ticks(speed);
    }

    /** Null when the tag holds none. */
    static @Nullable SerpentWay load(CompoundTag tag) {
        if (!tag.contains("ToX")) return null;
        Vec3 from = new Vec3(tag.getDouble("FromX"), tag.getDouble("FromY"), tag.getDouble("FromZ"));
        Vec3 to = new Vec3(tag.getDouble("ToX"), tag.getDouble("ToY"), tag.getDouble("ToZ"));
        double away = to.distanceTo(from);
        if (!(away > 4 && away < 100)) return null;
        float coil = tag.getFloat("Coil");
        return new SerpentWay(from, to, coil, Math.max(0.5F, tag.getFloat("Speed")), tag.getIntArray("Ground"), new SerpentTrack(coil, ModelBoss.pixels(to.subtract(from))));
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putDouble("FromX", from.x);
        tag.putDouble("FromY", from.y);
        tag.putDouble("FromZ", from.z);
        tag.putDouble("ToX", to.x);
        tag.putDouble("ToY", to.y);
        tag.putDouble("ToZ", to.z);
        tag.putFloat("Coil", coil);
        tag.putFloat("Speed", speed);
        tag.putIntArray("Ground", ground);
        return tag;
    }

    float gone(float tick) {
        return track.gone(tick, speed);
    }

    /** Where the serpent as a whole is, on the ground under the middle of its body. */
    Vec3 middle(float tick) {
        return from.add(ModelBoss.blocks(track.middle(gone(tick))));
    }

    // --- choosing one ---

    /**
     * Looks for a new spot from where the serpent can get at the player, or null when the ground around offers none.
     *
     * @param home  where it first came up
     * @param reach how far it can strike with what it has left
     */
    static @Nullable SerpentWay find(Level level, RandomSource random, Vec3 from, float coil, Vec3 home, Player player, double reach, Slither rules) {
        double wanted = Math.max(CLOSEST + 0.5, Math.min(6, reach * 0.7));
        record Spot(Vec3 at, double worth) {}
        List<Spot> spots = new ArrayList<>();
        for (int i = 0; i < TRIES; i++) {
            double turn = random.nextDouble() * Math.PI * 2, away = Mth.lerp(random.nextDouble(), rules.nearest(), Math.max(rules.nearest(), rules.farthest()));
            double x = Math.floor(from.x + Math.cos(turn) * away) + 0.5, z = Math.floor(from.z + Math.sin(turn) * away) + 0.5;
            if (Mth.square(x - home.x) + Mth.square(z - home.z) > Mth.square(rules.leash())) continue;
            double there = Math.sqrt(Mth.square(x - player.getX()) + Mth.square(z - player.getZ()));
            // Someone out of reach is at least brought closer.
            if (there < CLOSEST || there > reach && there > Math.sqrt(player.distanceToSqr(from)) - 2) continue;
            spots.add(new Spot(new Vec3(x, from.y, z), Math.abs(there - wanted) + random.nextDouble() * 4));
        }
        spots.sort(Comparator.comparingDouble(Spot::worth));
        for (Spot spot : spots) {
            SerpentWay way = lay(level, from, coil, spot.at, player, (float) rules.speed() * 16);
            if (way != null) return way;
        }
        return null;
    }

    private static @Nullable SerpentWay lay(Level level, Vec3 from, float coil, Vec3 column, Player player, float speed) {
        double floor = floor(level, column.x, column.y, column.z, 3);
        if (Double.isNaN(floor)) return null;
        Vec3 to = new Vec3(column.x, floor, column.z);
        // The coil only lies on flat ground, with room for the crystals.
        for (int i = 0; i < 12; i++) {
            double turn = Math.PI * 2 * i / 12;
            for (double out = RING; out > 0; out -= 1.2) {
                // Written so that no floor at all fails too.
                if (!(Math.abs(floor(level, to.x + Math.cos(turn) * out, floor, to.z + Math.sin(turn) * out, 1) - floor) <= 0.01)) return null;
            }
        }
        if (!level.noCollision(new AABB(to.x - RING, to.y + 0.05, to.z - RING, to.x + RING, to.y + 3.5, to.z + RING))) return null;
        SerpentTrack track = new SerpentTrack(coil, ModelBoss.pixels(to.subtract(from)));
        if (!RootSerpent.fits(level, to, track.yaw())) return null;
        Vector3f[] route = track.route();
        int[] ground = new int[route.length];
        double last = from.y;
        for (int i = 0; i < route.length; i++) {
            Vec3 at = from.add(ModelBoss.blocks(route[i]));
            if (Mth.square(at.x - player.getX()) + Mth.square(at.z - player.getZ()) < PAST * PAST) return null;
            double top = Double.NaN;
            for (int side = 0; side < 5; side++) {
                double x = at.x + (side == 1 ? SIDE : side == 2 ? -SIDE : 0), z = at.z + (side == 3 ? SIDE : side == 4 ? -SIDE : 0);
                double here = floor(level, x, last, z, 1);
                if (Double.isNaN(here)) return null;
                top = Double.isNaN(top) ? here : Math.max(top, here);
            }
            if (!level.noCollision(AABB.ofSize(new Vec3(at.x, top + 1.65, at.z), SIDE * 2, 1.2, SIDE * 2))) return null;
            boolean edge = i < 3 && Math.abs(top - from.y) > 0.01 || i > route.length - 4 && Math.abs(top - to.y) > 0.01;
            if (edge) return null;
            ground[i] = (int) Math.round((top - from.y) * 16);
            last = top;
        }
        return new SerpentWay(from, to, coil, speed, ground, track);
    }

    /** How high the firm, dry ground is there, at most that many blocks up or down. Not a number when there is none. */
    private static double floor(Level level, double x, double y, double z, int most) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int block = Mth.floor(y + most - 0.01); block >= Mth.floor(y - most - 0.01); block--) {
            pos.set(Mth.floor(x), block, Mth.floor(z));
            if (!level.isLoaded(pos)) return Double.NaN;
            var state = level.getBlockState(pos);
            if (!state.getFluidState().isEmpty()) return Double.NaN;
            VoxelShape shape = state.getCollisionShape(level, pos);
            if (shape.isEmpty()) continue;
            double top = block + shape.max(Direction.Axis.Y);
            return top > y + most + 0.01 || top < y - most - 0.01 || shape.max(Direction.Axis.X) - shape.min(Direction.Axis.X) < 0.9
                    || shape.max(Direction.Axis.Z) - shape.min(Direction.Axis.Z) < 0.9 ? Double.NaN : top;
        }
        return Double.NaN;
    }
}
