package com.altroz.nowplaying;

import android.os.SystemClock;

/** A slider grows while a finger holds it, the volume by a fifth and the song line by two fifths, and eases back when let go. Goes by the clock, so it takes equally long on a slow screen. */
final class Swell {
    static final float SONG = .4f; final float by; Swell() { this(.2f); } Swell(float by) { this.by = by; } private static final float PACE = 55; private float v; private boolean held; private long last;
    /** True when this changed something, so the slider needs drawing. */
    boolean hold(boolean on) { if (on == held) return false; held = on; last = 0; return true; }
    boolean held() { return held; }
    /** Call once a frame, before drawing. True while it still moves and wants another frame. */
    boolean step() {
        float to = held ? 1 : 0; if (v == to) return false; long now = SystemClock.uptimeMillis(), gone = last == 0 ? 16 : Math.min(64, now - last); last = now;
        v += (to - v) * (1 - (float) Math.exp(-gone / PACE)); if (Math.abs(to - v) < .012f) { v = to; last = 0; return false; } return true;
    }
    /** How far it has grown, 0 to 1. */
    float now() { return v; }
    /** What a thickness of this size gains on each side. */
    float side(float size) { return size * by / 2 * v; }
}
