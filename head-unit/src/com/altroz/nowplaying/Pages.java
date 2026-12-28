package com.altroz.nowplaying;

import android.content.*;
import android.graphics.Bitmap;
import android.os.SystemClock;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.util.*;
import org.json.*;

/** Opens the browsing pages, remembers the way back, and turns taps on them into Spotify requests. */
class Pages implements Browse.Art {
    /** What the pages need from the app around them. */
    interface Host { void main(); void upNext(); void again(long wait); boolean ready(); boolean moving(); int px(int v); Spotify.Song current(); void recolour(); void lyrics(); void night(); /** Clears the stored lyrics. */ void forget(); /** Puts a layer at its place on the page. */ void place(View v, android.graphics.Rect at); /** Shows a song before the phone plays it. */ void expect(Spotify.Song s); /** It will not play after all. */ void refused(); /** Shuffle is being switched on. */ void mixed(); /** Shows what can be done with a song. */ void choose(Spotify.Song s); }
    private final Context c; private final Host host; private final Screen screen; private final Spotify spotify; private final Covers covers; private final EditText typed; private final Keep keep; private final Shelf shelf;
    final HomePage home; final LibraryPage library; final PlaylistPage list; final AlbumPage album; final ArtistPage artist; final SearchPage search; final SettingsPage settings; final LowBar low; final Strip strip; private final Part melt; private final Browse[] all; private Browse now; private final Deque<Object[]> trail = new ArrayDeque<>();
    private long filled, mixed; private boolean asking, closed;

    Pages(Context c, FrameLayout f, Base.Tap tap, Screen screen, Spotify spotify, Covers covers, Shelf shelf, Host host) {
        this.c = c; this.host = host; this.screen = screen; this.spotify = spotify; this.covers = covers; this.shelf = shelf; keep = new Keep(c);
        home = new HomePage(c, tap, screen, this); library = new LibraryPage(c, tap, screen, this, this::moreLibrary); list = new PlaylistPage(c, tap, screen, this, this::pageEnd); album = new AlbumPage(c, tap, screen, this, this::pageEnd); artist = new ArtistPage(c, tap, screen, this, this::pageEnd); search = new SearchPage(c, tap, screen, this); settings = new SettingsPage(c, tap, screen, this);
        all = new Browse[]{home, library, list, album, artist, search, settings}; low = new LowBar(c, screen, tap); strip = new Strip(c); melt = new Part(c, (id, g) -> { if (now() != null) now().melt(g); }, 0, 0, 456, Strip.W, 600, false); melt.setVisibility(View.INVISIBLE); for (Browse b : all) { b.low = low; b.strip = strip; b.melt = melt; b.setVisibility(View.INVISIBLE); f.addView(b); for (Part k : b.kept) host.place(k, k.at); } host.place(strip, new android.graphics.Rect(0, 0, Strip.W, 600)); host.place(melt, melt.at); host.place(library.flow, library.flow.at); host.place(low.still, low.still.at); host.place(low.line, low.line.at); host.place(low.knob, low.knob.at());
        // The car's own keyboard, for Hindi and other scripts.
        typed = new EditText(c); typed.setVisibility(View.INVISIBLE); typed.setSingleLine(); typed.setBackground(null); typed.setPadding(0, 0, 0, 0); typed.setGravity(Gravity.CENTER_VERTICAL); typed.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, host.px(22)); typed.setTextColor(-1); typed.setImeOptions(EditorInfo.IME_ACTION_SEARCH | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        typed.setOnEditorActionListener((v, a, e) -> { String q = v.getText().toString().trim(); keyboard(false); if (now == search) { search.keys.text = q; run(); } else if (now == list) { list.keys.text = q; list.finding = false; list.arrange(); } sync(); return true; }); f.addView(typed, new FrameLayout.LayoutParams(1, 1)); load(); recall(); shelf.found = l -> { if (home.lists.isEmpty()) { home.lists = l; home.invalidate(); } };
    }
    void close() { closed = true; keep.close(); }
    @Override public void get(String url, float w, float h, float round, Covers.Found<Bitmap> f) { if (!closed) covers.ready(url, host.px(Math.round(w)), host.px(Math.round(h)), host.px(Math.round(round)), f); }
    @Override public void row(String url, float w, float h, float round, Covers.Found<Bitmap> f) { if (!closed) covers.plain(url, host.px(Math.round(w)), host.px(Math.round(h)), host.px(Math.round(round)), f); }
    boolean open() { return now != null; }
    private Browse now() { return now; }
    private void say(String s) { Toast.makeText(c, s, Toast.LENGTH_LONG).show(); }
    /** Shown after a request that starts music. */
    private final Spotify.Items started = (x, bad) -> { if (closed()) return; if (bad != null) { say(bad); refuse(); } else soon(); };
    private boolean closed() { return closed; }
    private void soon() { host.again(1200); }
    private void refuse() { host.refused(); }
    static Spotify.Song song(Spotify.Item i, Spotify.Item album) { Spotify.Song s = new Spotify.Song(); s.uri = i.uri; s.title = i.title; s.artist = i.sub; s.small = i.small; s.medium = i.image; s.large = i.large; s.ms = i.ms; s.album = i.album; s.albumId = i.albumId; s.artistId = i.artistId; s.artistName = i.artistName; if (album != null) { s.small = album.small; s.medium = album.image; s.large = album.large; s.album = album.title; s.albumId = album.id; } return s; }
    private void expect(Spotify.Item i) { if (i != null && i.uri != null && i.kind.equals("track")) host.expect(song(i, now == album ? album.data.album : null)); }
    private void expectFirst(List<Spotify.Item> l) { for (Spotify.Item i : l) if (i.uri != null) { expect(i); return; } }
    private void pageEnd() { if (now == list) moreSongs(list.data); if (now == album) moreTracks(album.data); if (now == artist) moreOf(artist.data, artist.data.tab); }

