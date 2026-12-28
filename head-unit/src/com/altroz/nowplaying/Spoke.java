package com.altroz.nowplaying;

import android.content.*;
import android.os.*;
import android.util.Log;
import java.util.*;

/** The steering wheel's buttons, for as long as the app lives. The unit itself changes songs and volume, mutes and hangs up; this only adds what it leaves undone, so no press counts twice. */
class Spoke {
    static final int UP = 0, DOWN = 1, NEXT = 2, BACK = 3, MIDDLE = 4, VOICE = 5, MUTE = 6; private static final String BT = "com.autochips.bluetooth.BluetoothReceiver.ACTION.ACTION_NOTIFICATION_CALL_";
    /** What the unit's own software sends to its phone app for a button. */ static final String ACCEPT = BT + "ACCEPT", REJECT = BT + "REJECT", SPEAK = "com.acloud.stub.speech.voice.control.action"; private static final String SPEAK2 = "com.txznet.adapter.recv";
    private static Context app; private static long spoke = -5000; private static Voice own; /** Set by the page in front: starts or stops the phone's assistant there. */ static Runnable talk; /** Set by the page in front: a short word about a press. */ static java.util.function.IntConsumer word; /** Set by the steering page while it is open. */ static java.util.function.IntConsumer seen;
    static void begin(Context c) {
        if (app != null) return; app = c.getApplicationContext(); IntentFilter f = new IntentFilter(); for (String s : new String[]{"xy.android.nextmedia", "xy.android.previousmedia", "xy.android.playpause", "xy.android.mute", ACCEPT, REJECT, SPEAK, SPEAK2, "xy.android.mode"}) f.addAction(s);
        app.registerReceiver(new BroadcastReceiver() { @Override public void onReceive(Context x, Intent i) { got(String.valueOf(i.getAction()), i.getIntExtra("key_type", 2099)); } }, f);
    }
    private static void got(String a, int type) {
        if (a.equals("xy.android.nextmedia")) press(NEXT); else if (a.equals("xy.android.previousmedia")) press(BACK); else if (a.equals(REJECT)) { Calls.refused(); press(MUTE); } else if (a.equals("xy.android.mute")) press(MUTE); else if (a.equals("xy.android.mode")) press(MIDDLE); else if (a.equals(ACCEPT)) press(VOICE); else if (a.equals(SPEAK) || a.equals(SPEAK2) && type == 2099) voice();
    }
    /** Remembers that this button has arrived once, for the steering page. */
    static void press(int k) { if (app == null) return; SharedPreferences b = app.getSharedPreferences("wheel", 0); if (!b.getBoolean("k" + k, false)) b.edit().putBoolean("k" + k, true).apply(); Log.i("NowPlaying", "wheel: button " + k); if (seen != null) seen.accept(k); else if (word != null) word.accept(k); }
    static boolean known(Context c, int k) { return c.getSharedPreferences("wheel", 0).getBoolean("k" + k, false); } static void forget(Context c) { c.getSharedPreferences("wheel", 0).edit().clear().apply(); }
    /** The buttons have been taught, so the short list for them is wanted. */ static boolean taught(Context c) { return known(c, NEXT) || known(c, VOICE) || known(c, MUTE); }
    /** Lines that make sense on every page. */
    static List<Reel.Go> common(Context c, java.util.function.Consumer<String> say) {
        List<Reel.Go> l = new ArrayList<>(); Guide g = Guide.of(c); if (g.state == Guide.GOING) l.add(new Reel.Go("End directions", Bar.CLOSE, () -> { g.stop(); say.accept("Directions ended"); })); l.add(new Reel.Go("Play liked songs", Bar.LOVE, () -> { say.accept("Liked songs, shuffled"); Spotify.liked(c, x -> { if (!x.startsWith("Playing")) say.accept(x); }); }));
        if (g.state != Guide.GOING) { for (String k : new String[]{"home", "work"}) { Guide.Place p = g.saved(k); if (p != null) l.add(new Reel.Go(k.equals("home") ? "Drive home" : "Drive to work", k.equals("home") ? Bar.HOUSE : Bar.CAR, () -> { g.go(p); say.accept("Finding the way"); })); } int n = 0; for (Guide.Place p : g.recent()) if (n++ < 2) l.add(new Reel.Go(p.name, Bar.CLOCK, () -> { g.go(p); say.accept("Finding the way"); })); } return l;
    }
    /** Answers a ringing phone; otherwise the phone's assistant. The unit may send one press in two ways. */
    static void voice() {
        long now = SystemClock.elapsedRealtime(); if (now - spoke < 900) return; spoke = now; press(VOICE); if (seen != null) return; if (Calls.answer()) return; if (Calls.now()) return; if (talk != null) { talk.run(); return; }
        if (own == null) { own = new Voice(app, s -> { }); new Handler(Looper.getMainLooper()).postDelayed(() -> own.start(), 500); } else if (own.state() != Voice.OFF) own.stop(); else own.start();
    }
}
