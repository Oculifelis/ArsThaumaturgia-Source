package com.arsthaumaturgia.boss.serpent;

import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Arrays;

import static com.arsthaumaturgia.boss.model.Moves.*;

/**
 * The line the serpent crawls along: once round and off its old coil, over the ground in waves, then round into the new coil and up.
 * Every part of the body passes through the same points as the head did, so nothing slides sideways. Pixels in model space,
 * measured from the old spot.
 */
public final class SerpentTrack {
    /** How far apart the ground is measured along the way. */
    public static final float GROUND_STEP = 8;
    private static final int JOINTS = SerpentPose.HEAD + 1;
    /** The joint of the old coil where the line leaves the way the body lies and just goes on round. */
    private static final int LEAVE = 10;
    private static final float WAVE = 13, HALF_WAVE = 62;
    /** How thick each length is, from its middle to the ground. */
    private static final float[] THICK = {6, 8, 9.5F, 9.8F, 10, 10.2F, 10.4F, 10.6F, 11, 10.5F, 10, 9.7F, 9.5F, 9.3F, 9.2F, 9, 9, 9, 9};
    private static final float[] LENGTH = new float[JOINTS - 1];
    /** Samples of the body per length, and how far apart along it two of them must be before one can lie on the other. */
    private static final int FINE = 3;
    private static final float APART = 70;
    /** How much further than the neck the head and the jaws reach down, and over how much of the way the new coil settles. */
    private static final float HEAD_WIDER = 8, SETTLE = 40, STEEP = .7F;
    /** How high the head is carried on the way, how often the heights are worked out, and over how much of the way they even out. */
    private static final float CARRY = 24, EVERY = 4, EVEN = 20;
    /** Over how much of the way it starts to climb before the first step. */
    private static final float FOOT = 48;
    /** Where along the body the crystals grow. */
    private static final float[] CRYSTALS = {4.3F, 6.3F, 7, 8.6F};

    static {
        for (int i = 0; i < LENGTH.length; i++) LENGTH[i] = SerpentPose.REST[i].distance(SerpentPose.REST[i + 1]);
    }

    private static final float DELAY = 13, RAMP_IN = 14, RAMP_OUT = 18;

    private float[] x = new float[1024], y = new float[1024], z = new float[1024];
    /** Which joint of the new coil comes to lie at a point, or -1 before the new coil. */
    private float[] coil = new float[1024];
    private float[] along;
    private int count;
    private int routeFrom, routeTo;
    private final Vector3f to;
    private final float yaw;
    private float start, end;
    /** See {@link #heights(int)}. */
    private float[][] heights;
    private final Quaternionf[][] roll = new Quaternionf[2][];
    private final Vector3f[][] past = new Vector3f[2][];

    /**
     * @param from which way the old coil is turned, in degrees
     * @param to   the new spot
     */
    public SerpentTrack(float from, Vector3f to) {
        this.to = new Vector3f(to);
        Vector3f leave = new Vector3f(SerpentPose.REST[LEAVE]).rotateY(rad(from));
        float ring = (float) Math.hypot(leave.x, leave.z), at = (float) Math.atan2(leave.z, leave.x);
        Vector3f in = new Vector3f(SerpentPose.REST[1]).sub(SerpentPose.REST[0]);
        // Straight from one ring to the other, touching both.
        float heading = (float) Math.atan2(to.z, to.x), turn = 0, x0 = 0, z0 = 0, x1 = 0, z1 = 0;
        for (int i = 0; i < 12; i++) {
            float out = heading - TAU / 4;
            x0 = ring * cos(out);
            z0 = ring * sin(out);
            turn = (float) Math.atan2(in.z, in.x) - heading;
            Vector3f tail = new Vector3f(SerpentPose.REST[0]).rotateY(turn).add(to);
            x1 = tail.x;
            z1 = tail.z;
            heading = (float) Math.atan2(z1 - z0, x1 - x0);
        }
        yaw = wrap((float) Math.toDegrees(turn));

        coil(from, new Vector3f(), 0, LEAVE, false);
        float round = heading - TAU / 4 - at;
        round -= TAU * (float) Math.floor(round / TAU);
        int steps = (int) Math.ceil(round * ring / 2);
        for (int i = 1; i <= steps; i++) {
            float a = at + round * i / steps;
            add(ring * cos(a), 0, ring * sin(a), -1);
        }
        routeFrom = count - 1;
        float far = (float) Math.hypot(x1 - x0, z1 - z0), dx = (x1 - x0) / far, dz = (z1 - z0) / far;
        int waves = Math.round(far / HALF_WAVE);
        steps = (int) Math.ceil(far / 2);
        for (int i = 1; i < steps; i++) {
            float u = far * i / steps, side = WAVE * ease((u - 16) / 50) * ease((far - u) / 45) * sin(waves * TAU / 2 * u / far);
            // The first wave swings away from the old coil.
            add(x0 + dx * u + dz * side, 0, z0 + dz * u - dx * side, -1);
        }
        routeTo = count;
        coil((float) Math.toDegrees(turn), to, 0, SerpentPose.HEAD, true);
        ground(new int[0]);
    }

