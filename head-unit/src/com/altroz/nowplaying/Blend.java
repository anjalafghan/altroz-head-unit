package com.altroz.nowplaying;

/**
 * Learns how long the phone lets two songs overlap, as with Spotify's crossfade. No app is told that setting, but every song that ends by itself shows it: the next
 * one begins while this one still had some seconds left. Plain Java, so it can be tested on its own.
 */
final class Blend {
    /** Spotify allows twelve seconds; anything longer was somebody skipping. */ static final long MOST = 13000; private static final long LEAST = 1500, FRESH = 3000;
    private final long[] ends = new long[3]; private int next; private long left, at = -1, had, jumped = -FRESH - 1;
    Blend(long known) { for (int i = 0; i < 3; i++) ends[i] = known; }
    /** What is left of the playing song, now and then. A phone may report the new song's start before its name, so the last word on the old one is kept for a moment. */
    void at(long left, long now) { long should = this.left - (now - at); if (at >= 0 && left > should + 4000) { had = should; jumped = now; } this.left = left; at = now; }
    /** Another song has begun. By hand says nothing about blending. */
    void changed(long now, boolean byHand) {
        if (at < 0) return; long l = now - jumped <= FRESH ? had : left - (now - at); at = -1; jumped = -FRESH - 1; if (byHand || l > MOST || l < -6000) return; ends[next] = Math.max(0, l); next = (next + 1) % 3;
    }
    /** Milliseconds of overlap, or 0. The middle of the last three, so one odd song changes nothing. */
    long lead() { long a = ends[0], b = ends[1], c = ends[2], m = Math.max(Math.min(a, b), Math.min(Math.max(a, b), c)); return m < LEAST ? 0 : m; }
}
