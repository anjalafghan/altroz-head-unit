package com.altroz.nowplaying;

import android.content.Context;
import android.graphics.*;
import java.util.*;

/** An album: large cover, its colour glowing from the top, and all its songs. */
class AlbumPage extends Browse {
    static class Data { Spotify.Item album; final List<Spotify.Item> songs = new ArrayList<>(); int tone = Look.GREY; String message = "Loading songs"; Bitmap cover; float scroll; boolean saved, busy; LinearGradient glow; }
    Data data = new Data(); private final Runnable more; private static final float TOP = 86, ROW = 52;
    AlbumPage(Context c, Tap tap, Screen from, Art art, Runnable more) { super(c, tap, from, art); this.more = more; }
    void open(Data d) { data.scroll = scroll; data = d; scroll = d.scroll; invalidate(); }
    @Override int here() { return LIBRARY; }
    private final RectF view = new RectF(356, TOP, 936, 600); @Override RectF view() { return data.album == null ? null : view; } @Override int rows() { return data.songs.size(); } @Override float rowHigh() { return ROW; } @Override float headHigh() { return 2; } @Override float after() { return 100; }
    @Override void moved() { if (data.album != null && data.album.total > data.songs.size() && scroll > scrollMax - 700) more.run(); }
    @Override Slip slip(int n) { return track(data.songs.get(n), n + 1); } @Override Spotify.Item what(int n) { return data.songs.get(n); }
    @Override void page(Canvas c) {
        Spotify.Item a = data.album; if (a == null) { round(c, BACK, Bar.BACK, 24, 20, 48, -1); note(c, data.message, 90, 51, 800); return; }
        if (data.glow == null) data.glow = new LinearGradient(0, 0, 0, 442, data.tone, Look.BG, Shader.TileMode.CLAMP); p.setColor(-1); p.setShader(data.glow); c.drawRect(0, 0, 1024, 600, p); p.setShader(null);
        for (int i = 4; i > 0; i--) Bar.piece(c, 28 - i * 2, 28 - i, 312 + i * 4, 312 + i * 4, 20 + i * 2, 0x14000000); if (data.cover != null) place(c, data.cover, 28, 24, 312, 312); else Bar.piece(c, 28, 24, 312, 312, 18, 0x24FFFFFF);
        text(c, a.year.isEmpty() ? "Album" : "Album, " + a.year, 30, 364, 17, 0xBFFFFFFF, body, 300); t.setTextScaleX(1.2f); boolean brief = wide(a.title, 46, heavy) < 312; t.setTextScaleX(1); fit(c, a.title, 28, brief ? 404 : 396, brief ? 42 : 34, 22, 312); text(c, a.sub, 30, 428, 19, -1, bold, 300); zone(ARTIST, 20, 406, 320, 32);
        float x = pill(c, START, "Play", Bar.PLAY, true, 28, 446, 54); x = round(c, MIXED, Bar.SHUF, x, 446, 54, -1); round(c, KEEP, data.saved ? Bar.LOVE : -Bar.LOVE, x, 446, 54, data.saved ? Bar.PINK : -1);
        if (data.songs.isEmpty()) note(c, data.message, 384, 126, 520); round(c, BACK, Bar.BACK, 372, 20, 48, -1); t.setTextScaleX(1.08f); text(c, "Songs", 436, 53, 25, -1, bold, 200); t.setTextScaleX(1); if (a.total > 0) right(c, a.total == 1 ? "1 song" : a.total + " songs", 914, 52, 17, 0xADFFFFFF, body); Bar.piece(c, 376, 80, 552, 1.5f, 0, 0x24FFFFFF);
    }
}
