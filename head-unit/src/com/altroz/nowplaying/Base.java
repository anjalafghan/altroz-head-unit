package com.altroz.nowplaying;

import android.content.Context;
import android.graphics.*;
import android.text.*;
import android.view.*;
import android.widget.OverScroller;
import java.util.*;

/** Drawing, tapping and scrolling shared by every page. All coordinates are on a 1024x600 grid. */
abstract class Base extends View {
    interface Tap { void on(int id); }
    static final int BLUE = 0xFF5468B4, MUTED = 0xFFA6A8B2;
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    final TextPaint t = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    final Path path = new Path(); final RectF r = new RectF();
    final Typeface body, head; final Tap tap;
    final LinkedHashMap<Integer, RectF> hit = new LinkedHashMap<>();
    final RectF area = new RectF(); float scroll, scrollMax; int pressed;
    private float pressX, downY, lastY; private boolean drag; private VelocityTracker speed; private final OverScroller fling;

    Base(Context c, Tap tap) {
        super(c); this.tap = tap; fling = new OverScroller(c);
        body = font(c, "body.ttf", Typeface.SANS_SERIF); head = font(c, "head.ttf", Typeface.create("sans-serif-medium", 0));
    }
    private static Typeface font(Context c, String f, Typeface other) { try { return Typeface.createFromAsset(c.getAssets(), f); } catch (RuntimeException e) { return other; } }

    /** Id of whatever is at a point; 0 for nothing. */
    int find(float x, float y) {
        for (Map.Entry<Integer, RectF> h : hit.entrySet()) { RectF b = h.getValue(); if (x >= b.left - 6 && x <= b.right + 6 && y >= b.top - 10 && y <= b.bottom + 10) return h.getKey(); }
        return 0;
    }
    void tapped(int id, float x, float y) { tap.on(id); }
    void scrollTo(float s) { scroll = Math.max(0, Math.min(scrollMax, s)); invalidate(); }

    @Override public void computeScroll() { if (fling.computeScrollOffset()) scrollTo(fling.getCurrY()); }

