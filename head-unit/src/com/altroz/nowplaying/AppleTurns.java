package com.altroz.nowplaying;

import android.bluetooth.*;
import android.content.Context;
import android.os.*;
import android.util.Log;
import java.util.*;

/** Reads the next turn, and the exact battery, from an iPhone, the way a smartwatch would. Only notifications from Google Maps or Apple Maps are ever opened. Gives up quietly on phones that do not offer it. */
class AppleTurns extends BluetoothGattCallback {
    private static final UUID CCCD = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb"), POWER = UUID.fromString("0000180f-0000-1000-8000-00805f9b34fb"), LEVEL = UUID.fromString("00002a19-0000-1000-8000-00805f9b34fb");
    private final Context c; private final Handler h = new Handler(Looper.getMainLooper()); private BluetoothDevice phone; private BluetoothGatt gatt; private int way, tries; private boolean live, asked; private long holding = -1;
    private final Map<Long, String> app = new HashMap<>(); private final ArrayDeque<long[]> queue = new ArrayDeque<>(); private Ancs.Answer open; private boolean text;
    AppleTurns(Context c) { this.c = c; }
    void phone(BluetoothDevice d) { if (d == null ? phone == null : d.equals(phone)) return; shut(); h.removeCallbacksAndMessages(null); phone = d; way = tries = 0; if (d != null) h.postDelayed(this::go, 4000); }
    private void shut() { live = false; open = null; queue.clear(); app.clear(); if (gatt != null) { gatt.disconnect(); gatt.close(); gatt = null; } if (holding >= 0) { holding = -1; Live.turn(null); } }
    private static void log(String s) { Log.i("NowPlaying", "iphone turns: " + s); }
    /** First over the normal link, then the low-energy one. Two rounds, then it leaves the phone in peace until it reconnects. */
    private void go() { if (phone == null) return; shut(); asked = false; if (tries >= 4) { log("not offered"); return; } way = tries++ % 2; gatt = phone.connectGatt(c, false, this, way == 0 ? BluetoothDevice.TRANSPORT_BREDR : BluetoothDevice.TRANSPORT_LE); limit(25000); }
    private void limit(long ms) { h.removeCallbacksAndMessages("wait"); h.postAtTime(() -> { if (!live) { log("way " + way + " gave nothing"); go(); } }, "wait", SystemClock.uptimeMillis() + ms); }

    @Override public void onConnectionStateChange(BluetoothGatt g, int status, int state) { h.post(() -> { if (g != gatt) return; if (state == BluetoothProfile.STATE_CONNECTED) { limit(25000); h.postDelayed(() -> { if (g == gatt) g.discoverServices(); }, 600); } else { boolean was = live; shut(); h.removeCallbacksAndMessages("wait"); if (was) tries = way; h.postDelayed(this::go, was ? 5000 : 1500); } }); }
    @Override public void onServicesDiscovered(BluetoothGatt g, int status) { h.post(() -> { if (g != gatt) return; if (g.getService(Ancs.SERVICE) == null) { log("way " + way + ": not offered"); go(); return; } limit(60000); if (way == 1) g.requestMtu(185); h.postDelayed(() -> listen(g, Ancs.DATA), way == 1 ? 900 : 100); }); }
    private void listen(BluetoothGatt g, UUID id) {
        BluetoothGattService s = g == gatt ? g.getService(Ancs.SERVICE) : null; BluetoothGattCharacteristic k = s == null ? null : s.getCharacteristic(id); BluetoothGattDescriptor d = k == null ? null : k.getDescriptor(CCCD); if (d == null) return;
        g.setCharacteristicNotification(k, true); d.setValue(BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE); if (!g.writeDescriptor(d)) h.postDelayed(() -> listen(g, id), 700);
    }
    @Override public void onDescriptorWrite(BluetoothGatt g, BluetoothGattDescriptor d, int status) { h.post(() -> {
        if (g != gatt) return; UUID id = d.getCharacteristic().getUuid(); if (status != 0) { if (!asked) { asked = true; h.postDelayed(() -> listen(g, id), 9000); } else go(); return; }
        if (id.equals(Ancs.DATA)) { listen(g, Ancs.SOURCE); return; } live = true; h.removeCallbacksAndMessages("wait"); log("listening, way " + way); power(); }); }
    /** The iPhone's exact battery, every five minutes, when this link offers it. */
    private void power() { if (!live || gatt == null) return; h.postDelayed(this::power, 300000); BluetoothGattService s = gatt.getService(POWER); BluetoothGattCharacteristic k = s == null ? null : s.getCharacteristic(LEVEL); if (k != null && open == null) gatt.readCharacteristic(k); }
    @Override public void onCharacteristicRead(BluetoothGatt g, BluetoothGattCharacteristic k, int status) { byte[] v = k.getValue(); if (status == 0 && v != null && v.length > 0 && LEVEL.equals(k.getUuid())) { int p = v[0] & 255; if (p <= 100) h.post(() -> { if (g == gatt) Live.power(p, -1, true); }); } h.post(this::next); }

