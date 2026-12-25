package com.altroz.nowplaying;

import android.content.Context;
import android.graphics.*;
import java.util.*;

/** Search: large keys when parked, results by kind, and only one-tap choices while the car moves. */
class SearchPage extends Browse {
    static final String[] TABS = {"All", "Songs", "Albums", "Artists", "Playlists"}, WHAT = {"", "tracks", "albums", "artists", "playlists"};
    final Keys keys = new Keys(); boolean typing = true, outside, followed; int tab; String message = ""; Map<String, List<Spotify.Item>> found = new HashMap<>(); final List<Spotify.Item> recent = new ArrayList<>();
    SearchPage(Context c, Tap tap, Screen from, Art art) { super(c, tap, from, art); }
    @Override int here() { return SEARCH; }
    @Override boolean bar() { return !typing || from.moving; }
    List<Spotify.Item> get(int n) { List<Spotify.Item> l = found.get(WHAT[n]); return l == null ? Collections.emptyList() : l; }
    @Override void page(Canvas c) {
        boolean moving = from.moving; if (!moving && !typing && rows() == 0 && (tab > 0 || found.isEmpty())) note(c, found.isEmpty() ? message : tab == 1 ? "No songs found" : "Nothing found here", 28, 168, 880);
        round(c, BACK, Bar.BACK, 24, 24, 48, -1); Bar.piece(c, 84, 20, 846, 56, 28, typing && !moving ? 0x24FFFFFF : 0x17FFFFFF); Bar.icon(c, Bar.FIND, 116, 48, 1.2f, moving ? 0x80FFFFFF : -1);
        if (moving) text(c, "Tap the microphone and say a song", 146, 55, 21, 0xADFFFFFF, body, 640);
        else { String q = keys.text; if (!outside) text(c, q.isEmpty() ? "Songs, artists, albums" : q, 146, 55.5f, 22, q.isEmpty() ? 0x9EFFFFFF : -1, head, 630); if (typing && !outside) Bar.piece(c, 150 + (q.isEmpty() ? -6 : Math.min(630, wide(q, 22, head))), 34, 2.5f, 28, 1, accent()); zone(TYPE, 84, 10, 722, 76); if (!q.isEmpty()) { Bar.icon(c, Bar.CLOSE, 838, 48, 1.15f, 0xCCFFFFFF); zone(CLEAR, 806, 10, 64, 76); } }
        // While the keys cover the bar, its microphone moves up here.
        if (!bar()) { Bar.piece(c, 878, 24, 48, 48, 24, pressed == Screen.VOICE ? 0x80FFFFFF : 0x24FFFFFF); Bar.icon(c, Bar.MIC, 902, 47.5f, 1.25f, -1); zone(Screen.VOICE, 870, 10, 66, 76); }
        if (moving) driving(c); else if (typing) typing(c); else { tabs(c, TABS, tab, 28, 112); Bar.piece(c, 24, 125.5f, 906, 1, 0, 0x1FFFFFFF); }
    }
    private void typing(Canvas c) {
        title(c, "Recent searches", 28, 114); if (recent.isEmpty()) note(c, "What you find will show here, ready for one tap", 28, 154, 880);
        for (int i = 0; i < Math.min(6, recent.size()); i++) tile(c, recent.get(i), 30 + i * 154, 130, 104, kind(recent.get(i))); if (!outside) keys.draw(c, this, "Search");
    }
    private void driving(Canvas c) {
        boolean show = Prefs.on(getContext(), Prefs.RECENT); if (!show || recent.isEmpty()) { note(c, "Typing opens again when you stop", 28, 124, 880); return; } title(c, "Recent searches", 28, 122);
        for (int i = 0; i < Math.min(6, recent.size()); i++) { Spotify.Item a = recent.get(i); float x = 24 + i % 2 * 457, y = 140 + i / 2 * 124; Bar.piece(c, x, y, 449, 114, 22, pressed == a.key ? 0x33FFFFFF : 0x11FFFFFF); pic(c, a, x + 11, y + 11, 92, 92, a.kind.equals("artist") ? 46 : 14); text(c, a.title, x + 122, y + 53, 24, -1, bold, 240); text(c, kind(a), x + 122, y + 81, 18, 0xADFFFFFF, body, 240); Bar.piece(c, x + 377, y + 31, 52, 52, 26, 0x21FFFFFF); Bar.icon(c, Bar.PLAY, x + 404, y + 57, 1.15f, -1); zone(a, x, y, 449, 114); }
    }
    static String kind(Spotify.Item i) { return i.kind.equals("track") ? "Song" : Character.toUpperCase(i.kind.charAt(0)) + i.kind.substring(1); }
    private boolean listed() { return !typing && !from.moving && !found.isEmpty(); } private static final float TOP = 127;
    private final RectF view = new RectF(0, TOP, 936, 600); @Override RectF view() { return listed() ? view : null; } @Override int rows() { return !listed() || tab == 0 ? 0 : tab == 1 ? get(1).size() : (get(tab).size() + 4) / 5; } @Override float rowHigh() { return tab < 2 ? 62 : 236; } @Override float headHigh() { return tab == 0 ? 666 - TOP : tab == 1 ? 9 : 21; } @Override float after() { return 90; }
    @Override void head(Canvas c) { if (tab == 0) { c.translate(0, -TOP); shift = -TOP; everything(c, 0); } }
    @Override Slip slip(int n) { List<Spotify.Item> l = get(tab); return tab == 1 ? song(l.get(n), n + 1, 20, RIGHT, l.get(n).sub) : tiles(l, n, tab == 2 ? 2 : 0); } @Override Spotify.Item what(int n) { return get(tab).get(tab == 1 ? n : n * 5); }
    private void everything(Canvas c, float s) {
            List<Spotify.Item> a = get(1), b = get(2), m = get(3), l = get(4); title(c, "Songs", 28, 160 - s); for (int i = 0; i < Math.min(4, a.size()); i++) row(c, a.get(i), 0, 172 + i * 62 - s, 14, 596, a.get(i).sub); if (a.isEmpty()) note(c, "No songs", 28, 200 - s, 400);
            if (!b.isEmpty()) { title(c, "Albums", 28, 452 - s); for (int i = 0; i < Math.min(4, b.size()); i++) tile(c, b.get(i), 28 + i * 143, 466 - s, 130, b.get(i).year); }
            if (!m.isEmpty()) { Spotify.Item w = m.get(0); title(c, "Artists", 632, 160 - s); if (pressed == w.key) Bar.piece(c, 624, 170 - s, 306, 66, 33, 0x1FFFFFFF); pic(c, w, 632, 175 - s, 56, 56, 28); String f = followed ? "Following" : "Follow"; float fw = wide(f, 18, bold) + 36; text(c, w.title, 704, 210 - s, 20.5f, -1, bold, 930 - fw - 716); zone(w, 624, 170 - s, 300 - fw, 66); Bar.piece(c, 930 - fw, 179 - s, fw, 48, 24, pressed == FOLLOW ? 0x40FFFFFF : 0x21FFFFFF); text(c, f, 948 - fw, 209 - s, 18, -1, bold, 120); zone(FOLLOW, 926 - fw, 172 - s, fw + 10, 62); }
            float y = m.isEmpty() ? 160 : 272; if (!l.isEmpty()) { title(c, "Playlists", 632, y - s); for (int i = 0; i < Math.min(5, l.size()); i++) row(c, l.get(i), 0, y + 12 + i * 62 - s, 618, RIGHT + 6, l.get(i).sub); }
    }
}
