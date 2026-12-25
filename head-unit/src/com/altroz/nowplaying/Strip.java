package com.altroz.nowplaying;

import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.*;
import java.util.*;

/**
 * The list on a browsing page, one for all pages. Every row is a finished picture, painted on the painter's thread and handed to the graphics chip before it comes
 * into view. Scrolling only moves the pictures. A row that is not finished yet leaves its place empty for a moment; the list never waits for it.
 */
class Strip extends ViewGroup {
    static final int W = 936; private static final int AT_ONCE = 2, PAINTING = 2; private static final float AWAY = -4000;
    /** What scrolls along above the rows, kept as one picture between changes. */
    final class Head extends View {
        final Spots spots = new Spots(); boolean waits; Head(Context c) { super(c); }
        @Override public boolean hasOverlappingRendering() { return false; }
        @Override protected void onDraw(Canvas c) { waits = false; spots.clear(); if (!live) return; c.scale(kx, ky); page.paint(this, c); }
    }
    /** A place on the screen that shows one row's picture, with a light behind it while it is pressed. */
    final class Cell extends View {
        int index = Integer.MIN_VALUE; Slip slip; Bitmap pic; Cell(Context c) { super(c); }
        @Override public boolean hasOverlappingRendering() { return false; }
        @Override protected void onDraw(Canvas c) { if (pic == null) return; c.save(); c.scale(kx, ky); page.glow(c, slip); c.restore(); c.drawBitmap(pic, clip.left, 0, null); }
    }
    /** One row's picture, on screen or ready beyond the edges. */
    private static final class Shot { int index = -1; Slip slip, next; Bitmap pic; boolean stale, busy; long due; }
    private float kx = 1, ky = 1; private Browse page; private boolean live; private int rows; private float high = 62, head, top, scroll, most; private boolean bar; private int way = 1;
    final Head first; final Cell[] cells = new Cell[14]; private int used, beyond; private Shot[] shots = new Shot[0]; private int time, painting; private final Rect clip = new Rect(); private final View thumb; private float thumbHigh, all; private Brush brush; private final Runnable placing = this::late, feeding = this::feedLater; private boolean placed, waiting;
    Strip(Context c) {
        super(c); first = new Head(c); addView(first); for (int i = 0; i < cells.length; i++) { cells[i] = new Cell(c); addView(cells[i]); }
        thumb = new View(c) { @Override protected void onDraw(Canvas g) { g.scale(kx, ky); Bar.piece(g, 0, 0, 4, thumbHigh, 2, 0x40FFFFFF); } }; addView(thumb); setWillNotDraw(true); setVisibility(INVISIBLE);
    }
    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) { kx = (r - l) / (float) W; ky = (b - t) / 600f; if (page != null) { forget(); shape(); if (live) page.invalidate(); } }
    @Override public boolean hasOverlappingRendering() { return false; }
    /** Shows this page's list inside v: how high its head and rows are, and how many. */
    void show(Browse p, RectF v, float head, float high, int rows) {
        int l = Math.round(v.left * kx), r = Math.round(Math.min(W, v.right) * kx); boolean same = page == p && this.high == high && this.head == head && clip.left == l && clip.right == r && used > 0; page = p; live = true; this.rows = rows; this.high = high; this.head = head; top = v.top; clip.set(l, Math.round(v.top * ky), r, Math.round(v.bottom * ky)); setClipBounds(clip); all = v.height();
        if (brush == null) brush = new Brush(p.body, p.head); if (!same) { forget(); shape(); } if (getVisibility() != VISIBLE) setVisibility(VISIBLE);
    }
    /** Its pictures stay, so coming back to the same page is instant. */
    void hide() { live = false; removeCallbacks(feeding); waiting = false; setVisibility(INVISIBLE); }
    /** Lets every picture go. */
    void forget() { time++; shots = new Shot[shots.length]; for (int i = 0; i < shots.length; i++) shots[i] = new Shot(); spare.clear(); for (Cell c : cells) { c.index = Integer.MIN_VALUE; c.pic = null; c.slip = null; c.setTranslationY(AWAY); } }
    private void shape() {
        int w = Math.round(W * kx), h = Math.max(1, Math.round(head * ky)); if (first.getWidth() != w || first.getHeight() != h) { first.layout(0, 0, w, h); first.setLayerType(head > 100 ? LAYER_TYPE_HARDWARE : LAYER_TYPE_NONE, null); }
        used = Math.min(cells.length, (int) (600 / high) + 3); beyond = high < 100 ? 8 : 2; shots = new Shot[used + 2 * beyond]; for (int i = 0; i < shots.length; i++) shots[i] = new Shot(); for (int i = 0; i < cells.length; i++) { cells[i].layout(0, 0, w, Math.round(high * ky)); cells[i].setVisibility(i < used ? VISIBLE : INVISIBLE); }
    }
    /** Moves the list here. */
    void to(float s, float most, boolean bar) {
        if (!live) return; if (s != scroll) way = s > scroll ? 1 : -1; scroll = s; this.most = most; this.bar = bar; first.setTranslationY(Math.round((top - s) * ky)); place(); feed();
        if (bar && most > 0) { float h = Math.max(36, all * all / (most + all)); if (h != thumbHigh) { thumbHigh = h; thumb.layout(0, 0, Math.round(4 * kx), Math.round(h * ky)); thumb.invalidate(); } thumb.setTranslationX(932 * kx); thumb.setTranslationY(clip.top + (all - h) * Math.min(1, s / most) * ky); if (thumb.getVisibility() != VISIBLE) thumb.setVisibility(VISIBLE); } else if (thumb.getVisibility() == VISIBLE) thumb.setVisibility(INVISIBLE);
    }
    /** The first row that has a cell: one above what is seen. */
    private int base() { return Math.max(0, (int) Math.floor((scroll - head) / high) - 1); }
    /** Puts every row where it belongs. At most two new ones appear in one frame. */
    private void place() {
        int base = base(), room = AT_ONCE; boolean more = false;
        for (int i = 0; i < used; i++) {
            int n = base + i; Cell c = cells[n % used]; Shot h = n < rows ? shots[n % shots.length] : null; if (h != null && (h.index != n || h.pic == null)) h = null; if (c.index != n || h == null) { c.index = n; c.pic = null; c.slip = null; }
            if (h != null && c.pic != h.pic) { if (room > 0) { room--; c.pic = h.pic; c.slip = h.slip; c.invalidate(); } else more = true; } c.setTranslationY(c.pic == null ? AWAY : Math.round((top + head + n * high - scroll) * ky));
        }
        if (more && !placed) { placed = true; postOnAnimation(placing); }
    }
    private void late() { placed = false; if (live) place(); }

    // ---- painting ahead
    private void feedLater() { waiting = false; feed(); }
    private void feed() { if (!live) return; for (int n; painting < PAINTING && (n = pick()) >= 0; ) start(n); }
    /** The row to paint next: what is seen, then what comes, then what lies behind. */
    private int pick() {
        int base = base(), best = -1, least = Integer.MAX_VALUE, last = (int) ((scroll - head + clip.height() / ky) / high); long now = SystemClock.uptimeMillis(), wake = Long.MAX_VALUE; int seen = base + (scroll > head ? 1 : 0);
        for (int n = Math.max(0, base - beyond), end = Math.min(rows, base - beyond + shots.length); n < end; n++) {
            Shot h = shots[n % shots.length]; if (h.busy) continue; boolean mine = h.index == n, missing = !mine || h.pic == null; if (!missing && !h.stale) continue; if (mine && now < h.due) { wake = Math.min(wake, h.due); continue; }
            int d = n < seen ? (seen - n) * 2 + (way > 0 ? 20 : 0) : n > last ? (n - last) * 2 + (way < 0 ? 20 : 0) : 0; if (!missing) d += d > 0 ? 60 : 1; if (d < least) { least = d; best = n; }
        }
        if (best < 0 && wake < Long.MAX_VALUE && !waiting) { waiting = true; postDelayed(feeding, wake - now); } return best;
    }
    private void start(int n) {
        Shot h = shots[n % shots.length]; Slip s = page.slip(n); if (h.index == n && h.pic != null && s.same(h.slip)) { h.stale = false; h.slip.waits = s.waits; return; }
        if (h.index != n) { free(h.pic); h.pic = null; h.slip = null; h.index = n; } h.stale = false; h.busy = true; h.next = s; h.due = 0; painting++; final int made = time, w = clip.width(), high = Math.round(this.high * ky), left = clip.left; final float kx = this.kx, ky = this.ky; final Bitmap old = take(w, high); final Brush brush = this.brush;
        Easel.run(() -> { Bitmap b = old != null ? old : Bitmap.createBitmap(w, high, Bitmap.Config.ARGB_8888); if (old != null) b.eraseColor(0); Canvas c = new Canvas(b); c.translate(-left, 0); c.scale(kx, ky); brush.draw(c, s); return b; }, b -> {
            painting--; if (made != time) { feed(); return; } if (b == null) { h.busy = false; h.due = SystemClock.uptimeMillis() + 1000; feed(); return; }
            Upload.soon(b, () -> { if (made != time) return; h.busy = false; h.next = null; if (n >= rows || page.what(n) != s.items[0]) free(b); else { free(h.pic); h.pic = b; h.slip = s; if (live) place(); } feed(); }); feed();
        });
    }
    /** Pictures no longer needed are painted over instead of making new ones, once no frame can still be showing them. */
    private static final class Spare { Bitmap b; long at; } private final ArrayDeque<Spare> spare = new ArrayDeque<>();
    private void free(Bitmap b) { if (b == null) return; Spare s = new Spare(); s.b = b; s.at = SystemClock.uptimeMillis(); spare.add(s); while (spare.size() > 4) spare.poll(); }
    private Bitmap take(int w, int h) { Spare s = spare.peek(); if (s == null || SystemClock.uptimeMillis() - s.at < 120) return null; for (Cell c : cells) if (c.pic == s.b) return null; spare.poll(); return s.b.getWidth() == w && s.b.getHeight() == h ? s.b : null; }

    // ---- news
    /** The page has news: rows that now hold another song go at once, the others are painted again only if they changed. */
    void refresh() { for (Shot h : shots) { h.stale = true; h.due = 0; if (h.pic != null && (h.index >= rows || page.what(h.index) != h.slip.items[0])) { free(h.pic); h.pic = null; h.slip = null; } } first.invalidate(); if (live) { place(); feed(); } }
    /** Something with this number is pressed, or no longer is. */
    void refresh(int id) { if (id == 0) return; if (first.spots.holds(id)) first.invalidate(); for (Cell c : cells) if (c.slip != null && c.slip.has(id)) c.invalidate(); }
    /** A cover has come. Rows of several wait a moment for the others. */
    void arrived(int id) { if (first.spots.holds(id)) first.invalidate(); boolean any = false; long now = SystemClock.uptimeMillis(); for (Shot h : shots) if (h.slip != null && h.slip.has(id) || h.next != null && h.next.has(id)) { if (!h.stale) h.due = now + (high > 100 ? 90 : 0); h.stale = any = true; } if (any) feed(); }
    /** The list has come to rest: rows that rushed past ask for their covers now. */
    void rest() { if (!live) return; for (Shot h : shots) if (h.slip != null && h.slip.waits || h.next != null && h.next.waits) { h.stale = true; h.due = 0; } if (first.waits) first.invalidate(); feed(); }
    boolean inside(float x, float y) { return live && x * kx >= clip.left && x * kx < clip.right && y * ky >= clip.top && y * ky < clip.bottom; }
    /** What is seen at this point: 0 for nothing, -1 when it is not on the list. */
    int find(float x, float y) { if (!inside(x, y)) return -1; float at = y - top + scroll; if (at < head) return Math.max(0, first.spots.find(x, at)); int n = (int) ((at - head) / high); Cell c = cells[n % used]; return c.index != n || c.slip == null ? 0 : page.hit(c.slip, x, at - head - n * high); }
    Spotify.Item item(int id) { Spotify.Item i = first.spots.item(id); if (i != null) return i; for (Shot h : shots) if (h.slip != null) for (Spotify.Item x : h.slip.items) if (x.key == id) return x; return null; }
}
