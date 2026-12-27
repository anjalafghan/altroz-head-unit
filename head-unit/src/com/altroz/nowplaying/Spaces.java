package com.altroz.nowplaying;

import android.content.Context;
import android.graphics.Canvas;
import android.os.SystemClock;
import android.view.*;
import android.widget.FrameLayout;

/** Desktops side by side, as on a Mac: the Drive screen to the left of Home, Music to the right. The shortcut bar stays where it is, and sliding along it moves the desktops with the finger; two fingers anywhere do the same where the glass can feel them. */
class Spaces extends FrameLayout {
    interface Host { /** A move begins. */ void leaving(); /** 0 home, 1 the Drive screen. */ void arrived(int space); void music(); boolean busy(); }
    final FrameLayout home, dash; private final Host host; private float at, goal, from, x0, y0, speed; private int space, fingers; private boolean may, moving, running; private long stepAt; private VelocityTracker pace; private boolean warm, armed; private final Runnable calm = this::disarm;
    Spaces(Context c, Host h) { super(c); host = h; home = new FrameLayout(c); dash = new FrameLayout(c); addView(home); addView(dash); dash.setVisibility(INVISIBLE); }
    int space() { return space; }
    /** The desktop out of sight waits just beside the screen as a finished picture, so a slide has nothing left to draw. */
    void warm(boolean w) { warm = w; if (moving || running || armed) return; aside(space == 0 ? dash : home); }
    private void aside(View v) { v.setVisibility(warm ? VISIBLE : INVISIBLE); layer(v, warm); }
    private static void layer(View v, boolean on) { int t = on ? LAYER_TYPE_HARDWARE : LAYER_TYPE_NONE; if (v.getLayerType() != t) v.setLayerType(t, null); }
    /** A finger on the shortcut bar may be about to slide: the desktop in sight becomes a picture before the finger has moved. */
    private void arm() { armed = true; ready(); removeCallbacks(calm); postDelayed(calm, 600); }
    private void disarm() { removeCallbacks(calm); if (armed && !moving && !running) settle(); }
    @Override public boolean dispatchTouchEvent(MotionEvent e) { int a = e.getActionMasked(); if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) disarm(); return super.dispatchTouchEvent(e); }
    private static float mean(MotionEvent e) { float x = 0; int n = Math.min(2, e.getPointerCount()); for (int i = 0; i < n; i++) x += e.getX(i); return x / n; }

    @Override public boolean onInterceptTouchEvent(MotionEvent e) {
        int a = e.getActionMasked(); if (a == MotionEvent.ACTION_DOWN) { fingers = 1; x0 = e.getX(); y0 = e.getY(); may = !host.busy() && y0 * 600 / getHeight() >= 512; if (running) { running = false; begin(e); return true; } if (may) arm(); return false; } if (host.busy()) return false;
        if (a == MotionEvent.ACTION_POINTER_DOWN && e.getPointerCount() == 2) { fingers = 2; may = true; x0 = mean(e); y0 = e.getY(); return false; } float x = fingers == 2 ? mean(e) : e.getX(); if (a == MotionEvent.ACTION_MOVE && may && Math.abs(x - x0) > getWidth() * .024f && Math.abs(x - x0) > 1.3f * Math.abs(e.getY() - y0)) { x0 = x; begin(e); return true; } return false;
    }
    private void begin(MotionEvent e) { moving = true; from = at; if (pace != null) pace.recycle(); pace = VelocityTracker.obtain(); pace.addMovement(e); ready(); }
    /** Both desktops become finished pictures for the time of the move, so only two pictures travel. */
    private void ready() { host.leaving(); home.setVisibility(VISIBLE); dash.setVisibility(VISIBLE); layer(space == 0 ? dash : home, true); }
    @Override public boolean onTouchEvent(MotionEvent e) {
        if (!moving) return false; int a = e.getActionMasked(); if (a == MotionEvent.ACTION_POINTER_UP || a == MotionEvent.ACTION_POINTER_DOWN) { float now = a == MotionEvent.ACTION_POINTER_UP ? e.getX(e.getActionIndex() == 0 ? 1 : 0) : mean(e); from = at; x0 = now; fingers = a == MotionEvent.ACTION_POINTER_UP ? 1 : 2; return true; } if (pace != null) pace.addMovement(e); float w = Math.max(1, getWidth());
        if (a == MotionEvent.ACTION_MOVE) { float q = from + ((fingers == 2 && e.getPointerCount() > 1 ? mean(e) : e.getX()) - x0) / w; at = q < 0 ? q * .55f : q > 1 ? 1 + (q - 1) * .25f : q; place(); return true; }
        moving = false; float v = 0; if (pace != null) { pace.computeCurrentVelocity(1000); v = pace.getXVelocity() / w; pace.recycle(); pace = null; } boolean ok = a == MotionEvent.ACTION_UP; float d = at - space;
        if (ok && space == 0 && (at < -.07f || v < -1.1f && at < -.01f)) { goal = -1; speed = v; go(); return true; } int to = !ok ? space : space == 0 ? d > .22f || v > .9f && d > .01f ? 1 : 0 : d < -.22f || v < -.9f && d < -.01f ? 0 : 1; speed = v; goal = to; go(); return true;
    }
    /** Moves to a desktop by itself. */
    void to(int s) { if (moving || s == space && !running) return; ready(); speed = 0; goal = s; go(); }
    /** Without any movement, when the page is not on screen yet. */
    void jump(int s) { running = moving = false; space = s; at = goal = s; settle(); }
    /** Music did not open after all: Home comes back. */
    void back() { if (at < 0 && !running && !moving) jump(0); }
    private void go() { running = true; stepAt = SystemClock.uptimeMillis(); postOnAnimation(step); }
    private final Runnable step = this::step;
    /** A spring without bounce, starting with the finger's own speed. */
    private void step() {
        if (!running) return; long now = SystemClock.uptimeMillis(); float dt = Math.max(.001f, Math.min(.04f, (now - stepAt) / 1000f)), k = goal < 0 ? 22 : 15; stepAt = now; float x = at - goal, n = speed + k * x, f = (float) Math.exp(-k * dt); at = goal + (x + n * dt) * f; speed = (speed - k * n * dt) * f;
        if (Math.abs(at - goal) < .0012f && Math.abs(speed) < .05f || goal < 0 && at < -.93f) { running = false; at = goal; if (goal < 0) { place(); host.music(); return; } space = (int) goal; settle(); return; } place(); postOnAnimation(step);
    }
    private void place() { int w = getWidth(); home.setTranslationX(at * w); dash.setTranslationX((at - 1) * w); }
    /** The first jump comes before the page has a width, which left the Drive screen lying over Home instead of beside it. */
    @Override protected void onSizeChanged(int w, int h, int ow, int oh) { super.onSizeChanged(w, h, ow, oh); place(); }
    private void settle() { armed = false; place(); View on = space == 0 ? home : dash; on.setVisibility(VISIBLE); layer(on, false); aside(space == 0 ? dash : home); host.arrived(space); }
    /** What lies between and behind the desktops while they move. */
    @Override protected void dispatchDraw(Canvas c) { if (at != 0 && at != 1) c.drawColor(0xFF070708); super.dispatchDraw(c); }
}
