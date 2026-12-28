package com.altroz.nowplaying;

import android.Manifest;
import android.app.Activity;
import android.content.*;
import android.bluetooth.*;
import android.content.pm.PackageManager;
import android.net.*;
import android.graphics.*;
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
import org.json.*;

/** Shows and controls what the phone plays over Bluetooth. Stops all work when off screen. */
public class MainActivity extends Activity implements Base.Tap, LocationListener {
    private final Handler handler = new Handler();
    private final Runnable connect = this::connect, tick = this::tick, sing = this::sing;
    private Screen screen; private PlayerPage player; private CalmPage calm; private boolean online = true; private BluetoothProfile sink; private String owner; private Pages pages; private Shelf shelf; private Island island; private float sx, sy; private long touchedAt, songAt; private View shade; private boolean stored, dim; private long playBy; static boolean inFront, playingNow; static long leftAt = -10000, playedAt = -20000; private Covers covers; private Spotify spotify; private Spotify.Now queue; private final List<Screen.Row> history = new ArrayList<>(); private final Runnable poll = this::loadQueue; private Sheet sheet; private Lane lane; private Choice choice; private Progress wave; private Lyrics lyrics; private Tether tether; private long jumped; private Voice voice; private VoicePage voicePage;
    private MediaBrowser browser; private MediaController controller; private PlaybackState state;
    private long duration; private int song; private float k = 1; private boolean visible;

