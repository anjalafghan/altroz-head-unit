package com.altroz.nowplaying;

import android.content.Context;
import android.graphics.*;
import java.util.*;

/** Everything saved in the user's Spotify: playlists and albums as covers, songs as rows. */
class LibraryPage extends Browse {
    static final String[] TABS = {"Playlists", "Albums", "Liked", "Recent", "Top songs"}, WHAT = {"playlists", "albums", "liked", "recent", "top|short_term"};
    int tab, total; String message = "Loading"; final List<Spotify.Item> items = new ArrayList<>(); private final Runnable more; /** Saved albums as covers to swipe through. */ final Flow flow; private boolean grid;
    LibraryPage(Context c, Tap tap, Screen from, Art art, Runnable more) { super(c, tap, from, art); this.more = more; grid = Prefs.num(c, "albumGrid", 0) == 1; flow = new Flow(c, art, new Flow.Ear() { @Override public void open(Spotify.Item i) { tap.on(i.key); } @Override public void more() { if (total > items.size()) more.run(); } }); }
    private boolean flowing() { return tab == 1 && !grid; }
    /** Swaps between the row of covers and the grid. */ void flip() { grid = !grid; Prefs.num(getContext(), "albumGrid", grid ? 1 : 0, true); scroll = 0; invalidate(); }
    @Override void news() { sync(getVisibility()); } @Override public void setVisibility(int v) { super.setVisibility(v); sync(v); }
    private void sync(int v) { if (flow == null) return; boolean on = v == VISIBLE && flowing(); if (on) flow.set(items); int s = on ? VISIBLE : INVISIBLE; if (flow.getVisibility() != s) flow.setVisibility(s); if (v == VISIBLE && !on) flow.release(); }
    @Override Spotify.Item item(int id) { if (flowing()) for (Spotify.Item i : items) if (i.key == id) return i; return super.item(id); }
    void open(int n) { if (n != tab) flow.start(); tab = n; items.clear(); total = 0; scroll = scrollMax = 0; message = "Loading"; invalidate(); }
    @Override int here() { return LIBRARY; }
    private boolean tiles() { return tab < 2; }
    private final RectF view = new RectF(0, 128, 936, 600); @Override RectF view() { return flowing() ? null : view; } @Override float after() { return 100; } @Override int rows() { return tiles() ? (items.size() + 4) / 5 : items.size(); } @Override float rowHigh() { return tiles() ? 236 : 62; } @Override float headHigh() { return tiles() ? 16 : 10; }
    @Override void moved() { if (total > items.size() && scroll > scrollMax - 700) more.run(); }
    @Override Slip slip(int n) { return tiles() ? tiles(items, n, 0) : song(items.get(n), n + 1, 20, RIGHT, items.get(n).sub); } @Override Spotify.Item what(int n) { return items.get(tiles() ? n * 5 : n); }
    @Override void page(Canvas c) {
        big(c, "Library", 28, 62, 38, -1, 400); if (tab > 1 && !items.isEmpty()) { pill(c, START, "Play", Bar.PLAY, true, 700, 20, 50); round(c, MIXED, Bar.SHUF, 822, 20, 50, -1); }
        if (tab == 1 && !items.isEmpty()) round(c, VIEW, grid ? Bar.FLOW : Bar.GRID, 880, 20, 50, -1);
        if (items.isEmpty()) note(c, message, 28, 176, 880); tabs(c, TABS, tab, 28, 108);
    }
}
