package com.altroz.nowplaying;

import android.app.Activity;
import android.content.Context;
import android.graphics.*;
import android.os.*;
import android.text.*;
import android.view.*;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;
import java.util.*;

/** One small card near the bottom of whichever page of ours is open: a trip worth offering, or a hint for the fingers. Goes away by itself. */
class Card extends View {
    static final int TRIP = 0; private static final int W = 560, H = 84; private static Activity page; private static Card card; private static final Handler main = new Handler(Looper.getMainLooper()); private static final Runnable gone = Card::clear;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); private final TextPaint t = new TextPaint(Paint.ANTI_ALIAS_FLAG); private final RectF r = new RectF(); private final int kind; private final String big, small; private final Runnable yes, no; private final long from = SystemClock.uptimeMillis(); private int down;
    private static java.util.function.BooleanSupplier free; /** The page now in front, or null. */ static Activity page() { return page; } /** The page now in front, and whether nothing is open on it. */ static void on(Activity a, java.util.function.BooleanSupplier clear) { page = a; free = clear; } static void off(Activity a) { if (page == a) { clear(); page = null; } } static boolean ready() { return page != null && free.getAsBoolean(); } static boolean open() { return card != null; }
    static boolean show(int kind, String big, String small, long ms, Runnable yes, Runnable no) { if (!ready()) return false; clear(); card = new Card(page, kind, big, small, yes, no); float k = page.getResources().getDisplayMetrics().widthPixels / 1024f, q = page.getResources().getDisplayMetrics().heightPixels / 600f; FrameLayout.LayoutParams l = new FrameLayout.LayoutParams(Math.round(W * k), Math.round(H * q)); l.leftMargin = Math.round(368 * k); l.topMargin = Math.round(414 * q); ((ViewGroup) page.findViewById(android.R.id.content)).addView(card, l); card.setAlpha(0); card.setTranslationY(16 * q); card.animate().alpha(1).translationY(0).setDuration(260).setInterpolator(new PathInterpolator(.2f, 0, 0, 1)); main.postDelayed(gone, ms); return true; }
    static void clear() { main.removeCallbacks(gone); Card c = card; card = null; if (c == null) return; c.animate().alpha(0).setDuration(160).withEndAction(() -> { ViewGroup g = (ViewGroup) c.getParent(); if (g != null) g.removeView(c); }); }
    private Card(Context c, int kind, String big, String small, Runnable yes, Runnable no) { super(c); this.kind = kind; this.big = big; this.small = small; this.yes = yes; this.no = no; }
    private void word(Canvas c, String s, float x, float y, float z, int col, boolean bold, float room) { t.setTypeface(Typeface.create(bold ? "sans-serif-medium" : "sans-serif", 0)); t.setTextSize(z); t.setColor(col); c.drawText(TextUtils.ellipsize(s, t, room, TextUtils.TruncateAt.END).toString(), x, y, t); }
    @Override protected void onDraw(Canvas c) {
        c.scale(getWidth() / (float) W, getHeight() / (float) H); p.setStyle(Paint.Style.FILL); p.setColor(0xF50F0E0D); r.set(1, 1, W - 1, H - 1); c.drawRoundRect(r, 42, 42, p); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.2f); p.setColor(0x33FFFFFF); c.drawRoundRect(r, 42, 42, p); p.setStyle(Paint.Style.FILL);
        if (kind == TRIP) { Bar.icon(c, big.startsWith("Home") ? Bar.HOUSE : Bar.CAR, 46, 42, 1.35f, Road.AMBER); word(c, big, 84, 38, 23, -1, true, 280); word(c, small, 84, 62, 17.5f, 0xB3FFFFFF, false, 280); p.setColor(down == 1 ? 0xFFD9A24F : Road.AMBER); r.set(374, 13, 484, 71); c.drawRoundRect(r, 29, 29, p); t.setTypeface(Typeface.create("sans-serif-medium", 0)); t.setTextSize(22); t.setColor(0xFF170D08); c.drawText("Start", 429 - t.measureText("Start") / 2, 50, t); Bar.icon(c, Bar.CLOSE, 520, 42, 1.05f, 0xCCFFFFFF); return; }
        // A dot that does what the finger should do, over and over.
        float f = (SystemClock.uptimeMillis() - from) % 1700 / 1700f, g = Math.min(1, Math.max(0, (f - .12f) / .5f)); g = g * g * (3 - 2 * g); float a = f < .12f ? f / .12f : f > .8f ? (1 - f) / .2f : 1, x = 58, y = 42; boolean tap = kind == Hints.PAUSE;
        if (tap) { a = f < .1f || f > .22f && f < .32f ? 1 : .35f; } else if (kind == Hints.LOUD || kind == Hints.LIST) y += 20 - 40 * g; else x += (kind == Hints.SONG ? 1 : -1) * (26 - 52 * g); if (!tap) { p.setColor(0x26FFFFFF); if (kind == Hints.LOUD || kind == Hints.LIST) r.set(54, 18, 62, 66); else r.set(28, 38, 88, 46); c.drawRoundRect(r, 4, 4, p); }
        p.setColor(Road.AMBER & 0xFFFFFF | (int) (a * 255) << 24); c.drawCircle(x, y, tap ? 9 + 4 * a : 11, p); word(c, big, 110, 38, 22, -1, true, 370); word(c, small, 110, 62, 17, 0xB3FFFFFF, false, 370); Bar.icon(c, Bar.CLOSE, 520, 42, 1.05f, 0x99FFFFFF); postInvalidateDelayed(32);
    }
    @Override public boolean onTouchEvent(MotionEvent e) { float x = e.getX() * W / getWidth(); int at = kind == TRIP && x > 366 && x < 490 ? 1 : x >= 490 ? 2 : 3, a = e.getActionMasked(); if (a == MotionEvent.ACTION_DOWN) { down = at; invalidate(); } else if (a == MotionEvent.ACTION_CANCEL) { down = 0; invalidate(); } else if (a == MotionEvent.ACTION_UP) { int was = down; down = 0; invalidate(); if (card != this || was != at) return true; if (at == 1) { clear(); yes.run(); } else if (at == 2 || kind != TRIP) { clear(); if (no != null) no.run(); } } return true; }
}
