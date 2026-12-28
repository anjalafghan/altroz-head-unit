package com.altroz.nowplaying;

import android.content.*;
import android.os.*;

/** Teaches the gestures one at a time, only while parked, and never one that this phone's owner has already used. */
class Hints {
    static final int SONG = 1, LOUD = 2, PAUSE = 3, DESKS = 4, LIST = 5; private static final int TIMES = 3; private static final long GAP = 45000, REST = 9000;
    private static final String[][] WORDS = {null, {"Swipe sideways for another song", "Anywhere on the music page"}, {"Slide up or down for the volume", "On the cover, or right of the car"}, {"Tap twice to pause or play", "Anywhere that isn't a button"}, {"Slide the bottom bar", "Drive on one side, Music on the other"}, {"Swipe up to see what's next", "From the lower part of the music page"}};
    private static final Handler h = new Handler(Looper.getMainLooper()); private static Context app; private static boolean music; private static long last = -GAP, came; private static final Runnable look = Hints::look;
    private static SharedPreferences box() { return app.getSharedPreferences("hints", 0); } private static String key(int k) { return app.getSharedPreferences("profiles", 0).getString("now", "") + "_" + k; }
    /** A page of ours has come to the front, or has gone. */ static void page(Context c, boolean isMusic, boolean here) { app = c.getApplicationContext(); if (!here && music != isMusic) return; music = isMusic; h.removeCallbacks(look); if (here) { came = SystemClock.elapsedRealtime(); h.postDelayed(look, 12000); } }
    /** The gesture was used: no need to teach it. */ static void used(int k) { if (app != null && box().getInt(key(k), 0) < 99) { box().edit().putInt(key(k), 99).apply(); if (Card.open() && showing == k) Card.clear(); } }
    static void again(Context c) { app = c.getApplicationContext(); box().edit().clear().apply(); last = -GAP; }
    private static int showing;
    /** Which one comes next on this page, or 0. */ static int pick(boolean music, int[] shown) { for (int k : music ? new int[]{SONG, LOUD, PAUSE, LIST} : new int[]{DESKS, LOUD, PAUSE}) if (shown[k] < TIMES) { int best = k; for (int o : music ? new int[]{SONG, LOUD, PAUSE, LIST} : new int[]{DESKS, LOUD, PAUSE}) if (shown[o] < shown[best]) best = o; return best; } return 0; }
    private static void look() {
        h.postDelayed(look, 5000); long now = SystemClock.elapsedRealtime(); if (!Prefs.on(app, Prefs.HINTS) || !Card.ready() || Card.open() || now - last < GAP || now - Math.max(Car.touchedAt, came) < REST || Live.speed > .5f || Live.turn() != null || Calls.now() || Drive.inReverse()) return;
        int[] n = new int[6]; for (int k = 1; k < 6; k++) n[k] = box().getInt(key(k), 0); int k = pick(music, n); if (k == 0) return; if (Card.show(k, WORDS[k][0], WORDS[k][1], 7500, null, () -> box().edit().putInt(key(k), TIMES).apply())) { showing = k; last = now; box().edit().putInt(key(k), n[k] + 1).apply(); }
    }
}
