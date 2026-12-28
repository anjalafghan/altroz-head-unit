package com.altroz.nowplaying;

import android.bluetooth.*;
import android.content.Context;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

/** The same conversation with an adapter that only speaks low-energy Bluetooth ("4.0"), made to look like an ordinary line. Whether the unit's own Bluetooth can do this shows on the first try. */
class Low extends BluetoothGattCallback implements Closeable {
    /** Bytes that arrive in pieces, read as one stream. */
    static class Pipe extends InputStream {
        private final ArrayDeque<byte[]> q = new ArrayDeque<>(); private int at; private boolean shut;
        synchronized void put(byte[] b) { if (b != null && b.length > 0 && !shut) { q.add(b); notifyAll(); } } @Override public synchronized void close() { shut = true; notifyAll(); }
        @Override public synchronized int read() throws IOException { while (q.isEmpty() && !shut) try { wait(); } catch (InterruptedException e) { throw new InterruptedIOException(); } if (q.isEmpty()) return -1; byte[] b = q.peek(); int v = b[at++] & 255; if (at >= b.length) { q.poll(); at = 0; } return v; }
        @Override public synchronized int available() { int n = -at; for (byte[] b : q) n += b.length; return Math.max(0, n); }
    }
    /** What one channel of the adapter can do. */ static class Way { final String service, id; final boolean talks, hears; Way(String s, String i, boolean t, boolean h) { service = s.toLowerCase(Locale.ROOT); id = i.toLowerCase(Locale.ROOT); talks = t; hears = h; } }
    /** Adapters found in shops, most usual first: service, the channel that talks to us, the one we write to. */
    private static final String[][] KNOWN = {{"fff0", "fff1", "fff2"}, {"ffe0", "ffe1", "ffe1"}, {"18f0", "2af0", "2af1"}, {"e7810a71-73ae-499d-8c15-faa9aef0c3f2", "bef8d6c9-9c21-4c9e-b632-bd58c1009f9f", "bef8d6c9-9c21-4c9e-b632-bd58c1009f9f"}, {"6e400001-b5a3-f393-e0a9-e50e24dcca9e", "6e400003-b5a3-f393-e0a9-e50e24dcca9e", "6e400002-b5a3-f393-e0a9-e50e24dcca9e"}};
    private static String full(String s) { return s.length() == 4 ? "0000" + s + "-0000-1000-8000-00805f9b34fb" : s; }
    /** Which two channels to use, hearing first; null when this is no adapter. A make nobody has listed still works if one service of its own has both. */
    static Way[] pick(List<Way> l) {
        for (String[] k : KNOWN) { Way in = null, out = null; for (Way w : l) if (w.service.equals(full(k[0]))) { if (w.id.equals(full(k[1])) && w.hears) in = w; if (w.id.equals(full(k[2])) && w.talks) out = w; } if (in != null && out == null) for (Way w : l) if (w.service.equals(in.service) && w.talks) out = w; if (in != null && out != null) return new Way[]{in, out}; }
        for (Way in : l) if (in.hears && !in.service.startsWith("000018")) for (Way out : l) if (out.talks && out.service.equals(in.service)) return new Way[]{in, out}; return null;
    }
    static List<byte[]> pieces(byte[] b, int most) { List<byte[]> l = new ArrayList<>(); for (int i = 0; i < b.length; i += most) l.add(Arrays.copyOfRange(b, i, Math.min(b.length, i + most))); return l; }

