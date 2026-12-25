package com.altroz.nowplaying;

import android.bluetooth.*;
import android.content.*;
import android.media.AudioManager;
import android.net.*;
import android.os.*;
import android.util.Log;
import java.io.*;
import java.net.*;
import java.util.*;

/** Keeps the phone's internet arriving over Bluetooth. It asks, checks that data really comes through, repairs what it can, and remembers how it went. One for the whole app, however many pages use it. */
class Tether {
    static final int OFF = 0, TRYING = 1, ON = 2; private static final String PAN = "com.android.bluetooth.pan.PanService", ACT = "com.android.bluetooth.btservice.action.STATE_CHANGED"; static final boolean SIM = Build.PRODUCT.contains("sdk");
    private static final Handler h = new Handler(Looper.getMainLooper()); private static Context app; private static int users; private static Object pan; private static boolean bound, cycling, checking; private static long asked, lastCycle = -600000, tryingSince; private static int cycles, missing, bad, turnedDown;
    /** For the test page. */
    static volatile int state; static volatile boolean flowing; static volatile long lastMs = -1; static volatile String trouble = ""; static int restarts; private static final ArrayDeque<String> story = new ArrayDeque<>(); private static int good, all;
    private static final Runnable round = Tether::round;

    Tether(Context c) { if (app == null) { app = c.getApplicationContext(); app.registerReceiver(power, new IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED)); bind(); } users++; h.removeCallbacks(round); h.postDelayed(round, 3000); }
    void close() { if (--users <= 0) h.removeCallbacks(round); }
    /** A nudge from a page that has no internet. */
    void ask(BluetoothDevice phone) { if (SystemClock.elapsedRealtime() - asked > 10000) round(); }
    void drop(BluetoothDevice phone) { if (pan == null || phone == null) return; try { if ((Integer) call("getConnectionState", phone) == 2) { call("disconnect", phone); note("dropped, Wi-Fi is on"); } } catch (Exception e) { note("drop: " + why(e)); } }
    /** Wi-Fi has joined: with both on, answers get lost, so the phone's internet is let go even when no page is open. */
    static void letGo() { if (app == null || pan == null || !wifi()) return; try { for (Object d : (List<?>) Class.forName("android.bluetooth.IBluetoothPan").getMethod("getConnectedDevices").invoke(pan)) { call("disconnect", (BluetoothDevice) d); note("let go, Wi-Fi joined"); } } catch (Exception e) { note("letting go: " + why(e)); } }
    void probe() { check(true); }

    static synchronized void note(String s) { Log.i("NowPlaying", "bluetooth internet: " + s); story.add(new java.text.SimpleDateFormat("h:mm:ss a", Locale.ENGLISH).format(new Date()) + "  " + s); while (story.size() > 200) story.poll(); if (app != null) try (FileWriter w = new FileWriter(new File(app.getExternalFilesDir(null), "internet-report.txt"), false)) { w.write("Checks that worked: " + good + " of " + all + "\n"); for (String x : story) w.write(x + "\n"); } catch (IOException | RuntimeException e) { } }
    static synchronized List<String> story() { return new ArrayList<>(story); } static int good() { return good; } static int all() { return all; }
    private static String why(Exception e) { Throwable t = e.getCause() == null ? e : e.getCause(); return t.getClass().getSimpleName() + (t.getMessage() == null ? "" : " " + t.getMessage()); }

    /** The maker left internet sharing out of the services that start with Bluetooth. It can only be added while Bluetooth is switching on. */
    private static final BroadcastReceiver power = new BroadcastReceiver() { @Override public void onReceive(Context c, Intent i) {
        int s = i.getIntExtra(BluetoothAdapter.EXTRA_STATE, 0);
        if (s == BluetoothAdapter.STATE_TURNING_ON) try { c.startService(new Intent().setClassName("com.android.bluetooth", PAN).putExtra("action", ACT).putExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.STATE_ON)); note("sharing service started with Bluetooth"); } catch (RuntimeException e) { note("sharing service would not start: " + why(e)); }
        if (s == BluetoothAdapter.STATE_OFF) { state = OFF; flowing = false; if (cycling) BluetoothAdapter.getDefaultAdapter().enable(); }
        if (s == BluetoothAdapter.STATE_ON) { cycling = false; asked = 0; missing = turnedDown = 0; note("Bluetooth is on"); bind(); h.removeCallbacks(round); h.postDelayed(round, 6000); }
    } };
    private static final ServiceConnection link = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName n, IBinder b) { try { pan = Class.forName("android.bluetooth.IBluetoothPan$Stub").getMethod("asInterface", IBinder.class).invoke(null, b); missing = 0; note("sharing service ready"); } catch (Exception e) { note("sharing service: " + why(e)); } }
        @Override public void onServiceDisconnected(ComponentName n) { pan = null; }
    };
    private static void bind() {
        if (bound) { try { app.unbindService(link); } catch (IllegalArgumentException e) { } bound = false; pan = null; }
        try { bound = app.bindService(new Intent("android.bluetooth.IBluetoothPan").setClassName("com.android.bluetooth", PAN), link, Context.BIND_AUTO_CREATE); } catch (SecurityException e) { note("sharing service refused: " + why(e)); }
    }
    private static Object call(String name, BluetoothDevice d) throws Exception { return Class.forName("android.bluetooth.IBluetoothPan").getMethod(name, BluetoothDevice.class).invoke(pan, d); }
    static boolean service() { return pan != null || SIM; }

    /** Every 15 seconds: is it up, does data flow, and if not, what is the next thing to try? */
    private static void round() {
        h.removeCallbacks(round); if (users <= 0) return; h.postDelayed(round, state == ON && flowing ? 30000 : 15000); asked = SystemClock.elapsedRealtime(); long now = asked; if (PhoneLink.ready()) { state = OFF; trouble = ""; return; } if (wifi()) { trouble = "Wi-Fi is on"; return; }
        BluetoothDevice d = Phone.device(); if (d == null) { state = OFF; flowing = false; trouble = "no phone connected"; return; } if (cycling) return;
        if (pan == null) { trouble = "sharing service missing"; bind(); if (++missing >= 2) cycle(trouble, false); return; }
        try {
            int s = (Integer) call("getConnectionState", d);
            if (s == 2) { if (state != ON) { note("connected to the phone's internet"); bad = turnedDown = 0; } state = ON; check(false); return; }
            flowing = false; if (s == 1 || s == 3) { if (state != TRYING) { state = TRYING; tryingSince = now; } else if (now - tryingSince > 30000) { note("stuck while connecting"); call("disconnect", d); state = OFF; } return; }
            if (state != OFF) { turnedDown++; note(state == ON ? "the phone ended it" : "the phone did not accept (" + turnedDown + ")"); if (turnedDown >= 2) trouble = "phone refuses"; }
            boolean ok = (Boolean) call("connect", d); if (ok) { state = TRYING; tryingSince = now; note("asked the phone"); h.removeCallbacks(round); h.postDelayed(round, 5000); } else { state = OFF; trouble = "unit cannot ask"; note("the unit could not ask"); cycle(trouble, false); }
        } catch (Exception e) { note("asking: " + why(e)); pan = null; }
    }
    static boolean wifi() { ConnectivityManager m = app.getSystemService(ConnectivityManager.class); for (Network n : m.getAllNetworks()) { NetworkCapabilities c = m.getNetworkCapabilities(n); if (!SIM && c != null && c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return true; } return false; }
    /** The network that comes over Bluetooth, or null. */
    static Network network() { if (app == null) return null; ConnectivityManager m = app.getSystemService(ConnectivityManager.class); if (SIM) return m.getActiveNetwork(); for (Network n : m.getAllNetworks()) { NetworkCapabilities c = m.getNetworkCapabilities(n); if (c != null && (c.hasTransport(NetworkCapabilities.TRANSPORT_BLUETOOTH))) return n; } return null; }
    static String address() { Network n = network(); if (n == null) return null; LinkProperties p = app.getSystemService(ConnectivityManager.class).getLinkProperties(n); if (p != null) for (LinkAddress a : p.getLinkAddresses()) if (a.getAddress() instanceof Inet4Address) return a.getAddress().getHostAddress(); return null; }

    /** Restarts Bluetooth, which brings the sharing service back. By itself at most three times, minutes apart, and never during a call. Bluetooth is always switched on again. */
    static boolean cycle(String reason, boolean asked) {
        long now = SystemClock.elapsedRealtime(); BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter(); if (a == null || cycling || app.getSystemService(AudioManager.class).getMode() != AudioManager.MODE_NORMAL) return false; if (!asked && (cycles >= 3 || now - lastCycle < 120000L * (1 + cycles))) return false;
        lastCycle = now; if (!asked) cycles++; restarts++; cycling = true; note("restarting Bluetooth: " + reason); if (!a.disable()) { cycling = false; return false; }
        for (int s : new int[]{12000, 25000, 45000}) h.postDelayed(() -> { if (a.getState() == BluetoothAdapter.STATE_OFF) { note("switching Bluetooth back on"); a.enable(); } if (a.getState() == BluetoothAdapter.STATE_ON) cycling = false; }, s); return true;
    }
    /** Asks for an empty page over the Bluetooth network itself. Two misses in a row and the connection is made afresh. */
    private static void check(boolean now) {
        if (checking) return; checking = true; new Thread(() -> { long t = SystemClock.elapsedRealtime(); boolean ok; try { get("http://connectivitycheck.gstatic.com/generate_204", 1024); ok = true; } catch (IOException e) { ok = false; } long ms = SystemClock.elapsedRealtime() - t; boolean fine = ok; h.post(() -> { checking = false; all++; if (fine) { good++; if (!flowing) note("data flows, " + ms + " ms"); lastMs = ms; flowing = true; bad = 0; trouble = ""; cycles = 0; } else { bad++; flowing = false; trouble = "no data"; note("connected, but no data came (" + bad + ")"); BluetoothDevice d = Phone.device(); if (bad >= 2 && pan != null && d != null) { bad = 0; try { call("disconnect", d); state = OFF; note("starting the connection afresh"); } catch (Exception e) { } } } }); }, "check").start();
    }
    /** Downloads over the Bluetooth network only, never over Wi-Fi, so a test cannot fool itself. */
    static byte[] get(String url, int max) throws IOException {
        Network n = network(); if (n == null) throw new IOException("no network over Bluetooth"); HttpURLConnection c = (HttpURLConnection) n.openConnection(new URL(url)); c.setConnectTimeout(10000); c.setReadTimeout(12000); c.setUseCaches(false); c.setRequestProperty("User-Agent", "car-now-playing/1.0"); try { int k = c.getResponseCode(); if (k / 100 != 2) throw new IOException("HTTP " + k); ByteArrayOutputStream o = new ByteArrayOutputStream(); if (k != 204) try (InputStream in = c.getInputStream()) { byte[] b = new byte[8192]; for (int r; (r = in.read(b)) > 0 && o.size() < max; ) o.write(b, 0, r); } return o.toByteArray(); } finally { c.disconnect(); }
    }
}
