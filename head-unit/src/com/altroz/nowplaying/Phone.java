package com.altroz.nowplaying;

import android.bluetooth.*;
import android.content.*;
import android.os.*;
import android.util.Log;
import java.util.*;

/** One place that keeps in touch with whichever phone is connected. Each page calls begin when it shows and end when it goes; the work is shared. */
class Phone {
    private static final String P = "android.bluetooth.headsetclient.", EVENT = P + "profile.action.AG_EVENT"; private static final int SINK = 11, CAR_SIDE = 16;
    private static final Set<Object> users = new HashSet<>(); private static final Handler main = new Handler(Looper.getMainLooper()); private static Context app; private static BluetoothProfile music, calls; private static AppleTurns apple;
    private static final Runnable round = Phone::look;
    private static final BroadcastReceiver news = new BroadcastReceiver() { @Override public void onReceive(Context c, Intent i) { read(i.getExtras()); } };

    /** Where the connected phone's music arrives. On the simulated device a stand-in plays the phone. */
    static ComponentName player() { return Build.PRODUCT.contains("sdk") ? new ComponentName("com.altroz.standin", "com.altroz.standin.Player") : new ComponentName("com.android.bluetooth", "com.android.bluetooth.a2dpsink.mbs.A2dpMediaBrowserService"); }

    static void begin(Context c) {
        users.add(c); if (app == null) {
            app = c.getApplicationContext(); app.registerReceiver(news, new IntentFilter(EVENT)); BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter();
            if (a != null) for (int id : new int[]{SINK, CAR_SIDE}) try { a.getProfileProxy(app, new BluetoothProfile.ServiceListener() { @Override public void onServiceConnected(int p, BluetoothProfile b) { if (p == SINK) music = b; else calls = b; look(); } @Override public void onServiceDisconnected(int p) { if (p == SINK) music = null; else calls = null; } }, id); } catch (RuntimeException e) { Log.w("NowPlaying", "phone: " + e); }
        } main.removeCallbacks(round); main.post(round);
    }
    static void end(Context c) { users.remove(c); if (users.isEmpty()) main.removeCallbacks(round); }
    /** The phone that plays music, or null. */
    static BluetoothDevice device() { return first(music); }
    private static BluetoothDevice first(BluetoothProfile p) { try { List<BluetoothDevice> d = p == null ? null : p.getConnectedDevices(); return d == null || d.isEmpty() ? null : d.get(0); } catch (RuntimeException e) { return null; } }

    private static void look() {
        main.removeCallbacks(round); if (users.isEmpty()) return; main.postDelayed(round, 15000); Net.look(app); if (music == null) return; BluetoothDevice d = device(); PhoneLink.phone(d);
        BluetoothDevice k = first(calls); if (k != null && Live.battery < 0) try { read((Bundle) calls.getClass().getMethod("getCurrentAgEvents", BluetoothDevice.class).invoke(calls, k)); } catch (ReflectiveOperationException | RuntimeException e) { }
        boolean want = d != null && app.getPackageManager().hasSystemFeature("android.hardware.bluetooth_le") && !PhoneLink.ready() && Prefs.on(app, Prefs.TURNS); if (want && apple == null) apple = new AppleTurns(app); if (apple != null) apple.phone(want ? d : null);
    }
    /** The call link gives battery and signal in steps from 0 to 5. */
    private static void read(Bundle b) { if (b == null) return; int p = b.getInt(P + "extra.BATTERY_LEVEL", -1), s = b.getInt(P + "extra.NETWORK_SIGNAL_STRENGTH", -1); if (p >= 0 || s >= 0) Live.power(p < 0 ? -1 : Math.min(100, p * 20), s < 0 ? -1 : Math.min(4, (s * 4 + 2) / 5), false); }
}
