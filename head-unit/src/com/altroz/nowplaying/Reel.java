package com.altroz.nowplaying;

import android.app.Activity;
import android.content.Context;
import android.graphics.*;
import android.os.*;
import android.text.*;
import android.view.*;
import android.widget.FrameLayout;
import java.util.*;

/** A short list for the steering wheel. The middle button opens it and chooses; louder and quieter move through it, and the volume is put straight back. A finger works too. */
class Reel extends View {
    static class Go { final String name; final int icon; final Runnable run; Go(String n, int i, Runnable r) { name = n; icon = i; run = r; } }
    private static final int W = 400, ROW = 62, ROWS = 5; private static final long STAY = 5000; private static Reel now; private static final Handler h = new Handler(Looper.getMainLooper()); private static final Runnable shut = Reel::close, poll = Reel::poll;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); private final TextPaint t = new TextPaint(Paint.ANTI_ALIAS_FLAG); private final RectF r = new RectF(); private final List<Go> all; private int at, base, last; private float seen; private long until; private int down = -1;
    private Reel(Context c, List<Go> l) { super(c); all = l; base = last = Volume.level(c); }
    static boolean open() { return now != null; } /** Something other than the first line is chosen. */ static boolean chosen() { return now != null && now.at > 0; }
    static void show(Activity a, List<Go> l) {
        close(); if (a == null || l.isEmpty()) return; now = new Reel(a, l); float k = a.getResources().getDisplayMetrics().widthPixels / 1024f, q = a.getResources().getDisplayMetrics().heightPixels / 600f; int n = Math.min(ROWS, l.size()); FrameLayout.LayoutParams m = new FrameLayout.LayoutParams(Math.round(W * k), Math.round((n * ROW + 24) * q)); m.leftMargin = Math.round(312 * k); m.topMargin = Math.round((484 - n * ROW) / 2f * q + 8 * q); ((ViewGroup) a.findViewById(android.R.id.content)).addView(now, m); now.setAlpha(0); now.animate().alpha(1).setDuration(140); now.stay(); h.postDelayed(poll, 120);
    }
    private void stay() { until = SystemClock.uptimeMillis() + STAY; h.removeCallbacks(shut); h.postDelayed(shut, STAY); }
    /** A page that goes away takes only its own list along. */ static void close(Activity a) { if (now != null && now.getContext() == a) close(); }
    static void close() { h.removeCallbacks(shut); h.removeCallbacks(poll); Reel o = now; now = null; if (o == null) return; o.animate().alpha(0).setDuration(120).withEndAction(() -> { ViewGroup g = (ViewGroup) o.getParent(); if (g != null) g.removeView(o); }); }
    /** The middle button again: does what is chosen. */ static void pick() { Reel o = now; if (o == null) return; Go g = o.all.get(o.at); android.util.Log.i("NowPlaying", "wheel: " + o.at + " of " + o.all.size() + " chosen"); close(); g.run.run(); }
    static void move(int by) { Reel o = now; if (o == null) return; o.at = Math.max(0, Math.min(o.all.size() - 1, o.at + by)); o.stay(); o.invalidate(); }
    /** The unit changes the volume itself, so a press is seen by its effect and taken back. */
private static void poll() { Reel o = now; if (o == null) return; int v = Volume.level(o.getContext()); if (o.base < 0) o.base = o.last = v; else if (v >= 0 && v != o.last) { if (!Volume.busy() && v != o.base) { move(v > o.last ? -1 : 1); Volume.to(o.getContext(), o.base); } o.last = v; } h.postDelayed(poll, 90); }
    @Override protected void onDraw(Canvas c) {
        int n = Math.min(ROWS, all.size()); float hi = n * ROW + 24; c.scale(getWidth() / (float) W, getHeight() / hi); float want = Math.max(0, Math.min(all.size() - n, at - 2)); seen += (want - seen) * .45f; boolean busy = Math.abs(want - seen) > .02f; if (!busy) seen = want;
        p.setStyle(Paint.Style.FILL); p.setColor(0xF50F0E0D); r.set(1, 1, W - 1, hi - 1); c.drawRoundRect(r, 30, 30, p); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.2f); p.setColor(0x33FFFFFF); c.drawRoundRect(r, 30, 30, p); p.setStyle(Paint.Style.FILL); c.save(); c.clipRect(0, 10, W, hi - 12);
        for (int i = 0; i < all.size(); i++) { float y = 10 + (i - seen) * ROW; if (y < -ROW || y > hi) continue; boolean me = i == at; if (me || i == down) { p.setColor(me ? Road.AMBER : 0x26FFFFFF); r.set(10, y + 3, W - 10, y + ROW - 3); c.drawRoundRect(r, 22, 22, p); } int ink = me ? 0xFF170D08 : -1; Bar.icon(c, all.get(i).icon, 44, y + ROW / 2f, 1.25f, ink); t.setTypeface(Typeface.create("sans-serif-medium", 0)); t.setTextSize(24); t.setColor(ink); c.drawText(TextUtils.ellipsize(all.get(i).name, t, W - 104, TextUtils.TruncateAt.END).toString(), 78, y + ROW / 2f + 8.5f, t); } c.restore();
        float left = Math.max(0, (until - SystemClock.uptimeMillis()) / (float) STAY); p.setColor(0x26FFFFFF); r.set(24, hi - 9, W - 24, hi - 6); c.drawRoundRect(r, 2, 2, p); p.setColor(0x99FFC061); r.set(24, hi - 9, 24 + (W - 48) * left, hi - 6); c.drawRoundRect(r, 2, 2, p); if (busy) postInvalidateOnAnimation(); else postInvalidateDelayed(100);
    }
    @Override public boolean onTouchEvent(MotionEvent e) { int n = Math.min(ROWS, all.size()), i = (int) ((e.getY() * (n * ROW + 24) / getHeight() - 10) / ROW + seen), a = e.getActionMasked(); i = Math.max(0, Math.min(all.size() - 1, i)); if (a == MotionEvent.ACTION_DOWN) { down = i; stay(); invalidate(); } else if (a == MotionEvent.ACTION_CANCEL) down = -1; else if (a == MotionEvent.ACTION_UP) { boolean same = down == i; down = -1; if (same && now == this) { at = i; pick(); } } return true; }
}
