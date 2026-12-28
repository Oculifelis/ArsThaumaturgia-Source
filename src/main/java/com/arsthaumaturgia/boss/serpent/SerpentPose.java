package com.arsthaumaturgia.boss.serpent;

import com.arsthaumaturgia.boss.model.Moves;
import com.arsthaumaturgia.boss.model.RigPose;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import static com.arsthaumaturgia.boss.model.Moves.*;

/**
 * How the serpent holds itself. While it fights, the lower coil lies still, so its crystals keep their sides. From there up the body
 * is a chain of nine lengths that is pulled along by the head. Between fights the whole body lies on a {@link SerpentTrack}.
 * Pixels, front at -z when {@link #WIND} is 0.
 */
public final class SerpentPose {
    /** Which way it faces, how far the head is pulled off its usual place, and that place: out from the middle, and up. */
    static final int WIND = 0, PULL = 1, OUT = 2, UP = 3;
    /** The head's own angles, how much further the jaws and the ruff stand open. */
    static final int PITCH = 4, ROLL = 5, JAW = 6, RUFF = 7;
    /** 0 under the ground to 1 up, how far the petals have wilted, how far it has sunk back. */
    static final int RISE = 8, WILT = 9, SINK = 10, SHAKE = 11;
    /** 0 coiled to 1 stretched out along its track, and how high it carries its head there. */
    public static final int LIE = 12, LIFT = 13;
    public static final int SIZE = 14;

    public static final int NONE = 0, OPEN = 9, SPAWN = 10, DEATH = 11, SLITHER = 12;
    /** Moves 1 to 4 wind up the attack of that crystal, 5 to 8 play it out after it landed. */
    static final int STRUCK = 4;
    static final int RISE_TICKS = 44, DEATH_TICKS = 50, STRUCK_TICKS = 26;
    /** How long it takes to lay its neck down, and to go back to fighting once it lies coiled. */
    public static final int UNCOIL_TICKS = 22, COILED_TICKS = 12;

    /** The joints of the whole body at rest: tail tip, lower coil, upper coil, neck, head. */
    static final Vector3f[] REST = {v(-45.7F, 6, -20.3F), v(-23.5F, 8, -32.4F), v(2.5F, 9.5F, -35.9F), v(25.9F, 9.8F, -25), v(36, 10, 1.3F), v(24.1F, 10.2F, 26.8F),
            v(-2.5F, 10.4F, 35.9F), v(-27.6F, 10.6F, 23.1F), v(-34.8F, 11, -3.7F), v(-21.4F, 17, -23.8F), v(0, 24, -28), v(17.4F, 30, -18), v(23, 36, -.8F), v(16.9F, 42, 14.1F),
            v(17, 57, 27), v(10, 76, 28), v(3, 93, 18), v(0, 102, 3), v(0, 104, -6)};
    static final int ROOT = 9, HEAD = 18;
    /** How much of the turn each joint takes. */
    private static final float[] SHARE = {0, .1F, .2F, .3F, .5F, .62F, .75F, .88F, 1, 1};
    private static final float STRETCH = 1.3F;
    /** How far {@link #JAW} goes down until the jaws are shut. */
    private static final float SHUT = 30;
    /** Where the leaves of the ruff fold, out from the middle of the head, how long they are, and how wide the body is to them. */
    private static final float RUFF_ROOT = 11, LEAF = 31, NECK_WIDE = 11, COIL_WIDE = 13;
    private static final float PX = 1 / 16F;

    /**
     * Where the coil and the track are. Pixels from the point the serpent is drawn at.
     *
     * @param coil  which way the coil is turned, in degrees
     * @param spot  the middle of the coil
     * @param track the way it crawls or last crawled, or null
     * @param from  where the track is measured from
     * @param gone  how far the head has crawled
     */
    public record Place(float coil, Vector3f spot, SerpentTrack track, Vector3f from, float gone) {
        public static final Place HOME = new Place(0, new Vector3f(), null, new Vector3f(), 0);
    }

    private SerpentPose() {}