    private static final UUID TELL = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb"); final Pipe in = new Pipe(); final OutputStream out = new OutputStream() { @Override public void write(int b) throws IOException { write(new byte[]{(byte) b}); } @Override public void write(byte[] b) throws IOException { send(b); } @Override public void write(byte[] b, int o, int n) throws IOException { send(Arrays.copyOfRange(b, o, o + n)); } };
    private final SynchronousQueue<String> news = new SynchronousQueue<>(); private BluetoothGatt gatt; private BluetoothGattCharacteristic to; private volatile boolean shut;
    Low(Context c, BluetoothDevice d) throws IOException {
        gatt = d.connectGatt(c, false, this, BluetoothDevice.TRANSPORT_LE); if (gatt == null) throw new IOException("this unit cannot open a low-energy link"); try {
            await("linked", 12000); Thread.sleep(300); if (!gatt.discoverServices()) throw new IOException("no list of channels"); await("listed", 8000); List<Way> l = new ArrayList<>(); for (BluetoothGattService s : gatt.getServices()) for (BluetoothGattCharacteristic k : s.getCharacteristics()) { int p = k.getProperties(); l.add(new Way(s.getUuid().toString(), k.getUuid().toString(), (p & (BluetoothGattCharacteristic.PROPERTY_WRITE | BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE)) != 0, (p & (BluetoothGattCharacteristic.PROPERTY_NOTIFY | BluetoothGattCharacteristic.PROPERTY_INDICATE)) != 0)); }
            Way[] w = pick(l); if (w == null) throw new IOException("not an adapter: " + l.size() + " channels"); BluetoothGattCharacteristic from = of(w[0]); to = of(w[1]); to.setWriteType((to.getProperties() & BluetoothGattCharacteristic.PROPERTY_WRITE) != 0 ? BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT : BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE);
            gatt.setCharacteristicNotification(from, true); BluetoothGattDescriptor t = from.getDescriptor(TELL); if (t != null) { t.setValue((from.getProperties() & BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0 ? BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE : BluetoothGattDescriptor.ENABLE_INDICATION_VALUE); if (!gatt.writeDescriptor(t)) throw new IOException("it will not talk"); await("told", 5000); }
        } catch (InterruptedException e) { close(); throw new InterruptedIOException(); } catch (IOException | RuntimeException e) { close(); throw e instanceof IOException ? (IOException) e : new IOException("low energy: " + e); }
    }
    private BluetoothGattCharacteristic of(Way w) { return gatt.getService(UUID.fromString(w.service)).getCharacteristic(UUID.fromString(w.id)); }
    private void await(String what, long ms) throws IOException, InterruptedException { long end = System.nanoTime() + ms * 1000000L; while (!shut) { String s = news.poll(Math.max(1, end - System.nanoTime()), TimeUnit.NANOSECONDS); if (s == null) throw new IOException("low energy: not " + what + " in time"); if (s.equals(what)) return; if (s.startsWith("!")) throw new IOException("low energy: " + s.substring(1)); } throw new IOException("closed"); }
    /** Handed over only while somebody waits for it; an answer nobody expects any more is dropped. */ private void tell(String s) { try { news.offer(s, 1500, TimeUnit.MILLISECONDS); } catch (InterruptedException e) { } }
    private void send(byte[] b) throws IOException { try { for (byte[] p : pieces(b, 20)) { to.setValue(p); if (shut || !gatt.writeCharacteristic(to)) throw new IOException("the adapter hung up"); await("sent", 3000); } } catch (InterruptedException e) { throw new InterruptedIOException(); } }
    @Override public void close() { shut = true; in.close(); BluetoothGatt g = gatt; gatt = null; if (g != null) try { g.disconnect(); g.close(); } catch (RuntimeException e) { } }
    @Override public void onConnectionStateChange(BluetoothGatt g, int status, int state) { if (state == BluetoothProfile.STATE_CONNECTED && status == 0) tell("linked"); else { in.close(); tell("!link lost, " + status); } }
    @Override public void onServicesDiscovered(BluetoothGatt g, int status) { tell(status == 0 ? "listed" : "!no channels, " + status); } @Override public void onDescriptorWrite(BluetoothGatt g, BluetoothGattDescriptor d, int status) { tell(status == 0 ? "told" : "!refused, " + status); }
    @Override public void onCharacteristicWrite(BluetoothGatt g, BluetoothGattCharacteristic k, int status) { tell(status == 0 ? "sent" : "!not sent, " + status); } @Override public void onCharacteristicChanged(BluetoothGatt g, BluetoothGattCharacteristic k) { byte[] v = k.getValue(); in.put(v == null ? null : v.clone()); }
}
