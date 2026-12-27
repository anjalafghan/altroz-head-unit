package com.altroz.nowplaying;

import android.bluetooth.BluetoothDevice;
import android.content.Context;
import android.content.SharedPreferences;
import android.net.*;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.*;
import android.util.Log;
import java.io.*;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.*;
import javax.net.ssl.HttpsURLConnection;

/** The lasting link to Joy, made once with a code from the phone. Finished drives go by themselves, one at a time and only while the phone that made the link is connected to the car. Joy asks its owner about each one; the key kept here can do nothing but hand over drives. */
final class JoyCar {
    private static final String HOME = "https://joy.fly.dev", KEY = "joyKey", PHONES = "joyPhones", SENT = "joySent";
    private static final long PAUSE = 60000, LONG_PAUSE = 600000;
    private static final Handler main = new Handler(Looper.getMainLooper());
    private static boolean busy; private static long next;

    static boolean linked(Context c) { return Prefs.of(c).contains(KEY); }
    static void forget(Context c) { Prefs.of(c).edit().remove(KEY).remove(PHONES).remove(SENT).apply(); }

    /** The phones that are here now: the one connected by Bluetooth, and the hotspot the unit has joined. */
    static Set<String> here(Context c) {
        Set<String> s = new HashSet<>();
        try { BluetoothDevice d = Phone.device(); if (d != null) s.add("bluetooth " + d.getAddress()); } catch (RuntimeException e) { /* Bluetooth is off. */ }
        try {
            WifiInfo w = c.getApplicationContext().getSystemService(WifiManager.class).getConnectionInfo();
            String n = w == null || w.getNetworkId() < 0 ? null : JoyTrip.wifi(w.getSSID());
            if (n != null) s.add("wifi " + n);
        } catch (RuntimeException e) { /* No Wi-Fi in this unit. */ }
        return s;
    }

    /** Keeps the link: drives that finish from now on are sent. False when the unit could not store it. */
    static boolean link(Context c, String key) {
        long newest = 0; for (Drives.One o : Drives.all) newest = Math.max(newest, o.at);
        next = 0; return Prefs.of(c).edit().putString(KEY, key).putStringSet(PHONES, here(c)).putLong(SENT, newest).commit();
    }

    /** Once a second, on the main thread; nearly always there is nothing to do. */
    static void second(Context c) {
        long now = SystemClock.elapsedRealtime(); if (busy || now < next) return; next = now + 5000;
        SharedPreferences p = Prefs.of(c); String key = p.getString(KEY, null); if (key == null) return;
        Drives.One o = null; long sent = p.getLong(SENT, 0); for (Drives.One x : Drives.all) if (x.at > sent && (o == null || x.at < o.at)) o = x; if (o == null) return;
        if (!JoyTrip.together(p.getStringSet(PHONES, Collections.emptySet()), here(c))) return;
        NetworkInfo n = c.getSystemService(ConnectivityManager.class).getActiveNetworkInfo(); if (n == null || !n.isConnected()) return;
        final long at = o.at; JoyTrip t = JoyTrip.parse(Drives.row(o)); if (t == null) { p.edit().putLong(SENT, at).apply(); return; }
        busy = true; new Thread(() -> { Reply r = post("/api/hook/drive/auto", "X-Drive-Key", key, t.payload()); main.post(() -> answered(c, key, at, r.status)); }).start();
    }
    private static void answered(Context c, String key, long at, int status) {
        busy = false; Log.i("NowPlaying", "joy: a drive was answered " + status); SharedPreferences p = Prefs.of(c); if (!key.equals(p.getString(KEY, null))) return;
        switch (JoyTrip.after(status)) {
            case JoyTrip.DONE: p.edit().putLong(SENT, at).apply(); next = SystemClock.elapsedRealtime() + 6000; break;
            case JoyTrip.UNLINKED: forget(c); break;
            default: next = SystemClock.elapsedRealtime() + (status == 0 ? PAUSE : LONG_PAUSE);
        }
    }

    static final class Reply { final int status; final String text; Reply(int s, String t) { status = s; text = t; } }
    /** Never call it on the main thread. Status 0 means no answer came; Joy may still have received it. */
    static Reply post(String path, String header, String secret, String body) {
        HttpsURLConnection c = null;
        try {
            byte[] b = body.getBytes(StandardCharsets.UTF_8); c = (HttpsURLConnection) new URL(HOME + path).openConnection();
            c.setInstanceFollowRedirects(false); c.setUseCaches(false); c.setRequestMethod("POST"); c.setConnectTimeout(8000); c.setReadTimeout(10000);
            c.setRequestProperty("Content-Type", "application/json"); c.setRequestProperty(header, secret); c.setFixedLengthStreamingMode(b.length); c.setDoOutput(true);
            try (OutputStream o = c.getOutputStream()) { o.write(b); }
            int s = c.getResponseCode(); String t = ""; if (s == 200) try (InputStream in = c.getInputStream()) { byte[] a = new byte[256]; int n = 0; for (int k; n < a.length && (k = in.read(a, n, a.length - n)) > 0; ) n += k; t = new String(a, 0, n, StandardCharsets.UTF_8); }
            return new Reply(s, t);
        } catch (IOException | RuntimeException e) { return new Reply(0, ""); } finally { if (c != null) c.disconnect(); }
    }
}
