package com.altroz.nowplaying;

import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.*;

/** The volume button, as its own small layer. It fills from the bottom; touching it makes it tall, so a finger can slide it in fine steps. */
class Knob extends View {
    static final int STEPS = 30; static final float TALL = 190, EDGE = 14;
    private final float x, top, w, high, round, k; private int volume = -1, from, want, page, chip, fill, mark; private boolean holding; private float open, holdY; private long until; private final Swell swell = new Swell();
    Knob(Context c, float x, float top, float w, float high, float round, float k) { super(c); this.x = x; this.top = top; this.w = w; this.high = high; this.round = round; this.k = k; }
    /** The part of the page it can cover when tall. */
    Rect at() { return new Rect((int) (x - EDGE), (int) (top - TALL - EDGE), (int) (x + w + EDGE), (int) (top + high + EDGE)); }
    void look(int page, int chip, int fill, int mark) { if (this.page == page && this.chip == chip && this.fill == fill && this.mark == mark) return; this.page = page; this.chip = chip; this.fill = fill; this.mark = mark; invalidate(); }
    /** What the sound chip reports, or another control has set; ignored while a finger is moving this one. */
    void set(int v) { if (!holding && v != volume) { volume = v; invalidate(); } }
    boolean touch(int a, float px, float py) {
        long now = SystemClock.uptimeMillis();
        if (a == MotionEvent.ACTION_DOWN && px > x - 3 && px < x + w + 3 && py > (now < until ? top - TALL : top) - 10) { holding = true; swell.hold(true); holdY = py; int l = Volume.shown(getContext()); from = l >= 0 ? l : volume; want = from; invalidate(); return true; }
        if (!holding) return false;
        if (a == MotionEvent.ACTION_MOVE && from >= 0) { int to = Math.max(0, Math.min(Math.min(STEPS, from + Slide.RISE), from + Math.round((holdY - py) / ((high + TALL) / STEPS)))); if (to != want) { want = volume = to; Volume.to(getContext(), to); invalidate(); } }
        else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) { holding = false; swell.hold(false); invalidate(); until = now + 1400; postInvalidateDelayed(1420); }
        return true;
    }
    @Override public boolean hasOverlappingRendering() { return false; }
    @Override protected void onDraw(Canvas c) {
        c.scale(getWidth() / (this.w + 2 * EDGE), getHeight() / (high + TALL + 2 * EDGE)); c.translate(EDGE - this.x, TALL + EDGE - top);
        float to = holding || SystemClock.uptimeMillis() < until ? 1 : 0; if (open != to) { open += (to - open) * .32f; if (Math.abs(to - open) < .01f) open = to; else postInvalidateOnAnimation(); }
        // It is already tall; under the finger it grows a fifth in width as well.
        if (swell.step()) postInvalidateOnAnimation(); float g = swell.side(this.w), x = this.x - g, w = this.w + 2 * g, round = this.round + g, k = this.k * (1 + swell.by * swell.now());
        float h = high + TALL * open, end = top + high, y = end - h, level = Math.max(0, Math.min(1, volume / (float) STEPS)), edge = end - h * level, m = top + high / 2, show = volume < 0 ? 1 : level;
        if (open > 0) Bar.piece(c, x - 5, y - 5, w + 10, h + 10, round + 5, (page & 0xFFFFFF) | (int) (open * 235) << 24);
        Bar.piece(c, x, y, w, h, round, chip); Bar.part(c, x, y, w, h, round, x, edge, x + w, end, fill);
        c.save(); c.clipRect(x, y, x + w, edge); Bar.sound(c, x + w / 2, m, k, -1, show); c.restore(); c.save(); c.clipRect(x, edge, x + w, end); Bar.sound(c, x + w / 2, m, k, mark, show); c.restore();
    }
}
