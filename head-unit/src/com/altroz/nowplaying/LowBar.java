package com.altroz.nowplaying;

import android.content.Context;
import android.graphics.*;
import android.text.TextPaint;
import android.view.*;

/** The song bar under every browsing page. One for all of them: the buttons are a still picture, and only the small timeline is drawn again each second. */
class LowBar implements Part.Painter {
    private static final int STILL = 0, LINE = 1; private static final float TOP = 520, HIGH = 62, MID = TOP + HIGH / 2;
    final Part still, line; final Knob knob; private final Screen from; private final Base.Tap tap; private final TextPaint t = new TextPaint(Paint.ANTI_ALIAS_FLAG); private final Paint plain = new Paint(Paint.FILTER_BITMAP_FLAG); private final RectF r = new RectF(); private final Typeface bold = Typeface.create("sans-serif", Typeface.BOLD), body = Typeface.create("sans-serif", 0), heavy = Typeface.create("sans-serif-black", 0);
    private long at, length; private float scrub = -1; private final Swell swell = new Swell(Swell.SONG); int pressed; private boolean on;
    LowBar(Context c, Screen from, Base.Tap tap) { this.from = from; this.tap = tap; still = new Part(c, this, STILL, 20, 516, 934, 586, true); line = new Part(c, this, LINE, 222, 505, 524, 597, false); knob = new Knob(c, 812, TOP, 54, HIGH, 22, 1.25f); knob.look(Look.BG, Look.CHIP, Look.FILL, -1); show(false); }
    void show(boolean on) { this.on = on; for (View v : new View[]{still, line, knob}) v.setVisibility(on ? View.VISIBLE : View.INVISIBLE); if (on) redraw(); }
    void redraw() { if (on) { still.invalidate(); line.invalidate(); } }
    void set(long a, long l) { if (l > 0) a = Math.min(a, l); if (a / 1000 == at / 1000 && l == length) { at = a; return; } at = a; length = l; if (on) line.invalidate(); }
    void press(int id) { if (id != pressed) { boolean mine = mine(id) || mine(pressed); pressed = id; if (on && mine) still.invalidate(); } }
    private static boolean mine(int id) { return id == Browse.LYRICS || id == Browse.UPNEXT || id == Screen.VOICE || id == Screen.PREV || id == Screen.PLAY || id == Screen.NEXT || id == PlayerPage.SHUFFLE || id == PlayerPage.REPEAT; }
    private float lx() { return from.guest ? 270 : 228; } private float lw() { return from.guest ? 248 : 212; } private float kx() { return from.guest ? 524 : 506; } private float kw() { return from.guest ? 74 : 60; }