    // ---- moving between pages
    private void show(Browse b, boolean remember) {
        keyboard(false); if (now != null && remember) { trail.push(new Object[]{now, now == list ? list.data : now == album ? album.data : now == artist ? artist.data : null}); while (trail.size() > 12) trail.removeLast(); }
        Browse was = now; now = b; if (b != list) list.finding = false; for (Browse x : all) x.setVisibility(x == b ? View.VISIBLE : View.INVISIBLE); if (was != null && was != b) was.shown(false); melt.setVisibility(View.INVISIBLE); if (b.view() == null) strip.hide(); melt.invalidate(); b.shown(true); b.invalidate(); sync();
    }
    /** The bar shows whenever the page leaves room for it. */
    private void sync() { boolean want = now != null && now.bar(); if (want != shows) { shows = want; low.show(want); } }
    private boolean shows;
    void hide() { keyboard(false); if (now != null) now.shown(false); now = null; strip.hide(); melt.setVisibility(View.INVISIBLE); sync(); trail.clear(); for (Browse x : all) x.setVisibility(View.INVISIBLE); }
    /** One step back; false when there was nothing to go back to. */
    boolean back() {
        if (now == null) return false; if (typed.getVisibility() == View.VISIBLE) { keyboard(false); return true; } if (now == list && list.finding) { list.finding = false; list.invalidate(); sync(); return true; }
        if (trail.isEmpty()) { host.main(); return true; } Object[] t = trail.pop(); if (t[0] == list) list.open((PlaylistPage.Data) t[1]); if (t[0] == album) album.open((AlbumPage.Data) t[1]); if (t[0] == artist) artist.open((ArtistPage.Data) t[1]); show((Browse) t[0], false); return true;
    }
    void progress(long a, long l) { low.set(a, l); }
    void redraw() { if (now != null) { now.invalidate(); low.redraw(); } }
    void volume(int v) { low.knob.set(v); }

