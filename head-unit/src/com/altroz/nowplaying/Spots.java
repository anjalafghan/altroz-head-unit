package com.altroz.nowplaying;

import java.util.Arrays;

/** Where a finger can press on one piece of a page, noted while the piece is drawn, so it always matches what is seen. */
final class Spots {
    private float[][] z = new float[16][5]; private Spotify.Item[] what = new Spotify.Item[16]; private int n;
    void clear() { n = 0; }
    void add(int id, Spotify.Item i, float x, float y, float w, float h) {
        if (n == z.length) { z = Arrays.copyOf(z, n * 2); for (int k = n; k < z.length; k++) z[k] = new float[5]; what = Arrays.copyOf(what, n * 2); }
        float[] a = z[n]; what[n++] = i; a[0] = id; a[1] = x; a[2] = y; a[3] = x + w; a[4] = y + h;
    }
    /** The topmost at this point, or -1. */
    int find(float x, float y) { for (int i = n - 1; i >= 0; i--) { float[] a = z[i]; if (x >= a[1] && x < a[3] && y >= a[2] && y < a[4]) return (int) a[0]; } return -1; }
    boolean holds(int id) { for (int i = 0; i < n; i++) if (z[i][0] == id) return true; return false; }
    Spotify.Item item(int id) { for (int i = 0; i < n; i++) if (what[i] != null && what[i].key == id) return what[i]; return null; }
}
