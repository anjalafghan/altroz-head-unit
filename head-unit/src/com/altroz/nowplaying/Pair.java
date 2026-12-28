package com.altroz.nowplaying;

import android.bluetooth.*;
import android.content.*;
import android.os.*;
import java.util.*;

/** Finds and pairs the adapter from the Drive screen, so nobody has to type its code. Searching costs the music some radio time, so it only runs when asked. */
class Pair extends BroadcastReceiver {
    private static final String[] CODES = {"1234", "0000", "6789"}; private final Dash page; private final Handler h = new Handler(Looper.getMainLooper()); boolean busy; String said = ""; private boolean on; private String at, called; private int code; private final Runnable end = this::stop; /** Heard over low energy; those need no pairing. */ private final Set<String> low = new HashSet<>(); private final BluetoothAdapter.LeScanCallback heard = (d, strength, data) -> h.post(() -> { if (busy) { low.add(d.getAddress()); add(d); } });
    Pair(Dash p) { page = p; }
    void look() {
        page.found.clear(); BluetoothAdapter b = BluetoothAdapter.getDefaultAdapter(); if (Obd.SIM && b == null) { say("Simulated unit"); return; } if (b == null || !b.isEnabled()) { say("Bluetooth is off"); return; } Prefs.of(page.getContext()).edit().remove("obdNo").apply(); listen(); BluetoothDevice phone = Phone.device();
        try { for (BluetoothDevice d : b.getBondedDevices()) if (!d.equals(phone) && Elm.likely(d.getName())) add(d); busy = b.startDiscovery(); low.clear(); try { if (b.startLeScan(heard)) busy = true; } catch (RuntimeException e) { } } catch (RuntimeException e) { busy = false; } say(busy ? "Searching, about 12 seconds" : "The search wouldn't start"); h.removeCallbacks(end); h.postDelayed(end, 20000);
    }
    private void listen() { if (on) return; on = true; IntentFilter f = new IntentFilter(BluetoothDevice.ACTION_FOUND); f.addAction(BluetoothDevice.ACTION_NAME_CHANGED); f.addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED); f.addAction(BluetoothDevice.ACTION_PAIRING_REQUEST); f.addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED); f.setPriority(999); page.getContext().registerReceiver(this, f); }
    void stop() { h.removeCallbacks(end); BluetoothAdapter b = BluetoothAdapter.getDefaultAdapter(); if (busy && b != null) { try { b.cancelDiscovery(); } catch (RuntimeException e) { } quiet(b); } busy = false; if (on && at == null) { on = false; try { page.getContext().unregisterReceiver(this); } catch (IllegalArgumentException e) { } } if (said.startsWith("Searching")) say(page.found.isEmpty() ? "Nothing found. Is the ignition on?" : ""); }
    private void quiet(BluetoothAdapter b) { try { b.stopLeScan(heard); } catch (RuntimeException e) { } }
    private void say(String s) { said = s; page.redraw(); page.refresh(); }
    private void add(BluetoothDevice d) { String n = d.getName(); if (n == null || n.trim().isEmpty()) return; for (String[] f : page.found) if (f[0].equals(d.getAddress())) return; String[] f = {d.getAddress(), n.trim()}; if (Elm.likely(n)) page.found.add(0, f); else page.found.add(f); page.redraw(); page.refresh(); }
    void take(String[] f) {
        BluetoothAdapter b = BluetoothAdapter.getDefaultAdapter(); if (b == null) return; if (busy) { busy = false; b.cancelDiscovery(); quiet(b); } BluetoothDevice d = b.getRemoteDevice(f[0]); at = f[0]; called = f[1]; code = 0; if (d.getBondState() == BluetoothDevice.BOND_BONDED || d.getType() == BluetoothDevice.DEVICE_TYPE_LE) done(); else { listen(); say("Pairing with " + called); if (!d.createBond()) fail(); else h.postDelayed(() -> { if (at != null) fail(); }, 45000); }
    }
    private void done() { String a = at; at = null; page.found.clear(); say(""); Obd.choose(a, called); stop(); } private void fail() { if (low.contains(at)) { done(); return; } at = null; say("Pairing didn't work. Try once more"); stop(); }
    @Override public void onReceive(Context c, Intent i) {
        BluetoothDevice d = i.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE); String a = String.valueOf(i.getAction()); if (a.equals(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)) { busy = false; stop(); return; } if (d == null) return; if (a.equals(BluetoothDevice.ACTION_FOUND) || a.equals(BluetoothDevice.ACTION_NAME_CHANGED)) { if (busy) add(d); return; } if (!d.getAddress().equals(at)) return; // never answers for any other device, such as a phone
        if (a.equals(BluetoothDevice.ACTION_PAIRING_REQUEST)) { try { if (i.getIntExtra(BluetoothDevice.EXTRA_PAIRING_VARIANT, 0) == BluetoothDevice.PAIRING_VARIANT_PIN && d.setPin(CODES[code].getBytes())) abortBroadcast(); } catch (RuntimeException e) { } }
        else { int s = i.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, 0), was = i.getIntExtra(BluetoothDevice.EXTRA_PREVIOUS_BOND_STATE, 0); if (s == BluetoothDevice.BOND_BONDED) done(); else if (s == BluetoothDevice.BOND_NONE && was == BluetoothDevice.BOND_BONDING) { if (++code < CODES.length) h.postDelayed(() -> { if (at != null && !d.createBond()) fail(); }, 700); else fail(); } }
    }
}