    /** Handles a tap; false when it is not about these pages. */
    boolean on(int id) { boolean h = handle(id); sync(); return h; }
    private boolean handle(int id) {
        if (id == Browse.LYRICS) { host.main(); return true; } if (id == Browse.UPNEXT) { host.upNext(); return true; } if (id == Browse.BACK) { back(); return true; }
        if (id >= Browse.MORE) { Spotify.Item i = now == null ? null : now.item(id); if (i != null) host.choose(song(i, now == album ? album.data.album : null)); return true; } if (id == Browse.VIEW) { library.flip(); return true; }
        if (id == Browse.SETTINGS) { size(); show(settings, now != settings); return true; }
        if (id == SettingsPage.WHEEL) { c.startActivity(new Intent(c, Wheel.class)); return true; } if (id >= SettingsPage.TAB && id <= SettingsPage.TAB + 2) { settings.tab = id - SettingsPage.TAB; settings.invalidate(); return true; } if (id >= SettingsPage.INK && id <= SettingsPage.WORDS + 2 || id >= SettingsPage.SWITCH && id < SettingsPage.SWITCH + SettingsPage.KEYS.length) { setting(id); return true; }
        if (id < Browse.HOME || id < 1000 && id > 700) return false; if (!host.ready()) return true;
        if (id == Browse.HOME) { fillHome(); show(home, now != home); }
        else if (id == Browse.LIBRARY) { boolean here = now == library; if (library.items.isEmpty() || here) openTab(here ? library.tab : 0); show(library, !here); }
        else if (id == Browse.SEARCH) { boolean fresh = now != search; if (fresh || search.typing) { search.keys.text = ""; search.outside = false; search.typing = true; } else edit(); show(search, fresh); }
        else if (id == Browse.ARTIST) { Spotify.Song s = host.current(); if (now == album && album.data.album != null) openArtist(album.data.album.artistId, album.data.album.artistName); else if (s != null && s.artistId != null) openArtist(s.artistId, s.artistName); else if (!screen.artist.isEmpty()) openArtist(null, Covers.mainArtist(screen.artist)); else say("Play a song first"); }
        else if (id == Browse.ALBUM) { Spotify.Song s = host.current(); if (s != null && s.albumId != null) openAlbum(s.albumId, null); else say("Waiting for Spotify to name this album"); }
        else if (id == Browse.START || id == Browse.MIXED) start(id == Browse.MIXED);
        else if (id == Browse.FOLLOW) follow(); else if (id == Browse.KEEP) save();
        else if (id == Browse.FIND) find(); else if (id == Browse.TYPE) edit(); else if (id == Browse.CLEAR) { if (now == list) { list.keys.text = ""; list.finding = false; list.arrange(); } else { search.keys.text = ""; edit(); } }
        else if (id >= Browse.SORT && id < Browse.SORT + 3) { list.data.sort = id - Browse.SORT; list.scroll = 0; if (list.data.sort > 0) everySong(); list.arrange(); }
        else if (id >= Browse.TAB && id < Browse.TAB + 5) { int n = id - Browse.TAB; if (now == library) openTab(n); else if (now == search) { search.tab = n; search.scroll = 0; search.invalidate(); } else if (now == artist) { artist.data.tab = n; if (artist.data.out.get(n).isEmpty()) moreOf(artist.data, n); artist.invalidate(); } }
        else if (id >= Browse.CARD && id <= HomePage.PAST + HomePage.NOW) { if (id > HomePage.PAST) playCard(id - HomePage.NOW); else card(id); }
        else if (id >= Keys.CHAR && id <= Keys.OTHER) key(id);
        else if (id >= Browse.ITEM && now != null) { Spotify.Item i = now.item(id); if (i != null) tap(i); }
        return true;
    }

    /** Opens the album or artist of a song from anywhere. */
    void go(Spotify.Song s, boolean toAlbum) { if (!host.ready()) return; if (toAlbum) openAlbum(s.albumId, null); else openArtist(s.artistId, s.artistName); sync(); }

