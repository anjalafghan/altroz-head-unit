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
        long now = SystemClock.elapsedRealtime(); if (l.hasBearing() && speed > 3) { heading = compass(l.getBearing(), heading); headingAt = now; }
        if (Prefs.on(c, Prefs.HELP) && shift.at(speed, now)) { long m = shift.minutes(now); say("Time for a break?", m / 60 + (m % 60 >= 30 ? "½" : "") + " hours at the wheel", 12000); }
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
    private static java.lang.reflect.Method get;
    static boolean inReverse() { try { if (get == null) get = Class.forName("android.os.SystemProperties").getMethod("get", String.class); return "1".equals(get.invoke(null, "sys.xy.backcar.status")); } catch (Exception e) { return false; } }
}
