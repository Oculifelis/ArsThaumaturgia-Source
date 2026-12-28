package com.arsthaumaturgia.boss.golem;

import com.arsthaumaturgia.boss.model.Moves;
import com.arsthaumaturgia.boss.model.RigPose;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.joml.Vector3f;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

import static com.arsthaumaturgia.boss.model.Moves.*;

/**
 * How the golem stands. Its moves are written tick by tick in {@code boss_models/runebound_golem_moves.json}, by
 * {@code tools/bossmodels/golem.py}. Knows nothing of the game, so it can be drawn and checked outside it.
 */
public final class GolemPose {
    public static final int NONE = 0, WALK = 1, CAST = 2, SLAM = 3, PUNCH = 4, KNEEL = 5, SPAWN = 6, DEATH = 7;
    public static final int RISE_TICKS = 40, DEATH_TICKS = 50, SLAM_TICKS = 24, PUNCH_HIT = 9, PUNCH_TICKS = 24;
    /** The cast rears up, holds the ring, and takes the last ticks to bring the fists down. */
    private static final int REAR = 20, HOLD = 30, DOWN = 6, LANDED = REAR + HOLD + DOWN;
    /** How far the model covers the ground in one round of the walk, in pixels. */
    private static final float STRIDE = 19 / 0.62F;
    private static final float TALL = 132;

    private static final String[] BONES;
    private static final float[][] IDLE, WALKING, CASTING, KNEELING, PUNCHING;

    static {
        String file = "/assets/ars_thaumaturgia/boss_models/runebound_golem_moves.json";
        try (var in = GolemPose.class.getResourceAsStream(file)) {
            if (in == null) throw new IOException("no " + file);
            JsonObject json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject(), clips = json.getAsJsonObject("clips");
            Gson gson = new Gson();
            BONES = gson.fromJson(json.get("bones"), String[].class);
            IDLE = gson.fromJson(clips.get("idle"), float[][].class);
            WALKING = gson.fromJson(clips.get("walk"), float[][].class);
            CASTING = gson.fromJson(clips.get("cast"), float[][].class);
            KNEELING = gson.fromJson(clips.get("kneel"), float[][].class);
            PUNCHING = gson.fromJson(clips.get("punch"), float[][].class);
        } catch (IOException e) {
            throw new UncheckedIOException("Can't read the golem's moves", e);
        }
    }

    /** After six numbers for each bone: the body's shift, then the ring's. */
    private static final int BODY = BONES.length * 6, RING = BODY + 3, SHOWN = RING + 3, SHAKE = SHOWN + 1;
    public static final int SIZE = SHAKE + 1;

    private GolemPose() {}

    /**
     * Writes the numbers for one tick.
     *
     * @param draw   how many ticks it takes to draw a circle
     * @param walked how far it has walked, in pixels
     */
    public static void fill(float[] o, int move, float t, int draw, float walked) {
        switch (move) {
            case WALK -> loop(o, WALKING, walked / STRIDE * WALKING.length);
            case CAST -> {
                float at = cast(t, draw);
                play(o, CASTING, at);
                o[SHOWN] = at > REAR && at < REAR + HOLD ? 1 : 0;
            }
            case SLAM -> play(o, CASTING, LANDED + t);
            case PUNCH -> play(o, PUNCHING, t);
            case KNEEL -> play(o, KNEELING, 0);
            case SPAWN -> { // comes up on its knees, then stands
                blend(o, KNEELING[0], IDLE[0], ease((t - 27) / 13));
                o[BODY + 1] -= TALL * (1 - ease(t / 26));
                o[SHAKE] = keys(t, 0, 1, 20, 1, 28, 0);
            }
            case DEATH -> { // falls to its knees and sinks into the ground
                play(o, KNEELING, 0);
                o[BODY + 1] -= TALL * ease((t - 16) / 32);
                o[SHAKE] = keys(t, 12, 0, 18, 1, 46, 1);
            }
            default -> loop(o, IDLE, t);
        }
    }

    /** Where in the cast it is, so that the fists land as the circle is finished. The sway on top always comes full circle. */
    static float cast(float t, int draw) {
        if (draw < REAR + DOWN + 8) return t * LANDED / draw;
        float hold = draw - REAR - DOWN;
        if (t <= REAR) return t;
        if (t >= REAR + hold) return Math.min(LANDED, LANDED - (draw - t));
        float turns = (t - REAR) / hold * Math.max(1, Math.round(hold / HOLD));
        return REAR + HOLD * (turns - (float) Math.floor(turns));
    }

    private static void loop(float[] o, float[][] clip, float at) {
        at %= clip.length;
        int i = (int) at;
        blend(o, clip[i], clip[(i + 1) % clip.length], at - i);
    }

    private static void play(float[] o, float[][] clip, float at) {
        at = Math.max(0, Math.min(clip.length - 1, at));
        int i = (int) at;
        blend(o, clip[i], clip[Math.min(i + 1, clip.length - 1)], at - i);
    }

    private static void blend(float[] o, float[] a, float[] b, float k) {
        for (int i = 0; i < a.length; i++) o[i] = lerp(a[i], b[i], k);
    }

    /** @param lit which of the four crystals shine: fire, water, earth, air */
    public static void pose(RigPose r, float[] p, float time, float flinch, boolean... lit) {
        r.rest();
        for (int b = 0, i = 0; b < BONES.length; b++, i += 6) {
            r.set(BONES[b], Moves.frame(new Vector3f(p[i], p[i + 1], p[i + 2]), new Vector3f(p[i + 3], p[i + 4], p[i + 5])));
        }
        float shake = p[SHAKE];
        r.move("body", p[BODY] + 0.8F * shake * sin(time * 2.9F), p[BODY + 1], p[BODY + 2] + 0.6F * shake * sin(time * 3.7F));
        r.move("ring", p[RING], p[RING + 1], p[RING + 2]);
        if (p[SHOWN] < 0.99F) r.hide("ring");
        r.add("head", rx(rad(-7 * flinch * sin(flinch * 9))));
        for (int i = 0; i < lit.length; i++) if (lit[i]) r.shine(CRYSTALS[i]);
        r.solve();
    }

    private static final String[] CRYSTALS = {"crystal_fire", "crystal_water", "crystal_earth", "crystal_air"};
}