    // ---- filling the pages
    private final Map<Integer, List<Spotify.Item>> tabs = new HashMap<>();
    /** What was on Home and in the Library last time, read before anyone asks for it. */
    private void recall() {
        keep.load("home-lists", (l, age) -> { if (home.lists.isEmpty()) { home.lists = l; home.invalidate(); } }); keep.load("home-top", (l, age) -> { if (home.top.isEmpty()) { home.top = l; home.invalidate(); } }); keep.load("home-mix-" + today(), (l, age) -> { if (home.mix.isEmpty()) { home.mix = l; mixed = today(); home.invalidate(); } });
        for (int i = 0; i < LibraryPage.WHAT.length; i++) { final int n = i; keep.load("library-" + n, (l, age) -> { if (!tabs.containsKey(n)) tabs.put(n, l); }); }
    }
    private static long today() { return System.currentTimeMillis() / 86400000L; }
    private void fillHome() {
        long day = today(), t = SystemClock.elapsedRealtime(); if (home.name.isEmpty()) { home.name = Prefs.of(c).getString("name", ""); spotify.name(n -> { if (!n.isEmpty()) { home.name = n.split(" ")[0]; Prefs.of(c).edit().putString("name", home.name).apply(); home.invalidate(); } }); }
        if (filled == 0 || t - filled > 600000) { filled = t; spotify.page("playlists", 0, (l, n, bad) -> { if (bad != null) { home.message = bad; filled = 0; } else { home.lists = l; keep.save("home-lists", l); } home.invalidate(); }); spotify.page("top|short_term", 0, (l, n, bad) -> { if (bad == null) { home.top = l; keep.save("home-top", l); } home.invalidate(); }); }
        if (mixed != day && !asking) { asking = true; spotify.mix(day, (l, n, bad) -> { asking = false; if (bad != null) home.message = bad; else { home.mix = l; mixed = day; keep.save("home-mix-" + day, l); } home.invalidate(); }); }
    }
    /** Opens with what was there last time, then brings it up to date without moving the page. */
    private void openTab(int n) {
        library.open(n); busy = false; List<Spotify.Item> was = tabs.get(n); if (was == null || was.isEmpty()) { moreLibrary(); return; } join(library.items, copies(was)); library.total = was.size(); library.invalidate(); busy = true;
        spotify.page(LibraryPage.WHAT[n], 0, (l, all, bad) -> { if (closed || library.tab != n) return; busy = false; if (bad != null || l.isEmpty()) return; fresh(n, l); library.total = n == 3 ? l.size() : all; if (!sameSongs(library.items, l)) { library.items.clear(); join(library.items, l); } library.invalidate(); });
    }
    private void fresh(int tab, List<Spotify.Item> l) { tabs.put(tab, new ArrayList<>(l)); keep.save("library-" + tab, l); }
    private static boolean sameSongs(List<Spotify.Item> a, List<Spotify.Item> b) { if (a.size() != b.size()) return false; for (int i = 0; i < a.size(); i++) if (!String.valueOf(a.get(i).uri).equals(b.get(i).uri) || !a.get(i).title.equals(b.get(i).title)) return false; return true; }
    private boolean busy;
    private void moreLibrary() {
        if (busy) return; busy = true; final int tab = library.tab, from = library.items.size(); String what = LibraryPage.WHAT[tab]; if (tab == 3 && from > 0) return;
        spotify.page(what, from, (l, n, bad) -> { if (library.tab != tab || library.items.size() != from) return; busy = false; if (bad != null) { if (from == 0) library.message = bad; library.total = library.items.size(); } else { if (from == 0) fresh(tab, l); join(library.items, l); library.total = l.isEmpty() || tab == 3 ? library.items.size() : n; } library.invalidate(); });
    }
    private static void join(List<Spotify.Item> to, List<Spotify.Item> l) { for (Spotify.Item i : l) i.group = to; to.addAll(l); }

