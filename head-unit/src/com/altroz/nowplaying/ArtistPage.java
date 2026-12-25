package com.altroz.nowplaying;

import android.content.Context;
import android.graphics.*;
import java.util.*;

/** An artist: newest release, what the user plays most by them, and everything they have put out. */
class ArtistPage extends Browse {
    static final String[] TABS = {"Albums", "Singles", "Appears on"}, WHAT = {"album", "single", "appears_on"};
    static class Data { Spotify.Item artist, latest; String message = "Loading"; final List<Spotify.Item> songs = new ArrayList<>(); final List<List<Spotify.Item>> out = Arrays.asList(new ArrayList<>(), new ArrayList<>(), new ArrayList<>()); final int[] total = {-1, -1, -1}; int tab, tone = Look.GREY; boolean mine = true, followed; final boolean[] waiting = new boolean[3]; Bitmap face, cover; float scroll; }
    Data data = new Data(); private final Runnable more;
    ArtistPage(Context c, Tap tap, Screen from, Art art, Runnable more) { super(c, tap, from, art); this.more = more; }
    void open(Data d) { data.scroll = scroll; data = d; scroll = d.scroll; invalidate(); }
    private static final float HEAD = 482; private final RectF view = new RectF(0, 0, 936, 600); @Override RectF view() { return data.artist == null ? null : view; } @Override int rows() { return (data.out.get(data.tab).size() + 4) / 5; } @Override float rowHigh() { return 236; } @Override float headHigh() { return HEAD; } @Override float after() { return 90; }
    @Override void moved() { if (data.total[data.tab] > data.out.get(data.tab).size() && scroll > scrollMax - 500) more.run(); }
    @Override void head(Canvas c) { top(c); } @Override Slip slip(int n) { return tiles(data.out.get(data.tab), n, 1); } @Override Spotify.Item what(int n) { return data.out.get(data.tab).get(n * 5); }
    @Override void page(Canvas c) {
        if (data.artist == null) { round(c, BACK, Bar.BACK, 24, 46, 48, -1); note(c, data.message, 90, 77, 800); } }
    /** Everything above the albums. */
    private void top(Canvas c) {
        final Data d = data; final float s = 0;
        List<Spotify.Item> l = d.out.get(d.tab); round(c, BACK, Bar.BACK, 24, 46 - s, 48, -1); if (d.face != null) place(c, d.face, 90, 20 - s, 100, 100); else { Bar.piece(c, 90, 20 - s, 100, 100, 50, 0x1FFFFFFF); Bar.icon(c, Bar.PERSON, 140, 70 - s, 2.6f, 0x73FFFFFF); }
        String follow = d.followed ? "Following" : "Follow"; float w = wide(follow, 19, bold) + (d.followed ? 66 : 48), x = RIGHT - w; Bar.piece(c, x, 44 - s, w, 52, 26, pressed == FOLLOW ? 0x40FFFFFF : 0x21FFFFFF); if (d.followed) Bar.icon(c, Bar.TICK, x + 28, 70 - s, 1.1f, -1); text(c, follow, x + (d.followed ? 45 : 24), 77 - s, 19, -1, bold, 200); zone(FOLLOW, x - 4, 38 - s, w + 8, 64);
        float px = x - 10 - (wide("Play", 19, bold) + 66); pill(c, START, "Play", Bar.PLAY, true, px, 44 - s, 52); text(c, "Artist", 212, 48 - s, 17, 0xA0FFFFFF, body, 200); fit(c, d.artist.title, 210, 92 - s, 44, 26, px - 230);

        title(c, "Latest release", 28, 160 - s); Bar.piece(c, 24, 176 - s, 318, 250, 26, d.latest == null ? Look.CARD : d.tone); Spotify.Item n = d.latest;
        if (n != null) { if (d.cover != null) place(c, d.cover, 42, 194 - s, 124, 124); else Bar.piece(c, 42, 194 - s, 124, 124, 14, 0x24FFFFFF); boolean single = n.total >= 0 && n.total < 4; text(c, single ? "Single" : "Album", 184, 216 - s, 17, 0xBFFFFFFF, body, 140); text(c, day(n.added), 184, 242 - s, 17, -1, head, 146); if (n.total > 0) text(c, n.total == 1 ? "1 song" : n.total + " songs", 184, 268 - s, 17, -1, head, 140);
            String[] two = halves(n.title, 25, 208); if (two[1] == null) big(c, two[0], 42, 398 - s, 25, -1, 208); else { big(c, two[0], 42, 369 - s, 25, -1, 212); big(c, two[1], 42, 399 - s, 25, -1, 212); } Bar.piece(c, 266, 350 - s, 58, 58, 29, 0xFFF4F4F6); Bar.icon(c, Bar.PLAY, 296, 379 - s, 1.35f, d.tone); zone(n, 24, 176 - s, 318, 250); zone(CARD, 256, 340 - s, 86, 86); }
        else note(c, d.total[0] < 0 ? "Loading" : "Nothing yet", 48, 220 - s, 260);
        title(c, d.mine ? "Your most played" : "Songs", 376, 160 - s); if (d.songs.isEmpty()) note(c, "Loading", 384, 214 - s, 500); for (int i = 0; i < Math.min(4, d.songs.size()); i++) { Spotify.Item a = d.songs.get(i); row(c, a, i + 1, 176 + i * 63 - s, 366, RIGHT, a.album); }
        x = 28; for (int i = 0; i < 3; i++) { int col = i == d.tab ? -1 : pressed == TAB + i ? 0xE6FFFFFF : 0x9EFFFFFF; w = wide(TABS[i], 22, head); text(c, TABS[i], x, 462 - s, 22, col, head, 200); float m = 0; if (d.total[i] >= 0) { String q = String.valueOf(d.total[i]); m = wide(q, 14, bold) + 6; text(c, q, x + w + 6, 454 - s, 14, col, bold, 60); } zone(TAB + i, x - 12, 432 - s, w + m + 26, 44); x += w + m + 30; }
        if (l.isEmpty()) note(c, d.total[d.tab] < 0 ? "Loading" : "Nothing here", 28, 478, 500);
    }
    /** "2025-01-31" as 31 Jan 2025. */
    static String day(String s) { try { String[] a = s.split("-"); return a.length < 3 ? a[0] : Integer.parseInt(a[2]) + " " + "JanFebMarAprMayJunJulAugSepOctNovDec".substring(Integer.parseInt(a[1]) * 3 - 3, Integer.parseInt(a[1]) * 3) + " " + a[0]; } catch (RuntimeException e) { return s; } }
    private String[] halves(String s, float size, float max) { t.setTextScaleX(1.2f); String a = s, b = null; if (wide(s, size, heavy) > max) { int cut = -1; for (int i = s.indexOf(' '); i > 0; i = s.indexOf(' ', i + 1)) if (wide(s.substring(0, i), size, heavy) <= max) cut = i; if (cut > 0) { a = s.substring(0, cut); b = s.substring(cut + 1); } } t.setTextScaleX(1); return new String[]{a, b}; }
}