    private void add(float px, float py, float pz, float joint) {
        if (count == x.length) {
            x = Arrays.copyOf(x, count * 2);
            y = Arrays.copyOf(y, count * 2);
            z = Arrays.copyOf(z, count * 2);
            coil = Arrays.copyOf(coil, count * 2);
        }
        x[count] = px;
        y[count] = py;
        z[count] = pz;
        coil[count++] = joint;
    }

    /** A soft curve through the joints of a coil. */
    private void coil(float yaw, Vector3f at, int from, int to, boolean fresh) {
        for (int i = from; i < to; i++) {
            for (int k = 0; k < 12; k++) add(curve(i + k / 12F).rotateY(rad(yaw)).add(at), fresh ? i + k / 12F : -1);
        }
        add(curve(to).rotateY(rad(yaw)).add(at), fresh ? to : -1);
    }

    private void add(Vector3f p, float joint) {
        add(p.x, p.y, p.z, joint);
    }

    private static Vector3f curve(float joint) {
        Vector3f[] r = SerpentPose.REST;
        int i = Math.min((int) joint, r.length - 2);
        float t = joint - i, t2 = t * t, t3 = t2 * t;
        Vector3f a = r[i], b = r[i + 1];
        Vector3f da = new Vector3f(b).sub(i > 0 ? r[i - 1] : a).mul(i > 0 ? .5F : 1), db = new Vector3f(i + 2 < r.length ? r[i + 2] : b).sub(a).mul(i + 2 < r.length ? .5F : 1);
        return new Vector3f(a).mul(2 * t3 - 3 * t2 + 1).add(da.mul(t3 - 2 * t2 + t)).add(new Vector3f(b).mul(3 * t2 - 2 * t3)).add(db.mul(t3 - t2));
    }

    /** Where the ground should be measured, from the old coil to the new one. */
    public Vector3f[] route() {
        int n = (int) Math.ceil((flat(routeTo) - flat(routeFrom)) / GROUND_STEP) + 1;
        Vector3f[] out = new Vector3f[n];
        int at = routeFrom;
        float gone = 0;
        for (int i = 0; i < n; i++) {
            for (; at < routeTo && gone < i * GROUND_STEP; at++) gone += (float) Math.hypot(x[at + 1] - x[at], z[at + 1] - z[at]);
            out[i] = new Vector3f(x[at], 0, z[at]);
        }
        return out;
    }

    private float flat(int to) {
        float sum = 0;
        for (int i = 1; i <= to; i++) sum += (float) Math.hypot(x[i] - x[i - 1], z[i] - z[i - 1]);
        return sum;
    }

    /** Lays the line on the ground, given its height at each point of the {@link #route()}. */
    public void ground(int[] steps) {
        heights = null;
        Arrays.fill(roll, null);
        Arrays.fill(past, null);
        float[] smooth = new float[steps.length];
        for (int i = 0; i < smooth.length; i++) {
            float sum = 0;
            // Over a step the body rides on the edge, not through it.
            for (int k = -2; k <= 2; k++) {
                int most = Integer.MIN_VALUE;
                for (int m = -2; m <= 2; m++) most = Math.max(most, steps[Math.max(0, Math.min(steps.length - 1, i + k + m))]);
                sum += most;
            }
            smooth[i] = sum / 5;
        }
        float gone = 0, left = flat(routeFrom);
        along = new float[count];
        for (int i = 0; i < count; i++) {
            if (i > routeFrom && i < routeTo) {
                gone += (float) Math.hypot(x[i] - x[i - 1], z[i] - z[i - 1]);
                float at = gone / GROUND_STEP;
                int k = (int) at;
                y[i] = smooth.length == 0 ? 0 : lerp(smooth[Math.min(k, smooth.length - 1)], smooth[Math.min(k + 1, smooth.length - 1)], at - k);
            } else if (i <= routeFrom) {
                // A step right in front of the old coil already lifts what lies just before it.
                if (i > 0) left -= (float) Math.hypot(x[i] - x[i - 1], z[i] - z[i - 1]);
                y[i] = smooth.length == 0 || left > FOOT ? 0 : smooth[0] * ease(1 - left / FOOT);
            }
            if (i > 0) along[i] = along[i - 1] + (float) Math.sqrt(square(x[i] - x[i - 1]) + square(y[i] - y[i - 1]) + square(z[i] - z[i - 1]));
        }
        end = along[count - 1];
        int at = 0;
        Vector3f p = point(0);
        for (float length : LENGTH) {
            while (at < count - 1 && square(x[at] - p.x) + square(y[at] - p.y) + square(z[at] - p.z) < length * length) at++;
            p.set(x[at], y[at], z[at]);
        }
        start = along[at];
    }

