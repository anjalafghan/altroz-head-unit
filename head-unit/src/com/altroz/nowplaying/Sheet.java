package com.altroz.nowplaying;

import android.content.Context;
import android.graphics.*;
import android.view.MotionEvent;
import java.util.*;

/** Slides up over the main page: the songs to come as a list, the one that plays, one-tap playlists and shortcuts. */
class Sheet extends PullPage {
    static final int CLOSE = 70, JUMP = 80; private static final float SIDE = 632, TILE = 180;
    private final Screen from; final List<Spotify.Item> jump = new ArrayList<>(); final Lane lane;
    /** Music pages along the bottom. */
    private static final int[] ROWS = {Browse.HOME, Browse.ARTIST, Browse.ALBUM, Browse.LIBRARY, Browse.SEARCH, Browse.SETTINGS}, MARKS = {Bar.HOUSE, Bar.PERSON, Bar.DISC, Bar.LIST, Bar.FIND, Bar.GEAR}; private static final String[] NAMES = {"Home", "Artist", "Album", "Playlists", "Search", "Settings"};
    private static RectF tile(int i) { float x = SIDE + i % 2 * (TILE + 8), y = 222 + i / 2 * 96; return new RectF(x, y, x + TILE, y + 88); }
    Sheet(Context c, Tap tap, Screen from, Lane lane) {
        super(c, tap, CLOSE); this.from = from; this.lane = lane; rider = lane;
        hit.put(Screen.VOICE, new RectF(Bar.SPEAK, 516, 1024, 600)); hit.put(Screen.HOME, new RectF(938, 8, 994, 56)); hit.put(CLOSE, new RectF(30, 516, 86, 600));
        for (int i = 0; i < 6; i++) hit.put(ROWS[i], new RectF(93 + i * (WIDE + 7), 516, 93 + WIDE + i * (WIDE + 7), 600));
        for (int i = 0; i < 6; i++) hit.put(JUMP + i, tile(i));
    }
    /** For a phone without the owner's Spotify there are no playlists here, and two wide buttons take the bottom. */
    private static final int[] FEW = {Screen.HOME, Browse.SETTINGS}, FEW_MARKS = {Bar.CAR, Bar.GEAR}; private static final String[] FEW_NAMES = {"Car home", "Settings"}; private static final float WIDE = (838 - 5 * 7) / 6f, FEW_W = (838 - 7) / 2f;
    void open() { Hints.used(Hints.LIST); lane.open(84, 506); invalidate(); slideUp(); }
    private static boolean top(float x, float y) { return x > 926 && y < 62; }
    @Override int find(float x, float y) {
        if (y > 506 && x > Bar.SPEAK - 5) return Screen.VOICE; if (from.guest) { if (y > 506 && x > 90) return FEW[Math.min(1, (int) ((x - 90) / (FEW_W + 7)))]; return y > 506 ? CLOSE : 0; } if (top(x, y)) return Screen.HOME;
        int id = super.find(x, y); return id >= JUMP && id < JUMP + 6 && (!from.linked || id - JUMP >= jump.size()) ? 0 : id;
    }
    private final Typeface bold = Typeface.create("sans-serif", Typeface.BOLD);
    @Override protected void onDraw(Canvas c) {
        int page = Look.mix(from.bg, 0xFF000000, .2f), chip = Bar.chip(page); c.scale(getWidth() / 1024f, getHeight() / 600f); c.drawColor(page); Bar.piece(c, 482, 12, 60, 5, 2.5f, 0x80FFFFFF);
        t.setTextScaleX(1.08f); text(c, from.listTitle, 30, 44, 22, -1, bold, 300); t.setTextScaleX(1); t.setTypeface(body); t.setTextSize(22); text(c, from.clock, (from.guest ? 994 : 920) - Fit.width(t, from.clock), 42, 22, 0xE0FFFFFF, body, 160);
        if (lane.count() == 0) text(c, from.none(), 34, 130, 20, 0xB3FFFFFF, body, 560);
        boolean has = !from.title.isEmpty(); Bar.piece(c, SIDE, 84, 368, 100, 24, chip); if (from.skin != null) c.drawBitmap(from.skin.card, null, set(SIDE + 10, 94, 80, 80), p); else { Bar.piece(c, SIDE + 10, 94, 80, 80, 12, 0x24FFFFFF); Bar.icon(c, Bar.DISC, SIDE + 50, 134, 2, 0x59FFFFFF); }
        text(c, has ? "Playing now" : "Nothing playing", SIDE + 106, 112, 16, 0xB3FFFFFF, body, 250); if (has) { text(c, from.name(), SIDE + 106, 140, 21, -1, bold, 250); text(c, from.singer(), SIDE + 106, 165, 17, 0xC7FFFFFF, body, 250); }
        if (!from.guest && from.linked && !jump.isEmpty()) { text(c, "Jump back in", SIDE + 2, 211, 18, 0xE0FFFFFF, head, 300);
            for (int i = 0; i < Math.min(6, jump.size()); i++) { Spotify.Item a = jump.get(i); RectF b = hit.get(JUMP + i); float x = b.left, y = b.top;
                if (a.uri == null) { Bar.piece(c, x, y, TILE, 88, 18, Look.ink(from.accent, 2)); Bar.icon(c, Bar.LOVE, x + 28, y + 28, 1.7f, Bar.INK); } else { if (a.img != null) crop(c, a.img, x, y, TILE, 88, 18); else Bar.piece(c, x, y, TILE, 88, 18, 0x1FFFFFFF); Bar.piece(c, x, y, TILE, 88, 18, 0x66000000); }
                text(c, a.title, x + 13, y + 73, 18, a.uri == null ? Bar.INK : -1, bold, TILE - 24); if (pressed == JUMP + i) Bar.piece(c, x, y, TILE, 88, 18, 0x33FFFFFF); } }
        Bar.piece(c, 30, 516, 56, 64, 22, pressed == CLOSE ? Bar.lit(chip) : chip); Bar.icon(c, Bar.DOWN, 58, 548, 1.24f, -1);
        Bar.piece(c, Bar.SPEAK, 516, 56, 64, 22, pressed == Screen.VOICE ? Bar.lit(chip) : chip); Bar.icon(c, Bar.MIC, Bar.SPEAK + 28, 548, 1.3f, -1);
        if (from.guest) { for (int i = 0; i < 2; i++) { float x = 93 + i * (FEW_W + 7); Bar.piece(c, x, 516, FEW_W, 64, 22, pressed == FEW[i] ? Bar.lit(chip) : chip); t.setTypeface(head); t.setTextSize(20); float l = x + (FEW_W - Fit.width(t, FEW_NAMES[i]) - 38) / 2; Bar.icon(c, FEW_MARKS[i], l + 12, 548, 1.3f, -1); text(c, FEW_NAMES[i], l + 38, 555, 20, -1, head, 200); } return; }
        for (int i = 0; i < 6; i++) { float x = 93 + i * (WIDE + 7); Bar.piece(c, x, 516, WIDE, 64, 22, pressed == ROWS[i] ? Bar.lit(chip) : chip); t.setTypeface(head); t.setTextSize(18); float l = x + (WIDE - Fit.width(t, NAMES[i]) - 34) / 2; Bar.icon(c, MARKS[i], l + 11, 548, 1.2f, -1); text(c, NAMES[i], l + 34, 554.5f, 18, -1, head, 110); }
        RectF b = hit.get(Screen.HOME); Bar.piece(c, b.left, b.top, b.width(), b.height(), 18, pressed == Screen.HOME ? Bar.lit(chip) : chip); Bar.icon(c, Bar.CAR, b.centerX(), b.centerY(), 1.25f, -1);
    }
    /** Same as every page's text, but remembers the measuring. */
    @Override void text(Canvas c, String s, float x, float base, float size, int color, Typeface f, float max) { t.setTypeface(f); t.setTextSize(size); t.setColor(color); c.drawText(Fit.cut(t, s, max), x, base, t); }
}
