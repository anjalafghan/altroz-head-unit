package com.altroz.nowplaying;

import android.content.*;
import android.net.ConnectivityManager;
import android.os.*;
import android.util.Log;

/** Notices the car waking, sleeping and phone calls for as long as the home screen's process lives; needs no special helper. The unit may close the app when the ignition goes off, or skip its signals, so a pulse is kept too: a long gap in it means the car was asleep. */
class Car extends BroadcastReceiver {
    private static final String ON = "xy.android.acc.on", OFF = "xy.android.acc.off", CALL = "android.bluetooth.headsetclient.profile.action.AG_CALL_CHANGED", CALL_LEFT = "xy.com.autochips.phonecall.leave";
    private static final long BEAT = 30000, ASLEEP = 240000; private static Car me; private final Context app; private final Handler h = new Handler(Looper.getMainLooper()); private long beatAt, openedAt = -600000, callFrom; private boolean was; private final Runnable beat = this::beat;

    /** When a finger last used the home screen; whoever is already busy there is not interrupted. */ static long touchedAt;
    private static long wokeAt = -600000; /** True once, for the first page shown after the car has woken. */ static boolean justWoke() { boolean w = SystemClock.elapsedRealtime() - wokeAt < 25000; if (w) wokeAt = -600000; return w; }
    /** The sound link for calls and Siri. */ private static final String SOUND = "android.bluetooth.headsetclient.profile.action.AUDIO_STATE_CHANGED"; private static final Regain regain = new Regain(); private static android.media.session.MediaController player; private static final Handler later = new Handler(Looper.getMainLooper()); private static final Runnable press = Car::press;
    /** Each page tells what the phone's music does. */
    static void music(boolean on, android.media.session.MediaController c) { player = c; regain.playing(on, SystemClock.elapsedRealtime()); again(); }
    /** A button was pressed on the screen. */ static void hand() { regain.hand(); later.removeCallbacks(press); }
    private static void again() { later.removeCallbacks(press); long d = regain.due(SystemClock.elapsedRealtime()); if (d >= 0) later.postDelayed(press, d + 20); }
    private static void press() { if (player != null && !calling() && regain.take(SystemClock.elapsedRealtime())) { log("music was cut off after the call link closed, starting it again"); try { player.getTransportControls().play(); } catch (RuntimeException e) { log("could not: " + e); } } else again(); }
    /** Presses play once, which wakes the music app the phone used last. */ static void wakeMusic() { if (player != null && !calling()) try { player.getTransportControls().play(); } catch (RuntimeException e) { log("could not wake the music: " + e); } }
    static boolean calling() { return me != null && me.callFrom != 0; }
    /** Any page may call this; only the first call in a process does anything. */
    static void begin(Context c) { if (me == null) me = new Car(c.getApplicationContext()); }
    private Car(Context c) {
        app = c; Post.begin(c); Calls.begin(c); Spoke.begin(c); IntentFilter f = new IntentFilter(ON); for (String a : new String[]{OFF, CALL, CALL_LEFT, SOUND, ConnectivityManager.CONNECTIVITY_ACTION}) f.addAction(a); c.registerReceiver(this, f);
        SharedPreferences p = Prefs.of(c); long now = SystemClock.elapsedRealtime(), last = p.getLong("beat", 0); was = p.getBoolean("wasPlaying", false); if (last == 0 && now > 180000) log("first run"); else if (now < last || now < 180000) wake("the unit started", 9000); else if (now - last > ASLEEP) wake("the app was closed while the car slept", 5000); p.edit().putLong("beat", now).apply(); beatAt = now; h.postDelayed(beat, BEAT);
    }
    private static void log(String s) { Log.i("NowPlaying", "car: " + s); }
    private void beat() { long now = SystemClock.elapsedRealtime(); if (now - beatAt > ASLEEP) { was = Prefs.of(app).getBoolean("wasPlaying", false); wake("the unit slept", 4000); } else if (now - openedAt > 90000) Prefs.of(app).edit().putBoolean("wasPlaying", playing()).putLong("beat", now).apply(); else Prefs.of(app).edit().putLong("beat", now).apply(); beatAt = now; h.removeCallbacks(beat); h.postDelayed(beat, BEAT); }
    private static boolean playing() { return MainActivity.playingNow || SystemClock.elapsedRealtime() - MainActivity.playedAt < 15000; }

    @Override public void onReceive(Context c, Intent i) {
        String a = String.valueOf(i.getAction()); long now = SystemClock.elapsedRealtime(); if (a.equals(SOUND)) { int s = i.getIntExtra("android.bluetooth.profile.extra.STATE", -1); if (s == 2 || s == 0) { regain.link(s == 2, now); again(); } return; }
        if (a.equals(ON)) { Obd.asleep(false); if (now - beatAt > 2 * BEAT) was = Prefs.of(app).getBoolean("wasPlaying", false); wake("ignition on", 4000); beatAt = now; }
        else if (a.equals(OFF)) { Obd.asleep(true); was = playing(); log("ignition off, playing=" + was); Prefs.of(app).edit().putBoolean("wasPlaying", was).putLong("beat", now).apply(); if (!reversing()) Farewell.show(app); }
        else if (a.equals(CALL)) { int s = stage(i); if (s == 7) back(1800); else if (callFrom == 0 && (MainActivity.inFront || now - MainActivity.leftAt < 4000)) callFrom = now; }
        else if (a.equals(CALL_LEFT)) back(1200); else h.postDelayed(Tether::letGo, 1500);
    }
    /** Opens the music page once the unit has settled, but never over the reverse camera, and only once however many signs there are. */
    private void wake(String why, long wait) {
        long now = SystemClock.elapsedRealtime(); if (now - openedAt < 60000) return; openedAt = wokeAt = now; Obd.asleep(false); log(why + ", was playing=" + was); if (!Prefs.on(app, Prefs.START)) return;
        h.postDelayed(new Runnable() { int tries; @Override public void run() { if (touchedAt > now) { log("already in use, staying here"); return; } if (reversing() && tries++ < 40) { h.postDelayed(this, 3000); return; } Prefs.of(app).edit().putBoolean("wasPlaying", was).commit(); open(true); } }, wait);
    }
    private static boolean reversing() { try { return "1".equals(Class.forName("android.os.SystemProperties").getMethod("get", String.class).invoke(null, "sys.xy.backcar.status")); } catch (Exception e) { return false; } }
    /** 7 is a call that is over. The number and name are never read. */
    private static int stage(Intent i) { try { Object call = i.getParcelableExtra("android.bluetooth.headsetclient.extra.CALL"); return (Integer) call.getClass().getMethod("getState").invoke(call); } catch (Exception e) { return -1; } }
    private void back(long wait) { if (callFrom == 0) return; boolean recent = SystemClock.elapsedRealtime() - callFrom < 3 * 3600000L; callFrom = 0; if (recent) h.postDelayed(() -> { if (!MainActivity.inFront && !reversing()) open(false); }, wait); }
    private void open(boolean byCar) { try { app.startActivity(new Intent(app, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("by_car", byCar)); } catch (RuntimeException e) { log("could not open: " + e.getClass().getSimpleName()); } }
}