    private static float square(float v) {
        return v * v;
    }

    /** Which way the new coil is turned, in degrees. */
    public float yaw() {
        return yaw;
    }

    /** How the head is turned when it lies on the line at one of the two ends, before it nods or rolls. */
    Matrix3f ahead(Vector3f[] on) {
        Vector3f[] rest = SerpentPose.REST;
        int head = SerpentPose.HEAD;
        return SerpentPose.look(new Vector3f(on[head]).sub(on[head - 2])).mul(SerpentPose.look(new Vector3f(rest[head]).sub(rest[head - 2])).transpose());
    }

    /** Where each length passes on its way between a coil and the line, and its neck last. Settled once for each end as well. */
    Vector3f[] past(boolean arriving, float coil) {
        int end = arriving ? 1 : 0, head = SerpentPose.HEAD;
        if (past[end] == null) {
            Vector3f[] on = body(arriving ? length() : 0, CARRY), out = new Vector3f[head + 1], rest = SerpentPose.REST;
            Vector3f before = new Vector3f(0, 1, 0);
            for (int i = 0; i < head; i++) {
                Vector3f from = new Vector3f(rest[i + 1]).sub(rest[i]).rotateY(rad(coil)).normalize(), to = new Vector3f(on[i + 1]).sub(on[i]).normalize();
                before = out[i] = SerpentPose.between(from, to, before);
            }
            Vector3f from = new Vector3f(rest[head - 2]).sub(rest[head]).rotateY(rad(coil)).normalize(), to = new Vector3f(on[head - 2]).sub(on[head]).normalize();
            out[head] = SerpentPose.between(from, to, new Vector3f(out[head - 3]).negate());
            past[end] = out;
        }
        return past[end];
    }

    /**
     * Which way round the head rolls between its coil and the line. It is settled once for each end, so it cannot change its mind halfway.
     *
     * @param coil how the head is turned at rest there
     * @param neck which way its neck goes from there
     */
    Quaternionf[] roll(boolean arriving, Matrix3f coil, Vector3f neck) {
        int end = arriving ? 1 : 0, head = SerpentPose.HEAD;
        if (roll[end] == null) {
            Vector3f[] on = body(arriving ? length() : 0, CARRY);
            Quaternionf from = new Quaternionf().setFromNormalized(coil), to = new Quaternionf().setFromNormalized(ahead(on));
            Quaternionf over = new Quaternionf().rotationTo(new Vector3f(on[head - 2]).sub(on[head]).normalize(), neck).mul(to);
            if (over.dot(from) < 0) to.mul(-1);
            roll[end] = new Quaternionf[]{from, to};
        }
        return roll[end];
    }

    /** How far the head crawls in all. */
    public float length() {
        return end - start;
    }

    /** How long the crawl takes in ticks, from laying the head down to lying coiled. */
    public int ticks(float speed) {
        return (int) Math.ceil(DELAY + length() / speed + (RAMP_IN + RAMP_OUT) / 2);
    }

    /**
     * How far the head has crawled. It lays its head down first, then speeds up, and slows down as it coils.
     *
     * @param speed in pixels a tick
     */
    public float gone(float tick, float speed) {
        float t = tick - DELAY, fast = ticks(speed) - DELAY - RAMP_IN - RAMP_OUT;
        float top = length() / (Math.max(0, fast) + (RAMP_IN + RAMP_OUT) / 2);
        if (t <= 0) return 0;
        if (t < RAMP_IN) return top * t * t / (2 * RAMP_IN);
        float left = RAMP_IN + Math.max(0, fast) + RAMP_OUT - t;
        if (left <= 0) return length();
        return left < RAMP_OUT ? length() - top * left * left / (2 * RAMP_OUT) : top * (t - RAMP_IN / 2);
    }

