package com.altroz.nowplaying;

import android.*;
import android.app.Activity;
import android.content.*;
import android.content.pm.*;
import android.graphics.Bitmap;
import android.location.*;
import android.media.*;
import android.media.browse.MediaBrowser;
import android.media.session.*;
import android.os.*;
import android.view.*;
import android.widget.FrameLayout;
import android.widget.Toast;
import java.text.SimpleDateFormat;
import java.util.*;

/** The car's home screen: your Altroz, the song, the trip and six shortcuts. */
public class HomeActivity extends Activity implements Base.Tap, LocationListener {
    private final Handler handler = new Handler(); private final Runnable connect = this::connect, tick = this::tick;
    private Scene scene; private HomePanel panel; private HomePanel.Wave wave; private HomePanel.Island island; private final Live.Seen heard = this::heard; private Spotify spotify; private PlaybackState last; private int exactFor = -1; private long duration; private PhoneNet net; private String lastScene = "", lastWords = ""; private AppsPage apps; private SimpleDateFormat hour = new SimpleDateFormat("h:mm a", Locale.ENGLISH), day = new SimpleDateFormat("EEEE, d MMMM", Locale.ENGLISH); private Covers covers; private MediaBrowser browser; private MediaController controller; private Location place; private boolean visible; private int song; private long fixAt;
    private final MediaController.Callback updates = new MediaController.Callback() {
        @Override public void onMetadataChanged(MediaMetadata m) { track(m); } @Override public void onPlaybackStateChanged(PlaybackState s) { state(s); } @Override public void onSessionDestroyed() { retry(); }
    };
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN); Car.begin(this); Guide.of(this).restore(); covers = new Covers(this); FrameLayout f = new FrameLayout(this); f.addView(scene = new Scene(this, this::arrived)); f.addView(panel = new HomePanel(this, this)); panel.behind = scene; for (HomePanel.Part q : panel.parts) f.addView(q); getWindow().setBackgroundDrawable(null); wave = new HomePanel.Wave(this, this::seek); spotify = new Spotify(this); f.addView(wave); f.addView(island = new HomePanel.Island(this)); HomePanel.Loudness loud = new HomePanel.Loudness(this); f.addView(loud); scene.hands = new Scene.Hands() {
            @Override public int volume() { return Volume.shown(HomeActivity.this); } @Override public void volume(int v, boolean done) { Volume.to(HomeActivity.this, v); loud.show(v, done); }
            @Override public void song(int way) { if (controller == null) { island.note(Bar.NEXT, "No phone connected"); return; } island.note(way > 0 ? Bar.NEXT : Bar.PREV, way > 0 ? "Next song" : "Previous song"); HomeActivity.this.on(way > 0 ? HomePanel.FORWARD : HomePanel.BACK); }
            @Override public void toggle() { if (controller == null) { island.note(Bar.PLAY, "No phone connected"); return; } island.note(panel.on ? Bar.PAUSE : Bar.PLAY, panel.on ? "Paused" : "Playing"); HomeActivity.this.on(HomePanel.TOGGLE); }
        }; net = new PhoneNet(this); f.addView(apps = new AppsPage(this, this)); apps.setVisibility(View.INVISIBLE); f.addView(way = new WayPage(this, this)); way.setVisibility(View.INVISIBLE); setContentView(f); f.addOnLayoutChangeListener((v, l, t, r, bt, a, b1, c, d) -> { float x = (r - l) / 1024f, y = (bt - t) / 600f; put(wave, 16 * x, 238 * y, 330 * x, 64 * y); put(loud, 500 * x, 420 * y, 360 * x, 72 * y); for (HomePanel.Part q : panel.parts) put(q, q.at.left * x, q.at.top * y, q.at.width() * x, q.at.height() * y); });
        handler.postDelayed(() -> { if (!isDestroyed()) listen(); }, 1500); // the link to the phone's assistant is ready before the first tap
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, 1);
    }
    private static void put(View v, float x, float y, float w, float h) { FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) v.getLayoutParams(); int k = Math.round(w), q = Math.round(h); if (p.width != k || p.height != q) { p.width = k; p.height = q; v.post(v::requestLayout); } v.setX(x); v.setY(y); }
    /** A new scene is up: match the shading to it. */
    private void arrived() { String s = scene.now(); if (s.isEmpty() || s.equals(lastScene)) return; lastScene = s; panel.scene = s; panel.invalidate(); }
    @Override protected void onDestroy() { super.onDestroy(); if (voice != null) voice.close(); net.close(); covers.close(); spotify.close(); }
    /** Time of day from the sun, weather from the internet. By day, drizzle and heavy rain have their own scenes for each hour; at night the rain falls on the night one. */
    private void look() { String s = demo != null ? demo : Night.scene(place, System.currentTimeMillis()); if (Weather.rain >= .2f && !s.equals("night")) s += Weather.rain < .45f ? "wet" : "rain"; scene.weather(Weather.wind, Weather.rain, Weather.storm); scene.show(s); String said = Weather.degrees + Weather.words + Weather.detail + Weather.air + Weather.soon; if (!said.equals(lastWords)) { lastWords = said; panel.invalidate(); } }
    @Override protected void onStart() { super.onStart(); visible = true; Phone.begin(this); Live.watch(heard); Trip.begin(this); locate(); tick(); scene.run(true); connect(); }
    @Override protected void onStop() { super.onStop(); visible = false; Live.unwatch(heard); Phone.end(this); scene.run(false); handler.removeCallbacks(connect); handler.removeCallbacks(tick); release(); ((LocationManager) getSystemService(LOCATION_SERVICE)).removeUpdates(this); }
    /** Gives the pictures back when the unit runs short of memory; they reload in a moment. */
    @Override public void onTrimMemory(int level) { super.onTrimMemory(level); if (!visible && level >= TRIM_MEMORY_BACKGROUND) scene.free(); }
    @Override public void onRequestPermissionsResult(int c, String[] p, int[] g) { if (visible) locate(); }
    /** The last place, roughly, so weather and sunset still work when GPS is off. */
    private Location remembered() { android.content.SharedPreferences p = Prefs.of(this); if (!p.contains("lat")) return null; Location l = new Location("remembered"); l.setLatitude(p.getFloat("lat", 0)); l.setLongitude(p.getFloat("lon", 0)); return l; }
    private boolean gpsOff; private void gps(boolean on) { gpsOff = !on; panel.gpsOff = !on; if (!on) { panel.speed = "–"; Live.speed = 0; scene.moving(false); wave.calm(false); } panel.invalidate(); }
    private void locate() { if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) return; LocationManager m = (LocationManager) getSystemService(LOCATION_SERVICE); if (place == null) place = remembered(); boolean has = m.getAllProviders().contains(LocationManager.GPS_PROVIDER); gps(has && m.isProviderEnabled(LocationManager.GPS_PROVIDER)); if (has) { m.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 0, this); Location l = m.getLastKnownLocation(LocationManager.GPS_PROVIDER); if (l != null) place = l; } }
    /** Something new from the phone: a turn, its battery, or the song with its own cover. */
    private void heard() { Live.Song s = Live.song(panel.title); panel.name = s == null || s.name.equals(s.title) ? "" : s.name; panel.by = s == null ? "" : s.by; if (s != null) { if (s.cover != null && panel.cover != s.cover) { panel.cover = s.cover; exactFor = song; } if (duration <= 0 && s.length > 0) { duration = s.length; place(); } } panel.invalidate(); island.invalidate(); }
    private void tick() {
        handler.removeCallbacks(tick); if (!visible) return; Date d = new Date(); String was = panel.clock; panel.clock = hour.format(d); panel.date = day.format(d); net.check(); look();
        // No fix for a while, as in a tunnel: say so rather than claim to stand still, and keep the driving view for another minute.
        long since = SystemClock.elapsedRealtime() - fixAt; if (demo == null && since > 8000 && !panel.speed.equals("–")) { panel.speed = "–"; Live.speed = 0; panel.invalidate(); } if (demo == null && since > 60000) { scene.moving(false); wave.calm(false); }
        Weather.ask(this, place, this::look); if (!was.equals(panel.clock)) panel.invalidate(); handler.postDelayed(tick, Math.min(15000, 60000 - d.getTime() % 60000 + 20));
    }

    private void connect() {
        handler.removeCallbacks(connect); if (!visible) return; release();
        browser = new MediaBrowser(this, Phone.player(), new MediaBrowser.ConnectionCallback() {
            @Override public void onConnected() { if (browser == null) return; controller = new MediaController(HomeActivity.this, browser.getSessionToken()); controller.registerCallback(updates); track(controller.getMetadata()); state(controller.getPlaybackState()); }
            @Override public void onConnectionSuspended() { retry(); } @Override public void onConnectionFailed() { retry(); }
        }, null);
        try { browser.connect(); } catch (IllegalStateException e) { retry(); }
    }
    private void retry() { if (demo == null) { track(null); state(null); } handler.removeCallbacks(connect); if (visible) handler.postDelayed(connect, 4000); }
    private void release() { if (controller != null) { controller.unregisterCallback(updates); controller = null; } if (browser != null) { browser.disconnect(); browser = null; } }
    private static String s(MediaMetadata m, String k) { String v = m == null ? null : m.getString(k); return v == null ? "" : v.trim(); }
    private void track(MediaMetadata m) {
        duration = m == null ? 0 : Math.max(0, m.getLong(MediaMetadata.METADATA_KEY_DURATION)); if (duration <= 0 && Live.song != null && Live.song.title.equalsIgnoreCase(s(m, MediaMetadata.METADATA_KEY_TITLE))) duration = Live.song.length; place(); String t = s(m, MediaMetadata.METADATA_KEY_TITLE), a = s(m, MediaMetadata.METADATA_KEY_ARTIST); if (t.equals(panel.title) && a.equals(panel.artist)) return; panel.title = t; panel.artist = a; panel.cover = null; int n = ++song; heard(); source(); panel.invalidate(); if (t.isEmpty()) return;
        // The helper app sends the player's own cover; look one up only if none has come.
        handler.postDelayed(() -> { if (n == song && panel.cover == null) covers.song(panel.name.isEmpty() ? t : panel.name, panel.name.isEmpty() ? a : panel.by, u -> { if (n == song && exactFor != n) picture(u, false); }); }, Live.helper ? 2500 : 0);
    }
    /** Spotify's own cover is the exact one, so it wins; the search by title and artist fills in when Spotify cannot be asked. */
    private void picture(String url, boolean exact) { int n = song; if (url == null || !exact && exactFor == n) return; if (exact) { if (exactFor == n) return; exactFor = n; } covers.image(url, 150, 0, (Bitmap b) -> { if (n != song || b == null || !exact && exactFor == n && panel.cover != null) return; panel.cover = b; panel.invalidate(); }); }
    private void state(PlaybackState s) { last = s; boolean on = s != null && s.getState() == PlaybackState.STATE_PLAYING; if (on != panel.on) { panel.on = on; panel.invalidate(); } place(); }
    private void place() { long ms = last == null ? 0 : last.getPosition(); if (last != null && last.getState() == PlaybackState.STATE_PLAYING && last.getLastPositionUpdateTime() > 0) ms += SystemClock.elapsedRealtime() - last.getLastPositionUpdateTime(); wave.place(Math.max(0, ms), duration, panel.on); }
    /** Spotify's own buttons only act on the phone it belongs to, never on another one that happens to be connected. */
    private boolean mine() { String p = net.address(), owner = getSharedPreferences("MainActivity", MODE_PRIVATE).getString("owner", null); return spotify.linked() && p != null && (owner == null || p.equals(owner)); }
    private void source() { if (!mine() || panel.title.isEmpty()) { panel.spotify = false; return; } int n = song; spotify.load(q -> { if (n != song) return; panel.spotify = q != null && q.current != null && q.current.title != null && q.current.title.equalsIgnoreCase(panel.title); if (panel.spotify) picture(q.current.medium != null ? q.current.medium : q.current.large, true); panel.invalidate(); }); }
    private void seek(float part) { if (duration > 0 && PhoneLink.seek((long) (part * duration))) return; if (!panel.spotify || duration <= 0) { Toast.makeText(this, "Moving within a song needs Spotify and internet", Toast.LENGTH_SHORT).show(); place(); return; } spotify.command("seek?position_ms=" + (long) (part * duration), this::source); }

    @Override public void on(int id) {
        if (id == HomePanel.TOGGLE || id == Screen.PLAY) { if (controller != null) { if (panel.on) controller.getTransportControls().pause(); else controller.getTransportControls().play(); } else go(new Intent(this, MainActivity.class)); }
        else if (id == HomePanel.BACK || id == HomePanel.FORWARD) { if (controller != null) { if (id == HomePanel.BACK) controller.getTransportControls().skipToPrevious(); else controller.getTransportControls().skipToNext(); } }
        else if (id == HomePanel.SONG || id == HomePanel.DOCK + 4) go(new Intent(this, MainActivity.class));
        else if (id == HomePanel.MIC) talk();
        else if (id == HomePanel.SPEED) { if (gpsOff) go(new Intent(android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS)); }
        else if (id == HomePanel.DOCK) { way.moving = Live.speed > 2; way.open(); way.setVisibility(View.VISIBLE); scene.run(false); wave.setVisibility(View.INVISIBLE); }
        else if (id == HomePanel.DOCK + 1) app("com.android.fmradio", "radio");
        else if (id == HomePanel.DOCK + 2) app("com.autochips.bluetooth", "bluetooth");
        else if (id == HomePanel.DOCK + 3) { apps.load(); apps.setVisibility(View.VISIBLE); scene.run(false); wave.setVisibility(View.INVISIBLE); }
        else if (id == HomePanel.DOCK + 5) app("com.xyauto.Settings", "setting");
        else if (id == AppsPage.CLOSE || id == WayPage.CLOSE) close(); else if (id >= AppsPage.APP) { ComponentName c = apps.at(id); if (c != null) go(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(c)); }
    }
    /** Wakes the connected phone's assistant: Siri on an iPhone, Google Assistant on an Android phone. A second tap stops it. */
    private Voice voice; private void listen() {
        if (voice == null) voice = new Voice(this, s -> { String who = Live.helper ? "Google Assistant" : mine() ? "Siri" : "Your phone"; island.voice(s == Voice.ASKING ? "Asking your phone" : s == Voice.LISTENING ? who + " is listening" : null); if (s == Voice.FAILED) Toast.makeText(this, "Your phone's assistant didn't answer", Toast.LENGTH_SHORT).show(); });
    }
    private void talk() { boolean first = voice == null; listen(); if (voice.state() != Voice.OFF) voice.stop(); else if (first) handler.postDelayed(() -> voice.start(), 400); else voice.start(); }
    private WayPage way; private void close() { if (way.getVisibility() == View.VISIBLE) { way.shut(); way.setVisibility(View.INVISIBLE); } apps.setVisibility(View.INVISIBLE); scene.run(true); wave.setVisibility(View.VISIBLE); }
    @Override public boolean dispatchTouchEvent(MotionEvent e) { Car.touchedAt = SystemClock.elapsedRealtime(); return super.dispatchTouchEvent(e); }
    @Override public void onBackPressed() { if (way.getVisibility() == View.VISIBLE) { if (!way.back()) close(); } else if (apps.getVisibility() == View.VISIBLE) close(); }
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); close(); demo(i); if (i.getBooleanExtra("way", false)) handler.post(() -> on(HomePanel.DOCK)); }
    /** Only on a simulated device: shows a chosen hour, weather, turn or speed, for checking the screens. */
    private String demo; private void demo(Intent i) {
        if (!Build.PRODUCT.contains("sdk") || i == null || !i.hasExtra("hour")) return; demo = i.getStringExtra("hour"); Weather.degrees = "24°"; Weather.words = i.getStringExtra("words") == null ? "Clear" : i.getStringExtra("words"); Weather.detail = "Wind 12 km/h NW"; Weather.rain = i.getFloatExtra("rain", 0); Weather.wind = i.getFloatExtra("wind", 6); Weather.storm = i.getBooleanExtra("storm", false); Weather.soon = i.getIntExtra("soon", 0); Weather.air = "Air moderate"; Weather.airColor = 0xFFFFD45E;
        Live.power(i.getIntExtra("battery", 82), 3, true); String t = i.getStringExtra("turn"); Live.turn(t == null ? null : Turns.read(t.replace('_', ' ').split(";"))); panel.title = "Lyrics Test"; panel.artist = "Someone Singing"; panel.on = true; duration = 214000; wave.place(74000, duration, true); int v = i.getIntExtra("speed", 0); panel.speed = "" + v; fixAt = SystemClock.elapsedRealtime() + 600000; scene.moving(v > 5); wave.calm(v > 5); lastWords = ""; look(); heard();
    }
    /** Opens an app by its package, or by a word in its name. */
    private void app(String pack, String word) {
        PackageManager m = getPackageManager(); Intent i = pack == null ? null : m.getLaunchIntentForPackage(pack);
        if (i == null) for (ResolveInfo x : m.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) if (x.loadLabel(m).toString().toLowerCase(Locale.ROOT).contains(word) || x.activityInfo.packageName.contains(word)) { i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(new ComponentName(x.activityInfo.packageName, x.activityInfo.name)); break; }
        if (i == null) Toast.makeText(this, "No " + word + " app found", Toast.LENGTH_SHORT).show(); else go(i);
    }
    private void go(Intent i) { try { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (ActivityNotFoundException | SecurityException e) { Toast.makeText(this, "That app wouldn't open", Toast.LENGTH_SHORT).show(); } }

    @Override public void onLocationChanged(Location l) { if (demo != null) return; if (place == null || Math.abs(place.getLatitude() - keptLat) > .05 || keptLat == 0) { keptLat = l.getLatitude(); Prefs.of(this).edit().putFloat("lat", Math.round(l.getLatitude() * 10) / 10f).putFloat("lon", Math.round(l.getLongitude() * 10) / 10f).apply(); } place = l; fixAt = SystemClock.elapsedRealtime(); Trip.at(this, l); Live.speed = Live.speed(l); int v = Math.round(Live.speed * 3.6f); if (v < 2) v = 0; scene.moving(v > 5); wave.calm(v > 5); String s = String.valueOf(v); if (!s.equals(panel.speed)) { panel.speed = s; panel.invalidate(); } }
    private double keptLat;
    @Override public void onStatusChanged(String p, int s, Bundle b) { } @Override public void onProviderEnabled(String p) { gps(true); } @Override public void onProviderDisabled(String p) { gps(false); }
}