    private static Vector3f v(float x, float y, float z) {
        return new Vector3f(x, y, z);
    }

    // --- moves ---

    /**
     * @param wind   the way it faces when it does nothing special, in degrees from the way its coil is turned
     * @param windup how long the attack is wound up
     * @param aim    where the bite goes, in blocks from its feet, or null
     */
    public static void fill(float[] o, int move, float t, float windup, float wind, Vector3f aim) {
        o[WIND] = wind;
        o[RISE] = 1;
        o[OUT] = 6;
        o[UP] = 104;
        if (move == NONE) return;
        if (move == SLITHER) {
            o[LIE] = 1;
            o[LIFT] = 24 + 2 * sin(t * TAU / 34);
            o[PITCH] = 4 * sin(t * TAU / 34 + 1);
            o[JAW] = -34;
            o[RUFF] = 52 + 4 * sin(t * TAU / 26);
            return;
        }
        o[PULL] = 1;
        if (move == OPEN) {
            float s = sin(t * TAU / 60);
            o[OUT] = 66 + 3 * sin(t * TAU / 80);
            o[UP] = 54 + 3 * s;
            o[PITCH] = -9 + 3 * s;
            o[ROLL] = 5 * sin(t * TAU / 100);
            o[JAW] = 22 + 3 * sin(t * TAU / 30);
            o[RUFF] = 34;
        } else if (move == SPAWN) {
            o[PULL] = 1 - ease((t - 32) / 12);
            o[RISE] = clamp(t / 34);
            o[OUT] = keys(t, 0, -4, 22, -4, 30, 10, 44, 6);
            o[UP] = keys(t, 0, 104, 20, 118, 30, 108, 44, 104);
            o[PITCH] = keys(t, 0, 60, 16, 50, 24, -6, 36, -4, 44, 0);
            o[JAW] = keys(t, 0, -34, 14, -34, 22, 24, 36, 20, 44, 0);
            o[RUFF] = keys(t, 0, 55, 16, 50, 24, -8, 44, 0);
            o[SHAKE] = keys(t, 20, 0, 24, 1, 34, 1, 40, 0);
        } else if (move == DEATH) {
            o[OUT] = keys(t, 0, 0, 9, -14, 22, 82, 26, 80);
            o[UP] = keys(t, 0, 106, 9, 122, 13, 118, 22, 26, 25, 29, 28, 24);
            o[PITCH] = keys(t, 0, 0, 9, 42, 22, -12, 26, -4);
            o[ROLL] = keys(t, 9, 0, 24, 64);
            o[JAW] = keys(t, 0, 0, 7, 26, 14, 20, 20, -32, 26, -30);
            o[RUFF] = keys(t, 0, 0, 8, -8, 24, 40);
            o[SHAKE] = keys(t, 0, 0, 3, 1.4F, 10, 1, 14, 0);
            o[WILT] = clamp((t - 22) / 16);
            o[SINK] = Moves.ease((t - 34) / 16) * 72;
        } else {
            boolean struck = move > STRUCK;
            float left = struck ? -t : windup - t;
            switch ((move - 1) % 4) {
                case 0, 1 -> bite(o, t, left, struck, aim);
                case 2 -> slam(o, t, left, struck);
                default -> whip(o, t, left, struck, wind);
            }
        }
    }

    /** Changes the death of a coiled serpent into that of one caught on its way. */
    public static void fallen(float[] o, float t) {
        o[PULL] = 0;
        o[LIE] = 1;
        o[LIFT] = keys(t, 0, 24, 9, 44, 13, 42, 22, 6);
        o[PITCH] = keys(t, 0, 0, 9, 30, 22, -6);
    }