    private int index(float s) {
        int i = Arrays.binarySearch(along, s);
        return Math.max(0, Math.min(count - 2, i < 0 ? -i - 2 : i));
    }

    private float share(int i, float s) {
        float step = along[i + 1] - along[i];
        return step < 1e-6F ? 0 : (s - along[i]) / step;
    }

    private Vector3f point(float s) {
        int i = index(s);
        float k = share(i, s);
        return new Vector3f(lerp(x[i], x[i + 1], k), lerp(y[i], y[i + 1], k), lerp(z[i], z[i + 1], k));
    }

    private float joint(float s) {
        int i = index(s);
        if (coil[i] < 0) return share(i, s) > 0 ? coil[i + 1] : -1;
        return lerp(coil[i], coil[i + 1], share(i, s));
    }

    /** Where along the line each joint is once the head has crawled this far. */
    private float[] arcs(float gone, float[] lengths) {
        float[] s = new float[JOINTS];
        s[SerpentPose.HEAD] = start + Math.max(0, Math.min(length(), gone));
        for (int n = SerpentPose.HEAD - 1; n >= 0; n--) {
            Vector3f p = point(s[n + 1]);
            int i = index(s[n + 1]);
            float near = 0, far = 0;
            float last = s[n + 1];
            while (i >= 0) {
                far = (float) Math.sqrt(square(x[i] - p.x) + square(y[i] - p.y) + square(z[i] - p.z));
                if (far >= lengths[n]) break;
                near = far;
                last = along[i--];
            }
            s[n] = i < 0 ? 0 : lerp(last, along[i], (lengths[n] - near) / Math.max(1e-4F, far - near));
        }
        return s;
    }

    /** The point under the middle of the body, on the ground. The middle of the coil at both ends. */
    public Vector3f middle(float gone) {
        float u = Math.max(0, Math.min(1, gone / length()));
        Vector3f p = centre(gone), first = centre(0), last = centre(length()).sub(to);
        p.sub(first.mul(1 - u)).sub(last.mul(u));
        float s = arcs(gone, LENGTH)[8];
        p.y = joint(s) >= 0 ? to.y : point(s).y;
        return p;
    }

    /** How high the ground is under the head. */
    float floor(float gone) {
        float s = start + Math.max(0, Math.min(length(), gone));
        return joint(s) >= 0 ? to.y : point(s).y;
    }

    private Vector3f centre(float gone) {
        Vector3f sum = new Vector3f();
        for (float s : arcs(gone, LENGTH)) sum.add(point(s));
        return sum.div(JOINTS);
    }

    /**
     * All joints of the body.
     *
     * @param lift how high the head is carried over the ground
     */
    Vector3f[] body(float gone, float lift) {
        gone = Math.max(0, Math.min(length(), gone));
        if (heights == null) heights = new float[(int) Math.ceil(length() / EVERY) + 1][];
        float step = length() / (heights.length - 1);
        // Taken over a little of the way, so nothing climbs or drops all at once.
        float[] high = new float[JOINTS];
        float all = 0;
        int first = (int) Math.ceil((gone - EVEN) / step), last = (int) Math.floor((gone + EVEN) / step);
        for (int k = first; k <= last; k++) {
            float w = 1 + cos((k * step - gone) / EVEN * TAU / 2);
            // Mirrored at both ends, so it starts and stops exactly in its coil.
            float[] is = heights(k), edge = k < 0 ? heights(0) : k >= heights.length ? heights(heights.length - 1) : null;
            for (int i = 0; i < JOINTS; i++) high[i] += w * (edge == null ? is[i] : 2 * edge[i] - is[i]);
            all += w;
        }
        for (int i = 0; i < JOINTS; i++) high[i] = high[i] / all + lift * raised(gone) * ease((i - 14.5F) / 3.5F);
        float[] arcs = arcs(gone, flat(high, arcs(gone, LENGTH)));
        arcs = arcs(gone, flat(high, arcs));
        Vector3f[] out = new Vector3f[JOINTS];
        for (int i = 0; i < JOINTS; i++) {
            out[i] = point(arcs[i]);
            out[i].y = high[i];
        }
        return out;
    }

