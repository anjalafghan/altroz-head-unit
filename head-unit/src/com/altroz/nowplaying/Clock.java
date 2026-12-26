package com.altroz.nowplaying;

/** Time for things that move by themselves. It truly stops while they are paused, so they carry on from the very picture they stopped at, and it picks up gently instead of with a jerk. */
class Clock {
    private static final float EASE = 450; private boolean going; private double held; private long since;
    /** Milliseconds of movement so far. */
    double at(long up) { if (!going) return held; double x = Math.max(0, up - since); return held + (x < EASE ? x * x / (2 * EASE) : x - EASE / 2); }
    boolean going() { return going; }
    void go(boolean g, long up) { if (g == going) return; held = at(up); since = up; going = g; }
}
