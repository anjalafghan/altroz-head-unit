package com.altroz.nowplaying;

import android.content.*;

/** The switches on the settings page, all on until turned off, and a few remembered values. */
class Prefs {
    static final String START = "autostart", RESUME = "resume", LYRICS = "lyrics", NIGHT = "night", AHEAD = "ahead", RECENT = "recentDriving", TURNS = "turns", LOUD = "loudWithSpeed", PLACES = "places", HELP = "carHelp", /** Words in English letters. */ ABC = "englishLetters", /** Evening light and no small talk, for the rest of the evening. */ DATE = "dateMode", /** Our own call screen, the caller's name on it, and its mute button once it has been tried. */ CALLS = "callScreen", WHO = "callNames", MUTE = "callMute", /** Usual places when setting off, and hints for the fingers. */ TRIPS = "tripTips", HINTS = "gestureHints";
    static SharedPreferences of(Context c) { return c.getSharedPreferences("settings", Context.MODE_PRIVATE); }
    static boolean on(Context c, String key) { if (key.equals(DATE)) { long at = of(c).getLong("dateAt", 0), now = System.currentTimeMillis(); return of(c).getBoolean(DATE, false) && now >= at && now - at < 8 * 3600000L; } return of(c).getBoolean(key, !key.equals(Talk.KEY) && !key.equals(MUTE)); }
    static int num(Context c, String key, int other) { return of(c).getInt(key, other); }
    static void num(Context c, String key, int value, boolean save) { if (save) of(c).edit().putInt(key, value).apply(); }
    static void flip(Context c, String key) { boolean n = !on(c, key); of(c).edit().putBoolean(key, n).putLong(key.equals(DATE) ? "dateAt" : "flippedAt", System.currentTimeMillis()).apply(); }
}