    private static void bite(float[] o, float t, float left, boolean struck, Vector3f aim) {
        float out = 90, up = 16;
        if (aim != null) {
            out = 16 * (float) Math.hypot(aim.x, aim.z);
            up = 16 * aim.y;
        }
        // Close by it strikes down over its own coil, far off it strikes flat.
        float pitch = lerp(-64, -12, ease((out - 40) / 130));
        float back = 44;
        // The lowest jaw stops at the ground, or over the coil when the prey stands against it.
        float least = 31 * cos(rad(pitch - 8)) - 50 * sin(rad(pitch - 8)) + 30 * (1 - ease((out - 70) / 40));
        float hitOut = Math.max(20, out - back * cos(rad(pitch))), hitUp = Math.max(least, up - back * sin(rad(pitch)));
        float k = struck ? 1 : (float) Math.pow(clamp(1 - left / 6), 1.6);
        if (struck) k = 1 - ease((t - 8) / 18);
        float rear = struck ? 0 : ease(t / 16);
        o[OUT] = lerp(struck ? 6 : lerp(6, -20, rear), hitOut, k);
        o[UP] = lerp(struck ? 104 : lerp(104, 112, rear), hitUp, k);
        o[PITCH] = lerp(struck ? 0 : 12 * rear, pitch, k);
        o[JAW] = struck ? keys(t, 0, 2, 2, -37, 9, -37, 18, 0) : lerp(14 * rear, keys(k, 0, 14, .6F, 22, 1, 2), clamp(k * 2));
        o[RUFF] = struck ? keys(t, 0, 40, 10, 24, 24, 0) : lerp(-10 * rear, 40, k);
        o[SHAKE] = struck ? keys(t, 0, 1, 7, .6F, 10, 0) : left < 16 && left > 6 ? .7F : 0;
    }

    private static void slam(float[] o, float t, float left, boolean struck) {
        float rear = struck ? 1 : ease(t / 20), k = struck ? 1 - ease((t - 12) / 14) : (float) Math.pow(clamp(1 - left / 6), 1.8);
        float upOut = struck ? 6 : lerp(6, 2, rear), upUp = struck ? 104 : lerp(104, 134, rear), upPitch = struck ? 0 : 44 * rear;
        o[OUT] = lerp(upOut, 74, k);
        o[UP] = lerp(upUp, 58, k) - (struck ? 3 * sin(clamp(t / 6) * 3.14F) : 0);
        o[PITCH] = lerp(upPitch, -66, k);
        o[JAW] = struck ? keys(t, 0, -30, 12, -30, 24, 0) : -30 * rear;
        o[RUFF] = struck ? keys(t, 0, 30, 14, 10, 24, 0) : lerp(24 * rear, 34, k);
        o[SHAKE] = struck ? keys(t, 0, 1.6F, 10, .4F, 14, 0) : left < 16 && left > 6 ? .8F : 0;
    }

    private static void whip(float[] o, float t, float left, boolean struck, float wind) {
        float way = wind >= 0 ? 1 : -1, low = struck ? 1 - ease((t - 9) / 14) : ease(t / 18);
        // Wound up as tight as it goes, then once round the whole ring.
        float start = way * 185, end = -way * 175;
        float turn = struck ? lerp(.45F, 1, 1 - (1 - clamp(t / 7)) * (1 - clamp(t / 7))) : .45F * (float) Math.pow(clamp(1 - left / 5), 2);
        float at = lerp(start, end, turn);
        o[WIND] = struck ? lerp(at, wind, ease((t - 9) / 16)) : lerp(wind, at, ease(t / 20));
        o[OUT] = lerp(6, 76, low);
        o[UP] = lerp(104, 30, low);
        o[PITCH] = -6 * low;
        o[ROLL] = way * 34 * low * (struck ? 1 : ease((t - 10) / 8));
        // The jaws stay shut, so the lowest one clears the ground.
        o[JAW] = -30 * low;
        o[RUFF] = 20 * low;
        o[SHAKE] = !struck && left < 12 && left > 5 ? .6F : 0;
    }

    // --- the body ---

    private static final class Body {
        final Vector3f[] at = new Vector3f[HEAD + 1];
        /** How each length turned away from where it is at rest. */
        final Matrix3f[] turn = new Matrix3f[HEAD + 1];
        Matrix3f head;
    }