    /** How high each joint lies once the head has crawled so many steps of about {@link #EVERY}, before it is carried any higher. */
    private float[] heights(int step) {
        int k = step < 0 ? -step : step >= heights.length ? 2 * (heights.length - 1) - step : step;
        k = Math.max(0, Math.min(heights.length - 1, k));
        if (heights[k] != null) return heights[k];
        float gone = length() * k / (heights.length - 1);
        float[] arcs = arcs(gone, LENGTH), high = lay(arcs, gone);
        // Where it climbs over itself it needs more of its length for the way up, so what follows is drawn on.
        for (int again = 0; again < 3; again++) {
            arcs = arcs(gone, flat(high, arcs));
            high = lay(arcs, gone);
        }
        for (int i = 0; i < JOINTS; i++) high[i] -= CARRY * raised(gone) * ease((i - 14.5F) / 3.5F);
        return heights[k] = high;
    }

    /** How much of the line each length covers with its ends that high. */
    private float[] flat(float[] high, float[] arcs) {
        float[] flat = new float[LENGTH.length];
        for (int i = 0; i < flat.length; i++) {
            float climb = high[i + 1] - high[i], line = point(arcs[i + 1]).y - point(arcs[i]).y;
            flat[i] = (float) Math.sqrt(Math.max(square(LENGTH[i] * .5F), square(LENGTH[i]) - climb * climb + line * line));
        }
        return flat;
    }

    /** How far the head is still from lying down on its new coil. */
    private float raised(float gone) {
        return 1 - ease((joint(start + gone) - 13) / 5);
    }

    private float[] lay(float[] s, float gone) {
        int n = (JOINTS - 1) * FINE + 1;
        Vector3f[] out = new Vector3f[JOINTS];
        float[] coiled = new float[JOINTS];
        // At rest the coil lies a little into itself, so it settles there over the last of the way.
        float settle = ease((end - s[JOINTS - 1]) / SETTLE);
        for (int i = 0; i < JOINTS; i++) {
            out[i] = point(s[i]);
            coiled[i] = joint(s[i]);
            float low = (coiled[i] >= 0 ? to.y : out[i].y) + THICK[i];
            out[i].y = coiled[i] < 0 ? low : lerp(low, out[i].y, ease((coiled[i] - 7.5F) / 1.5F));
        }
        // Whatever part of the body still lies below carries the one above. Once it has crawled on, that one comes down.
        for (int again = 0; again < 2; again++) {
            for (int k = 0; k < n; k++) {
                int i = Math.min(k / FINE, JOINTS - 2);
                float f = k / (float) FINE - i, at = lerp(s[i], s[i + 1], f), held = 0;
                Vector3f p = new Vector3f(out[i]).lerp(out[i + 1], f);
                float wide = lerp(THICK[i], THICK[i + 1], f) + HEAD_WIDER * clamp((i + f - 14) / 3);
                for (int m = 0; m < k; m++) {
                    int j = m / FINE;
                    float g = m / (float) FINE - j;
                    if (at - lerp(s[j], s[j + 1], g) <= APART) break;
                    float both = wide + lerp(THICK[j], THICK[j + 1], g) + crystal(m / (float) FINE);
                    float away = (float) Math.hypot(p.x - lerp(out[j].x, out[j + 1].x, g), p.z - lerp(out[j].z, out[j + 1].z, g)) / (both * 2);
                    if (away < 1) held = Math.max(held, lerp(out[j].y, out[j + 1].y, g) + both * (.5F + .5F * cos(away * TAU / 2)) - p.y);
                }
                float more = held * (coiled[i + 1] < 0 ? 1 : settle) / (f * f + (1 - f) * (1 - f));
                out[i].y += more * (1 - f);
                out[i + 1].y += more * f;
            }
        }
        float up = CARRY * raised(gone);
        for (int i = 0; i < JOINTS; i++) out[i].y += up * ease((i - 14.5F) / 3.5F);
        // It never bends up or down so sharply that one length runs into the next.
        if (settle > 0) {
            for (int i = JOINTS - 2; i >= 0; i--) out[i].y += settle * Math.max(0, out[i + 1].y - STEEP * LENGTH[i] - out[i].y);
            for (int i = 1; i < JOINTS; i++) out[i].y += settle * Math.max(0, out[i - 1].y - STEEP * LENGTH[i - 1] - out[i].y);
        }
        float[] high = new float[JOINTS];
        for (int i = 0; i < JOINTS; i++) high[i] = out[i].y;
        return high;
    }

    /** How much higher the body is where a crystal grows out of it. */
    private static float crystal(float joint) {
        float most = 0;
        for (float grown : CRYSTALS) most = Math.max(most, 1 - Math.abs(joint - grown) / 1.2F);
        return 9 * most;
    }
}
