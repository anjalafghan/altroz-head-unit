package com.altroz.nowplaying;

import android.content.*;
import android.location.Location;
import android.os.*;
import android.util.Log;
import java.util.*;

/** Watches where drives begin and end, and offers the usual place when setting off. Nothing starts by itself, and nothing leaves the unit. */
class Usual {
    private static final long PARKED = 15 * 60000, FRESH = 4 * 60000; private static Habits habits; private static SharedPreferences box; private static double ola, olo, la, lo; private static long from, at, saved, due; private static Habits.Guess guess; private static boolean loaded;
    private static void load(Context c) { if (loaded) return; loaded = true; box = c.getApplicationContext().getSharedPreferences("habits", 0); habits = new Habits(TimeZone.getDefault()); habits.read(box.getString("drives", "")); String[] s = box.getString("open", "").split(","); if (s.length == 6) try { ola = Double.parseDouble(s[0]); olo = Double.parseDouble(s[1]); from = Long.parseLong(s[2]); la = Double.parseDouble(s[3]); lo = Double.parseDouble(s[4]); at = Long.parseLong(s[5]); } catch (NumberFormatException e) { at = 0; } }
    private static void save(long now) { saved = now; box.edit().putString("open", ola + "," + olo + "," + from + "," + la + "," + lo + "," + at).apply(); }
    /** Each new position, from any page. */
    static void at(Context c, Location l) {
        if (!Prefs.on(c, Prefs.TRIPS) || l.hasAccuracy() && l.getAccuracy() > 60) return; load(c); long now = System.currentTimeMillis(); double y = l.getLatitude(), x = l.getLongitude(); if (now < 1700000000000L) return; // the unit's clock is not set yet
        if (at == 0 || now < at || now - at > PARKED) { if (at > 0 && now > at && habits.drove(ola, olo, from, la, lo, at)) box.edit().putString("drives", habits.text()).apply(); boolean slept = now - at > PARKED; ola = la = y; olo = lo = x; from = at = now; save(now); guess = slept ? habits.next(y, x, now) : null; due = SystemClock.elapsedRealtime() + FRESH; if (guess != null) Log.i("NowPlaying", "usual: a place for this hour, " + guess.times + " times before"); }
        else if (Habits.gap(la, lo, y, x) > 40) { if (Habits.gap(ola, olo, la, lo) < 100) from = now; la = y; lo = x; at = now; if (now - saved > 20000) save(now); }
        if (guess != null) offer(c);
    }
    private static void offer(Context c) {
        if (SystemClock.elapsedRealtime() > due || Habits.gap(ola, olo, la, lo) > 500 || Guide.of(c).state != Guide.IDLE || Live.turn() != null) { guess = null; return; } if (!Card.ready() || Card.open() || Calls.now() || Drive.inReverse()) return;
        Habits.Guess g = guess; Guide d = Guide.of(c); Guide.Place p = null; String name = null; for (String k : new String[]{"home", "work"}) { Guide.Place q = d.saved(k); if (q != null && Habits.gap(q.lat, q.lon, g.la, g.lo) < 400) { p = q; name = k.equals("home") ? "Home" : "Work"; break; } } if (p == null) for (Guide.Place q : d.recent()) if (Habits.gap(q.lat, q.lon, g.la, g.lo) < 400) { p = q; name = q.name; break; } if (p == null) { p = new Guide.Place("Your usual place", "", g.la, g.lo); name = "Your usual place"; }
        Guide.Place to = p; if (Card.show(Card.TRIP, name, "Usually " + (g.minutes < 60 ? g.minutes + " min" : g.minutes / 60 + " h " + g.minutes % 60 + " min") + " at this time", 25000, () -> d.go(to), null)) guess = null;
    }
    /** Switched off: everything learned is thrown away. */
    static void forget(Context c) { load(c); habits.drives.clear(); at = 0; guess = null; box.edit().clear().apply(); }
}
