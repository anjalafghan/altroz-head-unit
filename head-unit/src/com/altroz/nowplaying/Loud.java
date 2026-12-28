package com.altroz.nowplaying;

import android.content.*;
import android.os.SystemClock;

/** A little louder as the road gets noisier, and back again. It only ever takes away what it added, and never lifts the volume past a safe top. */
class Loud {
    /** Speeds in km/h at which one more step is added. */ private static final int[] UP = {45, 65, 85}; private static final int SLACK = 7; /** The user's speakers should not be driven harder than this by themselves. */ static final int TOP = 24;
    /** Steps wanted at this speed; a step stays until the car is clearly slower, so it does not flicker. */
    static int want(float kmh, int now) { int n = 0; for (int i = 0; i < UP.length; i++) if (kmh >= (i < now ? UP[i] - SLACK : UP[i])) n = i + 1; return n; }
    /** The level after one gentle step from "added" towards "want"; the same level when nothing should happen. */
    static int next(int level, int added, int want) { if (level <= 0) return level; if (want > added) return level < TOP ? level + 1 : level; return want < added && level > 1 ? level - 1 : level; }

    private static int added = -1, agreed, last = -1, before = -1, tried; private static long at;
    /** Called about once a second with the GPS speed. Without a call, as in a tunnel, everything stays as it is. */
    static void at(Context c, float speed) { if (Reel.open()) return;
        long now = SystemClock.elapsedRealtime(); if (now - at < 900) return; int level = Volume.level(c); if (level < 0 || Volume.busy() || Car.calling()) return;
        SharedPreferences p = Prefs.of(c); if (added < 0) added = p.getInt("loudAt", -1) == level ? p.getInt("loudBy", 0) : 0; // after a restart, only if nobody touched the volume since
        if (before >= 0) { if (level == before) added -= tried; before = -1; p.edit().putInt("loudBy", added).putInt("loudAt", level).apply(); } // the chip missed that step, so it does not count
        int want = Prefs.on(c, Prefs.LOUD) ? want(speed * 3.6f, added) : 0; if (want == added) { agreed = 0; last = -1; return; }
        if (want != last) { last = want; agreed = 0; } if (++agreed < 3) return; // three readings in a row, so one odd one changes nothing
        int to = next(level, added, want); int by = want > added ? 1 : -1; if (to == level) { if (by < 0) added += by; agreed = 0; return; }
        at = now + 600; before = level; tried = by; agreed = 2; Volume.to(c, to); added += by; p.edit().putInt("loudBy", added).putInt("loudAt", to).apply();
    }
}
