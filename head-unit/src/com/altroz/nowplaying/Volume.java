package com.altroz.nowplaying;

import android.content.*;
import android.os.*;
import android.provider.Settings;

/** The one place that changes the volume. The sound chip only knows "one louder" and "one quieter", so steps go out one at a time, and the result is checked once they have settled. Main thread only. */
class Volume {
    private static final Handler h = new Handler(Looper.getMainLooper()); private static Context app; private static int sent = -1, goal = -1; private static boolean running, due; private static int tries; private static long last; /** The least time between two steps; the chip misses closer ones. */ private static final long GAP = 40; private static final Runnable next = Volume::next, check = Volume::check;
    /** What the sound chip reports, 0 to 30, or -1. */
    static int level(Context c) { return Settings.System.getInt(c.getContentResolver(), "McuMainVolume", -1); }
    /** True while a change is still on its way. */ static boolean busy() { return running; }
    /** What to draw: where it is going while it changes, otherwise what the chip reports. */
    static int shown(Context c) { return running ? goal : level(c); }
    static void to(Context c, int level) { app = c.getApplicationContext(); if (!running) { sent = level(app); if (sent < 0) sent = level; } goal = Math.max(0, Math.min(Slide.TOP, level)); if (goal == sent && !running) return; running = true; tries = 0; h.removeCallbacks(check); if (!due) pace(); }
    /** The next step, never sooner than the chip can take it, however fast the finger moves. */
    private static void pace() { due = true; h.postDelayed(next, Math.max(0, last + GAP - SystemClock.uptimeMillis())); }
    /** One step from anywhere: a button, or the steering wheel. */
    static void step(Context c, int by) { int now = shown(c); if (now < 0) { app = c.getApplicationContext(); send(by > 0); } else to(c, now + by); }
    private static void next() { due = false; if (sent == goal) { h.removeCallbacks(check); h.postDelayed(check, 300); return; } boolean up = goal > sent; send(up); sent += up ? 1 : -1; pace(); }
    /** Steps the chip missed are sent again, up to three times. */
    private static void check() {
        int now = level(app); if (now < 0 || now == goal || Math.abs(now - goal) > 12 || tries >= 3) { running = false; return; }
        tries++; sent = now; if (!due) pace();
    }
    private static void send(boolean up) { last = SystemClock.uptimeMillis(); app.sendBroadcast(new Intent(up ? "xy.android.gtpkey.voladd" : "xy.android.gtpkey.voldec")); }
}
