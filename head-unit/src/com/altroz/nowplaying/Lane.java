package com.altroz.nowplaying;

import android.content.Context;
import android.graphics.*;
import android.view.*;
import java.util.*;

/**
 * The songs to come, as a list that can be put in another order: by the handle on the right, or by holding a finger on a row.
 * Every row is a finished picture; scrolling and rearranging only move the pictures.
 */
class Lane extends ViewGroup {
    interface Ear { void play(int at); void choose(Screen.Row r); /** This row now stands in front of the other, or at the end. */ void moved(Screen.Row r, Screen.Row before); }
    static final int LEFT = 24, WIDE = 580; static final float HIGH = 64; private static final float DOTS = 462, GRIP = 520, SLOP = 9; private static final int NONE = 0, ROW = 1, MORE = 2, HANDLE = 3; private static final long HOLD = 420;
    /** One song's place. It keeps its picture wherever it goes. */
    final class Cell extends View {
        Screen.Row row; Bitmap pic, img; boolean busy, stale; float y, goal; Cell(Context c) { super(c); }
        @Override public boolean hasOverlappingRendering() { return false; }
        @Override protected void onDraw(Canvas c) { if (row == null) return; if (row == down && on == ROW) { c.save(); c.scale(kx, ky); Bar.piece(c, 0, 1, WIDE - 4, HIGH - 3, 16, 0x24FFFFFF); c.restore(); } if (pic != null) c.drawBitmap(pic, 0, 0, null); if (row == down && on == MORE) { c.save(); c.scale(kx, ky); Bar.piece(c, DOTS + 5, 8, 48, 48, 24, 0x2EFFFFFF); c.restore(); } }
    }
    private final Ear ear; private final Brush brush; final Map<Screen.Row, Cell> cells = new HashMap<>(); private final ArrayDeque<Cell> spare = new ArrayDeque<>(); private List<Screen.Row> rows = new ArrayList<>(), waiting; private boolean free, waitFree, live; private float kx = 1, ky = 1, top = 84, bottom = 506, scroll, most;
    private final View lift; private Screen.Row held, down; private int on, from; private boolean settling, dragging, caught; private float grab, heldY, fingerY, startY, lastY, startX; private final android.widget.OverScroller glide; private VelocityTracker pace; private final Rect clip = new Rect();
    private final Runnable hold = () -> { if (down != null && on == ROW && free && !dragging) raise(down); }, frame = this::frame; private boolean running;
    Lane(Context c, Typeface body, Typeface head, Ear ear) {
        super(c); this.ear = ear; brush = new Brush(body, head); glide = new android.widget.OverScroller(c); setWillNotDraw(true);
        lift = new View(c) { @Override protected void onDraw(Canvas g) { Cell x = cells.get(held); if (x == null) return; g.save(); g.scale(kx, ky); Bar.piece(g, 0, 0, WIDE - 4, HIGH, 16, 0xFF3A3A40); g.restore(); if (x.pic != null) g.drawBitmap(x.pic, 0, 0, null); } }; lift.setVisibility(INVISIBLE); for (int i = 0; i < 22; i++) spare.add(fresh()); addView(lift);
    }
    private Cell fresh() { Cell c = new Cell(getContext()); c.setVisibility(INVISIBLE); addView(c); return c; }
    @Override public boolean hasOverlappingRendering() { return false; }
    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) { float a = (r - l) / (float) WIDE, z = (b - t) / 600f; boolean other = a != kx || z != ky; kx = a; ky = z; for (Cell c : cells.values()) { size(c); if (other) { c.pic = null; paint(c); } } size(lift); crop(); place(); need(); }
    private void size(View v) { v.layout(0, 0, Math.round(WIDE * kx), Math.round(HIGH * ky)); }
    private void crop() { clip.set(0, Math.round(top * ky), Math.round(WIDE * kx), Math.round(bottom * ky)); setClipBounds(clip); }
    /** Between these heights it is seen. Starts at the first song. */
    void open(float top, float bottom) { this.top = top; this.bottom = bottom; live = true; stop(); scroll = 0; limit(); crop(); place(); need(); setVisibility(VISIBLE); }
    @Override public void setVisibility(int v) { super.setVisibility(v); if (v != VISIBLE && live) { live = false; stop(); release(false); } }
    boolean arranging() { return held != null; } int count() { return rows.size(); }

    // ---- what it shows
    /** The songs in their order. While one is being moved, news waits. */
    void set(List<Screen.Row> l, boolean free) {
        if (held != null) { waiting = new ArrayList<>(l); waitFree = free; return; } if (free != this.free) { this.free = free; for (Cell c : cells.values()) paint(c); }
        rows = new ArrayList<>(l); Set<Screen.Row> now = new HashSet<>(rows); for (Iterator<Map.Entry<Screen.Row, Cell>> i = cells.entrySet().iterator(); i.hasNext(); ) { Map.Entry<Screen.Row, Cell> e = i.next(); if (!now.contains(e.getKey())) { Cell c = e.getValue(); i.remove(); c.row = null; c.pic = c.img = null; c.setVisibility(INVISIBLE); if (!c.busy) spare.add(c); } }
        for (int n = 0; n < rows.size(); n++) { Screen.Row r = rows.get(n); Cell c = cells.get(r); if (c == null) { c = spare.poll(); if (c == null) { c = fresh(); bringChildToFront(lift); } size(c); c.row = r; c.y = n * HIGH; c.setVisibility(VISIBLE); cells.put(r, c); } c.goal = n * HIGH; if (!live) c.y = c.goal; }
        limit(); need(); place(); if (live) run();
    }
    /** A cover may have come. */
    void refresh() { for (Cell c : cells.values()) if (c.row.img != c.img && (c.pic != null || c.busy)) paint(c); }
    private void limit() { most = Math.max(0, rows.size() * HIGH + 10 - (bottom - top)); if (scroll > most) scroll = most; }
    /** The first ones are always ready, so the list opens finished; the others are painted once it is open. */
    private void need() { for (int n = 0; n < rows.size() && (live || n < 8); n++) { Cell c = cells.get(rows.get(n)); if (c.pic == null && !c.busy) paint(c); } }
    private void paint(Cell c) {
        if (c.busy) { c.stale = true; return; } if (getWidth() == 0) return; c.busy = true; c.stale = false; final Screen.Row r = c.row; final String title = r.title, artist = r.artist; final Bitmap img = c.img = r.img; final boolean free = this.free; final float kx = this.kx, ky = this.ky;
        Easel.run(() -> { Bitmap b = Bitmap.createBitmap(Math.max(1, Math.round(WIDE * kx)), Math.max(1, Math.round(HIGH * ky)), Bitmap.Config.ARGB_8888); Canvas g = new Canvas(b); g.scale(kx, ky); brush.next(g, title, artist, img, free); return b; },
            b -> Upload.soon(b, () -> { c.busy = false; if (c.row == null) { spare.add(c); return; } if (c.row != r) { paint(c); return; } c.pic = b; c.invalidate(); if (r == held) lift.invalidate(); if (c.stale) paint(c); }));
    }

    // ---- moving
    private void place() { for (Cell c : cells.values()) c.setTranslationY(Math.round((top + c.y - scroll) * ky)); if (held != null) lift.setTranslationY(Math.round(heldY * ky)); }
    private void run() { if (!running) { running = true; postOnAnimation(frame); } }
    /** One step of whatever moves: a fling, rows making room, or the lifted row going to its place. */
    private void frame() {
        running = false; boolean more = false; if (!live) { for (Cell c : cells.values()) c.y = c.goal; place(); return; }
        if (glide.computeScrollOffset()) { scroll = Math.max(0, Math.min(most, glide.getCurrY() / 10f)); more = !glide.isFinished(); }
        for (Cell c : cells.values()) if (c.y != c.goal) { c.y += (c.goal - c.y) * .3f; if (Math.abs(c.goal - c.y) < .5f) c.y = c.goal; else more = true; }
        if (held != null && settling) { float to = top + rows.indexOf(held) * HIGH - scroll; heldY += (to - heldY) * .38f; if (Math.abs(to - heldY) < 1) { place(); drop(); return; } more = true; }
        else if (held != null) { float edge = fingerY < top + 44 ? (fingerY - top - 44) / 5 : fingerY > bottom - 44 ? (fingerY - bottom + 44) / 5 : 0; if (edge != 0) { float was = scroll; scroll = Math.max(0, Math.min(most, scroll + Math.max(-9, Math.min(9, edge)))); if (scroll != was) { room(); more = true; } } }
        place(); if (more) run();
    }
    private void stop() { glide.abortAnimation(); }
    private void press(Screen.Row r, int what) { Cell a = cells.get(down), b = cells.get(r); down = r; on = what; if (a != null) a.invalidate(); if (b != null && b != a) b.invalidate(); }
    /** Lifts a row off the list; it follows the finger from now on. */
    private void raise(Screen.Row r) { removeCallbacks(hold); Cell c = cells.get(r); if (c == null) return; press(null, NONE); held = r; settling = false; from = rows.indexOf(r); heldY = top + c.y - scroll; grab = fingerY - heldY; c.setVisibility(INVISIBLE); lift.setVisibility(VISIBLE); lift.invalidate(); place(); }
    /** The others make room where it would land. */
    private void room() { int at = Math.max(0, Math.min(rows.size() - 1, Math.round((heldY - top + scroll) / HIGH))), was = rows.indexOf(held); if (at != was) { rows.remove(was); rows.add(at, held); for (int n = 0; n < rows.size(); n++) cells.get(rows.get(n)).goal = n * HIGH; run(); } }
    /** Lets go: the row moves to its place, or back when the finger was taken away by the system. */
    private void release(boolean stays) { removeCallbacks(hold); press(null, NONE); if (held == null) return; if (!stays) { rows.remove(held); rows.add(Math.min(from, rows.size()), held); for (int n = 0; n < rows.size(); n++) cells.get(rows.get(n)).goal = n * HIGH; } if (live) { settling = true; run(); } else drop(); }
    private void drop() {
        Screen.Row r = held; int at = rows.indexOf(r); Cell c = cells.get(r); c.y = c.goal; held = null; settling = false; c.setVisibility(VISIBLE); lift.setVisibility(INVISIBLE); place(); List<Screen.Row> news = waiting; waiting = null; Screen.Row next = at + 1 < rows.size() ? rows.get(at + 1) : null; if (news != null) set(news, waitFree); if (at != from) ear.moved(r, next); else if (live) run();
    }

    // ---- touch
    @Override public boolean onInterceptTouchEvent(MotionEvent e) { return true; }
    @Override public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX() / kx, y = e.getY() / ky; int a = e.getActionMasked(); fingerY = y;
        if (a == MotionEvent.ACTION_DOWN) {
            if (!live || y < top || y >= bottom) return false; caught = !glide.isFinished(); stop(); dragging = false; if (held != null) return true; startX = x; startY = lastY = y; if (pace != null) pace.recycle(); pace = VelocityTracker.obtain(); pace.addMovement(e); requestUnbufferedDispatch(e);
            int n = (int) ((y - top + scroll) / HIGH); Screen.Row r = caught || n < 0 || n >= rows.size() ? null : rows.get(n); if (r == null) return true; if (free && x >= GRIP) { press(r, HANDLE); raise(r); return true; } press(r, free && x >= DOTS ? MORE : ROW); if (free && on == ROW) postDelayed(hold, HOLD); return true;
        }
        if (held != null) { if (settling) return true; if (a == MotionEvent.ACTION_MOVE) { heldY = Math.max(top - 20, Math.min(bottom - HIGH + 20, y - grab)); room(); place(); run(); } else if (a == MotionEvent.ACTION_UP) release(true); else if (a == MotionEvent.ACTION_CANCEL) release(false); return true; }
        if (pace == null) return true; pace.addMovement(e);
        if (a == MotionEvent.ACTION_MOVE) {
            if (!dragging && Math.abs(y - startY) > SLOP) { removeCallbacks(hold); press(null, NONE); dragging = true; lastY = startY + Math.signum(y - startY) * SLOP; } else if (!dragging && down != null && Math.abs(x - startX) > 24) { removeCallbacks(hold); press(null, NONE); }
            if (dragging) { scroll = Math.max(0, Math.min(most, scroll + lastY - y)); lastY = y; place(); } return true;
        }
        if (a != MotionEvent.ACTION_UP && a != MotionEvent.ACTION_CANCEL) return true; removeCallbacks(hold); Screen.Row r = down; int what = on; press(null, NONE); pace.computeCurrentVelocity(1000); float v = pace.getYVelocity() / ky; pace.recycle(); pace = null;
        if (dragging) { if (a == MotionEvent.ACTION_UP && Math.abs(v) > 60) { glide.fling(0, Math.round(scroll * 10), 0, Math.round(-v * 10), 0, 0, 0, Math.round(most * 10)); run(); } return true; }
        if (a == MotionEvent.ACTION_UP && r != null) { if (what == MORE) ear.choose(r); else if (what == ROW) { int n = rows.indexOf(r); if (n >= 0) ear.play(n); } } return true;
    }
}
