package com.arsthaumaturgia.summon.stag;

import java.util.Random;

/**
 * How the Stag moves, worked out from where it really goes. A hoof that is down stays on its spot in the world while the
 * body passes over it, so nothing slides at any speed. Walk, trot and rotary gallop follow measured gaits of deer and
 * other hoofed animals.
 *
 * <p>Knows nothing of the game, so the same code can be run and measured outside it. Lengths are in pixels with y up and
 * the head at -z, angles in radians. A positive turn about x lifts the nose or swings a leg forward.
 */
public final class StagMotion {
    public static final String[] BONES = {"mid", "front", "rear", "tail", "neck", "neck2", "head", "ear0", "ear1", "antler0", "antler1", "node",
            "arm0", "shin0", "hoof0", "arm1", "shin1", "hoof1", "thigh0", "gaskin0", "hock0", "foot0", "thigh1", "gaskin1", "hock1", "foot1"};
    static final int MID = 0, FRONT = 1, REAR = 2, TAIL = 3, NECK = 4, NECK2 = 5, HEAD = 6, EAR = 7, ANTLER = 9, NODE = 11, ARM = 12, THIGH = 18;
    public static final int LIFE_RISE = 30;
    public static final int LIFE_FALL = 20;

    /** Withers to ground of the legs alone, in blocks. Sets the size part of every stride. */
    private static final double LEG = 2.1;
    private static final double GRAVITY = 9.81;
    private static final int STEPS = 8;
    private static final double TELEPORT = 160;
    private static final double STEP_TICKS = 6;

    // Legs in the order left fore, right fore, left hind, right hind. +x is the right side of the animal seen from its back.
    private static final double[][] HOOF = {{-7.2, 6, -10.5}, {7.2, 6, -10.5}, {-7.2, 6, 19}, {7.2, 6, 19}};
    private static final double[][] HIP = {{-6.2, 36, -10}, {6.2, 36, -10}, {-6, 37, 18}, {6, 37, 18}};
    /** When in the stride each hoof comes down: a walk in four beats, a trot in diagonal pairs, a gallop in a circle. */
    private static final double[] WALK = {0.32, 0.82, 0, 0.5};
    private static final double[] TROT = {0.5, 1, 0, 0.5};
    /** Deer hang longest at full stretch, after the hind legs push off, and only about half as long with the legs gathered. */
    private static final double[] GALLOP = {0.70, 0.545, 0, 0.09};
    private static final double[] MOST = {29, 29, 36, 36};

    private static final class Leg {
        boolean down = true;
        /** Runs on the clock and not on the way covered: a step on the spot. */
        boolean timed;
        double phase, lifted, u;
        /** How long a step on the clock takes. */
        double ticks = STEP_TICKS;
        /** Spot in the world while down. */
        double wx, wz;
        /** Where the swing began, seen from the body. */
        double ax, az, ay;
        double roll, height, pitch, x, z;
        final double[] kx = new double[STEPS + 1], ky = new double[STEPS + 1], kz = new double[STEPS + 1], kp = new double[STEPS + 1];
    }

    private final Leg[] legs = {new Leg(), new Leg(), new Leg(), new Leg()};
    private boolean placed;
    private double x, y, z, yaw;
    private int airTicks;
    /** From the leap until the landing. */
    private boolean aloft;

    // Everything below is kept as it was and as it is, for the frames between two ticks.
    private double stride0, stride1, speed0, speed1, moving0, moving1, gallop0, gallop1, air0, air1, climb0, climb1, dip0, dip1, dipSpeed;
    private double lean0, lean1, age0, age1, life0 = 1, life1 = 1, fall0, fall1;
    private double dirX, dirZ = -1;
    private final Random random = new Random(7);
    private double earAt = 40, tailAt = 60;
    private int earSide;

    /** Turns and shifts per bone: rx, ry, rz, dx, dy, dz. */
    public final double[][] pose = new double[BONES.length][6];
    /** How far each hoof was from the spot it should be on, in the last pose. */
    public final double[] miss = new double[4];

    public double speed() {
        return speed1;
    }

    /** Whether a hoof stands on the ground: left fore, right fore, left hind, right hind. */
    public boolean down(int leg) {
        return legs[leg].down;
    }

