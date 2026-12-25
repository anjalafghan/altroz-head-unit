package com.altroz.link;

import android.app.Notification;
import android.bluetooth.*;
import android.content.*;
import android.graphics.*;
import android.media.*;
import android.media.session.*;
import android.os.*;
import android.service.notification.*;
import android.telephony.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

/** Waits for the chosen car over Bluetooth and tells it the next turn, the battery and the song. Notifications from anything but a map app are never opened. */
public class Listener extends NotificationListenerService {
    static volatile String status = "Waiting for the car"; static volatile boolean running;
    private final Handler main = new Handler(Looper.getMainLooper()); private final ExecutorService fetchers = Executors.newFixedThreadPool(2); private volatile Line car; private volatile BluetoothServerSocket door; private volatile boolean alive;
    private String mapKey, lastTurn = ""; private MediaSessionManager sessions; private MediaController player; private String lastSong = ""; private int battery = -1; private int coverOf;
    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("link", MODE_PRIVATE); }

    private final BroadcastReceiver news = new BroadcastReceiver() { @Override public void onReceive(Context c, Intent i) {
        if (Intent.ACTION_BATTERY_CHANGED.equals(i.getAction())) { int l = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1), s = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100), p = l < 0 || s <= 0 ? -1 : l * 100 / s; if (p != battery) { battery = p; state(); } }
        else if (i.getIntExtra(BluetoothAdapter.EXTRA_STATE, 0) == BluetoothAdapter.STATE_ON) open(); else if (i.getIntExtra(BluetoothAdapter.EXTRA_STATE, 0) == BluetoothAdapter.STATE_TURNING_OFF) shut(); } };
    private final MediaSessionManager.OnActiveSessionsChangedListener changed = this::choose;
    private final MediaController.Callback song = new MediaController.Callback() { @Override public void onMetadataChanged(MediaMetadata m) { later(); } @Override public void onPlaybackStateChanged(PlaybackState s) { if (s != null && s.getState() == PlaybackState.STATE_PLAYING || player == null) later(); else choose(active()); } @Override public void onQueueChanged(List<MediaSession.QueueItem> q) { later(); } @Override public void onSessionDestroyed() { choose(active()); } };
    private final Runnable tellSong = this::tellSong;

    @Override public void onListenerConnected() {
        if (alive) return; alive = running = true; IntentFilter f = new IntentFilter(Intent.ACTION_BATTERY_CHANGED); f.addAction(BluetoothAdapter.ACTION_STATE_CHANGED); registerReceiver(news, f); sessions = getSystemService(MediaSessionManager.class); ComponentName me = new ComponentName(this, Listener.class);
        try { sessions.addOnActiveSessionsChangedListener(changed, me, main); choose(active()); } catch (SecurityException e) { } try { for (StatusBarNotification n : getActiveNotifications()) onNotificationPosted(n); } catch (RuntimeException e) { } open();
    }
    @Override public void onListenerDisconnected() { end(); } @Override public void onDestroy() { end(); fetchers.shutdownNow(); super.onDestroy(); }
    private void end() { if (!alive) return; alive = running = false; unregisterReceiver(news); sessions.removeOnActiveSessionsChangedListener(changed); if (player != null) player.unregisterCallback(song); player = null; shut(); }

    // ---- the line to the car
    private void shut() { car = null; BluetoothServerSocket d = door; door = null; if (d != null) try { d.close(); } catch (IOException e) { } }
    private void open() { new Thread(() -> {
        BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter(); if (a == null || !a.isEnabled() || !alive || door != null) return; BluetoothServerSocket d; try { d = a.listenUsingRfcommWithServiceRecord("Altroz Link", Frames.ID); } catch (IOException | SecurityException e) { status = "Bluetooth is not ready"; main.postDelayed(this::open, 10000); return; } door = d;
        while (alive && door == d) { BluetoothSocket s = null; try { s = d.accept(); String who = s.getRemoteDevice().getAddress(), mine = prefs(this).getString("car", null); if (!who.equals(mine)) continue; talk(s); } catch (IOException | SecurityException e) { if (s == null) { if (door == d) { door = null; main.postDelayed(this::open, 5000); } return; } } finally { if (s != null) try { s.close(); } catch (IOException e) { } } }
    }, "car door").start(); }
    private void talk(BluetoothSocket s) throws IOException {
        Line o = new Line(s.getOutputStream()); DataInputStream in = new DataInputStream(new BufferedInputStream(s.getInputStream())); try {
            while (true) { Frames f = Frames.read(in);
                if (f.type == Frames.HELLO) { car = o; status = "Connected to the car"; main.post(() -> { state(); String t = lastTurn; if (!t.isEmpty()) send(Frames.TURN, t); lastSong = ""; tellSong(); }); }
                else if (f.type == Frames.SEEK) { long ms; try { ms = Long.parseLong(f.text()); } catch (NumberFormatException e) { continue; } main.post(() -> { if (player != null) player.getTransportControls().seekTo(ms); }); }
                else if (f.type == Frames.GET && f.data.length > 4) { int id = Frames.take(f.data, 0); String u = new String(f.data, 4, f.data.length - 4, "UTF-8"); fetchers.execute(() -> { byte[] r = fetch(id, u); o.normal(Frames.REPLY, r); }); } }
        } finally { o.close(); if (car == o) car = null; status = "Waiting for the car"; }
    }
    private void send(char type, String s) { Line o = car; if (o != null) o.urgent(type, s); }
    /** Downloads for the car, only from the four services it uses, never from anywhere else, redirects included. */
    static byte[] fetch(int id, String url) {
        for (int hop = 0; hop < 4; hop++) { if (!Frames.allowed(url)) return Frames.reply(id, 403, new byte[0]); HttpURLConnection c = null; try { c = (HttpURLConnection) new URL(url).openConnection(); c.setInstanceFollowRedirects(false); c.setConnectTimeout(7000); c.setReadTimeout(9000); c.setRequestProperty("User-Agent", "car-now-playing/1.0"); int k = c.getResponseCode(); if (k >= 301 && k <= 308 && c.getHeaderField("Location") != null) { url = new URL(new URL(url), c.getHeaderField("Location")).toString(); continue; } if (k != 200) return Frames.reply(id, k, new byte[0]);
            try (InputStream in = c.getInputStream()) { ByteArrayOutputStream b = new ByteArrayOutputStream(); byte[] q = new byte[16384]; for (int n; (n = in.read(q)) > 0; ) { b.write(q, 0, n); if (b.size() > Frames.MAX - 16) return Frames.reply(id, 413, new byte[0]); } return Frames.reply(id, 200, b.toByteArray()); } } catch (IOException e) { return Frames.reply(id, 599, new byte[0]); } finally { if (c != null) c.disconnect(); } } return Frames.reply(id, 508, new byte[0]);
    }

    // ---- battery and signal
    private void state() { if (car == null) return; int bars = -1; if (Build.VERSION.SDK_INT >= 28) try { SignalStrength s = getSystemService(TelephonyManager.class).getSignalStrength(); if (s != null) bars = s.getLevel(); } catch (RuntimeException e) { } send(Frames.STATE, "{\"battery\":" + battery + ",\"signal\":" + bars + "}"); }

    // ---- the next turn
    @Override public void onNotificationPosted(StatusBarNotification n) {
        if (!Maps.APPS.contains(n.getPackageName())) return; Notification a = n.getNotification(); boolean route = n.isOngoing() || Notification.CATEGORY_NAVIGATION.equals(a.category); if (!route || Notification.CATEGORY_TRANSPORT.equals(a.category)) return; mapKey = n.getKey(); String t = Maps.read(this, a); if (Build.PRODUCT.contains("sdk")) android.util.Log.i("AltrozLink", t); if (t.equals(lastTurn)) return; lastTurn = t; send(Frames.TURN, t); }
    @Override public void onNotificationRemoved(StatusBarNotification n) { if (n.getKey().equals(mapKey)) { mapKey = null; lastTurn = ""; send(Frames.TURN, "{\"lines\":[]}"); } }

    // ---- the song, from any music app
    private List<MediaController> active() { try { return sessions.getActiveSessions(new ComponentName(this, Listener.class)); } catch (SecurityException e) { return new ArrayList<>(); } }
    private void choose(List<MediaController> l) { if (l == null) l = new ArrayList<>(); MediaController best = null; for (MediaController m : l) { PlaybackState s = m.getPlaybackState(); if (s != null && s.getState() == PlaybackState.STATE_PLAYING) { best = m; break; } if (best == null && m.getMetadata() != null) best = m; } if (best == null ? player == null : player != null && best.getSessionToken().equals(player.getSessionToken())) { later(); return; } if (player != null) player.unregisterCallback(song); player = best; if (player != null) player.registerCallback(song, main); later(); }
    private void later() { main.removeCallbacks(tellSong); main.postDelayed(tellSong, 180); }
    private static String s(MediaMetadata m, String a, String b) { CharSequence v = m.getText(a); if (v == null || v.length() == 0) v = m.getText(b); return v == null ? "" : v.toString().trim(); }
    private void tellSong() {
        MediaMetadata m = player == null ? null : player.getMetadata(); if (car == null) return; if (m == null) { if (!lastSong.isEmpty()) { lastSong = ""; send(Frames.SONG, "{}"); } return; }
        try { PlaybackState st = player.getPlaybackState(); JSONArray q = new JSONArray(); List<MediaSession.QueueItem> all = player.getQueue(); if (all != null && st != null) { int at = -1; for (int i = 0; i < all.size(); i++) if (all.get(i).getQueueId() == st.getActiveQueueItemId()) at = i; for (int i = at + 1; at >= 0 && i < all.size() && q.length() < 20; i++) { MediaDescription d = all.get(i).getDescription(); if (d.getTitle() != null) q.put(new JSONArray().put(d.getTitle().toString()).put(d.getSubtitle() == null ? "" : d.getSubtitle().toString())); } }
            String o = new JSONObject().put("title", s(m, MediaMetadata.METADATA_KEY_TITLE, MediaMetadata.METADATA_KEY_DISPLAY_TITLE)).put("artist", s(m, MediaMetadata.METADATA_KEY_ARTIST, MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)).put("album", s(m, MediaMetadata.METADATA_KEY_ALBUM, MediaMetadata.METADATA_KEY_ALBUM)).put("length", Math.max(0, m.getLong(MediaMetadata.METADATA_KEY_DURATION))).put("app", player.getPackageName()).put("seek", st != null && (st.getActions() & PlaybackState.ACTION_SEEK_TO) != 0).put("next", q).toString();
            Bitmap b = m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART); if (b == null) b = m.getBitmap(MediaMetadata.METADATA_KEY_ART); if (b == null) b = m.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON); int id = b == null ? 0 : b.getGenerationId(); boolean fresh = !o.equals(lastSong); if (fresh) { lastSong = o; send(Frames.SONG, o); } if (b != null && (fresh || id != coverOf)) { coverOf = id; Bitmap pic = b; Line to = car; if (to != null) fetchers.execute(() -> { try { to.normal(Frames.COVER, jpeg(pic)); } catch (RuntimeException e) { } }); }
        } catch (JSONException e) { }
    }
    /** The app's own cover, square, at most 480 dots across. */
    private static byte[] jpeg(Bitmap b) { int n = Math.min(b.getWidth(), b.getHeight()), to = Math.min(480, n); Bitmap o = Bitmap.createBitmap(to, to, Bitmap.Config.ARGB_8888); if (b.getConfig() == Bitmap.Config.HARDWARE) b = b.copy(Bitmap.Config.ARGB_8888, false); new Canvas(o).drawBitmap(b, new Rect((b.getWidth() - n) / 2, (b.getHeight() - n) / 2, (b.getWidth() + n) / 2, (b.getHeight() + n) / 2), new Rect(0, 0, to, to), new Paint(Paint.FILTER_BITMAP_FLAG)); ByteArrayOutputStream s = new ByteArrayOutputStream(); o.compress(Bitmap.CompressFormat.JPEG, 82, s); return s.toByteArray(); }
}
