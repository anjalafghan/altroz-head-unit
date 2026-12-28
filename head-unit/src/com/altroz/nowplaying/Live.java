package com.altroz.nowplaying;

import android.graphics.Bitmap;
import android.os.*;
import java.util.*;

/** What the connected phone tells the car, whichever phone it is: the next turn, its battery and signal, and (from the Android helper app) the song itself. Read and changed on the main thread only. */
class Live {
    static final int UNKNOWN = 0, STRAIGHT = 1, LEFT = 2, RIGHT = 3, SLIGHT_LEFT = 4, SLIGHT_RIGHT = 5, SHARP_LEFT = 6, SHARP_RIGHT = 7, UTURN = 8, ROUND = 9, ARRIVE = 10;
    static class Turn { /** A message, not a turn. */ boolean note; /** Metres from the start of our own route, or -1. */ float mark = -1;
        /** Metres to go, or -1 when the phone gave none. */
        int metres = -1; int way; /** Which side the map app's own picture turns to, when it gave no words: -1, 0 or 1. */ int lean; String say = "", road = ""; /** The map app's own arrow as a see-through mask, or null. */ Bitmap icon; long at;
        /** -1 left, 1 right, 0 neither. */
        int side() { return way == LEFT || way == SLIGHT_LEFT || way == SHARP_LEFT ? -1 : way == RIGHT || way == SLIGHT_RIGHT || way == SHARP_RIGHT || way == UTURN ? 1 : way == UNKNOWN ? lean : 0; }
        /** Metres left right now: the phone's last figure, less what the car has driven since. */
        int left() { if (metres < 0) return -1; float gone = Math.min(8, (SystemClock.elapsedRealtime() - at) / 1000f) * speed; return Math.max(0, Math.round(metres - gone)); }
        /** Close enough to act on: 60 m, or six seconds at speed. */
        boolean now() { int m = left(); return m >= 0 && m <= Math.max(60, speed * 6); }
        /** Worth showing larger: within 330 m, or 25 seconds at speed. */
        boolean soon() { if (note) return true; int m = left(); return m >= 0 && m <= Math.max(330, speed * 25); }
        /** 0 at 400 m, or 30 seconds at speed, and 1 at the turn. */
        float closeness() { int m = left(); return m < 0 ? 0 : Math.max(0, Math.min(1, 1 - m / Math.max(400, speed * 30))); }
        /** "240 m", "1.2 km". */
        String distance() { int metres = left(); return metres < 0 ? "" : metres < 1000 ? (metres < 15 ? metres : Math.round(metres / 10f) * 10) + " m" : metres < 10000 ? String.format(Locale.ENGLISH, "%.1f km", metres / 1000f) : Math.round(metres / 1000f) + " km"; }
    }
    /** The song as the Android helper app reports it, from any music app. */
    static class Song { /** Exactly as Bluetooth reports it; use these to compare. */ String title = "", artist = "", album = "", app = ""; /** What to show: the real song, also when the phone plays a video of it. */ String name = "", by = ""; /** The catalogue recognised it; and gave its album cover. */ boolean real, ownCover; long length; Bitmap cover; boolean canSeek; final List<String[]> next = new ArrayList<>(); }
    /** The roads around the next turn, in metres, seen from the way in. */ static class Sketch { float at; List<float[]> roads; float[] way; } static Sketch sketch;
    interface Seen { void changed(); }
    /** The car's speed in metres a second, from GPS; set by whichever page is open. */ static float speed;

    private static Turn turn; static Song song; /** 0 to 100, or -1. */ static int battery = -1; /** 0 to 4 bars, or -1. */ static int signal = -1; /** False when the battery is only known in steps of 20, as over the call link. */ static boolean exact; /** The helper app on an Android phone is connected. */ static boolean helper;
    private static final List<Seen> watchers = new ArrayList<>(); private static final Handler main = new Handler(Looper.getMainLooper());

    static void watch(Seen s) { if (!watchers.contains(s)) watchers.add(s); } static void unwatch(Seen s) { watchers.remove(s); }
    /** The next turn, or null when there is no route or nothing has been heard for five minutes. */
    static Turn turn() { return turn != null && SystemClock.elapsedRealtime() - turn.at < 300000 ? turn : null; }
    static void turn(Turn t) { if (t != null) t.at = SystemClock.elapsedRealtime(); turn = t; tell(); }
    static void power(int percent, int bars, boolean precise) { if (exact && !precise) { percent = -1; precise = true; } int b = percent < 0 ? battery : percent, s = bars < 0 ? signal : bars; if (b == battery && s == signal && exact == precise) return; battery = b; signal = s; exact = precise; tell(); }
    /** The phone left. */
    static void gone() { turn = null; song = null; battery = signal = -1; exact = helper = false; tell(); }
    static void tell() { if (Looper.myLooper() != Looper.getMainLooper()) { main.post(Live::tell); return; } for (Seen s : new ArrayList<>(watchers)) s.changed(); }
    /** The helper app's song when it is the one Bluetooth reports, else null. */
    static Song song(String title) { return song != null && title != null && song.title.equalsIgnoreCase(title.trim()) ? song : null; }
    private static android.location.Location was; private static long wasAt;
    /** Metres a second. When the GPS gives a place but no speed, it is worked out from the distance covered; small wandering while parked counts as standing still. */
    static float speed(android.location.Location l) { if (Obd.fresh()) return Obd.engine.kmh / 3.6f; long now = SystemClock.elapsedRealtime(); float v = 0; if (l.hasSpeed()) v = l.getSpeed(); else if (was != null && now - wasAt < 6000) { float d = was.distanceTo(l), s = Math.max(.3f, (now - wasAt) / 1000f); v = d < 4 || d / s > 70 ? 0 : d / s; } was = l; wasAt = now; return v; }
    static boolean low() { return battery >= 0 && battery <= 20; }
}
