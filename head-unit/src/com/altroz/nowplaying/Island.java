package com.altroz.nowplaying;

import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.text.*;
import android.view.View;

/**
 * A thin layer over every music page. On the lyrics page a small pill always shows speed, weather, battery and time.
 * When a turn is near it grows into the turn, on whichever page is open, and the edge of the screen lights up on that side.
 */
class Island implements Part.Painter {
    private static final int DARK = 0xFF170D08, PILL = 0xFF0B0807; private static final float SMALL = 46, LARGE = 68, WIDE = 612, TOP = 14;
    private final Screen from; private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); private final TextPaint t = new TextPaint(Paint.ANTI_ALIAS_FLAG); private final RectF r = new RectF(); private final Typeface body = Typeface.create("sans-serif", 0), mid = Typeface.create("sans-serif-medium", 0), bold = Typeface.create("sans-serif", Typeface.BOLD), heavy = Typeface.create("sans-serif-black", 0);
    /** 0 small, 1 grown. */ private float grow; private boolean always = true; private Live.Turn last;
    static final int PILL_PART = 0, GLOW = 1; /** The pill keeps its picture until something on it changes. */ final Part pill, glow; private final Runnable shine = this::shine; private void shine() { glow.invalidate(); } private boolean still = true;
    Island(Context c, Screen from) { this.from = from; pill = new Part(c, this, PILL_PART, 170, 0, 854, 100, true); glow = new Part(c, this, GLOW, 0, 0, 1024, 600, false); glow.setVisibility(View.INVISIBLE); }
    private final android.os.Handler clock = new android.os.Handler(); private final Runnable pace = this::pace; private boolean awake, pacing; private String said = "";
    /** Only while the app is on screen. */
    void awake(boolean on) { awake = on; pacing = false; clock.removeCallbacks(pace); if (on) { said = ""; pace(); } }
    /** The car's speed brings the distance down between the phone's updates. Drawn again only when the words or the light would change. */
    private void pace() {
        clock.removeCallbacks(pace); pacing = false; Live.Turn t = Live.turn(); if (!words(t).equals(said)) invalidate(); else if (t != null && Live.speed > 1 && glow.getVisibility() == View.VISIBLE && !t.now()) glow.invalidate(); follow(t);
    }
    private static String words(Live.Turn t) { return t == null ? "" : t.distance() + t.soon() + t.now(); }
    private void follow(Live.Turn t) { if (awake && t != null && !pacing) { pacing = true; clock.postDelayed(pace, Live.speed > 1 ? 400 : 2000); } }
    void invalidate() {
        Live.Turn t = Live.turn(); said = words(t); follow(t); boolean near = t != null && t.soon(), lights = t != null && t.side() != 0 && t.closeness() >= .25f; boolean quiet = grow == (near ? 1 : 0); if (quiet != still) { still = quiet; pill.setLayerType(quiet ? View.LAYER_TYPE_HARDWARE : View.LAYER_TYPE_NONE, null); }
        int v = always || near || grow > 0 ? View.VISIBLE : View.INVISIBLE; if (pill.getVisibility() != v) pill.setVisibility(v); pill.invalidate(); v = lights ? View.VISIBLE : View.INVISIBLE; if (glow.getVisibility() != v) glow.setVisibility(v); if (lights) glow.invalidate();
    }
    /** True on the lyrics page, where the small pill stays; elsewhere only a near turn shows. */
    void always(boolean on) { if (on != always) { always = on; invalidate(); } }
    /** Called every second: a route that went quiet has to disappear by itself. */
    void check() { if (last != null && Live.turn() == null) invalidate(); }

    private float width(String s, float size, Typeface f) { t.setTypeface(f); t.setTextSize(size); return Fit.width(t, s); }
    /** Draws and returns the width. */
    private float put(Canvas c, String s, float x, float y, float size, int col, Typeface f, float max) { t.setTypeface(f); t.setTextSize(size); t.setColor(col); String q = Fit.cut(t, s, max); c.drawText(q, x, y, t); return Fit.width(t, q); }
    private void shape(Canvas c, float x, float y, float w, float h, int color, int alpha) {
        p.setStyle(Paint.Style.FILL); for (int i = 4; i > 0; i--) { p.setColor(0x16000000); p.setAlpha(0x16 * alpha / 255); r.set(x - i * 2.5f, y - i * 1.5f, x + w + i * 2.5f, y + h + i * 3.5f); c.drawRoundRect(r, r.height() / 2, r.height() / 2, p); } p.setColor(color); p.setAlpha(alpha); r.set(x, y, x + w, y + h); c.drawRoundRect(r, h / 2, h / 2, p);
    }
    private static int fade(int col, int a) { return (Color.alpha(col) * a / 255) << 24 | col & 0xFFFFFF; }

    @Override public void paint(int part, Canvas c) {
        Live.Turn turn = Live.turn(); if (part == GLOW) { if (Road.glow(c, turn, SystemClock.uptimeMillis())) { glow.removeCallbacks(shine); glow.postDelayed(shine, 33); } return; } boolean near = turn != null && turn.soon(); if (turn != null) last = turn;
        float to = near ? 1 : 0; if (grow != to) { grow += (to - grow) * .2f; if (Math.abs(to - grow) < .008f) grow = to; if (grow == to) pill.post(this::invalidate); else pill.postInvalidateOnAnimation(); }
        Live.Turn show = turn != null ? turn : last; boolean now = near && turn.now(); float e = grow, mid = always ? 512 : 480;
        if (always || e > 0) {
            float small = always ? status(c, 0, 0, 0, turn, false) + 48 : 200, w = small + ((always ? WIDE : 540) - small) * e, h = SMALL + (LARGE - SMALL) * e, x = mid - w / 2, y = always ? TOP : TOP - (1 - e) * 30; int seen = always ? 255 : (int) (255 * Math.min(1, e * 1.6f));
            shape(c, x, y, w, h, now ? Road.AMBER : PILL, seen); c.save(); c.clipRect(x + 6, y, x + w - 6, y + h);
            if (always && e < .5f) status(c, mid - (small - 48) / 2, y + h / 2, (int) (255 * (1 - e * 2)), turn, true); if (e >= .5f && show != null) turn(c, show, x, y, w, h, now, (int) (255 * (e * 2 - 1))); c.restore();
        }
        if (turn == null && grow == 0) last = null;
    }

    /** The small pill's contents from left to right; only measures when draw is false. Returns the width. */
    private float status(Canvas c, float x, float m, int a, Live.Turn turn, boolean draw) {
        float w = 0, gap = 19, z = 19, base = m + 6.7f; int white = fade(-1, a), soft = fade(0xDEFFFFFF, a);
        if (turn != null) { if (draw) Road.arrow(c, turn, x, m - 13, 26, fade(from.ink, a)); w += 34; String d = turn.metres < 0 ? turn.say : turn.distance(); if (draw) put(c, d, x + w, base, z, white, bold, 170); w += Math.min(170, width(d, z, bold)) + gap; }
        if (!from.speed.isEmpty()) { String s = from.speed + " km/h"; if (draw) put(c, s, x + w, base, z, soft, mid, 150); w += width(s, z, mid) + gap; }
        if (turn != null) w += marks(c, x + w, m, a, Road.AMBER, draw);
        else {
            if (!Weather.degrees.isEmpty()) { if (Weather.soon > 0) { if (draw) drop(c, x + w + 5, m, fade(Road.AMBER, a)); w += 18; } if (draw) put(c, Weather.degrees, x + w, base, z, soft, mid, 80); w += width(Weather.degrees, z, mid) + gap; }
            if (Live.signal >= 0) { if (draw) bars(c, x + w, m, soft, fade(0x4DFFFFFF, a)); w += 20 + 11; }
            if (Live.battery >= 0) { int col = Live.low() ? fade(Road.AMBER, a) : soft; if (draw) battery(c, x + w, m, col); w += 28; if (Live.exact) { String s = Live.battery + "%"; if (draw) put(c, s, x + w + 5, base, z, col, mid, 80); w += 5 + width(s, z, mid); } w += gap; }
        }
        if (!from.clock.isEmpty()) { if (draw) put(c, from.clock, x + w, base, z, white, bold, 130); w += width(from.clock, z, bold); } else w -= gap; return Math.max(60, w);
    }
    /** While a turn shows, only warnings stay: a nearly empty phone, or rain on its way. */
    private float marks(Canvas c, float x, float m, int a, int col, boolean draw) { float w = 0; if (Live.low()) { if (draw) battery(c, x, m, fade(col, a)); w += 28 + 14; } if (Weather.soon > 0) { if (draw) drop(c, x + w + 5, m, fade(col, a)); w += 11 + 15; } return w; }
    private void battery(Canvas c, float x, float m, int col) { p.setColor(col); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.7f); r.set(x + 1, m - 6.5f, x + 24, m + 6.5f); c.drawRoundRect(r, 3.6f, 3.6f, p); p.setStyle(Paint.Style.FILL); c.drawRect(x + 25, m - 2.5f, x + 27, m + 2.5f, p); float f = Math.max(2.5f, 19 * Math.min(100, Live.battery) / 100f); r.set(x + 3, m - 4.4f, x + 3 + f, m + 4.4f); c.drawRoundRect(r, 1.8f, 1.8f, p); }
    private void bars(Canvas c, float x, float m, int on, int off) { p.setStyle(Paint.Style.FILL); for (int i = 0; i < 4; i++) { p.setColor(i < Live.signal ? on : off); r.set(x + i * 5, m + 6.5f - 4 - i * 3, x + i * 5 + 3.4f, m + 6.5f); c.drawRoundRect(r, 1, 1, p); } }
    private static final Path DROP = new Path(); static { DROP.moveTo(0, -8); DROP.cubicTo(3.6f, -3, 5.4f, -.4f, 5.4f, 2.4f); DROP.cubicTo(5.4f, 5.6f, 3, 7.6f, 0, 7.6f); DROP.cubicTo(-3, 7.6f, -5.4f, 5.6f, -5.4f, 2.4f); DROP.cubicTo(-5.4f, -.4f, -3.6f, -3, 0, -8); DROP.close(); }
    private void drop(Canvas c, float x, float m, int col) { p.setStyle(Paint.Style.FILL); p.setColor(col); c.save(); c.translate(x, m); c.drawPath(DROP, p); c.restore(); }

    private void turn(Canvas c, Live.Turn u, float x, float y, float w, float h, boolean now, int a) {
        int main = fade(now ? DARK : -1, a), soft = fade(now ? 0xE6170D08 : 0xDEFFFFFF, a); float m = y + h / 2; Road.arrow(c, u, x + 22, m - 21, 42, fade(now ? DARK : from.ink, a));
        String s = from.speed.isEmpty() ? "" : from.speed + " km/h"; float side = Math.max(width(from.clock, 18, bold), width(s, 17, mid)), end = x + w - 28; put(c, from.clock, end - width(from.clock, 18, bold), s.isEmpty() ? m + 6 : m - 4, 18, main, bold, 140); if (!s.isEmpty()) put(c, s, end - width(s, 17, mid), m + 19, 17, soft, mid, 140);
        float mark = marks(c, 0, 0, 0, 0, false); if (mark > 0) marks(c, end - side - mark - 4, m, a, now ? DARK : Road.AMBER, true);
        float d = x + 76 + put(c, u.distance(), x + 76, m + 11, 32, main, heavy, 150) + 18, room = end - side - mark - 18 - d; boolean road = !u.road.isEmpty(); put(c, u.say, d, road ? m - 3 : m + 7, road ? 19 : 22, main, bold, room); if (road) put(c, u.road, d, m + 20, 18, soft, body, room);
    }
}
