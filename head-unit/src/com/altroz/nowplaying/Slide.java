package com.altroz.nowplaying;

/** Turns a finger's slide into volume steps, the same way every time. Plain Java, so it can be tested on its own. Lengths are on the 1024-wide grid. */
class Slide {
    /** 24 across for one of the 30 steps; it begins after 14, which are not counted. */
    static final float STEP = 24, START = 14, BACK = .25f; static final int TOP = 30, RISE = 10;
    private final float[] lx = new float[3], ly = new float[3]; private int seen; private float x0, y0, zero; private int sign, steps, from; private boolean going, on, lost, upright;
    /** Upright: the slide runs up for louder and down for quieter, instead of sideways. */
    void begin(float x, float y, int level, boolean upright) { x0 = x; y0 = y; from = level; this.upright = upright; going = true; on = lost = false; steps = seen = 0; }
    void begin(float x, float y, int level) { begin(x, y, level, false); }
    /** Every sample, in order. Returns the level to show. */
    int move(float x, float y) {
        if (!going || lost) return level(); int k = seen++ % 3; lx[k] = x; ly[k] = y; if (seen >= 3) { x = mid(lx); y = mid(ly); } // one wild sample, as from a bump, is ignored
        else if (seen == 2) { x = Math.abs(lx[1] - x0) < Math.abs(lx[0] - x0) ? lx[1] : lx[0]; y = Math.abs(ly[1] - y0) < Math.abs(ly[0] - y0) ? ly[1] : ly[0]; } else return level();
        float dx = x - x0, dy = y - y0, way = upright ? -dy : dx, off = upright ? dx : dy; if (!on) { if (Math.abs(way) >= START && Math.abs(way) > 1.2f * Math.abs(off)) { on = true; sign = way > 0 ? 1 : -1; zero = sign * START; } else { if (Math.abs(off) > START && Math.abs(off) >= Math.abs(way)) lost = true; return level(); } }
        float r = sign * (way - zero) / STEP; int s = sign * steps; if (r >= s + 1) s = (int) Math.floor(r); else if (r <= s - BACK) s = (int) Math.ceil(r + BACK) - 1;
        int want = sign * s, high = Math.min(RISE, TOP - from), kept = Math.max(-from, Math.min(high, want)); if (kept != want) zero += (want - kept) * STEP; // at a limit, turning back works at once
        steps = kept; return level();
    }
    private static float mid(float[] a) { return Math.max(Math.min(a[0], a[1]), Math.min(Math.max(a[0], a[1]), a[2])); }
    /** The slide has taken over from taps and swipes. */
    boolean on() { return on; } /** It was a movement the other way instead. */ boolean lost() { return lost; } boolean going() { return going && !lost; }
    int level() { return Math.max(0, Math.min(TOP, from + steps)); }
    void end() { going = false; }
}