    /** The coiled body, or the one on the track, or something between. */
    private static Body body(float[] p, Vector3f[] rest, Place place) {
        Body b = coiled(p, rest);
        Matrix3f coil = ry(rad(place.coil()));
        for (int i = 0; i <= HEAD; i++) {
            coil.transform(b.at[i]).add(place.spot());
            if (i < HEAD) b.turn[i] = new Matrix3f(coil).mul(b.turn[i]);
        }
        b.head = coil.mul(headTurn(p));
        float lie = clamp(p[LIE]);
        if (place.track() == null || lie < 1e-4F) return b;
        Vector3f[] on = place.track().body(place.gone(), p[LIFT]);
        for (Vector3f at : on) at.add(place.from().x, place.from().y - p[SINK], place.from().z);
        Vector3f last = new Vector3f(b.at[0]), neckWas = new Vector3f(b.at[HEAD - 2]).sub(b.at[HEAD]).normalize();
        b.at[0].lerp(on[0], lie);
        boolean arriving = place.gone() > place.track().length() / 2;
        Vector3f[] past = place.track().past(arriving, place.coil());
        Vector3f neckThen = new Vector3f(on[HEAD - 2]).sub(on[HEAD]).normalize(), neck = swing(neckWas, past[HEAD], neckThen, lie);
        for (int i = 0; i < HEAD; i++) {
            Vector3f was = new Vector3f(b.at[i + 1]).sub(last), is = new Vector3f(on[i + 1]).sub(on[i]);
            last.set(b.at[i + 1]);
            b.turn[i] = between(b.turn[i], look(is).mul(look(new Vector3f(rest[i + 1]).sub(rest[i])).transpose()), lie);
            // Swings each length over instead of moving its ends straight, which would shrink it on the way.
            float length = lerp(was.length(), is.length(), lie);
            // By the angle, so one that turns right round does not rush through the middle.
            was.normalize();
            is.normalize();
            // The last two go over together, or the head between them would whip round.
            Vector3f way = i < HEAD - 2 ? swing(was, past[i], is, lie) : slide(Moves.turn(neckWas, neck).transform(was), Moves.turn(neckThen, neck).transform(is), lie);
            b.at[i + 1] = lie >= 1 ? on[i + 1] : way.normalize(length).add(b.at[i]);
        }
        Matrix3f ahead = place.track().ahead(on).mul(rx(rad(p[PITCH]))).mul(rz(rad(p[ROLL])));
        if (lie >= 1) {
            b.head = ahead;
        } else {
            // The head keeps to its own neck on the way over, however far the two turn.
            Vector3f now = new Vector3f(b.at[HEAD - 2]).sub(b.at[HEAD]).normalize();
            Vector3f rests = new Vector3f(REST[HEAD - 2]).sub(REST[HEAD]).normalize().rotateY(rad(place.coil()));
            Quaternionf[] roll = place.track().roll(arriving, ry(rad(place.coil())), rests);
            Quaternionf from = same(new Quaternionf().setFromNormalized(b.head), roll[0]), to = same(new Quaternionf().setFromNormalized(ahead), roll[1]);
            b.head = slide(new Quaternionf().rotationTo(neckWas, now).mul(from), new Quaternionf().rotationTo(neckThen, now).mul(to), lie).get(new Matrix3f());
        }
        // It never points its jaws into the ground or back at its own neck.
        Vector3f back = b.head.transform(new Vector3f(0, 0, 1));
        neck.set(b.at[HEAD - 2]).sub(b.at[HEAD]).normalize();
        float most = (b.at[HEAD].y - place.from().y - place.track().floor(place.gone()) - 17) / 52;
        if (back.y > most) {
            Vector3f to = new Vector3f(back.x, 0, back.z).normalize((float) Math.sqrt(1 - Math.min(1, most * most)));
            to.y = Math.max(-1, most);
            b.head = Moves.turn(back, new Vector3f(back).lerp(to, lie).normalize()).mul(b.head);
            b.head.transform(back.set(0, 0, 1));
        }
        float off = (float) Math.acos(Math.max(-1, Math.min(1, back.dot(neck)))) - rad(50);
        if (off > 0) b.head = new Quaternionf().slerp(new Quaternionf().rotationTo(back, neck), off / (off + rad(50))).get(new Matrix3f()).mul(b.head);
        return b;
    }

