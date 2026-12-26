package com.altroz.nowplaying;

import android.content.*;

/** The switches on the settings page, all on until turned off, and a few remembered values. */
class Prefs {
    static final String START = "autostart", RESUME = "resume", LYRICS = "lyrics", NIGHT = "night", AHEAD = "ahead", RECENT = "recentDriving", TURNS = "turns", LOUD = "loudWithSpeed", PLACES = "places", HELP = "carHelp", /** Words in English letters. */ ABC = "englishLetters";
    static SharedPreferences of(Context c) { return c.getSharedPreferences("settings", Context.MODE_PRIVATE); }
    static boolean on(Context c, String key) { return of(c).getBoolean(key, true); }
    static int num(Context c, String key, int other) { return of(c).getInt(key, other); }
    static void num(Context c, String key, int value, boolean save) { if (save) of(c).edit().putInt(key, value).apply(); }
    static void flip(Context c, String key) { of(c).edit().putBoolean(key, !on(c, key)).apply(); }
}
