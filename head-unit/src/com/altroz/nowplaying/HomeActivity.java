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
    /** The unit can end up with two of these, one as its home page and one as an app; the older one goes. */ private static java.lang.ref.WeakReference<HomeActivity> only;
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); HomeActivity old = only == null ? null : only.get(); if (old != null && old != this && !old.isFinishing()) old.finishAndRemoveTask(); only = new java.lang.ref.WeakReference<>(this); if (b == null && getIntent().hasCategory(Intent.CATEGORY_HOME) && Spoke.taught(this)) offer(0, 900, 8); getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN); Car.begin(this); Obd.begin(this); Guide.of(this).restore(); covers = new Covers(this); Spaces f = spaces = new Spaces(this, desks); f.home.addView(scene = new Scene(this, this::arrived)); f.home.addView(scene.carView); f.home.addView(scene.front); f.home.addView(panel = new HomePanel(this, this)); panel.behind = scene; for (int i = 0; i < 4; i++) f.home.addView(panel.parts[i]); f.dash.addView(dash = new Dash(this, this)); for (Part q : dash.parts) f.dash.addView(q); dash.from = panel; f.addView(panel.parts[4]); f.addView(new HomePanel.Dock(panel)); getWindow().setBackgroundDrawable(null); wave = new HomePanel.Wave(this, this::seek); spotify = new Spotify(this); f.home.addView(wave); f.addView(island = new HomePanel.Island(this)); HomePanel.Loudness loud = new HomePanel.Loudness(this); f.addView(loud); scene.hands = new Scene.Hands() {
            @Override public int volume() { return Volume.shown(HomeActivity.this); } @Override public void volume(int v, boolean done) { Hints.used(Hints.LOUD); Volume.to(HomeActivity.this, v); loud.show(v, done); }
            @Override public void song(int way) { if (controller == null) { island.note(Bar.NEXT, "No phone connected"); return; } island.note(way > 0 ? Bar.NEXT : Bar.PREV, way > 0 ? "Next song" : "Previous song"); HomeActivity.this.on(way > 0 ? HomePanel.FORWARD : HomePanel.BACK); }
            @Override public void toggle() { Hints.used(Hints.PAUSE); if (controller == null) { island.note(Bar.PLAY, "No phone connected"); return; } island.note(panel.on ? Bar.PAUSE : Bar.PLAY, panel.on ? "Paused" : "Playing"); HomeActivity.this.on(HomePanel.TOGGLE); }
        }; dash.hands = scene.hands; net = new PhoneNet(this); f.addView(apps = new AppsPage(this, this)); apps.setVisibility(View.INVISIBLE); f.addView(way = new WayPage(this, this)); way.setVisibility(View.INVISIBLE); setContentView(f); f.addOnLayoutChangeListener((v, l, t, r, bt, a, b1, c, d) -> { float x = (r - l) / 1024f, y = (bt - t) / 600f; put(scene.carView, Scene.X * x, Scene.Y * y, 720 * x, 320 * y); put(wave, 16 * x, 238 * y, 330 * x, 64 * y); put(loud, 500 * x, 420 * y, 360 * x, 72 * y); for (HomePanel.Part q : panel.parts) put(q, q.at.left * x, q.at.top * y, q.at.width() * x, q.at.height() * y); for (Part q : dash.parts) put(q, q.at.left * x, q.at.top * y, q.at.width() * x, q.at.height() * y); });
        handler.postDelayed(() -> { if (!isDestroyed()) listen(); }, 1500); // the link to the phone's assistant is ready before the first tap
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, 1);
    }
    private static void put(View v, float x, float y, float w, float h) { FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) v.getLayoutParams(); int k = Math.round(w), q = Math.round(h); if (p.width != k || p.height != q) { p.width = k; p.height = q; v.post(v::requestLayout); } v.setX(x); v.setY(y); }
    /** The desktops: Drive, Home and Music. */
    private Spaces spaces; private Dash dash; private final Obd.Seen motor = this::motor; /** While two desktops travel, their figures wait, so only finished pictures move. */ private boolean sliding;
    private final Spaces.Host desks = new Spaces.Host() {
        @Override public void leaving() { if (sliding) return; sliding = true; Hints.used(Hints.DESKS); Card.clear(); if (spaces.space() == 0) dash.peek(); dash.hold(true); scene.still(); wave.frozen(true); } @Override public boolean busy() { return apps.getVisibility() == View.VISIBLE || way.getVisibility() == View.VISIBLE; }
        @Override public void arrived(int s) { sliding = false; dash.hold(false); if (panel.space != s) { panel.space = s; panel.parts[4].invalidate(); } if (s == 0) panel.parts[0].invalidate(); scene.run(s == 0 && visible && !busy() && !Calls.covering()); wave.frozen(s != 0); dash.show(s == 1 && visible); }
        @Override public void music() { go(new Intent(HomeActivity.this, MainActivity.class)); handler.postDelayed(() -> { if (visible) spaces.back(); }, 1500); }
    };
    /** Once Home has settled, the other desktop is made ready beside it. */
    private final Runnable beside = () -> { if (!visible) return; if (spaces.space() == 0) dash.peek(); spaces.warm(true); };
    /** News from the car itself: its speed is quicker and steadier than GPS, and works in tunnels. */
    private void motor() {
        if ((demo == null || demoCar) && Obd.fresh()) { fixAt = SystemClock.elapsedRealtime(); Live.speed = Obd.engine.kmh / 3.6f; Loud.at(this, Live.speed); shown(Math.round(Obd.engine.kmh)); } if (sliding) return; dash.refresh(); String a = "", b = ""; if (Drives.trouble()) { a = Obd.engine.hot() ? "Too hot" : "Check engine"; b = "tap to see"; } else if (Engine.has(Obd.engine.average())) { a = String.format(Locale.ENGLISH, "%.1f km/l", Obd.engine.average()); b = "average"; } if (!a.equals(panel.extra)) { panel.extra = a; panel.extraNote = b; panel.invalidate(); }
    }
    private boolean quietCabin, darkCabin, driving;
    /** How calm the pictures are, and whether Joy is offered: only once the car is seen standing still. */
    private void cabin(boolean moving, boolean still) {
        driving = moving;
        quietCabin = ExportDrive.quietNow();
        scene.moving(moving || quietCabin);
        wave.calm(JoyTrip.calm(moving, quietCabin));
        dash.moving = !still;
    }
    private void shown(int v) { if (v < 2) v = 0; cabin(v > 5, v == 0); String s = String.valueOf(v); if (!s.equals(panel.speed)) { panel.speed = s; if (!sliding && spaces.space() == 0) panel.parts[0].invalidate(); } }
    /** A new scene is up: match the shading to it. */
    private void arrived() { String s = scene.now(), k = scene.key(); if (s.isEmpty() || k.equals(lastScene)) return; lastScene = k; panel.scene = s; panel.spot = scene.spot(); panel.invalidate(); }
    @Override protected void onDestroy() { super.onDestroy(); if (voice != null) voice.close(); net.close(); covers.close(); spotify.close(); }
    /** Shared cabin. Never announce the previous driver's trip. */
    private void welcome() {
        if (!visible || quietCabin || Car.calling() || Drive.inReverse() || Live.turn() != null) return;
        scene.welcome();
        Drive.say(JoyTrip.greeting(Calendar.getInstance().get(Calendar.HOUR_OF_DAY)),
                Prefs.on(this, Prefs.DATE) ? "Enjoy the evening, you two" : Weather.rain >= .2f ? "Rain mode" : darkCabin ? "Night mode" : "Drive safely", 4000);
    }
    private final Places spots = new Places(); private String spotDemo;
    private void where(Location l) { if (l.hasAccuracy() && l.getAccuracy() > 500) return; if (spots.moved(l.getLatitude(), l.getLongitude(), Live.speed, SystemClock.elapsedRealtime())) { Prefs.of(this).edit().putString("spot", spots.now()).apply(); look(); } }
    /** Time of day from the sun, weather from the internet. By day, drizzle and heavy rain have their own scenes for each hour; at night the rain falls on the night one. */
    private void look() { String s = demo != null ? demo : Night.scene(place, System.currentTimeMillis()); boolean date = Prefs.on(this, Prefs.DATE); if (date && !s.equals("night")) s = "dusk"; if (Weather.rain >= .2f && !s.equals("night")) s += Weather.rain < .45f ? "wet" : "rain"; darkCabin = s.equals("night"); cabin(driving, !dash.moving); scene.weather(Weather.wind, Weather.rain, Weather.storm && !driving && !quietCabin); scene.show(s, spotDemo != null ? spotDemo : Prefs.on(this, Prefs.PLACES) ? spots.now() : ""); String said = Weather.degrees + Weather.words + Weather.detail + Weather.air + Weather.soon; if (!said.equals(lastWords)) { lastWords = said; panel.invalidate(); } }
    @Override protected void onStart() { super.onStart(); visible = fresh = true; handler.post(() -> fresh = false); Calls.covered = () -> { if (!visible) return; boolean c = Calls.covering(); scene.run(!c && spaces.space() == 0 && !desks.busy()); wave.frozen(c || spaces.space() != 0); }; Spoke.talk = talker; Spoke.word = worder; Card.on(this, () -> !desks.busy() && !sliding && spaces.space() == 0); Hints.page(this, false, true); cabin(driving, demo != null); handler.postDelayed(beside, 3000); Drive.shower = (w, ms) -> island.note(Bar.CAR, w, ms); if (Car.justWoke() && Prefs.on(this, Prefs.HELP)) handler.postDelayed(this::welcome, 900); Phone.begin(this); Live.watch(heard); Obd.watch(motor); Trip.begin(this); String kept = Prefs.of(this).getString("spot", null); if (kept != null) spots.begin(kept); locate(); tick(); if (spaces.space() == 0) { spaces.jump(0); } else desks.arrived(1); connect(); }
    @Override protected void onStop() { super.onStop(); visible = false; Reel.close(this); Card.off(this); if (Spoke.talk == talker) { Spoke.talk = null; Spoke.word = null; } Hints.page(this, false, false); Drive.shower = null; Live.unwatch(heard); Obd.unwatch(motor); Phone.end(this); scene.run(false); dash.show(false); handler.removeCallbacks(beside); spaces.warm(false); if (spaces.space() == 0) spaces.jump(0); handler.removeCallbacks(connect); handler.removeCallbacks(tick); release(); ((LocationManager) getSystemService(LOCATION_SERVICE)).removeUpdates(this); }
    /** Gives the pictures back when the unit runs short of memory; they reload in a moment. */
    @Override public void onTrimMemory(int level) { super.onTrimMemory(level); if (!visible && level >= TRIM_MEMORY_BACKGROUND) scene.free(); }
    @Override public void onRequestPermissionsResult(int c, String[] p, int[] g) { if (visible) locate(); }
    /** The last place, roughly, so weather and sunset still work when GPS is off. */
    private Location remembered() { android.content.SharedPreferences p = Prefs.of(this); if (!p.contains("lat")) return null; Location l = new Location("remembered"); l.setLatitude(p.getFloat("lat", 0)); l.setLongitude(p.getFloat("lon", 0)); return l; }
    private boolean gpsOff; private void gps(boolean on) { gpsOff = !on; panel.gpsOff = !on; if (!on && !Obd.fresh()) { panel.speed = "–"; Live.speed = 0; cabin(false, false); } panel.invalidate(); }
    private void locate() { if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) return; LocationManager m = (LocationManager) getSystemService(LOCATION_SERVICE); if (place == null) place = remembered(); boolean has = m.getAllProviders().contains(LocationManager.GPS_PROVIDER); gps(has && m.isProviderEnabled(LocationManager.GPS_PROVIDER)); if (has) { m.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 0, this); Location l = m.getLastKnownLocation(LocationManager.GPS_PROVIDER); if (l != null) place = l; } }
    /** Something new from the phone: a turn, its battery, or the song with its own cover. */
    private void heard() { Live.Song s = Live.song(panel.title); panel.name = s == null || s.name.equals(s.title) ? "" : s.name; panel.by = s == null ? "" : s.by; if (s != null) { if (s.cover != null && panel.cover != s.cover) { panel.cover = s.cover; exactFor = song; } if (duration <= 0 && s.length > 0) { duration = s.length; place(); } } panel.invalidate(); island.invalidate(); dash.refresh(); }
    private void tick() {
        handler.removeCallbacks(tick); if (!visible) return; Date d = new Date(); String was = panel.clock; panel.clock = hour.format(d); panel.date = day.format(d); net.check(); look();
        // No fix for a while, as in a tunnel: say so rather than claim to stand still, and keep the driving view for another minute. Joy waits for the next fix.
        long since = SystemClock.elapsedRealtime() - fixAt; if (demo == null && !Obd.fresh() && since > 8000 && !panel.speed.equals("–")) { panel.speed = "–"; Live.speed = 0; panel.invalidate(); } if (demo == null && !Obd.fresh() && since > 8000) cabin(driving && since <= 60000, false);
        Weather.ask(this, place, this::look); if (!was.equals(panel.clock)) { panel.invalidate(); dash.refresh(); } handler.postDelayed(tick, Math.min(15000, 60000 - d.getTime() % 60000 + 20));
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
    private void state(PlaybackState s) { last = s; boolean on = s != null && s.getState() == PlaybackState.STATE_PLAYING; if (on != panel.on) { panel.on = on; panel.invalidate(); dash.refresh(); } if (s != null) Car.music(on, controller); place(); }
    private void place() { long ms = last == null ? 0 : last.getPosition(); if (last != null && last.getState() == PlaybackState.STATE_PLAYING && last.getLastPositionUpdateTime() > 0) ms += SystemClock.elapsedRealtime() - last.getLastPositionUpdateTime(); wave.place(Math.max(0, ms), duration, panel.on); }
    /** Spotify's own buttons only act on the phone it belongs to, never on another one that happens to be connected. */
    private boolean mine() { String p = net.address(), owner = getSharedPreferences("MainActivity", MODE_PRIVATE).getString("owner", null); return spotify.linked() && p != null && (owner == null || p.equals(owner)); }
    private void source() { if (!mine() || panel.title.isEmpty()) { panel.spotify = false; return; } int n = song; spotify.load(q -> { if (n != song) return; panel.spotify = q != null && q.current != null && q.current.title != null && q.current.title.equalsIgnoreCase(panel.title); if (panel.spotify) picture(q.current.medium != null ? q.current.medium : q.current.large, true); panel.invalidate(); }); }
    private void seek(float part) { if (duration > 0 && PhoneLink.seek((long) (part * duration))) return; if (!panel.spotify || duration <= 0) { Toast.makeText(this, "Moving within a song needs Spotify and internet", Toast.LENGTH_SHORT).show(); place(); return; } spotify.command("seek?position_ms=" + (long) (part * duration), this::source); }

    @Override public void on(int id) {
        if (dash.own(id)) return; if (id == Screen.NEXT || id == Screen.PREV) { scene.hands.song(id == Screen.NEXT ? 1 : -1); return; } if (id == Screen.PLAY && spaces.space() == 1) { scene.hands.toggle(); return; } if (id == Dash.SONG) id = HomePanel.SONG; if (id == Dash.MIC) id = HomePanel.MIC;
        if (id == HomePanel.TOGGLE || id == Screen.PLAY) { if (controller != null) { Car.hand(); if (panel.on) controller.getTransportControls().pause(); else controller.getTransportControls().play(); } else go(new Intent(this, MainActivity.class)); }
        else if (id == HomePanel.BACK || id == HomePanel.FORWARD) { if (controller != null) { if (id == HomePanel.BACK) controller.getTransportControls().skipToPrevious(); else controller.getTransportControls().skipToNext(); } }
        else if (id == HomePanel.SONG || id == HomePanel.DOCK + 4) go(new Intent(this, MainActivity.class));
        else if (id == HomePanel.MIC) talk();
        else if (id == HomePanel.SPEED) { if (gpsOff && !Obd.fresh()) go(new Intent(android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS)); else { dash.face(Drives.trouble() ? Dash.HEALTH : Dash.DRIVE); spaces.to(1); } }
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
    private final Runnable talker = this::talk; private final java.util.function.IntConsumer worder = k -> { if (k == Spoke.NEXT || k == Spoke.BACK) island.note(k == Spoke.NEXT ? Bar.NEXT : Bar.PREV, k == Spoke.NEXT ? "Next song" : "Previous song"); };
    private void talk() { boolean first = voice == null; listen(); if (voice.state() != Voice.OFF) voice.stop(); else if (first) handler.postDelayed(() -> voice.start(), 400); else voice.start(); }
    private WayPage way; private void close() { if (way.getVisibility() == View.VISIBLE) { way.shut(); way.setVisibility(View.INVISIBLE); } apps.setVisibility(View.INVISIBLE); scene.run(spaces.space() == 0 && visible && !Calls.covering()); wave.setVisibility(View.VISIBLE); }
    @Override public boolean dispatchTouchEvent(MotionEvent e) { Car.touchedAt = SystemClock.elapsedRealtime(); return super.dispatchTouchEvent(e); }
    @Override public void onBackPressed() { if (way.getVisibility() == View.VISIBLE) { if (!way.back()) close(); } else if (apps.getVisibility() == View.VISIBLE) close(); else if (spaces.space() == 1) spaces.to(0); }
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); boolean open = desks.busy(), here = visible && !fresh; close(); demo(i); desk(i, open, here); if (i.getBooleanExtra("way", false)) handler.post(() -> on(HomePanel.DOCK)); }
    /** The unit's Home button: from anywhere it brings Home; pressed again there, the Drive screen, and once more, Home. */
    private void desk(Intent i, boolean open, boolean here) { if (i == null) return; String s = i.getStringExtra("space"); if (s != null) { if (s.equals("drive")) { dash.face(Math.max(0, i.getIntExtra("face", Dash.DRIVE))); if (here) spaces.to(1); else spaces.jump(1); } else if (here) spaces.to(0); else spaces.jump(0); } else if (i.hasCategory(Intent.CATEGORY_HOME) && !open) { Spoke.press(Spoke.MIDDLE); if (Reel.chosen() && !here) { Reel.pick(); boolean back = stay; stay = false; if (back) handler.postDelayed(() -> go(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION)), 60); return; } if (here && Reel.chosen()) { Reel.pick(); return; } Reel.close(); int next = !here ? 0 : spaces.space() == 0 ? 1 : Spoke.taught(this) ? 2 : 0; if (next == 2) { desks.music(); wheelOn = true; return; } if (here) spaces.to(next); else spaces.jump(0); if (Spoke.taught(this)) offer(next, here ? 380 : 200, 8); } }
    /** Shows the short list as soon as this page is really in front. */ private void offer(int s, long wait, int tries) { handler.postDelayed(() -> { if (visible && hasWindowFocus()) Reel.show(this, reel(s)); else if (tries > 0) offer(s, 120, tries - 1); }, wait); }
    /** Tells the music page to show its short list as it opens. */ static boolean wheelOn; /** Only just come to the front. */ private boolean fresh; /** The choice made on the music page belongs there: go back to it. */ static boolean stay;
    private List<Reel.Go> reel(int s) { List<Reel.Go> l = new ArrayList<>(); l.add(s == 0 ? new Reel.Go("Drive", Bar.CAR, () -> { spaces.to(1); handler.postDelayed(() -> { if (visible) Reel.show(this, reel(1)); }, 380); }) : new Reel.Go("Music", Bar.DISC, () -> { wheelOn = true; desks.music(); })); if (s == 1) { String[] f = {"Drive figures", "Trip", "Health", "Sport"}; for (int i = 0; i < 4; i++) { int k = i; l.add(new Reel.Go(f[i], i == 0 ? Bar.CAR : Bar.CHART, () -> dash.face(k))); } } l.addAll(Spoke.common(this, w -> island.note(Bar.CAR, w, 2600))); if (s == 0) l.add(new Reel.Go("Where to", Bar.FIND, () -> on(HomePanel.DOCK))); return l; }
    /** Only on a simulated device: shows a chosen hour, weather, turn or speed, for checking the screens. */
    private String demo; private boolean demoCar; private void demo(Intent i) {
        if (Build.PRODUCT.contains("sdk") && i != null && i.hasExtra("call")) Calls.pretend(this, i.getStringExtra("call")); if (!Build.PRODUCT.contains("sdk") || i == null || !i.hasExtra("hour")) return; demoCar = i.getBooleanExtra("car", false); demo = i.getStringExtra("hour"); spotDemo = i.getStringExtra("spot"); Weather.degrees = "24°"; Weather.words = i.getStringExtra("words") == null ? "Clear" : i.getStringExtra("words"); Weather.detail = "Wind 12 km/h NW"; Weather.rain = i.getFloatExtra("rain", 0); Weather.wind = i.getFloatExtra("wind", 6); Weather.storm = i.getBooleanExtra("storm", false); Weather.soon = i.getIntExtra("soon", 0); Weather.air = "Air moderate"; Weather.airColor = 0xFFFFD45E;
        Live.power(i.getIntExtra("battery", 82), 3, true); String t = i.getStringExtra("turn"); Live.turn(t == null ? null : Turns.read(t.replace('_', ' ').split(";"))); panel.title = "Lyrics Test"; panel.artist = "Someone Singing"; panel.on = true; duration = 214000; wave.place(74000, duration, true); int v = i.getIntExtra("speed", 0); panel.speed = "" + v; fixAt = SystemClock.elapsedRealtime() + 600000; cabin(v > 5, v < 2); lastWords = ""; look(); heard();
    }
    /** Opens an app by its package, or by a word in its name. */
    private void app(String pack, String word) {
        PackageManager m = getPackageManager(); Intent i = pack == null ? null : m.getLaunchIntentForPackage(pack);
        if (i == null) for (ResolveInfo x : m.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) if (x.loadLabel(m).toString().toLowerCase(Locale.ROOT).contains(word) || x.activityInfo.packageName.contains(word)) { i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(new ComponentName(x.activityInfo.packageName, x.activityInfo.name)); break; }
        if (i == null) Toast.makeText(this, "No " + word + " app found", Toast.LENGTH_SHORT).show(); else go(i);
    }
    private void go(Intent i) { try { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (ActivityNotFoundException | SecurityException e) { Toast.makeText(this, "That app wouldn't open", Toast.LENGTH_SHORT).show(); } }

    @Override public void onLocationChanged(Location l) { if (demo != null) return; if (place == null || Math.abs(place.getLatitude() - keptLat) > .05 || keptLat == 0) { keptLat = l.getLatitude(); Prefs.of(this).edit().putFloat("lat", Math.round(l.getLatitude() * 10) / 10f).putFloat("lon", Math.round(l.getLongitude() * 10) / 10f).apply(); } place = l; fixAt = SystemClock.elapsedRealtime(); Trip.at(this, l); Usual.at(this, l); Live.speed = Live.speed(l); Obd.gps(Live.speed); Loud.at(this, Live.speed); Drive.at(this, l, Live.speed); where(l); if (!panel.heading.equals(Drive.heading())) { panel.heading = Drive.heading(); panel.invalidate(); } Guide.of(this).limit(l, n -> { if (panel.limit != n) { panel.limit = n; panel.invalidate(); } }); shown(Math.round(Live.speed * 3.6f)); }
    private double keptLat;
    @Override public void onStatusChanged(String p, int s, Bundle b) { } @Override public void onProviderEnabled(String p) { gps(true); } @Override public void onProviderDisabled(String p) { gps(false); }
}
