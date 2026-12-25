package com.altroz.nowplaying;

import android.bluetooth.*;
import android.graphics.*;
import android.os.*;
import android.util.Log;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

/** The Bluetooth line to the helper app on an Android phone. It brings turns, exact battery, the song with its own cover, and small downloads. Phones without the app are left alone after three tries. */
class PhoneLink {
    private static final Handler main = new Handler(Looper.getMainLooper()); private static final Map<Integer, BlockingQueue<byte[]>> waiting = new ConcurrentHashMap<>(); private static final java.util.concurrent.atomic.AtomicInteger ids = new java.util.concurrent.atomic.AtomicInteger();
    private static volatile BluetoothDevice phone; private static volatile BluetoothSocket socket; private static volatile OutputStream out; private static Thread worker; private static volatile int misses;

    static boolean ready() { return out != null; }
    /** Tells the link which phone plays music now, or null. A different phone starts afresh. */
    static synchronized void phone(BluetoothDevice d) {
        BluetoothDevice was = phone; if (d == null ? was != null : !d.equals(was)) { phone = d; misses = 0; close(); if (was != null) main.post(Live::gone); }
        if (d != null && (worker == null || !worker.isAlive()) && misses < 3) { worker = new Thread(PhoneLink::run, "phone link"); worker.setDaemon(true); worker.setPriority(Thread.NORM_PRIORITY + 2); worker.start(); }
    }
    private static void close() { out = null; BluetoothSocket s = socket; socket = null; if (s != null) try { s.close(); } catch (IOException e) { } for (BlockingQueue<byte[]> q : waiting.values()) q.offer(new byte[0]); }

    private static void run() {
        while (phone != null && misses < 3) {
            BluetoothDevice d = phone; boolean was = false;
            try { BluetoothSocket s = d.createRfcommSocketToServiceRecord(Frames.ID); socket = s; s.connect(); OutputStream o = s.getOutputStream(); DataInputStream in = new DataInputStream(new BufferedInputStream(s.getInputStream(), 16384)); Frames.send(o, Frames.HELLO, "1"); out = o; was = true; misses = 0; Log.i("NowPlaying", "phone link: up"); main.post(() -> { Live.helper = true; Live.tell(); }); Line.Joiner parts = new Line.Joiner(); while (true) { Frames f = Frames.read(in); if (f.type == Line.PART) f = parts.add(f); if (f != null) got(f); } }
            catch (IOException | RuntimeException e) { Log.i("NowPlaying", "phone link: " + e.getMessage()); }
            close(); if (was) main.post(() -> { Live.helper = false; Live.song = null; Live.exact = false; Live.turn(null); }); else misses++; try { Thread.sleep(was ? 3000 : 8000L * misses); } catch (InterruptedException e) { return; }
        }
    }
    private static void got(Frames f) {
        if (f.type == Frames.REPLY) { if (f.data.length >= 8) { BlockingQueue<byte[]> q = waiting.get(Frames.take(f.data, 0)); if (q != null) q.offer(f.data); } return; }
        if (f.type == Frames.COVER) { BitmapFactory.Options o = new BitmapFactory.Options(); Bitmap b = f.data.length == 0 ? null : BitmapFactory.decodeByteArray(f.data, 0, f.data.length, o); main.post(() -> { if (Live.song != null && !Live.song.ownCover) { Live.song.cover = b; Live.tell(); } }); return; }
        try { JSONObject o = new JSONObject(f.text());
            if (f.type == Frames.STATE) main.post(() -> Live.power(o.optInt("battery", -1), o.optInt("signal", -1), true));
            else if (f.type == Frames.TURN) { JSONArray a = o.optJSONArray("lines"); String[] l = new String[a == null ? 0 : a.length()]; for (int i = 0; i < l.length; i++) l[i] = a.optString(i); Live.Turn t = l.length == 0 ? null : Turns.read(l); if (t != null) { if (t.way == Live.UNKNOWN) { t.lean = Integer.signum(o.optInt("side", 0)); if (t.lean != 0) t.say = t.lean < 0 ? "Turn left" : "Turn right"; } String p = o.optString("icon", ""); if (!p.isEmpty()) { byte[] b = android.util.Base64.decode(p, 0); t.icon = BitmapFactory.decodeByteArray(b, 0, b.length); } } main.post(() -> Live.turn(t)); }
            else if (f.type == Frames.SONG) { Live.Song s = new Live.Song(); s.title = o.optString("title"); s.artist = o.optString("artist"); s.album = o.optString("album"); s.app = o.optString("app"); s.length = o.optLong("length"); s.canSeek = o.optBoolean("seek"); JSONArray q = o.optJSONArray("next"); for (int i = 0; q != null && i < q.length() && i < 20; i++) { JSONArray r = q.optJSONArray(i); if (r != null) s.next.add(new String[]{r.optString(0), r.optString(1)}); }
                main.post(() -> { Live.Song old = Live.song; boolean same = old != null && old.title.equals(s.title) && old.artist.equals(s.artist); s.name = s.title; s.by = s.artist; if (same) { s.cover = old.cover; s.name = old.name; s.by = old.by; s.real = old.real; s.ownCover = old.ownCover; if (s.real) s.album = old.album; } Live.song = s.title.isEmpty() ? null : s; if (Live.song != null && !same) Finder.find(s); Live.tell(); }); }
        } catch (JSONException | IllegalArgumentException e) { Log.w("NowPlaying", "phone link: " + e); }
    }
    /** Asks the phone to download something small. */
    static byte[] fetch(String url, int max) throws IOException {
        OutputStream o = out; if (o == null || !Frames.allowed(url)) throw new IOException("not available through the phone"); int id = ids.incrementAndGet(); BlockingQueue<byte[]> q = new ArrayBlockingQueue<>(1); waiting.put(id, q);
        try { Frames.send(o, Frames.GET, Frames.ask(id, url)); byte[] r = q.poll(18, TimeUnit.SECONDS); if (r == null || r.length < 8) throw new IOException("the phone did not answer"); int code = Frames.take(r, 4); if (code == 404) return null; if (code != 200) throw new IOException("HTTP " + code); if (r.length - 8 > max) throw new IOException("too large"); return Arrays.copyOfRange(r, 8, r.length); }
        catch (InterruptedException e) { throw new InterruptedIOException(); } finally { waiting.remove(id); }
    }
    /** Moves within the song, whatever app plays it. Returns false when the phone cannot. */
    static boolean seek(long ms) { OutputStream o = out; if (o == null || Live.song == null || !Live.song.canSeek) return false; new Thread(() -> { try { Frames.send(o, Frames.SEEK, "" + ms); } catch (IOException e) { } }).start(); return true; }
}