    /** Volume and timeline take the finger for themselves. */
    boolean touch(int a, float x, float y) {
        if (knob.touch(a, x, y)) return true; if (a == MotionEvent.ACTION_DOWN && x > lx() - 3 && x < lx() + lw() + 3 && y > TOP - 8) { if (!from.movable) { tap.on(Screen.SEEK); return true; } if (length > 0) scrub = 0; }
        if (scrub < 0) return false; scrub = Math.max(0, Math.min(1, (x - lx()) / lw())); if (a == MotionEvent.ACTION_UP) { from.seekTo = scrub; scrub = -1; tap.on(Screen.SEEK); } else if (a == MotionEvent.ACTION_CANCEL) scrub = -1; swell.hold(scrub >= 0); line.invalidate(); return true;
    }
    /** What is at this point; 0 for nothing, -1 when it is not on the bar. */
    int find(float x, float y) {
        if (y < 512 || x > 934) return -1; boolean g = from.guest; if (x < lx() - 3) return Browse.LYRICS; if (x >= 869) return Screen.VOICE; if (x >= kx() && x < kx() + 3 * kw()) return new int[]{Screen.PREV, Screen.PLAY, Screen.NEXT}[(int) ((x - kx()) / kw())];
        if (!g && x >= 443 && x < 503) return PlayerPage.SHUFFLE; if (!g && x >= 689 && x < 749) return PlayerPage.REPEAT; return x >= 749 && x < 809 ? Browse.UPNEXT : 0;
    }
    private void text(Canvas c, String s, float x, float base, float size, int col, Typeface f, float max, boolean right) { t.setTypeface(f); t.setTextSize(size); t.setColor(col); String q = Fit.cut(t, s, max); c.drawText(q, right ? x - Fit.width(t, q) : x, base, t); }
    @Override public void paint(int part, Canvas c) {
        boolean guest = from.guest; if (part == LINE) { if (swell.step()) line.postInvalidateOnAnimation(); float v = swell.now(), g = 4 * v, gy = swell.side(HIGH), x = lx() - g, w = lw() + 2 * g, y = TOP - gy, h = HIGH + 2 * gy, round = 22 * (1 + swell.by * v), z = 18 + 7 * v, in = 18 + g, base = MID + z * .36f; Bar.piece(c, x, y, w, h, round, Look.CHIP); if (length <= 0) return; long now = scrub >= 0 ? (long) (scrub * length) : at; Bar.part(c, x, y, w, h, round, x, y, x + w * now / length, y + h, Look.FILL); text(c, Base.time(now), x + in, base, z, -1, bold, 100, false); text(c, Base.time(length), x + w - in, base, z, 0xA0FFFFFF, bold, 100, true); return; }
        int lit = Bar.lit(Look.CHIP), acc = Look.lift(from.accent); float sw = guest ? 240 : 198, kx = kx(), kw = kw(), tw = guest ? 162 : 120; boolean has = !from.title.isEmpty(), linked = from.linked;
        Bar.piece(c, 24, TOP, sw, HIGH, 22, pressed == Browse.LYRICS ? lit : Look.CHIP); if (from.skin != null) { r.set(32, TOP + 8, 78, TOP + 54); c.drawBitmap(from.skin.tiny, null, r, plain); } else Bar.piece(c, 32, TOP + 8, 46, 46, 14, 0x1FFFFFFF); text(c, has ? from.name() : "Nothing playing", 91, MID - 4.5f, 19, -1, bold, tw, false); text(c, has ? from.singer() : "Play a song", 91, MID + 17, 16, 0xA0FFFFFF, body, tw, false);
        if (!guest) {
            int off = linked ? 0x94FFFFFF : 0x40FFFFFF; boolean mix = linked && from.shuffle, again = linked && !from.repeat.equals("off");
            Bar.piece(c, 446, TOP, 54, HIGH, 22, pressed == PlayerPage.SHUFFLE ? lit : Look.CHIP); Bar.icon(c, Bar.SHUF, 473, MID, 1.25f, mix ? acc : off); if (mix) Bar.dot(c, 473, MID + 21.5f, acc); Bar.piece(c, 692, TOP, 54, HIGH, 22, pressed == PlayerPage.REPEAT ? lit : Look.CHIP); Bar.icon(c, Bar.REP, 719, MID, 1.25f, again ? acc : off); if (again) Bar.dot(c, 719, MID + 21.5f, acc); if (again && from.repeat.equals("track")) text(c, "1", 722.5f, MID + 4, 11, acc, heavy, 20, true);
        }
        Bar.piece(c, kx, TOP, kw * 3, HIGH, 22, Look.CHIP); int[] key = {Screen.PREV, Screen.PLAY, Screen.NEXT}, mark = {Bar.PREV, from.playing ? Bar.PAUSE : Bar.PLAY, Bar.NEXT}; for (int i = 0; i < 3; i++) { if (pressed == key[i]) Bar.piece(c, kx + 4 + i * kw, TOP + 4, kw - 8, HIGH - 8, 18, 0x24FFFFFF); Bar.icon(c, mark[i], kx + kw / 2 + i * kw, MID, 1.25f * (i == 1 ? 1.15f : 1.1f), -1); }
        Bar.piece(c, 752, TOP, 54, HIGH, 22, pressed == Browse.UPNEXT ? lit : Look.CHIP); Bar.icon(c, Bar.QUEUE, 779, MID, 1.25f, -1); Bar.piece(c, 872, TOP, 54, HIGH, 22, pressed == Screen.VOICE ? lit : Look.CHIP); Bar.icon(c, Bar.MIC, 899, MID, 1.3f, -1);
    }
}