    /** Looks along something and keeps upright. */
    static Matrix3f look(Vector3f way) {
        Vector3f d = new Vector3f(way).normalize(), side = new Vector3f(0, 1, 0).cross(d);
        if (side.lengthSquared() < 1e-5F) side.set(1, 0, 0);
        side.normalize();
        return new Matrix3f(side, new Vector3f(d).cross(side), d);
    }

    /** Which way a direction turns to get to another: a point between them. One that has to turn right round goes the way of the one before it. */
    static Vector3f between(Vector3f from, Vector3f to, Vector3f before) {
        float over = ease((-from.dot(to) - .5F) / .45F);
        Vector3f middle = new Vector3f(from).add(to).add(new Vector3f(before).sub(new Vector3f(from).mul(from.dot(before))).mul(over * 1.5F));
        return middle.lengthSquared() < 1e-3F ? new Vector3f(before) : middle.normalize();
    }

    /** Part of the way from one direction to another past one between them, at an even speed. */
    private static Vector3f swing(Vector3f from, Vector3f past, Vector3f to, float k) {
        return slide(slide(from, past, k), slide(past, to, k), k);
    }

    private static Vector3f slide(Vector3f from, Vector3f to, float k) {
        float angle = (float) Math.acos(Math.max(-1, Math.min(1, from.dot(to)))), whole = sin(angle);
        if (whole < 1e-3F) return new Vector3f(k < .5F ? from : to);
        return new Vector3f(from).mul(sin(angle * (1 - k)) / whole).add(new Vector3f(to).mul(sin(angle * k) / whole)).normalize();
    }

    private static Quaternionf same(Quaternionf q, Quaternionf as) {
        return q.dot(as) < 0 ? q.mul(-1) : q;
    }

    /** Goes the way the signs say, even where the other way round is shorter. */
    private static Quaternionf slide(Quaternionf from, Quaternionf to, float k) {
        float angle = (float) Math.acos(Math.max(-1, Math.min(1, from.dot(to)))), whole = sin(angle);
        float a = whole < 1e-3F ? 1 - k : sin(angle * (1 - k)) / whole, b = whole < 1e-3F ? from.dot(to) < 0 ? -k : k : sin(angle * k) / whole;
        return new Quaternionf(from.x * a + to.x * b, from.y * a + to.y * b, from.z * a + to.z * b, from.w * a + to.w * b).normalize();
    }

    private static Matrix3f between(Matrix3f a, Matrix3f b, float k) {
        return k >= 1 ? b : new Quaternionf().setFromNormalized(a).slerp(new Quaternionf().setFromNormalized(b), k).get(new Matrix3f());
    }

