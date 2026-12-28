package com.arsthaumaturgia.boss.model;

import java.util.function.Consumer;

/**
 * The few numbers a boss is posed by, one set per tick. When the move changes, the old numbers fade into the new ones, so nothing
 * jumps even when an attack is broken off half way.
 */
public final class Motion {
    private final float[] from, last, now, goal;
    private int since = 1000, fade = 1;
    private boolean fresh = true;

    public Motion(int size) {
        from = new float[size];
        last = new float[size];
        now = new float[size];
        goal = new float[size];
    }

    /** Starts a new move. What is on show now fades out over the given ticks. */
    public void change(int ticks) {
        if (fresh) return;
        System.arraycopy(now, 0, from, 0, now.length);
        since = 0;
        fade = Math.max(1, ticks);
    }

    /** One tick. The filler gets a cleared array and writes where the boss should be. */
    public void tick(Consumer<float[]> filler) {
        System.arraycopy(now, 0, last, 0, now.length);
        java.util.Arrays.fill(goal, 0);
        filler.accept(goal);
        since++;
        float k = Moves.ease(since / (float) fade);
        for (int i = 0; i < now.length; i++) now[i] = Moves.lerp(from[i], goal[i], k);
        if (fresh) System.arraycopy(goal, 0, now, 0, now.length);
        if (fresh) System.arraycopy(goal, 0, last, 0, now.length);
        fresh = false;
    }

    public float[] now() {
        return now;
    }

    public float[] at(float partialTick) {
        float[] out = new float[now.length];
        for (int i = 0; i < out.length; i++) out[i] = Moves.lerp(last[i], now[i], partialTick);
        return out;
    }
}