    private void openList(Spotify.Item i) { shelf.used(i.id); PlaylistPage.Data d = new PlaylistPage.Data(), kept = shelf.list(i.id); d.list = i; if (kept != null) { join(d.songs, copies(kept.songs)); d.total = kept.total; } if (kept == null && i.total >= 0) d.total = i.total; d.what = "playlist|" + i.id; if (i.large != null || i.image != null) face(d, i.large != null ? i.large : i.image); list.open(d); show(list, true); if (kept == null) moreSongs(d); }
    private static List<Spotify.Item> copies(List<Spotify.Item> l) { List<Spotify.Item> out = new ArrayList<>(); for (Spotify.Item i : l) { Spotify.Item n = copy(i); n.small = i.small; n.large = i.large; n.album = i.album; n.albumId = i.albumId; n.artistId = i.artistId; n.artistName = i.artistName; out.add(n); } return out; }
    /** A list that is not a Spotify playlist, such as liked songs or today's mix. */
    private PlaylistPage.Data loose(String title, String sub) { PlaylistPage.Data d = new PlaylistPage.Data(); d.list = new Spotify.Item(); d.list.title = title; d.list.sub = sub; d.list.kind = "playlist"; list.open(d); show(list, true); return d; }
    private void face(PlaylistPage.Data d, String url) { covers.toned(url, host.px(268), host.px(268), host.px(16), b -> { if (b != null) { d.cover = b.picture; d.tone = b.tone; list.invalidate(); } }); }
    private void put(PlaylistPage.Data d, List<Spotify.Item> l, String bad) { if (bad != null) d.message = bad; else { join(d.songs, l); d.total = d.songs.size(); dress(d); } if (list.data == d) list.arrange(); }
    private void dress(PlaylistPage.Data d) { if (d.cover == null && !d.list.list && !d.songs.isEmpty() && d.songs.get(0).large != null) face(d, d.songs.get(0).large); }
    private void moreSongs(PlaylistPage.Data d) {
        if (d.busy || d.what == null || d.total >= 0 && d.songs.size() >= d.total && !d.songs.isEmpty()) return; d.busy = true; final int from = d.songs.size();
        spotify.page(d.what, from, (l, n, bad) -> { d.busy = false; if (closed) return; if (bad != null) { d.message = bad; if (from > 0) d.total = from; d.all = false; } else { join(d.songs, l); d.total = l.isEmpty() ? d.songs.size() : n; dress(d); } if (list.data == d) { list.arrange(); if (d.all && d.songs.size() < d.total && d.songs.size() < PlaylistPage.CAP) moreSongs(d); } });
    }
    /** Sorting and finding need every song, so the rest is fetched, up to a limit. */
    private void everySong() { list.data.all = true; moreSongs(list.data); }

    private void openAlbum(String id, Spotify.Item known) {
        AlbumPage.Data d = new AlbumPage.Data(); album.open(d); show(album, true); if (known != null) { d.album = known; dress(d); }
        spotify.one("album", id, null, (i, bad) -> { if (closed) return; if (i == null) { if (d.album == null) d.message = bad; } else { d.album = i; dress(d); moreTracks(d); spotify.has(i.uri, y -> { d.saved = y; album.invalidate(); }); } album.invalidate(); });
    }
    private void dress(AlbumPage.Data d) { String u = d.album.large != null ? d.album.large : d.album.image; if (u != null && d.cover == null) covers.toned(u, host.px(312), host.px(312), host.px(18), b -> { if (b != null) { d.cover = b.picture; d.tone = b.tone; d.glow = null; album.invalidate(); } }); }
    private void moreTracks(AlbumPage.Data d) { if (d.busy || d.album == null || !d.songs.isEmpty() && d.songs.size() >= d.album.total) return; d.busy = true; final int from = d.songs.size(); spotify.page("album|" + d.album.id, from, (l, n, bad) -> { d.busy = false; if (bad != null) { d.message = bad; if (from > 0) d.album.total = from; } else { for (Spotify.Item i : l) { i.small = d.album.small; i.image = d.album.image; i.album = d.album.title; } join(d.songs, l); if (l.isEmpty()) d.album.total = d.songs.size(); } album.invalidate(); }); }

    private void openArtist(String id, String name) {
        ArtistPage.Data d = new ArtistPage.Data(); artist.open(d); show(artist, true);
        spotify.one("artist", id, name, (i, bad) -> { if (closed) return; if (i == null) { d.message = bad; artist.invalidate(); return; } d.artist = i; String u = i.image != null ? i.image : i.large; if (u != null) covers.ready(u, host.px(100), host.px(100), host.px(50), b -> { d.face = b; artist.invalidate(); });
            for (int g = 0; g < 3; g++) moreOf(d, g); spotify.mostBy(i.id, i.title, (l, n, none) -> { d.mine = n >= 0; join(d.songs, l); artist.invalidate(); }); spotify.has(i.uri, y -> { d.followed = y; artist.invalidate(); }); artist.invalidate(); });
    }
    private void moreOf(ArtistPage.Data d, int g) {
        final List<Spotify.Item> to = d.out.get(g); if (d.artist == null || d.total[g] >= 0 && to.size() >= d.total[g] || d.waiting[g]) return; d.waiting[g] = true; final int from = to.size();
        spotify.page("by|" + d.artist.id + "|" + ArtistPage.WHAT[g], from, (l, n, bad) -> { d.waiting[g] = false; join(to, l); d.total[g] = bad != null || l.isEmpty() ? to.size() : n;
            if (g < 2) for (Spotify.Item i : l) if (d.latest == null || i.added.compareTo(d.latest.added) > 0) { d.latest = i; d.cover = null; String u = i.image; if (u != null) covers.toned(u, host.px(124), host.px(124), host.px(14), b -> { if (b != null && d.latest == i) { d.cover = b.picture; d.tone = b.tone; artist.invalidate(); } }); } artist.invalidate(); });
    }