    /** 0 while it stands, 1 once it walks. */
    public double moving() {
        return moving1;
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static double smooth(double v, double lo, double hi) {
        double t = clamp((v - lo) / (hi - lo), 0, 1);
        return t * t * (3 - 2 * t);
    }

    private static double mix(double a, double b, double t) {
        return a + (b - a) * t;
    }

    private static double wrap(double turns) {
        return turns - Math.floor(turns);
    }

    private static double degrees(double d) {
        return ((d + 180) % 360 + 360) % 360 - 180;
    }

    private static double wave(double phase) {
        return Math.cos(phase * 2 * Math.PI);
    }

    /** Stride length in pixels. Animals of every size keep 2.4 leg lengths times the Froude number to the power 0.34. */
    static double strideLength(double speed) {
        return 16 * LEG * 2.4 * Math.pow(Math.max(speed * speed, 0.35) / (GRAVITY * LEG), 0.34);
    }

    private static double trotting(double speed) {
        return smooth(speed, 2.6, 4);
    }

    /** Share of the stride a hoof stays down. */
    private static double duty(int leg, double speed, double gallop) {
        boolean hind = leg > 1;
        double ground = mix(mix(0.66, 0.58, smooth(speed, 0.5, 2.6)), 0.38, trotting(speed));
        double d = mix(ground, hind ? 0.27 : 0.25, gallop);
        return Math.min(d, MOST[leg] / strideLength(speed));
    }

    private static double touch(int leg, double speed, double gallop) {
        return mix(mix(WALK[leg], TROT[leg], trotting(speed)), GALLOP[leg], gallop);
    }

    // --- one tick ---

    /**
     * @param yaw  the way the body faces, in the game's degrees
     * @param rise 0 when it was just called up to 1 when it stands
     * @param fall 0 alive up to 1 when it is gone
     */
    public void tick(double nx, double ny, double nz, double nyaw, boolean ground, double rise, double fall) {
        double mx = (nx - x) * 16, mz = (nz - z) * 16, far = Math.hypot(mx, mz);
        if (!placed || far > TELEPORT || Math.abs(ny - y) > 10) {
            placed = true;
            x = nx;
            y = ny;
            z = nz;
            yaw = nyaw;
            mx = mz = far = 0;
            for (int i = 0; i < 4; i++) {
                Leg leg = legs[i];
                leg.down = true;
                leg.roll = leg.height = 0;
                plant(leg, HOOF[i][0], HOOF[i][2], x, z, yaw);
            }
        }
        double up = ny - y, turn = degrees(nyaw - yaw);
        stride0 = stride1;
        speed0 = speed1;
        moving0 = moving1;
        gallop0 = gallop1;
        air0 = air1;
        climb0 = climb1;
        dip0 = dip1;
        lean0 = lean1;
        age0 = age1;
        life0 = life1;
        fall0 = fall1;
        age1++;
        life1 = rise;
        fall1 = fall;

        double now = far / 16 * 20;
        speed1 = mix(speed1, now, now > speed1 ? 0.5 : 0.35);
        if (speed1 < 0.02) speed1 = 0;
        boolean moves = far > 0.35 && fall <= 0;
        moving1 += clamp((moves ? 1 : 0) - moving1, -0.2, 0.34);
        gallop1 += clamp((speed1 > (gallop1 > 0.5 ? 6.4 : 7.6) ? 1 : 0) - gallop1, -0.12, 0.2);
        lean1 = mix(lean1, clamp(Math.toRadians(turn) * speed1 * 0.12, -0.2, 0.2), 0.3);

        airTicks = ground ? 0 : airTicks + 1;
        boolean flies = airTicks > 2 || !ground && (aloft || up > 0.25);
        boolean flew = air1 > 0;
        if (flies) {
            aloft = true;
            air1 = Math.min(1, air1 + 0.34);
            climb1 = mix(climb1, up, flew ? 0.5 : 1);
        } else if (flew) {
            if (aloft) land();
            aloft = false;
            air1 = Math.max(0, air1 - 0.34);
        }
        // The body gives when it lands and comes back up.
        dipSpeed += -dip1 * 0.28 - dipSpeed * 0.55;
        dip1 += dipSpeed;

        double nowX = 0, nowZ = 0;
        if (moves) {
            double[] local = local(mx, mz, nyaw);
            nowX = local[0] / far;
            nowZ = local[1] / far;
            double keep = moving0 > 0.3 ? 0.6 : 0;
            dirX = dirX * keep + nowX * (1 - keep);
            dirZ = dirZ * keep + nowZ * (1 - keep);
            double n = Math.hypot(dirX, dirZ);
            if (n < 0.05) {
                dirX = nowX;
                dirZ = nowZ;
            } else {
                dirX /= n;
                dirZ /= n;
            }
        }
        if (stride1 > 1000) {
            stride1 -= 1000;
            stride0 -= 1000;
        }
        double step = moves ? far / strideLength(speed1) / STEPS : 0;
        if (moves && moving0 <= 0 && !flies) begin();
        keep(0, x, z, yaw);
        for (int k = 1; k <= STEPS; k++) {
            double f = (double) k / STEPS, bx = x + mx / 16 * f, bz = z + mz / 16 * f, by = yaw + turn * f;
            stride1 += step;
            for (int i = 0; i < 4; i++) {
                if (flies) fly(i, bx, bz, by);
                else if (moves) go(i, step, bx, bz, by);
                else rest(i, bx, bz, by);
            }
            keep(k, bx, bz, by);
        }
        x = nx;
        y = ny;
        z = nz;
        yaw = degrees(nyaw);
        flick();
    }

    /** From standing: the stride starts with a hind hoof about to leave the ground. */
    private void begin() {
        stride1 = stride0 = duty(2, 1, 0);
        for (int i = 0; i < 4; i++) if (legs[i].down) legs[i].phase = wrap(stride1 - touch(i, speed1, gallop1));
    }

    /** One fore hoof takes the landing as the body comes down, then the other, and the hind ones follow. */
    private void land() {
        if (climb1 < 0) dipSpeed = Math.max(-3.2, climb1 * 3.4);
        climb1 = 0;
        boolean timed = moving1 <= 0;
        stride1 = stride0 = wrap(touch(1, speed1, gallop1) - 0.04);
        for (int i = 0; i < 4; i++) {
            Leg leg = legs[i];
            if (leg.down) continue;
            leg.phase = wrap(stride1 - touch(i, speed1, gallop1));
            // A hoof that should carry already comes straight down.
            if (leg.phase < duty(i, speed1, gallop1) * 0.7) leg.phase = i > 1 ? 0.92 : 0.96;
            restart(leg, timed);
            leg.lifted = leg.phase;
            leg.ticks = i > 1 ? 3 : 1.5;
        }
    }

    private static void restart(Leg leg, boolean timed) {
        leg.ax = leg.x;
        leg.az = leg.z;
        leg.ay = leg.height;
        leg.u = 0;
        leg.ticks = STEP_TICKS;
        leg.timed = timed;
    }

    private void lift(Leg leg, boolean timed) {
        leg.down = false;
        restart(leg, timed);
        leg.lifted = Math.min(leg.phase, 0.9);
    }

    /** One small part of a step while it travels. */
    private void go(int i, double step, double bx, double bz, double by) {
        Leg leg = legs[i];
        double duty = duty(i, speed1, gallop1), half = duty * strideLength(speed1) / 2;
        if (leg.down) {
            leg.phase += step;
            seen(leg, bx, bz, by);
            double dx = leg.x - HOOF[i][0], dz = leg.z - HOOF[i][2], behind = -(dx * dirX + dz * dirZ);
            leg.roll = Math.max(leg.roll * 0.9, 0.62 * smooth(behind, half * 0.35, half * 1.1) * clamp(-dirZ, 0, 1));
            leg.height *= 0.5;
            boolean stretched = Math.hypot(dx, dz) > MOST[i] * 0.62;
            if (leg.phase >= duty && leg.phase < 0.8 || stretched) {
                if (leg.phase > 0.6) leg.phase = 0.6;
                lift(leg, false);
            } else {
                if (leg.phase >= 1) leg.phase -= 1;
                leg.pitch = -leg.roll;
                return;
            }
        }
        if (leg.timed) {
            restart(leg, false);
            leg.phase = wrap(stride1 - touch(i, speed1, gallop1));
            leg.lifted = Math.min(leg.phase, 0.9);
        }
        // A leg changes its place in the pattern only while it is in the air.
        double wanted = wrap(stride1 - touch(i, speed1, gallop1) - leg.phase + 0.5) - 0.5;
        leg.phase += step + clamp(wanted, -0.45 * step, 0.8 * step);
        // Hind feet pass on the outside of the fore feet, as in any hoofed animal that oversteps.
        boolean hind = i > 1;
        // After a leap a hoof can come down in the middle of its turn on the ground. It then stands where it would be by now.
        double late = leg.ticks < STEP_TICKS ? wrap(stride1 - touch(i, speed1, gallop1)) : 0;
        if (late >= duty) late = 0;
        double ahead = half - late * strideLength(speed1);
        double tx = HOOF[i][0] * (hind ? 1.24 : mix(0.88, 0.78, gallop1)) + dirX * ahead, tz = HOOF[i][2] + (hind ? 1.5 : -1.5) + dirZ * ahead;
        if (leg.phase >= 1) {
            leg.phase += late - 1;
            leg.down = true;
            leg.roll = 0;
            leg.pitch = 0;
            leg.height = 0;
            plant(leg, tx, tz, bx, bz, by);
            seen(leg, bx, bz, by);
            return;
        }
        double u = clamp((leg.phase - leg.lifted) / (1 - leg.lifted), 0, 1);
        // The hoof still trails as it leaves and already swings back as it lands, as a real leg does.
        double way = strideLength(speed1) * (1 - leg.lifted) * 0.5, u2 = u * u, u3 = u2 * u;
        double a = 2 * u3 - 3 * u2 + 1, b = 1 - a, slope = (u3 - 2 * u2 + u) + (u3 - u2);
        leg.x = leg.ax * a + tx * b - dirX * way * slope;
        leg.z = leg.az * a + tz * b - dirZ * way * slope;
        leg.x += (HOOF[i][0] > 0 ? 1 : -1) * (hind ? 2 : -2) * Math.sin(Math.PI * u);
        double trot = trotting(speed1), high = mix(mix(4.5, hind ? 7 : 9, trot), hind ? 11 : 15, gallop1), fold = mix(mix(0.5, 0.9, trot), hind ? 1.0 : 1.35, gallop1);
        swing(leg, u, high, fold);
    }

    private static void swing(Leg leg, double u, double high, double fold) {
        double left = (1 - u) * (1 - u);
        leg.height = leg.ay * left * (1 + 2 * u) + high * Math.pow(Math.sin(Math.PI * Math.pow(u, 0.85)), 1.4);
        leg.pitch = -leg.roll * left - fold * Math.pow(Math.sin(Math.PI * Math.pow(u, 0.7)), 1.2) + 0.12 * smooth(u, 0.6, 0.9) * (1 - smooth(u, 0.9, 1));
    }

    /** Standing. A hoof left out of place is set right, never two on the same side at once. */
    private void rest(int i, double bx, double bz, double by) {
        Leg leg = legs[i];
        if (leg.down) {
            seen(leg, bx, bz, by);
            leg.roll *= 0.8;
            leg.height *= 0.5;
            leg.pitch = -leg.roll;
            double off = Math.hypot(leg.x - HOOF[i][0], leg.z - HOOF[i][2]);
            if (off < 2.5) return;
            boolean free = true;
            for (int o = 0; o < 4; o++) if (o != i && o != 3 - i && !legs[o].down) free = false;
            if (!free) return;
            lift(leg, true);
        } else if (!leg.timed) {
            restart(leg, true);
        }
        leg.u += 1.0 / STEPS / leg.ticks;
        double s = smooth(leg.u, 0, 1);
        leg.x = mix(leg.ax, HOOF[i][0], s);
        leg.z = mix(leg.az, HOOF[i][2], s);
        swing(leg, Math.min(leg.u, 1), leg.ticks < STEP_TICKS ? 0 : 3.5, leg.ticks < STEP_TICKS ? 0 : 0.35);
        if (leg.u < 1) return;
        leg.down = true;
        leg.roll = leg.height = leg.pitch = 0;
        plant(leg, HOOF[i][0], HOOF[i][2], bx, bz, by);
    }

    /** In the air: the hind legs push off and trail, all four fold at the top, the fore legs reach for the ground. */
    private void fly(int i, double bx, double bz, double by) {
        Leg leg = legs[i];
        if (leg.down) {
            lift(leg, false);
            leg.phase = 0.5;
        }
        double c = clamp(climb1 / 0.55, -1, 1), rising = Math.max(c, 0), falling = Math.max(-c, 0), other = i % 2 == 0 ? 0 : 1;
        double tx = HOOF[i][0] * (i > 1 ? 1.24 : 0.84), tz, th, tp;
        if (i < 2) {
            // The faster it comes down ahead, the further and straighter they reach.
            tz = HOOF[i][2] + (-5 - other * 3) * (1 - falling) - (11 + 12 * clamp(speed1 / 8, 0, 1) - other * 5) * falling;
            th = (16 - other * 1.5) * (1 - falling);
            tp = -1.5 * (1 - falling) - 0.1 * falling;
        } else {
            tz = HOOF[i][2] + (15 - other * 3) * rising * rising - (7 - other * 4) * falling;
            th = 4 * rising + 13 * (1 - rising) * (1 - falling) + 7 * falling;
            tp = -1.1 * rising - 0.9 * (1 - rising) * (1 - falling) - 0.3 * falling;
        }
        double ease = (i > 1 && rising > 0.5 ? 0.45 : 0.32) / STEPS * 1.4;
        leg.x += (tx - leg.x) * ease;
        leg.z += (tz - leg.z) * ease;
        leg.height += (th - leg.height) * ease;
        leg.pitch += (tp - leg.pitch) * ease;
        leg.roll = 0;
    }

    private void keep(int k, double bx, double bz, double by) {
        double[] out = new double[2];
        for (Leg leg : legs) {
            // Rolling over the toe carries the joint above it forward and up.
            double ry = 0, rz = 0;
            if (leg.roll > 0) {
                double left = leg.down ? 1 : Math.pow(1 - clamp(leg.timed ? leg.u : (leg.phase - leg.lifted) / (1 - leg.lifted), 0, 1), 2);
                double s = Math.sin(leg.roll), c = Math.cos(leg.roll);
                ry = (6 * c + 4.5 * s - 6) * left;
                rz = (-6 * s + 4.5 * c - 4.5) * left;
            }
            world(leg.x, leg.z + rz, bx, bz, by, out);
            leg.kx[k] = out[0];
            leg.kz[k] = out[1];
            leg.ky[k] = leg.height + ry;
            leg.kp[k] = leg.pitch;
        }
    }

    private void flick() {
        if (--earAt < -8) {
            earAt = 30 + random.nextInt(90);
            earSide = random.nextInt(3);
        }
        if (--tailAt < -16) tailAt = 50 + random.nextInt(120);
    }

    // --- between the body and the world ---

    private static double[] local(double dx, double dz, double yaw) {
        double c = -Math.cos(Math.toRadians(yaw)), s = Math.sin(Math.toRadians(yaw));
        return new double[] {c * dx - s * dz, s * dx + c * dz};
    }

    private static void world(double lx, double lz, double bx, double bz, double yaw, double[] out) {
        double c = -Math.cos(Math.toRadians(yaw)), s = Math.sin(Math.toRadians(yaw));
        out[0] = bx + (c * lx + s * lz) / 16;
        out[1] = bz + (-s * lx + c * lz) / 16;
    }

    private static void plant(Leg leg, double lx, double lz, double bx, double bz, double yaw) {
        double[] out = new double[2];
        world(lx, lz, bx, bz, yaw, out);
        leg.wx = out[0];
        leg.wz = out[1];
        leg.x = lx;
        leg.z = lz;
    }

    private static void seen(Leg leg, double bx, double bz, double yaw) {
        double[] l = local((leg.wx - bx) * 16, (leg.wz - bz) * 16, yaw);
        leg.x = l[0];
        leg.z = l[1];
    }

    // --- one frame ---

    private double[] at(int bone) {
        return pose[bone];
    }

    /**
     * Fills {@link #pose} for a moment between the last two ticks.
     *
     * @param bx where the body is drawn, with bz and yaw
     * @param lookYaw head against body in degrees, right positive
     * @param lookPitch degrees, down positive
     * @param clear 1 for the rider's own eyes: the head goes down out of the view
     */
    public void frame(float part, double bx, double bz, double byaw, double lookYaw, double lookPitch, double clear) {
        for (double[] b : pose) java.util.Arrays.fill(b, 0);
        double p = mix(stride0, stride1, part), v = mix(speed0, speed1, part), mv = mix(moving0, moving1, part) * smooth(v, 0, 1.2), g = mix(gallop0, gallop1, part) * mv;
        double air = mix(air0, air1, part), climb = mix(climb0, climb1, part), dip = mix(dip0, dip1, part), lean = mix(lean0, lean1, part), age = mix(age0, age1, part);
        double calm = (1 - mv) * (1 - air), t = trotting(v) * mv * (1 - g), w = (mv - t - g);
        double land = 1 - air;
        w = Math.max(w, 0) * land;
        t *= land;
        g *= land;

        double breath = Math.sin(age * 2 * Math.PI / 60);
        // Height, pitch and roll of the trunk.
        double high = -0.5 * w - 1.2 * t - 3.1 * g + dip + calm * 0.25 * breath;
        high += w * 0.5 * wave(2 * (p - 0.1)) - t * 1.7 * wave(2 * (p - 0.17)) + g * (1.5 * wave(2 * (p - 0.43)) + 1.1 * wave(p - 0.43));
        double pitch = w * 0.012 * wave(2 * (p - 0.35)) + g * 0.095 * wave(p - 0.17) + air * clamp(Math.atan2(climb, Math.max(v / 20, 0.3)) * 0.55, -0.3, 0.42) + dip * 0.012;
        double roll = w * 0.022 * Math.sin((p - 0.05) * 2 * Math.PI) - lean;
        double flex = g * 0.14 * wave(p - 0.93) + air * 0.14 * clamp(-climb * 1.2, -0.8, 0.6) + calm * 0.004 * breath;

        // Called: up on the hind legs first, the way deer get up. Dying: the knees give and it sinks onto its chest.
        double life = mix(life0, life1, part), fall = mix(fall0, fall1, part);
        double back = 1 - smooth(life, 0.05, 0.6), fore = 1 - smooth(life, 0.4, 0.92), sink = smooth(fall, 0.05, 0.75);
        double down = Math.max((back + fore) / 2, 0) * 18 + sink * 18;
        high -= down;
        pitch += (back - fore) * 0.3 - 0.16 * Math.sin(Math.PI * clamp(fall * 1.4, 0, 1));
        roll += 0.2 * smooth(fall, 0.4, 1);

        double[] mid = at(MID), front = at(FRONT), rear = at(REAR);
        mid[0] = pitch;
        mid[2] = roll;
        mid[3] = w * 0.5 * Math.sin((p - 0.05) * 2 * Math.PI);
        mid[4] = high;
        front[0] = -flex * 0.55;
        rear[0] = flex;

        // Neck and head. The neck does the work and the head stays level.
        double nod = w * 0.045 * wave(2 * (p - 0.42)) + t * 0.015 * wave(2 * (p - 0.17));
        double carry = -0.09 * w - 0.12 * t - 0.30 * g - 0.1 * air - 0.42 * clear - 0.55 * fore - 0.95 * sink;
        double steady = -(pitch + front[0]);
        double side = clamp(degrees(lookYaw), -70, 70), nose = clamp(lookPitch, -35, 35);
        double turnSide = -Math.toRadians(side) * (1 - sink) - lean * 0.8, turnNose = -Math.toRadians(nose) * 0.6 * (1 - 0.5 * mv) * (1 - sink);
        double[] neck = at(NECK), neck2 = at(NECK2), head = at(HEAD);
        neck[0] = carry * 0.6 + nod + steady * 0.45 + calm * 0.022 * breath + turnNose * 0.2;
        neck[1] = turnSide * 0.3;
        neck2[0] = carry * 0.4 - nod * 0.3 + steady * 0.25 + calm * 0.02 * Math.sin(age * 2 * Math.PI / 60 - 0.6) + turnNose * 0.25;
        neck2[1] = turnSide * 0.3;
        head[0] = 0.07 - carry * 0.75 + 0.16 * g - nod * 0.7 + steady * 0.25 + calm * 0.03 * Math.sin(age * 2 * Math.PI / 60 - 1.4) + turnNose * 0.55 - 0.25 * clear;
        head[1] = turnSide * 0.4 + calm * 0.05 * Math.sin(age * 2 * Math.PI / 97);
        head[2] = -roll * 0.6;

        double ears = 0.5 * g + 0.25 * air + 0.5 * sink;
        for (int s = 0; s < 2; s++) {
            double sign = s == 0 ? -1 : 1, flick = 0;
            double e = -(earAt - part + 1);
            if (e > 0 && e < 8 && earSide != 1 - s) flick = Math.sin(e / 8 * 2 * Math.PI) * (1 - e / 8);
            double[] ear = at(EAR + s);
            // The leaf hangs out sideways and points back when it runs.
            ear[2] = -sign * Math.toRadians(68) + sign * (0.06 * Math.sin(age * 2 * Math.PI / 60 + 2) + 0.5 * flick);
            ear[1] = -sign * ears;
            at(ANTLER + s)[2] = sign * 0.012 * Math.sin(age * 2 * Math.PI / 60 - 1);
        }
        double tl = -(tailAt - part + 1), wag = tl > 0 && tl < 16 ? Math.sin(tl / 16 * 6 * Math.PI) * Math.sin(tl / 16 * Math.PI) : 0;
        double[] tail = at(TAIL);
        tail[0] = -0.14 + calm * 0.06 * Math.sin(age * 2 * Math.PI / 60 + 1) - 0.12 * t - 0.62 * g - 0.7 * air + g * 0.14 * wave(p - 0.2) + t * 0.05 * wave(2 * (p - 0.4)) + 0.5 * back;
        tail[2] = 0.35 * wag + w * 0.07 * Math.sin(p * 2 * Math.PI) - lean * 0.5 + calm * 0.05 * Math.sin(age * 2 * Math.PI / 60);
        double[] node = at(NODE);
        node[1] = age / 60 * Math.PI / 2 * 2;
        node[4] = 1.2 * Math.sin(age * 2 * Math.PI / 60 + 0.5);

        // Legs last, because they join a moving body to hooves that stay put.
        double[][] m = join(null, mid, 0, 37, 4);
        double[][] mf = join(m, front, 0, 38, -3), mr = join(m, rear, 0, 38, 12);
        double kf = part * STEPS;
        int k = (int) Math.min(kf, STEPS - 1);
        kf -= k;
        double spread = Math.max(Math.max(back, fore), sink);
        for (int i = 0; i < 4; i++) {
            Leg leg = legs[i];
            double[] l = local((mix(leg.kx[k], leg.kx[k + 1], kf) - bx) * 16, (mix(leg.kz[k], leg.kz[k + 1], kf) - bz) * 16, byaw);
            double sign = i % 2 == 0 ? -1 : 1;
            double[] to = {l[0] + sign * 5 * spread, 6 + mix(leg.ky[k], leg.ky[k + 1], kf), l[1] + (i > 1 ? -9 : -3) * spread, 0};
            double hoof = mix(leg.kp[k], leg.kp[k + 1], kf) - (i > 1 ? 0 : 1.35) * spread;
            to[1] += (i > 1 ? 0 : 1) * spread;
            if (i > 1) hind(i, back(mr, to), hoof - mid[0] - rear[0]);
            else fore(i, back(mf, to), hoof - mid[0] - front[0]);
        }
    }

    private static double lengthOf(double a, double b) {
        return Math.hypot(a, b);
    }

    /** Angle of a line from straight down, forward positive. */
    private static double angle(double dy, double dz) {
        return Math.atan2(-dz, -dy);
    }

    private static final double A1 = lengthOf(17, 1), A2 = lengthOf(13, 0.5), ALPHA1 = angle(-17, -1), ALPHA2 = angle(-13, 0.5);
    private static final double H1 = lengthOf(14, 3.5), H2 = lengthOf(7, 9.5), H3 = lengthOf(10, 5);
    private static final double ETA1 = angle(-14, -3.5), ETA2 = angle(-7, 9.5), ETA3 = angle(-10, -5);

    private static final double MOST_HIND = reach(0.12, null);

    private double[] open(int i, double[] to, double[] upper) {
        double hx = HIP[i][0], rx = HOOF[i][0] - hx, ry = HOOF[i][1] - HIP[i][1], tx = to[0] - hx, ty = Math.min(to[1] - HIP[i][1], -3), tz = to[2] - HIP[i][2];
        double out = Math.atan2(tx, -ty) - Math.atan2(rx, -ry), c = Math.cos(-out), s = Math.sin(-out);
        upper[2] = out;
        return new double[] {s * tx + c * ty, tz, out};
    }

    private void fore(int i, double[] to, double hoof) {
        double[] arm = at(ARM + i * 3), shin = at(ARM + i * 3 + 1), foot = at(ARM + i * 3 + 2), l = open(i, to, arm);
        // The shoulder blade slides along the ribs with the leg.
        double slide = clamp(l[1] * 0.27, -4.5, 4.5);
        arm[5] = slide;
        arm[4] = -Math.abs(slide) * 0.2;
        double ty = l[0] - arm[4], tz = l[1] - slide, d = lengthOf(ty, tz), most = A1 + A2 - 0.005;
        // At full stretch the shoulder gives a little more.
        double give = clamp((d - most) / d, 0, 2.5 / d);
        arm[4] += ty * give;
        arm[5] += tz * give;
        ty -= ty * give;
        tz -= tz * give;
        d = lengthOf(ty, tz);
        double r = clamp(d, 5, most);
        miss[i] = Math.abs(d - r);
        double a = Math.acos(clamp((r * r + A1 * A1 - A2 * A2) / (2 * r * A1), -1, 1)), b = Math.acos(clamp((r * r + A2 * A2 - A1 * A1) / (2 * r * A2), -1, 1)), dir = angle(ty, tz);
        double up = dir + a - ALPHA1, low = dir - b - ALPHA2;
        arm[0] = up;
        shin[0] = low - up;
        foot[0] = hoof - low;
        foot[2] = -l[2] * 0.8;
    }

    private void hind(int i, double[] to, double hoof) {
        int n = THIGH + (i - 2) * 4;
        double[] thigh = at(n), gaskin = at(n + 1), hock = at(n + 2), foot = at(n + 3), l = open(i, to, thigh);
        double d = lengthOf(l[0], l[1]), lo = 0.12, hi = 1.95, give = clamp((d - MOST_HIND) / d, 0, 2.5 / d);
        thigh[4] = l[0] * give;
        thigh[5] = l[1] * give;
        l[0] -= thigh[4];
        l[1] -= thigh[5];
        d = lengthOf(l[0], l[1]);
        // Stifle and hock are tied together in a real hind leg, so both bend by the same share.
        for (int k = 0; k < 14; k++) {
            double share = (lo + hi) / 2;
            if (reach(share, null) > d) lo = share;
            else hi = share;
        }
        double share = (lo + hi) / 2;
        double[] dir = new double[1];
        miss[i] = Math.abs(reach(share, dir) - d);
        double top = angle(l[0], l[1]) - dir[0], stifle = (ETA2 - ETA1) * (share - 1), bend = (ETA3 - ETA2) * (share - 1);
        thigh[0] = top;
        gaskin[0] = stifle;
        hock[0] = bend;
        foot[0] = hoof - top - stifle - bend;
        foot[2] = -l[2] * 0.8;
    }

    /** Hip to fetlock with both joints bent by a share of their bend at rest, thigh turned as at rest. */
    private static double reach(double share, double[] dir) {
        double b = ETA1 + (ETA2 - ETA1) * share, c = b + (ETA3 - ETA2) * share;
        double y = -(H1 * Math.cos(ETA1) + H2 * Math.cos(b) + H3 * Math.cos(c)), z = -(H1 * Math.sin(ETA1) + H2 * Math.sin(b) + H3 * Math.sin(c));
        if (dir != null) dir[0] = angle(y, z);
        return lengthOf(y, z);
    }

    // --- small matrices: three rows of turn and shift ---

    private static double[][] join(double[][] parent, double[] b, double px, double py, double pz) {
        double cx = Math.cos(b[0]), sx = Math.sin(b[0]), cy = Math.cos(b[1]), sy = Math.sin(b[1]), cz = Math.cos(b[2]), sz = Math.sin(b[2]);
        double[][] r = {{cz * cy, cz * sy * sx - sz * cx, cz * sy * cx + sz * sx, 0}, {sz * cy, sz * sy * sx + cz * cx, sz * sy * cx - cz * sx, 0}, {-sy, cy * sx, cy * cx, 0}};
        double[] pivot = {px, py, pz};
        for (int i = 0; i < 3; i++) r[i][3] = pivot[i] + b[3 + i] - r[i][0] * px - r[i][1] * py - r[i][2] * pz;
        if (parent == null) return r;
        double[][] out = new double[3][4];
        for (int i = 0; i < 3; i++) for (int j = 0; j < 4; j++) {
            out[i][j] = parent[i][0] * r[0][j] + parent[i][1] * r[1][j] + parent[i][2] * r[2][j] + (j == 3 ? parent[i][3] : 0);
        }
        return out;
    }

    private static double[] back(double[][] m, double[] p) {
        double x = p[0] - m[0][3], y = p[1] - m[1][3], z = p[2] - m[2][3];
        return new double[] {m[0][0] * x + m[1][0] * y + m[2][0] * z, m[0][1] * x + m[1][1] * y + m[2][1] * z, m[0][2] * x + m[1][2] * y + m[2][2] * z};
    }

    /** Where a spot of the middle of the trunk went in the last frame, in pixels: the rider's seat. */
    public double[] seat(double px, double py, double pz) {
        double[][] m = join(null, pose[MID], 0, 37, 4);
        double[] out = new double[3];
        for (int i = 0; i < 3; i++) out[i] = m[i][0] * px + m[i][1] * py + m[i][2] * pz + m[i][3];
        return out;
    }
}