    @Override public boolean onTouchEvent(MotionEvent e) { return onTouchBase(e); }
    final boolean onTouchBase(MotionEvent e) {
        fingerAt = e.getEventTime();
        float x = e.getX() * 1024 / getWidth(), y = e.getY() * 600 / getHeight();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                boolean moving = !fling.isFinished(); fling.abortAnimation(); drag = moving && area.contains(x, y); pressed = drag ? 0 : find(x, y); pressX = x; downY = lastY = y;
                if (speed != null) speed.recycle(); speed = area.contains(x, y) && scrollMax > 0 ? VelocityTracker.obtain() : null; if (speed != null) speed.addMovement(e); break;
            case MotionEvent.ACTION_MOVE:
                if (speed != null) { speed.addMovement(e); if (!drag && Math.abs(y - downY) > 12) { drag = true; pressed = 0; lastY = y; } if (drag) { scrollTo(scroll + lastY - y); lastY = y; return true; } }
                if (find(x, y) == pressed) return true; pressed = 0; break;
            default:
                boolean still = e.getActionMasked() == MotionEvent.ACTION_UP && !drag && find(x, y) == pressed; int go = still ? pressed : 0; pressed = 0;
                if (speed != null) { if (drag && e.getActionMasked() == MotionEvent.ACTION_UP) { speed.computeCurrentVelocity(1000); fling.fling(0, (int) scroll, 0, (int) (-speed.getYVelocity() * 600 / getHeight()), 0, 0, 0, (int) scrollMax); } speed.recycle(); speed = null; }
                drag = false; if (still && soft(go) && Math.abs(x - pressX) < 30 && Math.abs(y - downY) < 30 && e.getEventTime() - e.getDownTime() < 350) softTap(go, x, y); else if (go != 0) tapped(go, x, y);
        }
        touched(); return true;
    }
    /** What a finger did shows: here the whole page is drawn again, elsewhere only the button. */ void touched() { invalidate(); }

    /** Spots where two quick taps pause or play. Buttons are left out, so they stay instant. */
    boolean soft(int id) { return false; }
    boolean playing() { return false; }
    private long tapAt, flashAt = -1000; private float tapX, tapY; private Runnable single; private boolean flashPause;
    /** When the finger itself moved, however late the page hears of it. */ private long fingerAt;
    private void softTap(int id, float x, float y) {
        long now = android.os.SystemClock.uptimeMillis(); boolean twice = single != null && fingerAt - tapAt < 400 && Math.abs(x - tapX) < 140 && Math.abs(y - tapY) < 140;
        if (single != null) removeCallbacks(single); single = null;
        if (twice) { Hints.used(Hints.PAUSE); flashPause = playing(); flashAt = now; tap.on(Screen.PLAY); invalidate(); return; }
        tapAt = fingerAt; tapX = x; tapY = y; single = () -> { single = null; if (id != 0 && isShown()) tapped(id, x, y); }; postDelayed(single, 400);
    }
    /** Shows for a moment what the double tap did. Call last while drawing. */
    void flash(Canvas c) {
        float f = (android.os.SystemClock.uptimeMillis() - flashAt) / 650f; if (f >= 1) return; int a = (int) (Math.min(1, (1 - f) * 2) * 255);
        p.setColor(0x0B0B0E | (a * 7 / 10) << 24); c.drawCircle(512, 290, 70, p); p.setColor(0xFFFFFF | a << 24); if (flashPause) pause(c, 512, 290, 30); else tri(c, 492, 544, 290, 32); postInvalidateOnAnimation();
    }

    float slide; private float sideX, sideY; private boolean sideMay, siding;
    /** Sideways swipe: left for the next song, right for the previous one. Changes song only on release, so a slip can be undone. */
    boolean swipe(MotionEvent e, boolean allowed) {
        float x = e.getX() * 1024 / getWidth(), y = e.getY() * 600 / getHeight(); int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN) { sideX = x; sideY = y; sideMay = allowed; siding = false; slide = 0; return false; }
        if (!siding && Math.abs(y - sideY) > 16 && Math.abs(y - sideY) > Math.abs(x - sideX)) sideMay = false;
        if (sideMay && !siding && a == MotionEvent.ACTION_MOVE && Math.abs(x - sideX) > 22 && Math.abs(x - sideX) > 1.3f * Math.abs(y - sideY)) { siding = true; MotionEvent c = MotionEvent.obtain(e); c.setAction(MotionEvent.ACTION_CANCEL); onTouchBase(c); c.recycle(); }
        if (!siding) return false;
        if (a == MotionEvent.ACTION_MOVE) slide = Math.max(-150, Math.min(150, x - sideX));
        else { siding = false; if (a == MotionEvent.ACTION_UP && Math.abs(x - sideX) > 64) { Hints.used(Hints.SONG); tap.on(x < sideX ? Screen.NEXT : Screen.PREV); } }
        invalidate(); return true;
    }
    /** Call while drawing: eases the swipe back to rest. */
    void settle() { if (!siding && slide != 0) { slide *= .78f; if (Math.abs(slide) < .5f) slide = 0; else postInvalidateOnAnimation(); } }

    void text(Canvas c, String s, float x, float base, float size, int color, Typeface f, float max) {
        t.setTypeface(f); t.setTextSize(size); t.setColor(color);
        c.drawText(TextUtils.ellipsize(s, t, max, TextUtils.TruncateAt.END).toString(), x, base, t);
    }
    void box(Canvas c, float x, float y, float w, float h, float rad, int color) { p.setShader(null); p.setColor(color); r.set(x, y, x + w, y + h); c.drawRoundRect(r, rad, rad, p); }
    RectF set(float x, float y, float w, float h) { p.setColor(-1); p.setShader(null); r.set(x, y, x + w, y + h); return r; }
    void tri(Canvas c, float a, float tip, float y, float h) { path.reset(); path.moveTo(a, y - h); path.lineTo(tip, y); path.lineTo(a, y + h); path.close(); c.drawPath(path, p); }
    void pause(Canvas c, float x, float y, float s) { c.drawRect(x - s * .8f, y - s, x - s * .2f, y + s, p); c.drawRect(x + s * .2f, y - s, x + s * .8f, y + s, p); }
    void skip(Canvas c, float x, float y, float d, float s) { tri(c, x - s * .9f * d, x + s * .55f * d, y, s); float a = x + s * .62f * d, b = x + s * .98f * d; c.drawRect(Math.min(a, b), y - s, Math.max(a, b), y + s, p); }
    void heart(Canvas c, float x, float y, boolean on) {
        path.reset(); path.moveTo(x, y + 10); path.cubicTo(x - 18, y - 2, x - 9, y - 15, x, y - 6); path.cubicTo(x + 9, y - 15, x + 18, y - 2, x, y + 10); path.close();
        p.setColor(on ? 0xFFFF7A8C : -1); p.setStyle(on ? Paint.Style.FILL : Paint.Style.STROKE); p.setStrokeWidth(2); c.drawPath(path, p); p.setStyle(Paint.Style.FILL);
    }
    void speaker(Canvas c, float x, float y, boolean louder, int color) {
        p.setColor(color); path.reset(); path.moveTo(x - 13, y - 4); path.lineTo(x - 7, y - 4); path.lineTo(x + 1, y - 11); path.lineTo(x + 1, y + 11); path.lineTo(x - 7, y + 4); path.lineTo(x - 13, y + 4); path.close(); c.drawPath(path, p);
        c.drawRect(x + 5, y - 1.3f, x + 15, y + 1.3f, p); if (louder) c.drawRect(x + 8.7f, y - 5, x + 11.3f, y + 5, p);
    }
    void shuffle(Canvas c, float x, float y, int col) {
        p.setColor(col); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.6f); path.reset(); path.moveTo(x - 13, y - 7); path.lineTo(x - 6, y - 7); path.lineTo(x + 5, y + 7); path.lineTo(x + 10, y + 7); path.moveTo(x - 13, y + 7); path.lineTo(x - 6, y + 7); path.lineTo(x + 5, y - 7); path.lineTo(x + 10, y - 7); c.drawPath(path, p);
        p.setStyle(Paint.Style.FILL); tri(c, x + 9, x + 16, y - 7, 5); tri(c, x + 9, x + 16, y + 7, 5);
    }
    void repeat(Canvas c, float x, float y, int col, boolean one) {
        p.setColor(col); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.6f); c.drawRoundRect(x - 13, y - 8, x + 13, y + 8, 6, 6, p); p.setStyle(Paint.Style.FILL); tri(c, x - 1, x + 7, y - 8, 5.5f); tri(c, x + 1, x - 7, y + 8, 5.5f);
        if (one) { t.setTypeface(head); t.setTextSize(11); t.setColor(col); c.drawText("1", x - t.measureText("1") / 2, y + 4, t); }
    }
    void cross(Canvas c, float x, float y) { p.setColor(-1); p.setStrokeWidth(2.5f); c.drawLine(x - 9, y - 9, x + 9, y + 9, p); c.drawLine(x + 9, y - 9, x - 9, y + 9, p); }
    static String time(long ms) { long s = ms / 1000; return s / 60 + (s % 60 < 10 ? ":0" : ":") + s % 60; }

    /** Off-white: pure white glares on the car's screen. */
    static final int PAPER = 0xFFE4E4E6;
    /** The cover's strongest colour, as a background (dark) or accent (light). The car's screen lifts dark shades and exaggerates blue, so both are held back. */
    static int tint(Bitmap b, boolean dark) {
        if (b == null) return dark ? 0xFF121216 : PAPER;
        Bitmap one = Bitmap.createScaledBitmap(b, 24, 24, true); float[] h = new float[3], weight = new float[18], hue = new float[18], sat = new float[18]; float total = 0;
        for (int i = 0; i < 576; i++) { Color.colorToHSV(one.getPixel(i % 24, i / 24), h); float w = h[1] * h[1] * h[2]; int k = (int) (h[0] / 20) % 18; weight[k] += w; hue[k] += w * h[0]; sat[k] += w * h[1]; total += w; }
        int k = 0; for (int i = 1; i < 18; i++) if (weight[i] > weight[k]) k = i;
        if (total < 9) return dark ? 0xFF141416 : PAPER;
        if (!dark) {
            // A second, clearly different colour from the cover; a light shade of the main one when there is none.
            int two = -1; for (int i = 0; i < 18; i++) { int gap = Math.abs(i - k); gap = Math.min(gap, 18 - gap); if (gap >= 2 && weight[i] > Math.max(1.2f, weight[k] * .07f) && (two < 0 || weight[i] > weight[two])) two = i; }
            int use = two < 0 ? k : two; float a = hue[use] / weight[use], v = Math.max(.5f, Math.min(.72f, sat[use] / weight[use])); if (a > 185 && a < 265) v *= .6f;
            return Color.HSVToColor(new float[]{a, two < 0 ? v * .75f : v, .8f});
        }
        float a = hue[k] / weight[k], v = Math.min(.82f, sat[k] / weight[k] * Math.min(1, total / 45 + .35f)), lum = .19f; if (a > 185 && a < 265) { v *= .3f; lum = .14f; } if (a > 40 && a < 185) lum = .15f;
        return Color.HSVToColor(new float[]{a, v, lum});
    }
    private static final java.util.WeakHashMap<Bitmap, BitmapShader> fills = new java.util.WeakHashMap<>(); private static final Matrix fit = new Matrix();
    /** Fills a rounded shape with a picture, cutting off what does not fit. */
    void crop(Canvas c, Bitmap b, float x, float y, float w, float h, float round) {
        BitmapShader s = fills.get(b); if (s == null) fills.put(b, s = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)); float k = Math.max(w / b.getWidth(), h / b.getHeight());
        fit.setScale(k, k); fit.postTranslate(x + (w - b.getWidth() * k) / 2, y + (h - b.getHeight() * k) / 2); s.setLocalMatrix(fit); p.setColor(-1); p.setShader(s); r.set(x, y, x + w, y + h); c.drawRoundRect(r, round, round, p); p.setShader(null);
    }
    static int darker(int c) { return Color.rgb((int) (Color.red(c) * .52f), (int) (Color.green(c) * .52f), (int) (Color.blue(c) * .52f)); }
    /** Double arrow: d = 1 forward, -1 back. */
    void wind(Canvas c, float x, float y, float d, float s) { tri(c, x - s * 1.05f * d, x + s * .05f * d, y, s * .72f); tri(c, x + s * .0f * d, x + s * 1.1f * d, y, s * .72f); }
}