    /** Pulls the chain. The joints given may already sway a little. */
    private static Body coiled(float[] p, Vector3f[] rest) {
        Body b = new Body();
        Vector3f[] wound = new Vector3f[HEAD + 1];
        for (int i = 0; i <= HEAD; i++) {
            wound[i] = new Vector3f(rest[i]);
            if (i > ROOT) wound[i].rotateY(rad(p[WIND]) * SHARE[i - ROOT]);
            b.at[i] = new Vector3f(wound[i]);
        }
        float pull = clamp(p[PULL]);
        if (pull > .001F) {
            Vector3f goal = new Vector3f(0, p[UP], -p[OUT]).rotateY(rad(p[WIND]));
            goal.lerp(wound[HEAD], 1 - pull);
            float[] length = new float[HEAD];
            float whole = 0;
            for (int i = ROOT; i < HEAD; i++) whole += length[i] = rest[i].distance(rest[i + 1]);
            Vector3f back = headTurn(p).transform(new Vector3f(0, 0, 1));
            // The last two lengths go in from behind, so the way there is a little longer.
            float last = length[HEAD - 1] + length[HEAD - 2], far = Math.max(goal.distance(b.at[ROOT]), new Vector3f(back).mul(last * .8F).add(goal).distance(b.at[ROOT]) + last);
            float stretch = Math.max(1, Math.min(STRETCH, far / (whole * .96F)));
            for (int i = ROOT; i < HEAD; i++) length[i] *= stretch;
            // What lies further off than it reaches it only snaps towards.
            Vector3f under = new Vector3f(b.at[ROOT].x, goal.y, b.at[ROOT].z);
            float reach = whole * stretch * .98F, high = goal.y - b.at[ROOT].y, wide = (float) Math.sqrt(Math.max(0, reach * reach - high * high));
            if (goal.distance(under) > wide) goal.lerp(under, 1 - wide / goal.distance(under));
            for (int n = 0; n < 16; n++) {
                b.at[HEAD].set(goal);
                for (int i = HEAD - 1; i > HEAD - 3; i--) behind(b.at[i], b.at[i + 1], back, length[i], i == HEAD - 1 ? .8F : .55F);
                for (int i = HEAD - 1; i > ROOT; i--) draw(b.at[i], b.at[i + 1], length[i], true);
                for (int i = ROOT + 1; i <= HEAD; i++) draw(b.at[i], b.at[i - 1], length[i - 1], i < HEAD);
            }
            b.at[HEAD].set(goal);
            for (int i = HEAD - 1; i > HEAD - 3; i--) behind(b.at[i], b.at[i + 1], back, length[i], i == HEAD - 1 ? .8F : .55F);
            float k = clamp(pull * 3);
            for (int i = ROOT + 1; i <= HEAD; i++) b.at[i].lerp(wound[i], 1 - k);
        }
        for (int i = 0; i <= HEAD; i++) {
            float rise = ease((p[RISE] - (1 - (float) i / HEAD) * .35F) / .65F);
            b.at[i].y -= 170 * (1 - rise) + p[SINK];
        }
        for (int i = 0; i < HEAD; i++) {
            Matrix3f wind = i < ROOT ? new Matrix3f() : ry(rad(p[WIND]) * (SHARE[i - ROOT] + SHARE[i - ROOT + 1]) / 2);
            Vector3f was = wind.transform(new Vector3f(rest[i + 1]).sub(rest[i])).normalize(), is = new Vector3f(b.at[i + 1]).sub(b.at[i]).normalize();
            b.turn[i] = Moves.turn(was, is).mul(wind);
        }
        return b;
    }

    /** Puts a joint at the right distance from its neighbour, above the ground and above the coil. */
    private static void draw(Vector3f joint, Vector3f to, float length, boolean clear) {
        Vector3f d = new Vector3f(joint).sub(to);
        if (d.lengthSquared() < 1e-4F) d.set(0, 1, 0);
        joint.set(d.normalize(length).add(to));
        if (!clear) return;
        float r = (float) Math.hypot(joint.x, joint.z), low = lerp(30, 10, clamp((r - 44) / 16));
        if (joint.y < low) joint.y = low;
    }

    /** Puts a joint of the neck behind the one it leads to, so the open jaws never close on it. */
    private static void behind(Vector3f joint, Vector3f to, Vector3f back, float length, float least) {
        Vector3f d = new Vector3f(joint).sub(to);
        if (d.lengthSquared() < 1e-4F) d.set(back);
        d.normalize();
        float along = d.dot(back);
        if (along < least) {
            Vector3f side = new Vector3f(back).mul(-along).add(d);
            if (side.lengthSquared() < 1e-4F) side.set(0, -1, 0);
            d.set(side.normalize((float) Math.sqrt(1 - least * least))).add(back.x * least, back.y * least, back.z * least);
        }
        joint.set(d.mul(length)).add(to);
    }

    private static Matrix3f headTurn(float[] p) {
        return ry(rad(p[WIND])).mul(rx(rad(p[PITCH]))).mul(rz(rad(p[ROLL])));
    }

    /** Where the hit boxes go: the upper coil, lower neck, upper neck, head and jaws, then the lengths from the tail up. */
    static final float[] LOWER = {.6F, 2, 3.5F, 5, 6.5F, 8, 9.6F};
    /** The length each crystal grows on, in the order of the elements. */
    private static final int[] GROWN_ON = {8, 4, 6, 6};