    private final MediaController.Callback updates = new MediaController.Callback() {
        @Override public void onMetadataChanged(MediaMetadata m) { track(m); }
        @Override public void onPlaybackStateChanged(PlaybackState s) { state(s); }
        @Override public void onSessionDestroyed() { retry(); }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); Car.begin(this); getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN); covers = new Covers(this); demo = Demo.allowed() && getIntent().hasExtra(Demo.EXTRA); spotify = demo ? new Demo(this) : new Spotify(this); lyrics = new Lyrics(this); tether = new Tether(this);
        Point s = new Point(); getWindowManager().getDefaultDisplay().getRealSize(s); sx = s.x / 1024f; sy = s.y / 600f; k = Math.min(sx, sy);
        FrameLayout f = new FrameLayout(this);
        root = f; screen = new Screen(this, this); screen.k = k; Dial.prepare(k); place(screen.back, screen.back.at); place(screen.still.base, screen.still.base.at); place(screen.still.veil, screen.still.veil.at); place(screen.still.front, screen.still.front.at); place(screen.words, screen.words.at); place(screen.deck, screen.deck.at);
        wave = new Progress(this); add(f, wave, (int) Bar.LINE - Progress.SIDE, (int) Bar.TOP - Progress.OVER, (int) Bar.LINE_W + 2 * Progress.SIDE, (int) Bar.HIGH + 2 * Progress.OVER, sx, sy); place(screen.knob, screen.knob.at()); add(f, screen.dial, Skin.LEFT, 0, 1024 - Skin.LEFT, Skin.FOOT, sx, sy); place(screen.still.dial, new Rect((int) Still.COVER.left, (int) Still.COVER.top, (int) Still.COVER.right, (int) Still.COVER.bottom)); f.addView(screen);
        lane = new Lane(this, screen.body, screen.head, new Listed()); lane.setVisibility(View.INVISIBLE);
        sheet = new Sheet(this, this, screen, lane); sheet.setVisibility(View.INVISIBLE); f.addView(sheet); place(lane, new Rect(Lane.LEFT, 0, Lane.LEFT + Lane.WIDE, 600));
        calm = new CalmPage(this, this); calm.setVisibility(View.INVISIBLE); f.addView(calm);
        player = new PlayerPage(this, this); player.setVisibility(View.INVISIBLE); f.addView(player); add(f, player.dial, 44, 50, 500, 500, sx, sy);
        shelf = new Shelf(this, spotify, covers, lyrics, this::calm); pages = new Pages(this, f, this, screen, spotify, covers, shelf, new Host());
        island = new Island(this, screen); place(island.glow, island.glow.at); place(island.pill, island.pill.at);
        choice = new Choice(this, this); f.addView(choice);
        voicePage = new VoicePage(this, this); voicePage.setVisibility(View.INVISIBLE); f.addView(voicePage); voice = new Voice(this, this::voice);
        shade = new View(this); shade.setBackgroundColor(0x40000000); shade.setVisibility(View.INVISIBLE); f.addView(shade);
        setContentView(f); getWindow().setBackgroundDrawable(null);
        loadHistory(); last(); owner = getPreferences(MODE_PRIVATE).getString("owner", null);
        BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter();
        if (a != null) a.getProfileProxy(this, new BluetoothProfile.ServiceListener() {
            @Override public void onServiceConnected(int i, BluetoothProfile b) { sink = b; }
            @Override public void onServiceDisconnected(int i) { sink = null; }
        }, 11 /* A2DP_SINK: phones playing to this unit */);
        getSystemService(ConnectivityManager.class).registerDefaultNetworkCallback(net, handler);
    }
    private final ConnectivityManager.NetworkCallback net = new ConnectivityManager.NetworkCallback() {
        @Override public void onCapabilitiesChanged(Network n, NetworkCapabilities c) { online(c.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)); }
        @Override public void onLost(Network n) { online(false); }
    };
    private void online(boolean on) {
        if (demo) on = true; if (on == online) return; online = on;
        if (!on) { screen.unlook(); queue = null; screen.linked = player.linked = false; who(); player.invalidate(); showNext(); }
        else if (!screen.title.isEmpty() && mine != null) { if (spotifyPhone()) loadQueue(); else if (screen.cover == null) look(song, mine); if (!screen.lyricsOn()) words(song); }
        base();
    }
    /** True when covers and lyrics can be fetched: over the unit's own internet, or by the helper app on an Android phone. */
    private boolean can() { return online || PhoneLink.ready(); }
    /** The normal page stays as long as something can be fetched, or this song's cover is there; only then the sunset page takes over. */
    private boolean rich() { return can() || stored || screen.cover != null; }
    private void base() { boolean page = pageOpen() && !sliding, rich = rich(); calm.setVisibility(!page && !rich ? View.VISIBLE : View.INVISIBLE); screen.setVisibility(!page && rich ? View.VISIBLE : View.INVISIBLE); wave.setVisibility(!page && rich ? View.VISIBLE : View.INVISIBLE); island.always(!page && rich); look(); }

    /** Puts a finished song on every page at once. */
    private void adopt(Skin s) {
        if (s != null && !s.up) s.raise(null); screen.setSkin(s); player.setSkin(s); look(); base(); redraw(); if (s != null) Prefs.of(this).edit().putInt("lastPage", s.bg).putInt("lastAccent", s.accent).apply();
    }
    private boolean deep() { return Look.rich(this); }
    private boolean old;
    /** The first thing seen after starting: the last song in its colours, until the phone says what it plays. */
    private void last() {
        if (history.isEmpty()) return; Screen.Row h = history.get(0); old = true; screen.title = player.title = calm.title = h.title; screen.artist = player.artist = calm.artist = h.artist; screen.bg = Prefs.num(this, "lastPage", screen.bg); screen.accent = Prefs.num(this, "lastAccent", screen.accent); screen.paint(); look(); final int now = song;
        if (h.url != null) covers.now(h.url, k, deep(), b -> { if (now != song || screen.skin != null || covers == null) return; if (b != null) adopt(b); else covers.kept(h.title, h.artist, u -> { if (u != null && covers != null) covers.now(u, k(), deep(), x -> { if (now == song && x != null && screen.skin == null) adopt(x); }); }); });
    }
    private final Live.Seen seen = this::seen; private Bitmap brought; private boolean helped; private List<String> nextNames = new ArrayList<>();
    /** The helper app's own word on this song, or null. */
    private Live.Song help() { return Live.helper ? Live.song(screen.title) : null; }
    /** Hides what cannot work for the phone that is connected, and says whether its songs can be moved along. */
    private void who() {
        Live.Song s = help(); boolean guest = phone() != null && !spotifyPhone(); if (guest != screen.guest) { screen.guest(guest); player.guest(guest); wave.wide(screen.lineW); FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) wave.getLayoutParams(); p.width = Math.round((screen.lineW + 2 * Progress.SIDE) * sx); wave.setLayoutParams(p); if (guest && pages.open() && pages.settings.getVisibility() != View.VISIBLE) show(null); screen.invalidate(); if (sheet.getVisibility() == View.VISIBLE) sheet.invalidate(); }
        screen.movable = player.movable = screen.linked || s != null && s.canSeek; player.source = guest && s != null ? s.app : "";
    }
    /** Something the phone tells the car has changed. */
    private void seen() {
        who(); island.invalidate(); if (Live.helper != helped) { helped = Live.helper; if (helped && mine != null) { if (screen.cover == null) look(song, mine); if (!screen.lyricsOn()) words(song); } base(); }
        Live.Song s = help(); if (s == null) { if (!nextNames.isEmpty()) { nextNames = new ArrayList<>(); showNext(); redraw(); } return; } if (duration <= 0 && s.length > 0) { duration = s.length; progress(); }
        if (!s.name.isEmpty() && (!s.name.equals(screen.name()) || !s.by.equals(screen.singer()))) {
            screen.shown = s.name; screen.by = s.by; player.title = calm.title = s.name; player.artist = calm.artist = s.by; if (mine != null) { mine.title = s.name; mine.artist = s.by; saveHistory(); } if (!screen.lyricsOn()) words(song); player.invalidate(); calm.invalidate(); redraw();
        }
        if (s.cover != null && s.cover != brought) { final Bitmap b = brought = s.cover; final int now = song; covers.now(b, k, deep(), x -> { if (now == song && x != null && brought == b) adopt(x); }); }
        List<String> names = new ArrayList<>(); for (String[] n : s.next) names.add(n[0] + "|" + n[1]); if (!names.equals(nextNames)) { nextNames = names; showNext(); redraw(); }
    }
    private BluetoothDevice device() { try { List<BluetoothDevice> d = sink == null ? null : sink.getConnectedDevices(); return d == null || d.isEmpty() ? null : d.get(0); } catch (RuntimeException e) { return null; } }
    private String phone() { BluetoothDevice d = device(); return d == null ? null : d.getAddress(); }
    /** False when a different phone from the one linked to Spotify is connected, so its owner's music is left alone. */
    private boolean spotifyPhone() { String p = phone(); return spotify.linked() && (owner == null || p == null || p.equals(owner)); }
    private boolean demo; private FrameLayout root;
    private void place(View v, Rect r) { add(root, v, r.left, r.top, r.width(), r.height(), sx, sy); }
    private void add(FrameLayout f, View v, int x, int y, int w, int h, float sx, float sy) {
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(Math.round(w * sx), Math.round(h * sy)); p.leftMargin = Math.round(x * sx); p.topMargin = Math.round(y * sy); f.addView(v, p);
    }

    @Override protected void onStart() {
        super.onStart(); Card.on(this, () -> !pages.open() && player.getVisibility() != View.VISIBLE && sheet.getVisibility() != View.VISIBLE && calm.getVisibility() != View.VISIBLE); Hints.page(this, true, true); Spoke.talk = talker; Spoke.word = null; if (HomeActivity.wheelOn) { HomeActivity.wheelOn = false; handler.postDelayed(() -> { if (visible) Reel.show(this, reel()); }, 350); } handler.removeCallbacks(afar); Phone.begin(this); Live.watch(seen); Obd.begin(this); Obd.watch(motor); island.awake(true); visible = inFront = true; byCar(getIntent()); tick(); handler.postDelayed(poll, 500); if (Prefs.on(this, Prefs.AHEAD)) shelf.start();
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            LocationManager m = getSystemService(LocationManager.class);
            if (m.getAllProviders().contains(LocationManager.GPS_PROVIDER)) m.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 0, this);
        }
        Intent i = getIntent(); if (demo) { if (screen.title.isEmpty() || old) says(Demo.song(0)); final String to = i.getStringExtra(Demo.EXTRA); handler.postDelayed(() -> demoPage(to), 900); return; }
        if (i.hasExtra("sample_title")) {
            track(new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE, i.getStringExtra("sample_title")).putString(MediaMetadata.METADATA_KEY_ARTIST, i.getStringExtra("sample_artist"))
                    .putString(MediaMetadata.METADATA_KEY_ALBUM, i.getStringExtra("sample_album")).putLong(MediaMetadata.METADATA_KEY_DURATION, i.getLongExtra("sample_ms", 184000)).build());
            state(new PlaybackState.Builder().setState(PlaybackState.STATE_PLAYING, 84000, 1).build());
            if (i.getBooleanExtra("sample_offline", false)) handler.postDelayed(() -> online(false), 800);
        } else connect();
    }
    /** Stands in for the phone: reports a song as playing. */
    private void says(Spotify.Song s) { Demo.plays(s.title); track(new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE, s.title).putString(MediaMetadata.METADATA_KEY_ARTIST, s.artist).putString(MediaMetadata.METADATA_KEY_ALBUM, s.album).putLong(MediaMetadata.METADATA_KEY_DURATION, s.ms).build()); state(new PlaybackState.Builder().setState(PlaybackState.STATE_PLAYING, 0, 1).build()); }
    /** Opens a page by its name, on the simulated device only. */
    private void demoPage(String to) {
        if (to == null) return; if (to.startsWith("song")) { says(Demo.song(Integer.parseInt(to.substring(4)))); return; } if (to.equals("break")) { Drive.say("Time for a break?", "2 hours at the wheel", 12000); return; } if (to.equals("next")) { show(sheet); sheet.open(); } else if (to.equals("player")) show(player); else if (to.equals("playlist") || to.equals("results")) { pages.demo(to); handler.postDelayed(() -> { if (pages.open()) away(); }, 200); }
        else { String[] n = {"home", "library", "search", "settings", "artist", "album"}; int k = Arrays.asList(n).indexOf(to); if (k >= 0) on(Browse.HOME + k); else show(null); }
    }
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); setIntent(i); if (demo && i.hasExtra(Demo.EXTRA)) { final String to = i.getStringExtra(Demo.EXTRA); handler.postDelayed(() -> demoPage(to), 200); return; } byCar(i); if (i.getBooleanExtra("probe", false)) tether.probe(); }
    @Override protected void onStop() {
        super.onStop(); Reel.close(this); Card.off(this); if (Spoke.talk == talker) Spoke.talk = null; Hints.page(this, true, false); settle(); handler.removeCallbacks(afar); alone = 0; if (order.changed()) handler.postDelayed(afar, Order.REST + 500); choice.setVisibility(View.INVISIBLE); Live.unwatch(seen); Obd.unwatch(motor); Phone.end(this); island.awake(false); shelf.pause(); visible = inFront = false; leftAt = SystemClock.elapsedRealtime(); handler.removeCallbacks(connect); handler.removeCallbacks(tick); handler.removeCallbacks(poll); release(); handler.removeCallbacks(sing);
        getSystemService(LocationManager.class).removeUpdates(this);
    }
    @Override protected void onDestroy() { super.onDestroy(); handler.removeCallbacks(afar); shelf.stop(); pages.close(); voice.close(); covers.close(); covers = null; spotify.close(); lyrics.close(); tether.close(); getSystemService(ConnectivityManager.class).unregisterNetworkCallback(net); if (sink != null) BluetoothAdapter.getDefaultAdapter().closeProfileProxy(11, sink); }
    @Override public void onWindowFocusChanged(boolean on) {
        super.onWindowFocusChanged(on);
        if (on) getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
    }

    private void connect() {
        release();
        browser = new MediaBrowser(this, Phone.player(), new MediaBrowser.ConnectionCallback() {
            @Override public void onConnected() {
                controller = new MediaController(MainActivity.this, browser.getSessionToken()); controller.registerCallback(updates);
                track(controller.getMetadata()); state(controller.getPlaybackState());
            }
            @Override public void onConnectionFailed() { retry(); }
            @Override public void onConnectionSuspended() { retry(); }
        }, null);
        browser.connect();
    }
    private void retry() { track(null); state(null); handler.removeCallbacks(connect); if (visible) handler.postDelayed(connect, 3000); }
    private void release() {
        if (controller != null) { controller.unregisterCallback(updates); controller = null; }
        if (browser != null) { browser.disconnect(); browser = null; }
    }

    private static String get(MediaMetadata m, String key) { String s = m == null ? null : m.getString(key); return s == null ? "" : s.trim(); }

    private final Guess guess = new Guess(); private final Runnable doubt = this::doubt; private Screen.Row mine; private boolean worded;
    /** What the phone says it is playing. A song that is already shown, because it was just tapped, is only confirmed. */
    private void track(MediaMetadata m) {
        String title = get(m, MediaMetadata.METADATA_KEY_TITLE), artist = get(m, MediaMetadata.METADATA_KEY_ARTIST), album = get(m, MediaMetadata.METADATA_KEY_ALBUM); long length = m == null ? 0 : m.getLong(MediaMetadata.METADATA_KEY_DURATION);
        if (guess.open()) {
            if (title.isEmpty() && m != null) return; int says = guess.heard(Guess.key(title, artist), SystemClock.elapsedRealtime()); if (says == Guess.OLD) return; handler.removeCallbacks(doubt);
            if (says == Guess.RIGHT) { if (length > 0) duration = length; screen.title = calm.title = player.title = title; screen.artist = calm.artist = player.artist = artist; if (mine != null) { mine.title = title; mine.artist = artist; remember(mine); } screen.invalidate(); progress(); handler.postDelayed(poll, 700); return; }
        }
        if (!old && title.equals(screen.title) && artist.equals(screen.artist)) { if (length > 0 || m == null) duration = length; return; }
        learn(); change(title, artist, album, length, false);
    }
    private Blend blend; private long handAt = -10000;
    /** A song has given way to the next one: how much of it was left tells whether the phone blends them. */
    private void learn() { if (blend == null) return; long was = order.lead; blend.changed(SystemClock.elapsedRealtime(), SystemClock.elapsedRealtime() - handAt < 8000); order.lead = blend.lead(); if (order.lead / 500 != was / 500) { Prefs.num(this, "blend", (int) order.lead, true); android.util.Log.i("NowPlaying", "songs overlap by " + order.lead + " ms"); } }
    /** Shows a song at once, before the phone has got round to playing it. The phone has five seconds to agree. */
    private void expect(Spotify.Song s) {
        if (s == null || s.title == null || s.title.isEmpty() || !demo && (controller == null || phone() == null)) return; String to = Guess.key(s.title, s.artist), from = Guess.key(screen.title, screen.artist); if (to.equals(from)) return;
        handAt = SystemClock.elapsedRealtime(); guess.make(from, to, SystemClock.elapsedRealtime()); tapped = s; change(s.title, s.artist, s.album == null ? "" : s.album, s.ms, true); tapped = null; jumpTo = 0; jumpAt = SystemClock.elapsedRealtime(); progress(); handler.removeCallbacks(doubt); handler.postDelayed(doubt, Guess.WAIT + 200); if (demo) handler.postDelayed(() -> says(s), 700);
    }
    /** The song could not start: say why, and show what really plays. */
    private void failed(String why) { doubt(); Toast.makeText(this, why, Toast.LENGTH_LONG).show(); }
    private Spotify.Song tapped;
    /** The phone did not follow: go back to what it really plays. */
    private void doubt() { if (!guess.open()) return; guess.drop(); if (controller != null) track(controller.getMetadata()); }

    private void change(String title, String artist, String album, long length, boolean early) {
        old = false; if (screen.skin != null && !screen.title.isEmpty()) near.put(Guess.key(screen.title, screen.artist), screen.skin); Spotify.Now kept = queue == null || title.isEmpty() ? null : order.advance(queue, title, artist); duration = length;
        calm.title = player.title = title; calm.artist = player.artist = artist; calm.invalidate(); brought = null; signed = ""; worded = false; screen.shown = screen.by = ""; jumpTo = -1; screen.title = title; screen.artist = artist; screen.album = album; screen.setSkin(null); player.setSkin(null); screen.setLyrics(null); handler.removeCallbacks(sing); stored = false; if (!title.isEmpty() && can() && Prefs.on(this, Prefs.LYRICS)) screen.look();
        // When the song was next in the queue, the rest of the queue is known too, so nothing blinks while Spotify is asked again.
        queue = kept; screen.linked = player.linked = kept != null; screen.liked = player.liked = false; final int now = ++song; songAt = SystemClock.elapsedRealtime(); mine = null;
        if (!title.isEmpty()) {
            final Screen.Row row = mine = new Screen.Row(); row.title = title; row.artist = artist; if (!early) remember(row);
            final boolean had = warm(now, row); stored = !can() && had && hitStored;
            // Wait a moment so skipping quickly through songs does not look each one up.
            if (!had) memory(now);
            handler.postDelayed(() -> { if (now != song || !can()) return; if (!had && !worded) words(now); if (online && spotifyPhone()) loadQueue(); else if (screen.cover == null && !Live.helper) look(now, row); }, 500);
            // The helper app usually brings the cover itself; if it has not, look for the real song.
            if (Live.helper) handler.postDelayed(() -> { if (now == song && can() && screen.cover == null && brought == null) look(now, row); }, 2500);
        }
        nextNames = new ArrayList<>(); showNext(); seen(); look(); base(); screen.invalidate(); redraw();
    }
    /** A song heard before shows its cover and words at once, from the unit itself, also without any signal. */
    private void memory(int now) {
        final String t = screen.title, a = screen.artist; covers.kept(t, a, u -> { if (u == null || now != song || screen.skin != null || covers == null) return; if (mine != null && mine.url == null) mine.url = u; covers.now(u, k(), deep(), b -> { if (now == song && b != null && screen.skin == null && brought == null) adopt(b); }); });
        screen.shift = Prefs.of(this).getLong(nudgeKey(), 0); lyrics.abc = Prefs.on(this, Prefs.ABC); if (!demo && Prefs.on(this, Prefs.LYRICS)) lyrics.kept(t, a, duration, l -> { if (l != null && now == song && !worded) { worded = true; screen.setLyrics(l); sing(); } });
    }
    private String rememberedSong = "";
    private void remember(Screen.Row row) {
        for (Iterator<Screen.Row> i = history.iterator(); i.hasNext(); ) { Screen.Row r = i.next(); if (r.title.equals(row.title) && r.artist.equals(row.artist)) i.remove(); } history.add(0, row); while (history.size() > 5) history.remove(5); saveHistory();
    }
    /** What comes next: from Spotify, from the helper app, or else what was heard before. */
    private void showNext() {
        List<Screen.Row> old = new ArrayList<>(screen.rows); Live.Song s = help(); screen.rows.clear();
        if (queue != null || s != null && !s.next.isEmpty()) {
            screen.listTitle = "Up next"; if (mine != null) screen.rows.add(mine);
            if (queue != null) for (Spotify.Song n : order.songs()) { Screen.Row x = row(old, n.title, n.artist, n.small, n.medium); x.song = n; screen.rows.add(x); } else for (String[] n : s.next) { Screen.Row x = row(old, n[0], n[1], null, null); screen.rows.add(x); }
        } else { screen.listTitle = "Recently heard"; if (mine != null && (history.isEmpty() || history.get(0) != mine)) screen.rows.add(mine); screen.rows.addAll(history); }
        screen.invalidate(); listed();
    }
    private Screen.Row row(List<Screen.Row> old, String title, String artist, String small, String art) {
        for (Screen.Row o : old) if (o != mine && !screen.rows.contains(o) && o.title.equals(title) && o.artist.equals(artist) && (small == null || small.equals(o.url))) return o; final Screen.Row x = new Screen.Row(); x.title = title; x.artist = artist; x.url = small; x.art = art;
        if (small != null) covers.image(small, px(64), 0, b -> { x.img = b; redraw(); }); else if (can() && screen.rows.size() < 7) covers.find(title, artist, u -> { if (u == null || covers == null) return; x.url = u; x.art = u; covers.image(u, px(64), 0, b -> { x.img = b; redraw(); }); }); return x;
    }

    /** The list has everything but the song that plays. */
    private void listed() { List<Screen.Row> l = new ArrayList<>(screen.rows); l.remove(mine); if (lane != null) { lane.set(l, queue != null); if (sheet.getVisibility() == View.VISIBLE) sheet.invalidate(); } }

    /** A good moment for quiet work: nobody is touching the screen, the song has settled, and the next songs are already stored. */
    private boolean calm() { long t = SystemClock.elapsedRealtime(); return visible && online && !warming && Prefs.on(this, Prefs.AHEAD) && queue != null && settled() && !guess.open() && spotifyPhone() && voice.state() == Voice.OFF && t - touchedAt > 8000 && t - songAt > 20000; }
    @Override public boolean dispatchTouchEvent(MotionEvent e) { touchedAt = SystemClock.elapsedRealtime(); return two(e) || slip(e) || super.dispatchTouchEvent(e); }
    @Override public void onTrimMemory(int level) { super.onTrimMemory(level); if (level == TRIM_MEMORY_RUNNING_LOW || level == TRIM_MEMORY_RUNNING_CRITICAL) { shelf.stop(); Browse.release(); if (!pages.open()) pages.strip.forget(); pages.redraw(); } }

    /** The playing song has its cover and its words, so other things may be fetched. */
    private float k() { return k; }
    private boolean settled() { return screen.cover != null && worded; }
    private void look(int now, Screen.Row row) {
        covers.song(row == mine ? screen.name() : row.title, row == mine ? screen.singer() : row.artist, url -> {
            row.url = url; saveHistory();
            if (url == null || covers == null) return;
            art(now, row, url, url);
        });
    }

    private void art(int now, Screen.Row row, String url, String small) {
            covers.image(small, px(64), 0, b -> { row.img = b; redraw(); });
            if (now != song) return;
            covers.now(url, k, deep(), b -> { if (now == song && b != null && brought == null) adopt(b); });
    }

    private static final int AHEAD = 10;
    /** Covers ready to draw: the next three songs, and those just played. */
    private final Map<String, Skin> near = new LinkedHashMap<String, Skin>(8, .75f, true) { @Override protected boolean removeEldestEntry(Map.Entry<String, Skin> e) { return size() > 5; } }; private final Set<String> tried = new HashSet<>(); private boolean fetching;
    private boolean warming, hitStored; private int slow;
    private List<Spotify.Song> upcoming = new ArrayList<>(); private final Set<String> warmed = new HashSet<>();
    /** The very next song's page goes to the graphics chip early; there is not room there for more. */
    private void soonest() { Live.Song s = queue == null ? help() : null; List<Spotify.Song> l = order.songs(); String k = queue != null ? l.isEmpty() ? null : Guess.key(l.get(0).title, l.get(0).artist) : s == null || s.next.isEmpty() ? null : Guess.key(s.next.get(0)[0], s.next.get(0)[1]); Skin x = k == null ? null : near.get(k); if (x != null) x.ahead(); }
    /** Once this song has its cover and words: the next three covers go into memory, then lyrics and covers for ten songs are stored. */
    private void preload() {
        if (!can() || !settled() || guess.open() || SystemClock.elapsedRealtime() - songAt < 3000) return; soonest(); if (SystemClock.elapsedRealtime() - songAt > 30000 && !rememberedSong.equals(screen.name() + screen.singer())) { rememberedSong = screen.name() + screen.singer(); covers.remember(screen.name(), screen.singer()); } if (tried.size() > 200) tried.clear();
        if (queue == null || order.songs().isEmpty()) { Live.Song s = help(); if (s == null || fetching) return; for (int i = 0; i < Math.min(3, s.next.size()); i++) { final String[] n = s.next.get(i); final String k = Guess.key(n[0], n[1]); if (near.containsKey(k) || !tried.add(k)) continue; fetching = true; covers.find(n[0], n[1], u -> { if (u == null || covers == null) { fetching = false; return; } covers.later(u, k(), deep(), b -> { fetching = false; if (b != null) near.put(k, b); }); lyrics.later(n[0], n[1], 0, l -> { }); }); return; } return; }
        upcoming = new ArrayList<>(order.songs()); if (!fetching) for (int i = 0; i < Math.min(3, upcoming.size()); i++) { final Spotify.Song n = upcoming.get(i); final String k = Guess.key(n.title, n.artist); if (n.large == null || near.containsKey(k) || !tried.add(k)) continue; fetching = true; lyrics.later(n.title, n.artist, n.ms, l -> { }); covers.later(n.large, k(), deep(), b -> { fetching = false; if (b != null) { near.put(k, b); warmed.add(n.uri + "+"); } else handler.postDelayed(() -> tried.remove(k), 30000); }); return; }
        if (!warming && !fetching) { warming = true; handler.postDelayed(this::warmNext, 1500); }
    }
    /** One song at a time with a pause between, so the music sharing the Bluetooth link is not disturbed. */
    private void warmNext() {
        // Full covers for the next two songs, small ones for the rest: enough to show at once, sharpened if the song is played.
        Spotify.Song s = null; boolean full = false; if (covers != null && visible && online && queue != null) for (int i = 0; i < Math.min(slow >= 3 || !settled() ? 0 : Prefs.on(this, Prefs.AHEAD) ? AHEAD : 1, upcoming.size()) && s == null; i++) { Spotify.Song u = upcoming.get(i); if (!warmed.contains(u.uri + "+") && (i < 2 || !warmed.contains(u.uri))) { s = u; full = i < 2; } }
        if (s == null) { warming = false; return; }
        final Spotify.Song n = s; final boolean big = full; if (warmed.size() > 300) warmed.clear(); final long began = SystemClock.elapsedRealtime();
        lyrics.later(n.title, n.artist, n.ms, l -> {
            if (covers == null) return;
            covers.prefetch(big ? n.large : n.medium, ok -> { boolean good = ok != null; long took = SystemClock.elapsedRealtime() - began; slow = good && took < 5000 ? 0 : slow + 1; if (good) { warmed.add(big ? n.uri + "+" : n.uri); android.util.Log.i("NowPlaying", "stored ahead: " + warmed.size() + ", " + l.size() + " lyric lines"); } handler.postDelayed(this::warmNext, good ? Math.max(1200, Math.min(15000, took * 2)) : 15000); });
        });
    }
    /** Uses what was fetched early; false when an unexpected song started. */
    private boolean warm(int now, Screen.Row row) {
        Spotify.Song hit = tapped; String k = Guess.key(row.title, row.artist); if (hit == null && queue != null) hit = queue.current; if (hit == null) for (Spotify.Song s : upcoming) if (Guess.key(s.title, s.artist).equals(k)) { hit = s; break; }
        if (hit == null) hit = shelf.song(row.title, row.artist); Skin ready = near.get(k); slow = 0; if (hit == null && ready == null) return false; hitStored = ready != null || hit.uri != null && (shelf.has(hit.uri) || warmed.contains(hit.uri) || warmed.contains(hit.uri + "+"));
        if (ready != null) adopt(ready);
        if (hit != null && hit.medium != null) { row.url = hit.medium; covers.image(row.url, px(64), 0, b -> { row.img = b; redraw(); });
            if (ready == null) { covers.now(hit.medium, k(), deep(), b -> { if (now == song && b != null && screen.skin == null) adopt(b); }); if (hit.large != null && !hit.large.equals(hit.medium)) covers.now(hit.large, k(), deep(), b -> { if (now == song && b != null && brought == null) adopt(b); }); } }
        words(now); return true;
    }
    /** Remembers how far this song's lyrics were nudged. */
    private String nudgeKey() { return "nudge:" + (screen.title + "|" + Covers.mainArtist(screen.artist)).toLowerCase(Locale.ROOT); }
    private void nudge(long by) {
        screen.shift = Math.max(-10000, Math.min(10000, screen.shift + by)); SharedPreferences p = Prefs.of(this); SharedPreferences.Editor e = p.edit();
        if (p.getAll().size() > 400) for (String k : p.getAll().keySet()) if (k.startsWith("nudge:")) e.remove(k);
        if (screen.shift == 0) e.remove(nudgeKey()); else e.putLong(nudgeKey(), screen.shift); e.apply(); screen.hold(); sing();
    }
    private void words(int now) { screen.shift = Prefs.of(this).getLong(nudgeKey(), 0); if (!Prefs.on(this, Prefs.LYRICS)) { worded = true; return; } if (demo) { worded = true; screen.setLyrics(Demo.words(screen.title)); sing(); return; } final int name = screen.name().hashCode(); lyrics.abc = Prefs.on(this, Prefs.ABC); lyrics.find(screen.name(), screen.singer(), duration, l -> { if (now == song && name == screen.name().hashCode()) { worded = true; if (lyrics.lost) { if (!screen.lyricsOn() && !screen.still.on()) screen.lost(); return; } screen.setLyrics(l); sing(); } }); }
    private long jumpTo = -1, jumpAt;
    private long position() {
        long now = SystemClock.elapsedRealtime(), q = state == null ? 0 : Math.max(0, state.getPosition());
        if (state != null && screen.playing && state.getLastPositionUpdateTime() > 0) q += Math.max(0, now - state.getLastPositionUpdateTime());
        if (jumpTo >= 0) { long j = jumpTo + (screen.playing ? now - jumpAt : 0); if (now - jumpAt < 3500 && Math.abs(q - j) > 2500) return j; jumpTo = -1; }
        return q;
    }
    /** Shows the new place at once; the phone's own position takes over when it catches up. */
    private void seek(long ms) {
        boolean helper = queue == null && duration > 0 && help() != null && PhoneLink.seek(ms);
        if (!helper && (queue == null || duration <= 0)) { Toast.makeText(this, screen.guest ? "This phone can't move within a song from here" : "Moving within a song needs Spotify and internet", Toast.LENGTH_SHORT).show(); return; }
        jumpTo = ms; jumpAt = SystemClock.elapsedRealtime(); progress(); sing(); if (!helper) spotify.command("seek?position_ms=" + ms, this::loadQueue);
    }
    /** Moves to the line being sung, then sleeps until the next one. */
    private void sing() { handler.removeCallbacks(sing); if (!visible || !screen.lyricsOn()) return; long wait = screen.follow(position() + screen.shift); if (wait > 0 && screen.playing) handler.postDelayed(sing, wait); }
    private void redraw() { screen.invalidate(); if (lane != null) lane.refresh(); if (sheet.getVisibility() == View.VISIBLE) sheet.invalidate(); pages.redraw(); }
    private void look() { wave.look(screen.bg, screen.ink); }
    private int px(int v) { return Math.max(1, Math.round(v * k)); }

    private void state(PlaybackState s) {
        state = s; boolean on = s != null && s.getState() == PlaybackState.STATE_PLAYING;
        if (on != screen.playing) { screen.playing = player.playing = calm.playing = on; redraw(); calm.invalidate(); player.invalidate(); }
        if (on || playingNow) playedAt = SystemClock.elapsedRealtime(); playingNow = on; Car.music(on, controller); if (on) playBy = 0;
        motion(); progress(); sing();
    }
    /** Nothing on the main page moves while another page covers it. */
    private void motion() { look(); }
    private boolean covered() { return pageOpen() || calm.getVisibility() == View.VISIBLE; }
    private boolean pageOpen() { return player.getVisibility() == View.VISIBLE || sheet.getVisibility() == View.VISIBLE || pages.open(); }
    /** Opened by the car starting: carry on if music was playing when it was parked. */
    private void byCar(Intent i) { if (!i.getBooleanExtra("by_car", false)) return; i.removeExtra("by_car"); show(null); playBy = Prefs.on(this, Prefs.RESUME) && Prefs.of(this).getBoolean("wasPlaying", false) ? SystemClock.elapsedRealtime() + 60000 : 0; seenPhone = 0; }
    private long seenPhone; private String clockSeen = "-";
    /** Only the owner's phone is ever started by itself, once, a few seconds after it connects. */
    private void carryOn(String phone) {
        if (playBy == 0) return; long now = SystemClock.elapsedRealtime(); if (now > playBy || screen.playing) { playBy = 0; return; }
        if (phone == null || controller == null || !phone.equals(owner)) { seenPhone = 0; return; } if (seenPhone == 0) seenPhone = now;
        if (now - seenPhone > 5000) { playBy = 0; controller.getTransportControls().play(); }
    }
    private void status(String phone) {
        who(); island.check(); boolean other = screen.guest; String x = demo ? "" : phone == null ? "No phone" : can() ? "" : "No internet";
        if (!x.equals(screen.status)) { screen.status = x; screen.invalidate(); }
        final SettingsPage settings = pages.settings; if (settings.getVisibility() != View.VISIBLE) return; ConnectivityManager m = getSystemService(ConnectivityManager.class); NetworkCapabilities c = m.getNetworkCapabilities(m.getActiveNetwork());
        settings.phone = phone == null ? "Not connected" : other ? "Connected" : "Your phone"; settings.helper = Live.helper ? "Connected" : "Not found"; settings.internet = !online && PhoneLink.ready() ? "Through phone" : !online || c == null ? "None" : c.hasTransport(NetworkCapabilities.TRANSPORT_BLUETOOTH) ? "Bluetooth" : c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ? "Wi-Fi" : "Connected";
        settings.spotify = !spotify.linked() ? "Not linked" : other ? "Off" : queue != null ? "Working" : "Waiting"; settings.invalidate();
    }
    private void night() {
        Location l = null; try { l = getSystemService(LocationManager.class).getLastKnownLocation(LocationManager.GPS_PROVIDER); } catch (SecurityException | IllegalArgumentException e) { }
        boolean d = Prefs.on(this, Prefs.NIGHT) && Night.now(l, System.currentTimeMillis()); if (d == dim) return; dim = d; shade.setVisibility(d ? View.VISIBLE : View.INVISIBLE);
        WindowManager.LayoutParams p = getWindow().getAttributes(); p.screenBrightness = d ? .3f : WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE; getWindow().setAttributes(p);
    }
    private void tick() {
        String on = phone(); carryOn(on); status(on); if (!clockSeen.equals(screen.clock)) { clockSeen = screen.clock; night(); }
        String c = new SimpleDateFormat("h:mm a", Locale.ENGLISH).format(new Date()); if (!c.equals(screen.clock)) { screen.clock = c; island.invalidate(); if (sheet.getVisibility() == View.VISIBLE) sheet.invalidate(); }
        if (getSystemService(ConnectivityManager.class).getActiveNetwork() == null) { if (online) online(false); tether.ask(device()); }
        else { NetworkCapabilities nc = getSystemService(ConnectivityManager.class).getNetworkCapabilities(getSystemService(ConnectivityManager.class).getActiveNetwork()); if (nc != null && nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) tether.drop(device()); }
        lost(false); progress(); arrange(); volume(); handler.removeCallbacks(tick); if (visible) handler.postDelayed(tick, 1000);
    }
    private void progress() {
        long p = position(); if (blend == null) { blend = new Blend(Prefs.num(this, "blend", 0)); order.lead = blend.lead(); } if (duration > 0 && screen.playing && !screen.title.isEmpty()) blend.at(duration - p, SystemClock.elapsedRealtime());
        wave.set(p, duration); screen.still.run(); preload(); calm.at = player.at = p; calm.length = player.length = duration; if (calm.getVisibility() == View.VISIBLE) calm.invalidate(); if (player.getVisibility() == View.VISIBLE) player.invalidate(); pages.progress(p, duration);
    }

    @Override public void on(int id) {
        boolean was = pages.open(); if (pages.on(id)) { if (!was && pages.open()) away(); if (id == Browse.SETTINGS) status(phone()); return; }
        MediaController.TransportControls t = controller == null ? null : controller.getTransportControls(); if (id == Screen.NEXT || id == Screen.PREV) handAt = SystemClock.elapsedRealtime();
        if (id == Screen.PLAY && t != null) { Car.hand(); if (screen.playing) t.pause(); else t.play(); }
        // Phones go back to the start of the song first, and to the one before it only within its first seconds. The start shows at once.
        if (id == Screen.PREV && (t != null || demo)) { boolean start = position() > 3000; Spotify.Song b4 = order.before(); if (!start && queue != null && mixTo == null && order.goBack(now(), bad -> { if (covers == null) return; if (bad == null) { loadQueue(); return; } if (t != null) t.skipToPrevious(); failed(bad); })) { expect(b4); pages.redraw(); return; }
            if (t != null) t.skipToPrevious(); if (demo) { int b = start ? -1 : Demo.back(); says(b < 0 ? Demo.song(Demo.current) : Demo.song(b)); } if (start && duration > 0) { jumpTo = 0; jumpAt = SystemClock.elapsedRealtime(); progress(); sing(); } }
        if (id == Screen.NEXT && (t != null || demo)) { List<Spotify.Song> l = order.songs(); if (queue != null && mixTo == null && !l.isEmpty()) { go(0); pages.redraw(); return; } if (t != null) t.skipToNext(); Live.Song s = help(); if (queue == null && s != null && !s.next.isEmpty()) { Spotify.Song n = new Spotify.Song(); n.title = s.next.get(0)[0]; n.artist = s.next.get(0)[1]; expect(n); } }
        if (id == Screen.LIKE && queue != null) { final Spotify.Now q = queue; q.liked = !q.liked; screen.liked = player.liked = q.liked; screen.invalidate(); player.invalidate();
            signed = ""; spotify.like(q.current.uri, q.liked, () -> { q.liked = !q.liked; if (q == queue) { screen.liked = player.liked = q.liked; screen.invalidate(); player.invalidate(); } Toast.makeText(this, "Spotify didn't save that", Toast.LENGTH_SHORT).show(); }); }
        if (id > Screen.ROW && id < Browse.HOME && queue != null && id - Screen.ROW <= order.songs().size()) { go(id - Screen.ROW - 1); show(null); }
        if (id == Screen.DRIVE) startActivity(new Intent(this, HomeActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("space", "drive"));
        if (id == Screen.HOME) startActivity(new Intent(this, HomeActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("space", "home"));
        if (id == Screen.MAPS) open("com.google.android.apps.maps");
        if (id == Screen.RADIO) open("com.acloud.stub.localradio");
        if (id == Screen.PHONE) open("com.autochips.bluetooth");
        // The sound chip keeps its own volume, which only the maker's own commands change.
        if (id == Screen.QUIET || id == Screen.LOUD) { Volume.step(this, id == Screen.LOUD ? 1 : -1); volume(); }
        if (id == Screen.PLAYER) show(player);
        if (id == Screen.SHEET) { show(sheet); sheet.open(); }
        if (id == Sheet.CLOSE) show(null);
        if (id >= Choice.OFF && id <= Choice.ARTIST) { choice.setVisibility(View.INVISIBLE); Spotify.Song s = choice.song; if (id == Choice.FIRST || id == Choice.LAST) add(s, id == Choice.FIRST); if (id == Choice.REMOVE) { order.remove(s.uri, now()); showNext(); redraw(); } if (id == Choice.ALBUM || id == Choice.ARTIST) { boolean was2 = pages.open(); pages.go(s, id == Choice.ALBUM); if (!was2 && pages.open()) away(); } }
        if (id == Sheet.CLOSE + 6) show(sheet);
        if (id == Screen.SCRUB) wave.scrub(screen.seekTo);
        if (id == Screen.SCRUBOFF || id == Screen.SEEK) wave.scrub(-1);
        if (id == Screen.SEEK) seek((long) (screen.seekTo * duration));
        if (id == Screen.SEEKLINE) seek(screen.seekMs);
        if (id >= Sheet.JUMP && id < Sheet.JUMP + 6 && id - Sheet.JUMP < sheet.jump.size()) {
            // Closes at once; the lyrics page shows what is coming, or says why it did not.
            Spotify.Items done = (x, bad) -> { if (bad != null) failed(bad); else handler.postDelayed(this::loadQueue, 1200); }; final Spotify.Item to = sheet.jump.get(id - Sheet.JUMP); show(null); anew();
            if (to.uri != null) { if (!screen.shuffle) expect(pages.opening(to.uri)); spotify.play(sheet.jump, id - Sheet.JUMP, done); } else spotify.items(1, null, (list, bad) -> { if (bad != null) done.on(null, bad); else { List<Spotify.Item> all = new ArrayList<>(list); if (screen.shuffle) Collections.shuffle(all); if (!all.isEmpty()) expect(Pages.song(all.get(0), null)); spotify.play(all, 0, done); } });
        }
        if (id == PlayerPage.SETTLE) show(player);
        if (id == PlayerPage.PEEK || id == Sheet.CLOSE + 5) { boolean r = rich(); calm.setVisibility(r ? View.INVISIBLE : View.VISIBLE); screen.setVisibility(r ? View.VISIBLE : View.INVISIBLE); wave.setVisibility(r ? View.VISIBLE : View.INVISIBLE); }
        if (id == Screen.LATER || id == Screen.SOONER) nudge(id == Screen.SOONER ? 300 : -300);
        if (id == Screen.VOICE) voice.start();
        if (id == VoicePage.STOP) voice.stop();
        if (id == PlayerPage.CLOSE) onBackPressed();
        if (id == PlayerPage.SHUFFLE || id == PlayerPage.REPEAT) signed = "";
        if (id == PlayerPage.SHUFFLE && queue != null) { order.mix(); mixed(!screen.shuffle); spotify.tell("shuffle?state=" + screen.shuffle, told(acts)); }
        if (id == PlayerPage.REPEAT && queue != null) { repeat(screen.repeat.equals("off") ? "context" : screen.repeat.equals("context") ? "track" : "off"); }
        if (id == PlayerPage.SEEK) seek((long) (player.seekTo * duration));
        if (id == PlayerPage.CREDIT && queue != null) startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://open.spotify.com/track/" + queue.current.uri.replaceAll(".*:", ""))));
        pages.redraw();
    }
    // ---- the order of the songs to come
    private static long now() { return SystemClock.elapsedRealtime(); }
    private final Order order = new Order(new Order.Phone() {
        @Override public void push(String add, int skip, Covers.Found<String> done) { spotify.push(add, skip, done); }
        @Override public void restart(Spotify.Now q, List<Spotify.Song> songs, Covers.Found<String> done) { spotify.restart(q, songs, (x, bad) -> done.on(bad)); }
        @Override public void play(Spotify.Now q, int index, Covers.Found<String> done) { spotify.play(q, index, (x, bad) -> done.on(bad)); }
    });
    /** Goes to one of the songs to come, and shows it at once. */
    private void go(int n) {
        MediaController.TransportControls t = controller == null ? null : controller.getTransportControls(); Spotify.Song s = order.songs().get(n);
        boolean asked = order.jump(n, now(), bad -> { if (covers == null) return; if (bad == null) { loadQueue(); return; } if (n == 0 && t != null) t.skipToNext(); failed(bad); }); if (!asked && t != null) t.skipToNext(); expect(s);
    }
    /** Something else is being started, so the order made by hand is over. */
    private void anew() { order.clear(); signed = ""; }
    /** Puts a song next, or behind those already lined up. */
    private void add(Spotify.Song s, boolean first) {
        if (queue == null) { say(!online ? "This needs internet" : screen.guest ? "This works with the phone linked to Spotify" : "Play something from Spotify first"); return; }
        int n = order.add(s, first, now(), bad -> { if (bad != null && covers != null) say(bad); }); if (n == 0) { say("That song is playing now"); return; } say(n == 1 ? "Plays next" : "In the queue, number " + n); if (screen.repeat.equals("track")) repeat("context"); showNext(); redraw();
    }
    private void say(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
    /** Every second: hands the next song over in time. */
    private void arrange() { if (queue == null || !online || guess.open()) return; long left = duration > 0 && screen.playing ? duration - position() : Long.MAX_VALUE; if (order.work(now(), left, lane.getVisibility() != View.VISIBLE)) { List<Spotify.Song> l = order.songs(); Spotify.Song s = l.isEmpty() ? null : l.get(0); if (order.turn(now(), bad -> { if (covers == null) return; if (bad == null) loadQueue(); else android.util.Log.i("NowPlaying", "order: " + bad); }) && s != null) expect(s); pages.redraw(); } }
    /** With the map or the home screen in front, it looks once per song and hands over the next one. Only while the order was changed. */
    private final Runnable afar = this::afar; private int alone;
    private void afar() {
        if (visible || covers == null || !order.changed() || alone > 30) return; if (!online) { alone++; handler.postDelayed(afar, 30000); return; }
        spotify.load(n -> { if (visible || covers == null) return; if (n == null || !n.runs) { alone++; handler.postDelayed(afar, 60000); return; } alone = 0; queue = n; order.read(n, now()); long left = n.current.ms - n.at; if (order.work(now(), left, true)) { order.turn(now(), bad -> { }); left = 6000; } if (order.changed()) handler.postDelayed(afar, Math.max(1000, order.waits() && left < 600000 ? left - order.end() + 500 : left + 4000)); });
    }

    // ---- shuffle and repeat. They show at once; an answer that was already on its way is not believed.
    private int acts; private Boolean mixTo; private String againTo; private long toldAt;
    private void mixed(boolean on) { acts++; mixTo = on; toldAt = now(); signed = ""; screen.shuffle = player.shuffle = on; player.invalidate(); screen.invalidate(); }
    private void repeat(String to) { acts++; againTo = to; toldAt = now(); signed = ""; screen.repeat = player.repeat = to; player.invalidate(); screen.invalidate(); spotify.tell("repeat?state=" + to, told(acts)); }
    /** Only the last press counts. */
    private Spotify.Items told(int mine) { return (x, bad) -> { if (covers == null || mine != acts) return; toldAt = now(); if (bad != null) { mixTo = null; againTo = null; say(bad); } loadQueue(); }; }
    /** True while Spotify's answer does not show yet what was just asked for. */
    private boolean behind(Spotify.Now n) {
        if (mixTo != null && n.shuffle == mixTo) mixTo = null; if (againTo != null && n.repeat.equals(againTo)) againTo = null; if (mixTo == null && againTo == null) return false; if (now() - toldAt < 6000) return true; say(mixTo != null ? "Spotify didn't change shuffle" : "Spotify didn't change repeat"); mixTo = null; againTo = null; return false;
    }

    /** What the list of songs to come asks for. */
    private class Listed implements Lane.Ear {
        @Override public void play(int n) { if (queue != null) on(Screen.ROW + 1 + n); }
        @Override public void choose(Screen.Row r) { if (r.song != null) pick(r.song, true); }
        @Override public void moved(Screen.Row r, Screen.Row before) { if (queue == null || r.song == null) return; order.move(r.song.uri, before == null || before.song == null ? null : before.song.uri, now()); showNext(); redraw(); }
    }
    private void pick(Spotify.Song s, boolean coming) { choice.page = Look.mix(screen.bg, 0xFF1C1C20, .6f); choice.open(s, coming); String u = s.medium != null ? s.medium : s.small; if (u != null) covers.ready(u, px(88), px(88), px(14), b -> { if (choice.song == s) { choice.picture = b; choice.invalidate(); } }); }

    /** Shows what the phone's assistant is doing. */
    private void voice(int state) {
        String p = phone(); voicePage.siri = p == null || owner == null || p.equals(owner); voicePage.accent = screen.accent; voicePage.state = state; voicePage.setVisibility(state == Voice.ASKING || state == Voice.LISTENING ? View.VISIBLE : View.INVISIBLE); voicePage.invalidate();
        if (state == Voice.FAILED) Toast.makeText(this, voicePage.siri ? "Siri didn't start from here. Say \u201CHey Siri\u201D instead" : "Your phone didn't start its assistant", Toast.LENGTH_LONG).show();
    }
    private void volume() { int v = Volume.shown(this); screen.knob.set(v); player.setVolume(v); pages.volume(v); }
    /** Shows the player or Up next over the main page, or neither. */
    private void show(View page) {
        sliding = page == sheet; if (sliding) handler.postDelayed(() -> { sliding = false; base(); }, 240); pages.hide(); player.setVisibility(page == player ? View.VISIBLE : View.INVISIBLE); sheet.setVisibility(page == sheet ? View.VISIBLE : View.INVISIBLE); base(); if (page == player) volume(); progress(); motion();
    }
    /** What the wheel can do on the music page. */
    private List<Reel.Go> reel() { List<Reel.Go> l = new ArrayList<>(); l.add(new Reel.Go("Home", Bar.HOUSE, () -> on(Screen.HOME))); l.add(new Reel.Go(screen.shuffle ? "Shuffle off" : "Shuffle on", Bar.SHUF, () -> { HomeActivity.stay = true; on(PlayerPage.SHUFFLE); })); l.add(new Reel.Go("Repeat", Bar.REP, () -> { HomeActivity.stay = true; on(PlayerPage.REPEAT); })); l.addAll(Spoke.common(this, w -> { HomeActivity.stay = true; Toast.makeText(this, w, Toast.LENGTH_SHORT).show(); })); return l; }
    private final Runnable talker = () -> on(voice.state() != Voice.OFF ? VoicePage.STOP : Screen.VOICE);
    private boolean sliding;
    private void away() { sliding = false;  player.setVisibility(View.INVISIBLE); sheet.setVisibility(View.INVISIBLE); base(); progress(); }
    /** What the browsing pages may ask of the app. */
    private class Host implements Pages.Host {
        @Override public void main() { show(null); }
        @Override public void upNext() { show(sheet); sheet.open(); }
        @Override public void again(long wait) { anew(); handler.postDelayed(MainActivity.this::loadQueue, wait); }
        @Override public boolean ready() { String bad = !online ? "Your music pages need internet" : !spotify.linked() ? "Spotify isn't linked" : !spotifyPhone() ? "These pages work with the phone linked to Spotify" : null; if (bad != null) Toast.makeText(MainActivity.this, bad, Toast.LENGTH_LONG).show(); return bad == null; }
        @Override public boolean moving() { return MainActivity.this.moving(); }
        @Override public int px(int v) { return MainActivity.this.px(v); }
        @Override public Spotify.Song current() { return queue == null ? null : queue.current; }
        @Override public void forget() { lyrics.clear(); }
        @Override public void expect(Spotify.Song s) { anew(); MainActivity.this.expect(s); }
        @Override public void mixed() { MainActivity.this.mixed(true); }
        @Override public void choose(Spotify.Song s) { pick(s, false); }
        @Override public void refused() { doubt(); }
        @Override public void recolour() { near.clear(); tried.clear(); screen.paint(); player.paint(); look(); redraw(); final int now = song; if (screen.skin != null) covers.again(screen.skin, k(), deep(), b -> { if (now == song && b != null) adopt(b); }); }
        @Override public void place(View v, Rect at) { MainActivity.this.place(v, at); }
        @Override public void lyrics() { if (Prefs.on(MainActivity.this, Prefs.LYRICS)) { if (can() && !screen.title.isEmpty()) words(song); } else { screen.setLyrics(null); handler.removeCallbacks(sing); } }
        @Override public void night() { MainActivity.this.night(); }
    }
    @Override public void onBackPressed() { if (voice.state() != Voice.OFF) { voice.stop(); return; } if (choice.getVisibility() == View.VISIBLE) { choice.setVisibility(View.INVISIBLE); return; } if (pages.back()) return; if (pageOpen()) show(null); else super.onBackPressed(); }
    private boolean moving() { return screen.moving; }

    private String jumps = "";
    /** Liked songs and the first playlists, for one-tap starting. Refreshed at most every ten minutes. */
    private void jump() {
        if (jumped != 0 && SystemClock.elapsedRealtime() - jumped < 600000) return; jumped = SystemClock.elapsedRealtime();
        spotify.items(0, null, (list, bad) -> { if (covers == null) return; if (bad != null) { jumped = 0; return; } StringBuilder names = new StringBuilder(); for (Spotify.Item i : list) names.append(i.uri).append(i.title); if (names.toString().equals(jumps) && !sheet.jump.isEmpty()) return; jumps = names.toString();
            Spotify.Item liked = new Spotify.Item(); liked.title = "Liked songs"; sheet.jump.clear(); sheet.jump.add(liked); for (int i = 0; i < Math.min(5, list.size()); i++) { Spotify.Item x = list.get(i); sheet.jump.add(x); if (x.image != null) covers.image(x.image, px(154), 2, b -> { x.img = b; redraw(); }); } redraw(); });
    }

    private void open(String pkg) { Intent i = getPackageManager().getLaunchIntentForPackage(pkg); if (i != null) startActivity(i); else Toast.makeText(this, "That app isn't available", Toast.LENGTH_SHORT).show(); }

    private static boolean same(String a, String b) { return a.toLowerCase(Locale.ROOT).trim().equals(b.toLowerCase(Locale.ROOT).trim()); }

    private String signed = "";
    private static String sign(Spotify.Now n) { StringBuilder b = new StringBuilder(n.current.uri + n.liked + n.shuffle + n.repeat + n.context); for (Spotify.Song s : n.next) b.append(s.uri); return b.toString(); }
    /** Shows the real queue, but only while Spotify and Bluetooth agree on the current song. */
    private void loadQueue() {
        handler.removeCallbacks(poll);
        if (!visible || !online || !spotifyPhone() || screen.title.isEmpty() || mine == null) return; if (guess.open()) { handler.postDelayed(poll, 1500); return; }
        final int now = song, asked = acts;
        spotify.load(n -> {
            if (now != song || !visible || covers == null) return;
            handler.removeCallbacks(poll); handler.postDelayed(poll, screen.playing ? 20000 : 60000);
            if (guess.open()) { handler.removeCallbacks(poll); handler.postDelayed(poll, 1500); return; }
            if (asked != acts || n != null && behind(n)) { handler.removeCallbacks(poll); handler.postDelayed(poll, 900); return; }
            // Spotify can be a moment behind the phone just after a song starts.
            if (n != null && !same(n.current.title, screen.title) && queue != null && SystemClock.elapsedRealtime() - songAt < 8000) { handler.removeCallbacks(poll); handler.postDelayed(poll, 2000); return; }
            if (n == null || !same(n.current.title, screen.title)) { if (screen.cover == null) look(now, mine); if (queue != null) { queue = null; screen.linked = player.linked = false; who(); player.invalidate(); showNext(); } return; }
            // Asked again every twenty seconds; when the answer is the same, nothing is drawn again.
            String is = sign(n); boolean same = queue != null && screen.linked && is.equals(signed) && screen.cover != null; signed = is; queue = n; order.read(n, now()); if (same) { jump(); return; } if (owner == null && (owner = phone()) != null) getPreferences(MODE_PRIVATE).edit().putString("owner", owner).apply();
            screen.linked = player.linked = true; screen.liked = player.liked = n.liked; screen.shuffle = player.shuffle = n.shuffle; screen.repeat = player.repeat = n.repeat; who(); player.invalidate(); showNext();
            if (screen.cover == null) { if (n.current.large != null) { mine.url = n.current.medium; saveHistory(); art(now, mine, n.current.large, n.current.medium); } else look(now, mine); }
            redraw(); jump();
        });
    }

    private void saveHistory() {
        JSONArray a = new JSONArray();
        try { for (Screen.Row r : history) a.put(new JSONObject().put("t", r.title).put("a", r.artist).put("u", r.url)); } catch (JSONException e) { return; }
        getPreferences(MODE_PRIVATE).edit().putString("recent", a.toString()).apply();
    }
    private void loadHistory() {
        try {
            JSONArray a = new JSONArray(getPreferences(MODE_PRIVATE).getString("recent", "[]"));
            for (int i = 0; i < a.length(); i++) { JSONObject o = a.getJSONObject(i); Screen.Row r = new Screen.Row(); r.title = o.getString("t"); r.artist = o.getString("a"); r.url = o.optString("u", null); history.add(r);
                if (r.url != null) covers.image(r.url, px(64), 0, b -> { r.img = b; redraw(); }); }
        } catch (JSONException e) { history.clear(); }
        showNext();
    }

    @Override public void onLocationChanged(Location l) { fixAt = SystemClock.elapsedRealtime(); Trip.at(this, l); Usual.at(this, l); Live.speed = Live.speed(l); Obd.gps(Live.speed); Loud.at(this, Live.speed); Drive.at(this, l, Live.speed); Weather.ask(this, l, () -> { if (island != null) island.invalidate(); }); int v = Math.round(Live.speed * 3.6f); speed(String.valueOf(v < 2 ? 0 : v), v > 5); }
    private static final String UNKNOWN = "\u2013"; private long fixAt = -60000;
    private void speed(String s, boolean moves) { if (!s.equals(screen.speed)) { screen.speed = s; island.invalidate(); } if (moves != screen.moving) { screen.moving = moves; pages.driving(moves); } }
    /** The car's own speed, when the adapter gives it. */ private final Obd.Seen motor = () -> { if (!Obd.fresh()) return; fixAt = SystemClock.elapsedRealtime(); Live.speed = Obd.engine.kmh / 3.6f; Loud.at(this, Live.speed); int v = Math.round(Obd.engine.kmh); speed(String.valueOf(v < 2 ? 0 : v), v > 5); };
    private float slipX, slipY; private boolean maySlip, slipping; private long slipAt; private View slid; /** About 7 mm on the unit's glass, as on Home: less than this is still a tap. */ private static final float WOBBLE = 36; private final Runnable settle = this::settle;
    /** One finger to the right along the bottom bar, or on the pill, brings Home back, and the page goes with the finger as between the other desktops. The timeline is left alone: there a finger moves the song. */
    private boolean slip(MotionEvent e) {
        int a = e.getActionMasked(); ViewGroup under = findViewById(android.R.id.content); if (under == null || under.getChildCount() == 0) return false; View page = under.getChildAt(0); float w = Math.max(1, page.getWidth()), x = e.getRawX() * 1024 / w, y = e.getRawY() * 600 / Math.max(1, page.getHeight());
        if (a == MotionEvent.ACTION_DOWN) { slipping = false; slipX = x; slipY = y; slipAt = e.getEventTime(); boolean line = calm.getVisibility() != View.VISIBLE && x > Bar.LINE - Bar.GAP && x < Bar.LINE + screen.lineW + Bar.GAP; maySlip = !pageOpen() && choice.getVisibility() != View.VISIBLE && (y >= Bar.TOP - 8 && !line || y < 68 && x > 330 && x < 694); return false; }
        float d = x - slipX; if (maySlip && !slipping && a == MotionEvent.ACTION_MOVE && d > WOBBLE && d > 1.3f * Math.abs(y - slipY)) { slipping = true; MotionEvent c = MotionEvent.obtain(e); c.setAction(MotionEvent.ACTION_CANCEL); super.dispatchTouchEvent(c); c.recycle(); handler.removeCallbacks(settle); page.animate().cancel(); slid = page; under.setBackgroundColor(0xFF070708); page.setLayerType(View.LAYER_TYPE_HARDWARE, null); }
        if (!slipping) return false; if (a == MotionEvent.ACTION_MOVE) { page.setTranslationX(Math.max(0, d - WOBBLE) * w / 1024); return true; } if (a != MotionEvent.ACTION_UP && a != MotionEvent.ACTION_CANCEL) return true;
        slipping = maySlip = false; boolean go = a == MotionEvent.ACTION_UP && (d > Math.max(60, Math.min(225, (1024 - slipX) * .55f)) || d > 60 && d / Math.max(1, e.getEventTime() - slipAt) > .9f); page.animate().translationX(go ? w : 0).setDuration(go ? 170 : 150).withEndAction(() -> { if (go) { on(Screen.HOME); handler.postDelayed(settle, 1500); } else settle(); }); return true;
    }
    /** The page is back in its place. */
    private void settle() { if (slid == null) return; handler.removeCallbacks(settle); slid.animate().cancel(); slid.setTranslationX(0); slid.setLayerType(View.LAYER_TYPE_NONE, null); ((View) slid.getParent()).setBackground(null); slid = null; }
    private float pairX; private boolean pairs;
    /** Two fingers to the right bring Home back, as between desktops. */
    private boolean two(MotionEvent e) { int a = e.getActionMasked(); if (a == MotionEvent.ACTION_DOWN) pairs = false; if (a == MotionEvent.ACTION_POINTER_DOWN && e.getPointerCount() == 2) { pairs = true; pairX = e.getX(0) + e.getX(1); MotionEvent c = MotionEvent.obtain(e); c.setAction(MotionEvent.ACTION_CANCEL); super.dispatchTouchEvent(c); c.recycle(); } if (pairs && a == MotionEvent.ACTION_MOVE && e.getPointerCount() > 1 && pairX > 0 && e.getX(0) + e.getX(1) - pairX > 200) { pairX = -1; on(Screen.HOME); } return pairs; }
    /** Without a new place for 8 seconds the speed is unknown; the driving rules stay for a minute, as in a tunnel. */
    private void lost(boolean off) { if (Obd.fresh()) return; long since = SystemClock.elapsedRealtime() - fixAt; if (!off && since <= 8000) return; Live.speed = 0; speed(UNKNOWN, screen.moving && since <= 60000); }
    @Override public void onStatusChanged(String p, int s, Bundle b) { }
    @Override public void onProviderEnabled(String p) { }
    @Override public void onProviderDisabled(String p) { if (LocationManager.GPS_PROVIDER.equals(p)) lost(true); }


}
