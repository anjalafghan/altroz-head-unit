package com.altroz.nowplaying;

import android.bluetooth.*;
import android.content.Context;
import android.net.*;
import java.util.List;

/** Keeps the phone's Bluetooth internet up while the home screen shows, so the weather arrives without a hotspot. */
class PhoneNet {
    private final Context c; private final Tether tether; private BluetoothProfile sink;
    PhoneNet(Context c) { this.c = c; tether = new Tether(c); BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter(); if (a != null) try { a.getProfileProxy(c, new BluetoothProfile.ServiceListener() { @Override public void onServiceConnected(int p, BluetoothProfile b) { sink = b; } @Override public void onServiceDisconnected(int p) { sink = null; } }, 11); } catch (RuntimeException e) { } }
    private BluetoothDevice phone() { try { List<BluetoothDevice> d = sink == null ? null : sink.getConnectedDevices(); return d == null || d.isEmpty() ? null : d.get(0); } catch (RuntimeException e) { return null; } }
    /** The connected phone's address, or null. */
    String address() { BluetoothDevice d = phone(); return d == null ? null : d.getAddress(); }
    void check() { if (PhoneLink.ready()) return; ConnectivityManager m = c.getSystemService(ConnectivityManager.class); Network n = m.getActiveNetwork(); if (n == null) { tether.ask(phone()); return; } NetworkCapabilities k = m.getNetworkCapabilities(n); if (k != null && k.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) tether.drop(phone()); }
    void close() { tether.close(); if (sink != null) BluetoothAdapter.getDefaultAdapter().closeProfileProxy(11, sink); }
}