    /**
     * The middles of the hit boxes and of the crystals, in blocks from the point the serpent is drawn at. While it lies coiled, the
     * lengths from the tail up stay inside the coil, so they never cover a crystal.
     *
     * @param crystals where the crystals are when it rests, in pixels
     */
    public static Vector3f[][] boxes(float[] p, Vector3f[] crystals, Place place) {
        Body b = body(p, REST, place);
        float lie = place.track() == null ? 0 : clamp(p[LIE]);
        Vector3f[] parts = new Vector3f[5 + LOWER.length], grown = new Vector3f[crystals.length];
        parts[0] = b.at[11].add(b.at[12], new Vector3f()).mul(PX / 2);
        parts[1] = new Vector3f(b.at[14]).mul(PX);
        parts[2] = new Vector3f(b.at[16]).mul(PX);
        parts[3] = new Vector3f(b.at[HEAD]).mul(PX);
        parts[4] = b.head.transform(new Vector3f(0, 0, -27)).add(b.at[HEAD]).mul(PX);
        for (int i = 0; i < LOWER.length; i++) {
            int k = (int) LOWER[i];
            parts[5 + i] = new Vector3f(place.spot()).add(0, 20, 0).lerp(new Vector3f(b.at[k]).lerp(b.at[k + 1], LOWER[i] - k), lie).mul(PX);
        }
        for (int i = 0; i < grown.length; i++) {
            int k = GROWN_ON[i];
            Vector3f on = b.turn[k].transform(new Vector3f(crystals[i]).sub(REST[k])).add(b.at[k]);
            grown[i] = new Vector3f(crystals[i]).rotateY(rad(place.coil())).add(place.spot()).lerp(on, lie).mul(PX);
        }
        return new Vector3f[][]{parts, grown};
    }

    /**
     * @param time  ticks lived
     * @param flinch 0 to 1, how fresh the last hit is
     */
    public static void pose(RigPose r, float[] p, float time, float flinch, Place place) {
        r.rest();
        float t = time / 60;
        r.set("top", ry(sway(t, 1.2F, .6F)));
        for (int i = 0; i < 4; i++) r.set("neck" + (i + 1), rx(sway(t, 1.6F, -.5F * i)).mul(rz(sway(t, 1.4F, -.5F * i + 1))));
        r.set("head", rx(rad(-8) + sway(t, 2, -2)).mul(rz(sway(t, 2, -1.4F))));
        float wilt = p[WILT], jolt = flinch * sin(flinch * 9);
        for (int k = 0; k < 4; k++) {
            r.set("turn" + k, rz(rad(45 + 90 * k)));
            float open = p[JAW] + p[SHAKE] * 2.5F * sin(time * 2.4F + k * 2) + jolt * 12;
            // Shut, the four jaws meet at their gold hooks. The hooks straighten as they close, or they would run through each other.
            float shut = clamp(-open / SHUT), loose = 1 - .9F * shut;
            r.set("jaw" + k, rx(rad(43 + Math.max(0, open) - 20 * shut) + sway(t, 4, -2.6F) * loose));
            r.set("tip" + k, rx(rad(-40 + Math.max(0, open) * .6F - 6 * shut) + sway(t, 4, -3) * loose));
            r.add("hook" + k, rx(rad(26 * shut)));
        }
        r.set("node", ry(t * TAU).scale(Math.max(.02F, 1 - wilt)));
        r.set("star", scale(Math.max(.02F, 1 - wilt), Math.max(.02F, 1 - wilt), 1));
        r.solve();

        Vector3f[] rest = REST.clone();
        for (int i = ROOT; i <= 13; i++) rest[i] = r.at("top", REST[i].x, REST[i].y, REST[i].z);
        for (int i = 14; i <= HEAD; i++) rest[i] = r.at("neck" + Math.min(4, i - 13), REST[i].x, REST[i].y, REST[i].z);
        Body b = body(p, rest, place);
        for (int i = 0; i < 13; i++) moveLength(r, "seg" + i, b, rest, i);
        for (int i = 3; i >= 0; i--) alone(r, "neck" + (i + 1), i == 3 ? "head" : "neck" + (i + 2), length(b, rest, 13 + i));
        float shake = p[SHAKE];
        Matrix3f turn = b.head.mul(rx(rad(jolt * 16 + shake * 1.6F * sin(time * 2.1F)))).mul(rz(rad(jolt * 12 + shake * 2.2F * sin(time * 1.7F))));
        r.after("head", around(rest[HEAD], turn, b.at[HEAD]));
        for (int k = 0; k < 8; k++) {
            float gone = Math.max(.02F, 1 - ease(wilt * 2 - k * .12F));
            leaf(r, k, rad((k % 2 == 1 ? 24 : 12) + p[RUFF] + jolt * 22) + sway(t, 4, -2.4F - k * .4F), gone, b, p[RISE] < 1 || p[SINK] > 0 ? -1000 : place.track() == null ? 0 : clamp(p[LIE]) * (place.from().y + place.track().floor(place.gone())));
        }
    }

