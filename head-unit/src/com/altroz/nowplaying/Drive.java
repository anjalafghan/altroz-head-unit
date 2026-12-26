package com.altroz.nowplaying;

import android.content.*;
import android.location.Location;
import android.os.*;
import android.util.Log;

/** Small helpers modern cars have: a word after two hours at the wheel, the direction of travel, and quieter music while reversing. */
class Drive {
    // ---- time at the wheel
    /** Counts driving without a real break. Plain logic, tested on its own; times in milliseconds. */
    static class Shift {
        static final long LONG = 2 * 3600000L, AGAIN = 30 * 60000L, REST = 15 * 60000L; private long from = -1, moved, told;
        /** True when it is time to suggest a break. */
        boolean at(float speed, long now) {
            if (from >= 0 && now - moved > REST) from = -1; if (speed > 3) { if (from < 0) { from = now; told = 0; } moved = now; }
            if (from < 0 || speed <= 3 || now - from < LONG || told > 0 && now - told < AGAIN) return false; told = now; return true;
        }
        long minutes(long now) { return from < 0 ? 0 : (now - from) / 60000; }
    }
    private static final Shift shift = new Shift(); private static String heading = ""; private static long headingAt;
    static void at(Context c, Location l, float speed) {
        long now = SystemClock.elapsedRealtime(); if (l.hasBearing() && speed > 3) { heading = compass(l.getBearing(), heading); headingAt = now; } if (speed > 6) reversing(c, false);
        if (Prefs.on(c, Prefs.HELP) && shift.at(speed, now)) { long m = shift.minutes(now); say("Time for a break?", m / 60 + (m % 60 >= 30 ? "½" : "") + " hours at the wheel", 12000); } gear(c, speed);
    }
    /** The way the car points, or last pointed; empty until it has driven. */
    static String heading() { return heading; }
    private static final String[] WAYS = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
    /** Eight directions; the last one is kept until the car is clearly past the border, so it does not flicker. */
    static String compass(float b, String was) { int i = Math.round(b / 45) & 7; for (int k = 0; k < 8; k++) if (WAYS[k].equals(was)) { float d = Math.abs(((b - k * 45) % 360 + 540) % 360 - 180); if (d < 29) return was; } return WAYS[i]; }

    /** A short message in the pill on whichever page is open, unless directions need it. */
    interface Shower { void show(String s, long ms); } /** Set by the home screen while it is open; it has room for the whole sentence. */ static Shower shower;
    static void say(String what, String more, long ms) {
        if (Live.turn() != null) return; if (shower != null) { shower.show(what + (more.isEmpty() ? "" : "  ·  " + more), ms); return; } Live.Turn t = new Live.Turn(); t.note = true; t.way = Live.UNKNOWN; t.say = what; t.road = more; Live.turn(t); new Handler(Looper.getMainLooper()).postDelayed(() -> { if (Live.turn() == t) Live.turn(null); }, ms);
    }

    // ---- reversing
    private static Handler h; private static Runnable look; private static int before = -1, low; private static long since; private static java.lang.reflect.Method get;
    static boolean quiet() { return before >= 0; }
    /** Looks at the reverse gear about once a second, only while the car is slow and a page of ours is alive. */
    private static final boolean DIPS = false; /* This unit mutes itself for the camera and ignores volume steps while it does, so a dip of ours cannot work (seen in the car, 2026-12-26). */ private static void gear(Context c, float speed) { if (!DIPS || look != null || speed > 6 || !Prefs.on(c, Prefs.HELP)) return; Context a = c.getApplicationContext(); if (h == null) h = new Handler(Looper.getMainLooper()); look = () -> { reversing(a, inReverse()); if (Live.speed > 6 || !Prefs.on(a, Prefs.HELP)) { look = null; return; } h.postDelayed(look, before >= 0 ? 500 : 1100); }; h.post(look); }
    static boolean inReverse() { try { if (get == null) get = Class.forName("android.os.SystemProperties").getMethod("get", String.class); return "1".equals(get.invoke(null, "sys.xy.backcar.status")); } catch (Exception e) { return false; } }
    /** What the music drops to: a good deal lower, but never silent, and quiet music is left alone. */
    static int lower(int level) { return level <= 8 ? level : Math.max(7, Math.round(level * .6f)); }
    /** Brings the volume back exactly, unless someone has changed it since; after two minutes in any case. */
    private static void reversing(Context c, boolean on) {
        long now = SystemClock.elapsedRealtime(); int level = Volume.level(c); if (on && before < 0 && level > 0 && !Volume.busy() && !Car.calling() && now - since > 3000) { low = lower(level); if (low == level) return; before = level; since = now; Volume.to(c, low); Log.i("NowPlaying", "car: reversing, music " + level + " to " + low); }
        else if (before >= 0 && !Volume.busy() && (!on || now - since > 120000)) { if (level == low) Volume.to(c, before); before = -1; since = on ? now + 3600000L : now; }
    }
}
