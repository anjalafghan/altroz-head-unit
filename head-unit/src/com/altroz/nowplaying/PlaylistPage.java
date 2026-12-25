package com.altroz.nowplaying;

import android.content.Context;
import android.graphics.*;
import java.util.*;

/** A playlist, or any list of songs: a card in the cover's colour on the left, the songs on the right. */
class PlaylistPage extends Browse {
    /** One opened list, kept while other pages are looked at. */
    static class Data { Spotify.Item list; String what; final List<Spotify.Item> songs = new ArrayList<>(); int total = -1, sort, tone = Look.GREY; String message = "Loading songs"; Bitmap cover; float scroll; boolean busy, all; }
    static final int CAP = 1000; private static final float TOP = 84, ROW = 62; private static final String[] SORTS = {"Default", "Title", "Album"};
    Data data = new Data(); final Keys keys = new Keys(); boolean finding; private final Runnable more; private List<Spotify.Item> seen = new ArrayList<>();
    PlaylistPage(Context c, Tap tap, Screen from, Art art, Runnable more) { super(c, tap, from, art); this.more = more; }
    void open(Data d) { data.scroll = scroll; data = d; finding = false; keys.text = ""; arrange(); scroll = d.scroll; invalidate(); }
    /** Sorts and filters what has been loaded so far. */
    void arrange() {
        List<Spotify.Item> l = new ArrayList<>(); String w = keys.text.trim().toLowerCase(Locale.ROOT); for (Spotify.Item i : data.songs) if (w.isEmpty() || i.title.toLowerCase(Locale.ROOT).contains(w) || i.sub.toLowerCase(Locale.ROOT).contains(w)) l.add(i);
        if (data.sort > 0) Collections.sort(l, (a, b) -> { String x = data.sort == 1 ? a.title : String.valueOf(a.album), y = data.sort == 1 ? b.title : String.valueOf(b.album); return x.compareToIgnoreCase(y); });
        seen = l; invalidate();
    }
    List<Spotify.Item> seen() { return seen; }
    boolean plain() { return data.sort == 0 && keys.text.trim().isEmpty(); }
    @Override int here() { return LIBRARY; }
    @Override boolean bar() { return !finding; }
    private final RectF view = new RectF(332, TOP, 940, 600); @Override RectF view() { view.bottom = finding ? 330 : 600; return data.list == null ? null : view; } @Override int rows() { return seen.size(); } @Override float after() { return finding ? 6 : 114; } @Override boolean thumb() { return !finding; }
    @Override void moved() { if (data.total > data.songs.size() && scroll > scrollMax - 700) more.run(); }
    @Override Slip slip(int n) { Spotify.Item s = seen.get(n); return song(s, plain() ? n + 1 : 0, 342, RIGHT, s.sub); } @Override Spotify.Item what(int n) { return seen.get(n); }
    @Override void page(Canvas c) {
        if (data.list == null) return; if (seen.isEmpty()) note(c, data.songs.isEmpty() ? data.message : data.all && data.busy ? "Looking through every song" : "No song here matches", 356, 126, 560);
        Bar.piece(c, 24, 20, 300, 488, 28, data.tone); for (int i = 3; i > 0; i--) Bar.piece(c, 40 - i * 2, 40 - i, 268 + i * 4, 268 + i * 4, 18 + i * 2, 0x14000000);
        if (data.cover != null) place(c, data.cover, 40, 36, 268, 268); else { Bar.piece(c, 40, 36, 268, 268, 16, 0x24FFFFFF); Bar.icon(c, data.list.title.equals("Liked songs") ? Bar.LOVE : Bar.QUEUE, 174, 170, 6, 0xCCFFFFFF); }
        String kind = data.list.list ? data.list.sub.isEmpty() ? "Playlist" : "Playlist by " + data.list.sub : data.list.sub; text(c, kind, 44, 338, 17, 0xD0FFFFFF, body, 262); fit(c, data.list.title, 43, 373, 30, 21, 262); text(c, data.total < 0 ? "" : data.total == 1 ? "1 song" : data.total + " songs", 44, 403, 18, 0xDEFFFFFF, body, 262);
        round(c, MIXED, Bar.SHUF, pill(c, START, "Play", Bar.PLAY, true, 42, 434, 54), 434, 54, -1);

        round(c, BACK, Bar.BACK, 348, 20, 48, -1);
        if (finding || !keys.text.isEmpty()) { Bar.piece(c, 408, 20, 520, 48, 24, 0x21FFFFFF); Bar.icon(c, Bar.FIND, 434, 44, 1.1f, -1); String s = keys.text; text(c, s.isEmpty() ? "Find a song here" : s, 458, 51, 20, s.isEmpty() ? 0x9EFFFFFF : -1, head, 400); if (finding) Bar.piece(c, 460 + (s.isEmpty() ? -6 : Math.min(400, wide(s, 20, head))), 32, 2.5f, 24, 1, accent()); Bar.icon(c, Bar.CLOSE, 902, 44, 1.1f, 0xCCFFFFFF); zone(FIND, 404, 12, 468, 64); zone(CLEAR, 872, 12, 62, 64); }
        else { round(c, FIND, Bar.FIND, 408, 20, 48, -1); float x = RIGHT; for (int i = 2; i >= 0; i--) { float w = wide(SORTS[i], 19, bold); x -= w; text(c, SORTS[i], x, 51, 19, i == data.sort ? -1 : 0x94FFFFFF, bold, 120); if (i == data.sort) Bar.piece(c, x, 62, w, 3, 1.5f, Bar.FILL); zone(SORT + i, x - 14, 14, w + 28, 62); x -= 30; } }
        if (finding) { p.setShader(null); p.setStyle(Paint.Style.FILL); p.setColor(Look.BG); c.drawRect(0, 330, 936, 600, p); zone(0, 0, 330, 936, 270); keys.draw(c, this, "Done"); }
    }
}