    /** Folds a leaf of the ruff back over the edge of the head, but never into the neck or the coil behind it. */
    private static void leaf(RigPose r, int k, float fold, float size, Body b, float ground) {
        Matrix4f at = new Matrix4f(r.world("head")).translate(0, 104, 1).mul(new Matrix4f(rz(rad(45 * k)))).translate(0, RUFF_ROOT, 0), in = new Matrix4f(at).invert();
        for (int i = HEAD - 1; i > 0; i--) {
            for (int n = 0; n < 3; n++) {
                Vector3f q = in.transformPosition(new Vector3f(b.at[i]).lerp(b.at[i - 1], n / 3F));
                float wide = i > 13 ? NECK_WIDE : COIL_WIDE, side = Math.max(0, Math.abs(q.x) - 7), far = (float) Math.hypot(q.y, q.z);
                float near = side >= wide ? 0 : (float) Math.sqrt(wide * wide - side * side) * clamp((LEAF + wide - far) / wide);
                float behind = (float) Math.atan2(q.z, q.y);
                if (near > 0 && behind > 0) fold = Math.min(fold, behind - (float) Math.asin(Math.min(1, near / Math.max(.1F, far))));
            }
        }
        // Where the neck leaves the head too far to the side for it, the leaf lies flat under it.
        if (fold < 0) size *= 1 - .98F * ease(-fold / rad(20));
        fold = Math.max(fold, rad(-14));
        // One that hangs down to the ground draws itself in.
        Vector3f root = at.transformPosition(new Vector3f()), tip = at.transformPosition(new Vector3f(0, LEAF * cos(fold), LEAF * sin(fold)));
        if (tip.y < ground + 1) size *= Math.max(.3F, Math.min(1, (root.y - ground - 1) / Math.max(1, root.y - tip.y)));
        r.put("leaf" + k, at.mul(new Matrix4f(rx(fold))).scale(size).translate(0, -104 - RUFF_ROOT, -1));
    }

    private static float sway(float t, float degrees, float phase) {
        return rad(degrees) * sin(t * TAU + phase);
    }

    private static void moveLength(RigPose r, String bone, Body b, Vector3f[] rest, int i) {
        r.after(bone, length(b, rest, i));
    }

    private static Matrix4f length(Body b, Vector3f[] rest, int i) {
        return around(rest[i], b.turn[i], b.at[i]);
    }

    private static Matrix4f around(Vector3f from, Matrix3f turn, Vector3f to) {
        return new Matrix4f().translation(to).mul(new Matrix4f(turn)).translate(-from.x, -from.y, -from.z);
    }

    /** Moves a neck length with its crystals, but leaves the next one where it was. */
    private static void alone(RigPose r, String bone, String next, Matrix4f change) {
        Matrix4f kept = new Matrix4f(change).invert();
        r.after(bone, change);
        r.after(next, kept);
    }
}