    /** Pages that need something opened first, for the simulated device. */
    void demo(String to) { if (to.equals("playlist")) spotify.page("playlists", 0, (l, n, bad) -> { openList(l.get(0)); sync(); }); else { show(search, now != search); search.keys.text = "Demo"; run(); sync(); } }
    // ---- what taps do
    private void card(int id) {
        if (now == artist) { Spotify.Item i = artist.data.latest; if (i != null) spotify.playFrom(i.uri, null, false, started); return; }
        if (id == HomePage.MIX) { if (home.mix.isEmpty()) return; List<Spotify.Item> l = new ArrayList<>(home.mix); put(loose("Your mix", "New every morning"), l, null); }
        if (id == HomePage.LIKED) { PlaylistPage.Data d = loose("Liked songs", "Your Spotify"); d.what = "liked"; moreSongs(d); }
        if (id == HomePage.TOP) { PlaylistPage.Data d = loose("Most played", "This month"); d.what = "top|short_term"; moreSongs(d); }
        if (id == HomePage.PAST) { PlaylistPage.Data d = loose("Back to " + home.year, "Songs you liked then"); spotify.past(home.year, (l, y, bad) -> { if (closed) return; if (bad == null) { home.year = y; d.list.title = "Back to " + y; } put(d, l, bad); }); }
    }
    /** The small play buttons on the home page start the list without opening it. */
    private void playCard(int id) {
        Page go = (l, bad) -> { if (closed) return; if (bad != null) { say(bad); return; } List<Spotify.Item> all = new ArrayList<>(l); if (screen.shuffle) Collections.shuffle(all); expectFirst(all); spotify.play(all, 0, started); };
        if (id == HomePage.TOP && !home.top.isEmpty()) go.on(home.top, null); else if (id == HomePage.PAST) spotify.past(home.year, (l, y, bad) -> { if (bad == null) { home.year = y; home.invalidate(); } go.on(l, bad); }); else spotify.page(id == HomePage.TOP ? "top|short_term" : "liked", 0, (l, n, bad) -> go.on(l, bad));
    }
    private interface Page { void on(List<Spotify.Item> l, String bad); }
    private void tap(Spotify.Item i) {
        if (now == search) { remember(i); if (host.moving()) { if (!i.kind.equals("track")) { spotify.playFrom(i.uri, null, false, started); return; } } }
        if (i.kind.equals("playlist")) openList(i); else if (i.kind.equals("album")) openAlbum(i.id, i); else if (i.kind.equals("artist")) openArtist(i.id, i.title); else song(i);
    }
    /** Plays one song and carries on with the list it was tapped in. */
    private void song(Spotify.Item i) {
        expect(i);
        if (now == list && list.data.list.list && list.plain()) { spotify.playFrom(list.data.list.uri, i.uri, false, started); return; } if (now == album) { spotify.playFrom(album.data.album.uri, i.uri, false, started); return; }
        List<Spotify.Item> l = now == list ? list.seen() : i.group; int n = l == null ? -1 : l.indexOf(i); if (n < 0) { l = Collections.singletonList(i); n = 0; } spotify.play(l, n, started);
    }
    /** The first song of a playlist, when its songs are already here. */
    Spotify.Song opening(String uri) { PlaylistPage.Data d = uri == null ? null : shelf.list(uri.replaceAll(".*:", "")); if (d != null) for (Spotify.Item i : d.songs) if (i.uri != null) return song(i, null); return null; }
    private void start(boolean mix) {
        // With shuffle on, Spotify would begin with a song of its own choice. The choice is made here instead, so the right one shows at once.
        boolean mixed = mix || screen.shuffle; if (now == artist) { if (artist.data.artist == null) return; if (mix) host.mixed(); spotify.playFrom(artist.data.artist.uri, null, mix, started); return; }
        boolean whole = now == list && list.data.list.list && list.plain() || now == album; if (now == album && album.data.album == null) return;
        List<Spotify.Item> l = new ArrayList<>(); for (Spotify.Item i : now == home ? home.mix : now == library ? library.items : now == album ? album.data.songs : list.seen()) if (i.uri != null) l.add(i); if (mixed) Collections.shuffle(l);
        if (l.isEmpty() && !whole) { say("The songs are still loading"); return; } if (mix) host.mixed(); if (!l.isEmpty()) expect(l.get(0)); if (whole) spotify.playFrom(now == album ? album.data.album.uri : list.data.list.uri, mixed && !l.isEmpty() ? l.get(0).uri : null, mix, started); else spotify.play(l, 0, started);
    }
    private void follow() {
        if (now == artist && artist.data.artist != null) { final ArtistPage.Data d = artist.data; d.followed = !d.followed; artist.invalidate(); spotify.keep(d.artist.uri, d.followed, (x, bad) -> { if (bad != null) { d.followed = !d.followed; artist.invalidate(); say(signIn(bad)); } }); }
        if (now == search && !search.get(3).isEmpty()) { search.followed = !search.followed; search.invalidate(); spotify.keep(search.get(3).get(0).uri, search.followed, (x, bad) -> { if (bad != null) { search.followed = !search.followed; search.invalidate(); say(signIn(bad)); } }); }
    }
    private static String signIn(String bad) { return bad.contains("permission") ? "Following needs a new Spotify sign-in first" : bad; }
    private void save() { final AlbumPage.Data d = album.data; if (d.album == null) return; d.saved = !d.saved; album.invalidate(); spotify.keep(d.album.uri, d.saved, (x, bad) -> { if (bad != null) { d.saved = !d.saved; album.invalidate(); say(bad); } }); }

