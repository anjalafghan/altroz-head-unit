package com.altroz.nowplaying;

import android.content.Context;
import android.graphics.*;
import android.text.TextPaint;
import android.view.View;

/**
 * The lyrics page for a song that has none: the cover in the middle, and behind it the cover's own colours, very soft and drifting very slowly.
 * The colours are two tiny pictures stretched over the page. They are painted once a song; after that they are only moved, about fifteen times a second, and only while music plays.
 */
final class Still implements Part.Painter {
    static final RectF COVER = new RectF(356, 82, 668, 394); private static final int BASE = 0, VEIL = 1, FRONT = 2, W = 96, H = 64, PACE = 66;
    final Part base, veil, front; /** Volume by sliding on this cover. */ final Dial dial;
    private final Screen from; private final TextPaint t = new TextPaint(Paint.ANTI_ALIAS_FLAG); private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG); private final RectF r = new RectF(); private final Typeface heavy = Typeface.create("sans-serif-black", 0);
    private Bitmap low, high, cover; private Skin skin; private boolean on, shown, ready; private float at; private long last; private String label = ""; private final Runnable step = this::step;

    Still(Context c, Screen from, Dial.Moved m) {
        this.from = from; base = new Part(c, this, BASE, -150, -100, 1174, 700, false); veil = new Part(c, this, VEIL, -20, -160, 1044, 760, false); front = new Part(c, this, FRONT, 30, 20, 994, 510, false);
        dial = new Dial(c, COVER, new RectF(COVER.left, 62, 1024, 506), 18, false, m); for (View v : new View[]{base, veil, front}) v.setVisibility(View.INVISIBLE);
    }
    boolean on() { return on; }
    /** True once the colours cover the whole page, so nothing below them needs drawing. */
    boolean covers() { return on && shown && ready; }
    void say(String s) { if (!s.equals(label)) { label = s; front.invalidate(); } }
    /** Comes and goes with the page it stands in for. */
    void show(boolean want) {
        if (want == on) { if (on) run(); return; } on = want; shown = ready = false; for (View v : new View[]{base, veil, front}) { v.animate().cancel(); v.setAlpha(0); v.setVisibility(on ? View.VISIBLE : View.INVISIBLE); }
        if (!on) { base.removeCallbacks(step); last = 0; dial.setVisibility(View.INVISIBLE); return; } move(); if (from.skin != skin) skin(from.skin); else if (cover != null) come(); if (skin == null) front.setAlpha(1);
    }
    /** A new cover. Its colours are worked out away from the screen, and it is shown when the graphics chip has it. A sharper picture of the same song just takes its place. */
    void skin(Skin s) {
        if (!on || s == skin && s != null) return; skin = s; if (s == null || s.cover == null) { low = high = cover = null; shown = ready = false; for (View v : new View[]{base, veil, front}) v.animate().cancel(); base.setAlpha(0); veil.setAlpha(0); front.setAlpha(1); front.invalidate(); from.settle(this); return; }
        if (cover == null) front.setAlpha(0); Easel.run(() -> clouds(s.cover, s.bg), b -> { if (skin != s) return; Upload.first(s.cover, () -> { if (skin != s) return; cover = s.cover; low = b == null ? null : b[0]; high = b == null ? null : b[1]; for (View v : new View[]{base, veil, front}) v.invalidate(); if (on && !shown) come(); }); if (b != null) { Upload.first(b[1], null); Upload.first(b[0], null); } });
    }
    private void come() { shown = true; for (View v : new View[]{base, veil, front}) v.animate().alpha(1).setDuration(320).withEndAction(v != base ? null : () -> { if (skin == null || !on) return; ready = low != null; from.settle(this); }); run(); }
    /** Starts the drift if it should be running. Harmless to call often. */
    void run() { if (on && shown && from.playing && last == 0) { last = now(); base.postDelayed(step, PACE); } }
    private void step() {
        if (!on || !shown || !from.playing || base.getWindowVisibility() != View.VISIBLE) { last = 0; return; } long n = now(); at += Math.min(200, n - last) / 1000f; last = n; move(); base.postDelayed(step, PACE);
    }
    private static long now() { return android.os.SystemClock.uptimeMillis(); }
    private static float wave(float at, float every, float from) { return (float) Math.sin(at * 2 * Math.PI / every + from); }
    private void move() { float k = from.getWidth() / 1024f; base.setTranslationX(k * 140 * wave(at, 113, 0)); base.setTranslationY(k * 90 * wave(at, 83, 1)); veil.setTranslationX(k * 230 * wave(at, 97, 2)); veil.setTranslationY(k * 110 * wave(at, 71, 4)); }

    /** The cover's colours without any shapes: a few averages, blended into each other. Dark enough for white letters on every cover. */
    static Bitmap[] clouds(Bitmap cover, int bg) {
        Bitmap one = Bitmap.createScaledBitmap(cover, 24, 24, true); float[][][] g = new float[4][4][3]; for (int y = 0; y < 4; y++) for (int x = 0; x < 4; x++) { for (int j = 0; j < 5; j++) for (int i = 0; i < 5; i++) { int c = one.getPixel(2 + x * 5 + i, 2 + y * 5 + j); g[y][x][0] += Color.red(c) / 25f; g[y][x][1] += Color.green(c) / 25f; g[y][x][2] += Color.blue(c) / 25f; } }
        int[] a = new int[W * H], b = new int[W * H]; for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            float u = x / (W - 1f), v = y / (H - 1f); a[y * W + x] = 0xFF000000 | shade(g, u, v, bg); float dx = (u - .5f) * 2, dy = (v - .5f) * 2, d = 1 - (float) Math.sqrt(dx * dx + dy * dy); d = Math.max(0, Math.min(1, d)); d = d * d * (3 - 2 * d); b[y * W + x] = (int) (d * 215) << 24 | shade(g, 1 - u, 1 - v, bg);
        }
        return new Bitmap[]{Bitmap.createBitmap(a, W, H, Bitmap.Config.ARGB_8888), Bitmap.createBitmap(b, W, H, Bitmap.Config.ARGB_8888)};
    }
    private static int shade(float[][][] g, float u, float v, int bg) {
        float x = u * 3, y = v * 3; int i = Math.min(2, (int) x), j = Math.min(2, (int) y); float e = x - i, f = y - j; e = e * e * (3 - 2 * e); f = f * f * (3 - 2 * f); float[] c = new float[3]; for (int n = 0; n < 3; n++) c[n] = (g[j][i][n] * (1 - e) + g[j][i + 1][n] * e) * (1 - f) + (g[j + 1][i][n] * (1 - e) + g[j + 1][i + 1][n] * e) * f;
        // A little livelier than the average, a little of the page's own colour, and never brighter than white letters can stand.
        float l = .3f * c[0] + .59f * c[1] + .11f * c[2]; int[] own = {Color.red(bg), Color.green(bg), Color.blue(bg)}; for (int n = 0; n < 3; n++) c[n] = Math.max(0, l + (c[n] - l) * 1.3f) * .5f * .8f + own[n] * .2f; l = .3f * c[0] + .59f * c[1] + .11f * c[2]; float k = l > 74 ? 74 / l : 1; k = Math.min(k, 150 / Math.max(1, Math.max(c[0], Math.max(c[1], c[2]))));
        return Math.round(c[0] * k) << 16 | Math.round(c[1] * k) << 8 | Math.round(c[2] * k);
    }

    private void middle(Canvas c, String s, float base, int col) { s = Fit.cut(t, s, 640); t.setColor(col); c.drawText(s, 512 - Fit.width(t, s) / 2, base, t); }
    @Override public void paint(int part, Canvas c) {
        if (part != FRONT) { Bitmap b = part == BASE ? low : high; Rect to = part == BASE ? base.at : veil.at; r.set(to.left, to.top, to.right, to.bottom); if (b != null) c.drawBitmap(b, null, r, p); return; }
        from.status(c); if (cover != null) { for (int i = 4; i > 0; i--) Bar.piece(c, COVER.left - i * 3, COVER.top + 5 - i, COVER.width() + i * 6, COVER.height() + i * 5, 18 + i * 3, 0x12000000); p.setColor(-1); c.drawBitmap(cover, null, COVER, p); } else { Bar.piece(c, COVER.left, COVER.top, COVER.width(), COVER.height(), 18, Bar.chip(from.bg)); Bar.icon(c, Bar.DISC, 512, COVER.centerY(), 6, 0x40FFFFFF); }
        t.setTypeface(heavy); t.setTextScaleX(1.08f); t.setTextSize(28); middle(c, from.name(), 434, from.name); t.setTextScaleX(1); t.setTypeface(from.head); t.setTextSize(20); middle(c, from.singer(), 462, from.name & 0xFFFFFF | 0xE6000000); t.setTypeface(from.body); t.setTextSize(17); middle(c, label, 491, 0xB8FFFFFF);
    }
}
