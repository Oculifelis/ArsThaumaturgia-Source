package com.arsthaumaturgia.summon.moth;

import com.arsthaumaturgia.piece.PieceData;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** How a ridden Page Moth moves. Every number comes from the server config, which clients are sent when they join. */
public final class PageMothFlight {
    private PageMothFlight() {}

    /** Speeds are in blocks a tick. */
    public record Tuning(double speed, double acceleration, double climb, double minimum, double ground, double glide, double sink,
                         int beatTicks, double beatLift) {
        public static Tuning config() {
            return new Tuning(perTick("speed"), PieceData.number("moth.acceleration"), perTick("climb_speed"), perTick("minimum_speed"),
                    perTick("ground_speed"), perTick("glide_speed"), perTick("sink_speed"),
                    PieceData.whole("moth.beat_ticks"), perTick("beat_lift"));
        }

        private static double perTick(String key) {
            return PieceData.number("moth." + key) / 20;
        }
    }

    /** What the rider is doing. {@code forward} and {@code left} run from -1 to 1, as the movement keys give them. */
    public record Steering(float yaw, float pitch, float forward, float left, boolean up) {}

    /** The motion for the next tick. */
    public static Vec3 next(Vec3 motion, Steering steer, boolean powered, boolean grounded, int age, Tuning tuning) {
        Vec3 ahead = Vec3.directionFromRotation(0, steer.yaw());
        Vec3 side = Vec3.directionFromRotation(0, steer.yaw() - 90).scale(steer.left());
        Vec3 aim = Vec3.directionFromRotation(steer.pitch(), steer.yaw());
        boolean takesOff = powered && (steer.up() || steer.forward() > 0 && aim.y > 0.25);

        if (grounded && !takesOff) {
            Vec3 walk = motion.lerp(ahead.scale(steer.forward()).add(side).scale(tuning.ground()), 0.5);
            // A small push down keeps it on the ground over steps and slabs.
            return new Vec3(walk.x, -0.08, walk.z);
        }
        if (!powered) {
            Vec3 glide = ahead.scale(Math.max(0, steer.forward()) * tuning.glide());
            return motion.lerp(new Vec3(glide.x, -tuning.sink(), glide.z), tuning.acceleration());
        }

        double pace = steer.forward() * tuning.speed() * (steer.forward() < 0 ? 0.4 : 1);
        if (tuning.minimum() > 0) pace = Math.max(pace, tuning.minimum());
        // Going backwards stays level, or looking down would lift it.
        Vec3 want = (pace > 0 ? aim : ahead).scale(pace).add(side.scale(tuning.speed() * 0.5));
        double rise = Math.min(want.y + (steer.up() ? tuning.climb() : 0), tuning.climb());
        if (tuning.beatTicks() > 0) rise += tuning.beatLift() * Mth.sin(Mth.TWO_PI * (age % tuning.beatTicks()) / tuning.beatTicks());
        return motion.lerp(new Vec3(want.x, rise, want.z), tuning.acceleration());
    }
}
