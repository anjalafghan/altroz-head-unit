package com.altroz.nowplaying;

import android.bluetooth.*;
import android.content.*;
import android.os.Handler;
import android.util.Log;
import java.util.List;

/** Asks the connected phone to start its own assistant (Siri on an iPhone) over the hands-free call link, as a car's voice button does. */
class Voice {
    interface Seen { void on(int state); }
    static final int OFF = 0, ASKING = 1, LISTENING = 2, FAILED = 3;
    /** Android's number for "this device is the car and a phone is connected for calls". Not in the public list, but present on this unit. */
    private static final int CAR_SIDE = 16;
    private static final String P = "android.bluetooth.headsetclient.", EVENT = P + "profile.action.AG_EVENT", AUDIO = P + "profile.action.AUDIO_STATE_CHANGED", TALKING = P + "extra.VOICE_RECOGNITION";
    private final Context context; private final Seen seen; private final Handler handler = new Handler(); private BluetoothProfile link; private BluetoothDevice phone; private int state = OFF;
    private final Runnable late = () -> { if (state == ASKING) { Log.w("NowPlaying", "voice: the phone never opened its microphone link"); ask("stopVoiceRecognition"); fail(); } }, enough = this::stop;
    private final BroadcastReceiver news = new BroadcastReceiver() { @Override public void onReceive(Context c, Intent i) { heard(i); } };

    Voice(Context c, Seen s) {
        context = c; seen = s; IntentFilter f = new IntentFilter(EVENT); f.addAction(AUDIO); c.registerReceiver(news, f);
        BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter(); if (a == null) return;
        try { a.getProfileProxy(c, new BluetoothProfile.ServiceListener() {
            @Override public void onServiceConnected(int i, BluetoothProfile b) { link = b; }
            @Override public void onServiceDisconnected(int i) { link = null; end(); }
        }, CAR_SIDE); } catch (RuntimeException e) { Log.w("NowPlaying", "voice: " + e); }
    }
    int state() { return state; }
    void start() {
        if (state != OFF) return; phone = null;
        try { List<BluetoothDevice> d = link == null ? null : link.getConnectedDevices(); if (d != null && !d.isEmpty()) phone = d.get(0); } catch (RuntimeException e) { Log.w("NowPlaying", "voice: " + e); }
        if (phone == null) { Log.w("NowPlaying", "voice: no phone on the call link, link " + (link == null ? "missing" : "ready")); fail(); return; }
        set(ASKING); if (!ask("startVoiceRecognition")) { fail(); return; } handler.postDelayed(late, 7000);
    }
    void stop() { if (state == ASKING || state == LISTENING) { ask("stopVoiceRecognition"); end(); } }
    void close() { stop(); context.unregisterReceiver(news); if (link != null) BluetoothAdapter.getDefaultAdapter().closeProfileProxy(CAR_SIDE, link); link = null; }

    private boolean ask(String what) {
        try { Object ok = link.getClass().getMethod(what, BluetoothDevice.class).invoke(link, phone); Log.i("NowPlaying", "voice: " + what + " " + ok); return Boolean.TRUE.equals(ok); }
        catch (ReflectiveOperationException | RuntimeException e) { Log.w("NowPlaying", "voice: " + what + " " + e + " " + e.getCause()); return false; }
    }
    private void heard(Intent i) {
        if (state == OFF) return; int talking = i.getIntExtra(TALKING, -1), sound = AUDIO.equals(i.getAction()) ? i.getIntExtra(BluetoothProfile.EXTRA_STATE, -1) : -1; Log.i("NowPlaying", "voice: talking " + talking + " sound " + sound);
        // Its sound link opening means the assistant is on; closing means it has finished.
        if ((talking == 1 || sound == BluetoothProfile.STATE_CONNECTED) && state == ASKING) { handler.removeCallbacks(late); set(LISTENING); handler.postDelayed(enough, 45000); }
        else if ((talking == 0 || sound == BluetoothProfile.STATE_DISCONNECTED) && state == LISTENING) end();
    }
    private void set(int s) { if (s != state) { state = s; seen.on(s); } }
    private void end() { handler.removeCallbacks(late); handler.removeCallbacks(enough); set(OFF); }
    private void fail() { seen.on(FAILED); end(); }
}
