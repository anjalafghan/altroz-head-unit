package com.altroz.nowplaying;

import android.content.*;
import android.location.Location;
import java.util.Locale;

/** Distance and time for the current drive. A stop of half an hour starts a new one. */
class Trip {
    private static Location last; private static long saved; static float metres; static long seconds; private static boolean loaded;
    private static void load(Context c) { if (loaded) return; loaded = true; SharedPreferences p = Prefs.of(c); if (System.currentTimeMillis() - p.getLong("tripAt", 0) < 1800000L) { metres = p.getFloat("tripM", 0); seconds = p.getLong("tripS", 0); if (seconds <= 0 || metres / seconds > 70) { metres = 0; seconds = 0; } } }
    /** Safe to call from any page. Time spent in another app is bridged with the straight line between two places. */
    static void at(Context c, Location l) {
        load(c); if (l.hasAccuracy() && l.getAccuracy() > 60) return;
        if (last == null) { last = l; return; }
        long gap = (l.getElapsedRealtimeNanos() - last.getElapsedRealtimeNanos()) / 1000000000L; if (gap < 1) return;
        if (gap > 1800) { metres = 0; seconds = 0; last = l; return; }
        float d = last.distanceTo(l); if (d / gap > 70) { last = l; return; } // faster than 250 km/h: the GPS jumped, the car did not
        boolean driving = l.hasSpeed() ? l.getSpeed() > 1.2f : d > 25; if (gap > 8) driving = d > 60; if (!driving) { if (gap > 8) last = l; return; }
        metres += d; seconds += gap; last = l; long now = System.currentTimeMillis();
        if (now - saved > 20000) { saved = now; Prefs.of(c).edit().putFloat("tripM", metres).putLong("tripS", seconds).putLong("tripAt", now).apply(); }
    }
    static void begin(Context c) { load(c); }
    /** The last drive in words, as "12.4 km in 31 min", or empty if it was too short to mention or too long ago. */
    static String last(Context c) { SharedPreferences p = Prefs.of(c); float m = p.getFloat("tripM", 0); long s = p.getLong("tripS", 0); return words(m, s, System.currentTimeMillis() - p.getLong("tripAt", 0)); }
    static String words(float m, long s, long ago) { if (m < 800 || s < 60 || ago < 0 || ago > 5 * 86400000L) return ""; long n = s / 60; return "Last drive " + (m < 100000 ? String.format(Locale.ENGLISH, "%.1f", m / 1000) : "" + Math.round(m / 1000)) + " km in " + (n < 60 ? n + " min" : n / 60 + " h " + n % 60 + " min"); }
}