    // ---- searching
    private void find() { if (host.moving()) { say("Typing works when you're parked"); return; } list.finding = true; list.scroll = 0; everySong(); list.invalidate(); }
    private void edit() { if (host.moving()) return; if (now == list) { find(); return; } search.typing = true; search.outside = false; search.invalidate(); }
    private void key(int id) {
        if (host.moving()) { say("Typing works when you're parked"); return; } Keys k = now == list ? list.keys : search.keys;
        if (id == Keys.OTHER) { keyboard(true); return; } if (id == Keys.ENTER) { if (now == list) { list.finding = false; list.invalidate(); } else run(); return; } if (k.press(id)) { if (now == list) { list.scroll = 0; list.arrange(); } else search.invalidate(); }
    }
    private int asked;
    private void run() {
        String q = search.keys.text.trim(); if (q.isEmpty()) return; search.typing = false; search.outside = false; search.tab = 0; search.scroll = 0; search.found = new HashMap<>(); search.followed = false; search.message = "Searching"; search.invalidate(); final int n = ++asked;
        spotify.find(q, (m, bad) -> { if (n != asked || closed) return; search.found = m; if (bad != null) search.message = bad; List<Spotify.Item> a = m.get("artists"); if (a != null) spotify.has(a.get(0).uri, y -> { if (n == asked) { search.followed = y; search.invalidate(); } }); search.invalidate(); });
    }
    private void keyboard(boolean on) {
        InputMethodManager m = c.getSystemService(InputMethodManager.class); if (!on) { if (typed.getVisibility() != View.VISIBLE) return; typed.setVisibility(View.INVISIBLE); typed.clearFocus(); m.hideSoftInputFromWindow(typed.getWindowToken(), 0); search.outside = false; if (now != null) now.invalidate(); return; }
        boolean l = now == list; FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) typed.getLayoutParams(); p.width = host.px(l ? 400 : 640); p.height = host.px(48); p.leftMargin = host.px(l ? 458 : 146); p.topMargin = host.px(l ? 20 : 24); typed.setLayoutParams(p); typed.setBackgroundColor(l ? 0xFF2C2B2D : 0xFF302F31);
        typed.setText(l ? list.keys.text : search.keys.text); typed.setSelection(typed.getText().length()); search.outside = !l; typed.setVisibility(View.VISIBLE); typed.requestFocus(); m.showSoftInput(typed, 0); now.invalidate();
    }
    /** Called when the car starts or stops moving. */
    void driving(boolean moving) { if (moving) { keyboard(false); if (list.finding) list.finding = false; } if (now != null) now.invalidate(); sync(); }

    private void remember(Spotify.Item i) {
        for (Iterator<Spotify.Item> x = search.recent.iterator(); x.hasNext(); ) if (String.valueOf(x.next().uri).equals(i.uri)) x.remove(); Spotify.Item n = copy(i); search.recent.add(0, n); while (search.recent.size() > 6) search.recent.remove(6); JSONArray a = new JSONArray();
        try { for (Spotify.Item r : search.recent) a.put(new JSONObject().put("k", r.kind).put("i", r.id).put("t", r.title).put("s", r.sub).put("p", r.image).put("u", r.uri).put("m", r.ms).put("n", r.total)); } catch (JSONException e) { return; } Prefs.of(c).edit().putString("found", a.toString()).apply();
    }
    /** A fresh copy, so its picture is loaded at the size this page needs. */
    private static Spotify.Item copy(Spotify.Item i) { Spotify.Item n = new Spotify.Item(); n.kind = i.kind; n.id = i.id; n.title = i.title; n.sub = i.sub; n.image = i.image; n.small = i.small; n.large = i.large; n.year = i.year; n.uri = i.uri; n.ms = i.ms; n.total = i.total; n.list = i.kind.equals("playlist"); return n; }
    private void load() { try { JSONArray a = new JSONArray(Prefs.of(c).getString("found", "[]")); for (int k = 0; k < a.length(); k++) { JSONObject o = a.getJSONObject(k); Spotify.Item n = new Spotify.Item(); n.kind = o.getString("k"); n.id = o.optString("i", null); n.title = o.getString("t"); n.sub = o.optString("s"); n.image = o.isNull("p") ? null : o.optString("p"); n.uri = o.getString("u"); n.ms = o.optLong("m"); n.total = o.optInt("n", -1); n.list = n.kind.equals("playlist"); search.recent.add(n); } } catch (JSONException e) { search.recent.clear(); } }

    // ---- settings
    private void size() { covers.size(n -> { if (n != null) { settings.stored = n; settings.invalidate(); } }); }
    private void setting(int id) {
        if (id == SettingsPage.WIPE) covers.clear(ok -> { shelf.forget(); keep.clear(); host.forget(); size(); say("Saved covers and lyrics cleared"); });
        else if (id >= SettingsPage.SWITCH) toggle(SettingsPage.KEYS[id - SettingsPage.SWITCH]);
        else if (id >= SettingsPage.WORDS) { int n = id - SettingsPage.WORDS; if (Prefs.on(c, Prefs.LYRICS) != n > 0) Prefs.flip(c, Prefs.LYRICS); if (n > 0 && Prefs.on(c, Prefs.ABC) != (n == 2)) Prefs.flip(c, Prefs.ABC); host.lyrics(); } else if (id >= SettingsPage.RICH) { Prefs.num(c, Look.RICH, id - SettingsPage.RICH, true); host.recolour(); } else if (id >= SettingsPage.INK) { Prefs.num(c, Look.INK, id - SettingsPage.INK, true); host.recolour(); }
        settings.invalidate();
    }
    private void toggle(String k) { { if (k.equals(Talk.KEY)) { Talk.flip(c); return; } Prefs.flip(c, k); if (k.equals(Prefs.TRIPS) && !Prefs.on(c, k)) Usual.forget(c); if (k.equals(Prefs.HINTS) && Prefs.on(c, k)) Hints.again(c); if (k.equals(Prefs.AHEAD)) { if (Prefs.on(c, k)) shelf.start(); else shelf.pause(); } if (k.equals(Prefs.NIGHT)) host.night(); if (k.equals(Prefs.LYRICS)) host.lyrics(); }
    }
}