    @Override public void onCharacteristicChanged(BluetoothGatt g, BluetoothGattCharacteristic k) { byte[] v = k.getValue() == null ? null : k.getValue().clone(); UUID id = k.getUuid(); h.post(() -> { if (g == gatt && v != null) { if (id.equals(Ancs.SOURCE)) event(Ancs.Event.of(v)); else if (id.equals(Ancs.DATA)) answer(v); } }); }
    private void event(Ancs.Event e) {
        if (e == null) return; if (e.kind == Ancs.REMOVED) { app.remove(e.uid); if (e.uid == holding) { holding = -1; h.postDelayed(() -> { if (holding < 0) Live.turn(null); }, 4000); } return; } if (!e.maybeMaps()) return;
        String a = app.get(e.uid); if (a != null && !Ancs.maps(a)) return; for (long[] q : queue) if (q[0] == e.uid) return; queue.add(new long[]{e.uid, a == null ? 0 : 1}); next();
    }
    /** One question at a time: first only which app it is, and the words only when it is a maps app. */
    private void next() {
        if (open != null || queue.isEmpty() || gatt == null) return; long[] q = queue.poll(); text = q[1] == 1; open = new Ancs.Answer(q[0], text ? 3 : 1); BluetoothGattService s = gatt.getService(Ancs.SERVICE); BluetoothGattCharacteristic k = s == null ? null : s.getCharacteristic(Ancs.CONTROL); if (k == null) { open = null; return; }
        k.setValue(text ? Ancs.ask(q[0], Ancs.TITLE, Ancs.SUBTITLE, Ancs.MESSAGE) : Ancs.ask(q[0], Ancs.APP)); k.setWriteType(BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT); Ancs.Answer mine = open;
        if (!gatt.writeCharacteristic(k)) { open = null; queue.addFirst(q); h.postDelayed(this::next, 300); return; } h.postDelayed(() -> { if (open == mine) { open = null; next(); } }, 4000);
    }
    @Override public void onCharacteristicWrite(BluetoothGatt g, BluetoothGattCharacteristic k, int status) { if (status != 0) h.post(() -> { open = null; next(); }); }
    private void answer(byte[] v) {
        if (open == null) return; Map<Integer, String> m; try { m = open.add(v); } catch (IllegalStateException e) { open = null; next(); return; } if (m == null) return; long uid = open.uid; boolean words = text; open = null;
        if (!words) { String a = m.get(Ancs.APP); app.put(uid, a == null ? "" : a); if (Ancs.maps(a)) queue.addFirst(new long[]{uid, 1}); }
        else { Live.Turn t = Turns.read(m.get(Ancs.TITLE), m.get(Ancs.SUBTITLE), m.get(Ancs.MESSAGE)); if (t != null) { holding = uid; Live.turn(t); } } next();
    }
}
