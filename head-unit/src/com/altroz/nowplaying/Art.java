package com.altroz.nowplaying;

import android.graphics.*;

/** Small moving things, drawn once into pictures. Placing a ready picture costs the unit almost nothing, while a shape that changes has to be worked out again on every frame. */
class Art {
    static final int POSES = 16, CW = 64, CH = 52; private static final float SPAN = 26;
    private static Bitmap birds, kite, jet, hill, shade; private static final Rect from = new Rect(); private static final RectF to = new RectF();
    private static Bitmap make(int w, int h) { return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); }

    /** All wing positions side by side, from fully down to fully up. */
    private static Bitmap birds() {
        if (birds != null) return birds; Bitmap b = make(CW * POSES, CH); Canvas c = new Canvas(b); Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); p.setColor(0xFF221A1E); Path w = new Path(); float s = SPAN;
        for (int i = 0; i < POSES; i++) { float x = CW * (i + .5f), y = CH / 2f, k = i / (POSES - 1f) * 2 - 1, tip = -k * s * .62f, mid = -s * .2f - k * s * .16f; w.rewind(); for (int e = -1; e < 2; e += 2) { w.moveTo(x + s * .16f, y); w.quadTo(x + e * s * .42f + s * .08f, y + mid - s * .1f, x + e * s, y + tip); w.quadTo(x + e * s * .42f - s * .03f, y + mid + s * .06f, x - s * .1f, y + s * .05f); w.close(); } c.drawPath(w, p); to.set(x + s * .04f - s * .24f, y - s * .065f, x + s * .04f + s * .24f, y + s * .065f); c.drawOval(to, p); }
        return birds = b;
    }
    /** One bird of this half-span; k says how far up its wings are, -1 to 1. */
    static void bird(Canvas c, float x, float y, float s, float k, Paint p) { int i = Math.max(0, Math.min(POSES - 1, Math.round((k + 1) / 2 * (POSES - 1)))); float q = s / SPAN; from.set(i * CW, 0, (i + 1) * CW, CH); to.set(x - CW / 2f * q, y - CH / 2f * q, x + CW / 2f * q, y + CH / 2f * q); c.drawBitmap(birds(), from, to, p); }
    /** A black kite from above, 128 across, centred. */
    static void kite(Canvas c, Paint p) {
        if (kite == null) { Bitmap b = make(128, 128); Canvas k = new Canvas(b); k.translate(64, 64); k.scale(1.15f, 1.15f); Path w = new Path(); for (int e = -1; e < 2; e += 2) { w.moveTo(20, 0); w.cubicTo(15, 3 * e, 9, 4 * e, 6, 5 * e); w.cubicTo(6, 20 * e, 1, 36 * e, -7, 50 * e); w.lineTo(-11, 49 * e); w.lineTo(-10, 44 * e); w.lineTo(-14, 45 * e); w.cubicTo(-10, 33 * e, -8, 18 * e, -8, 5 * e); w.lineTo(-19, 3 * e); w.lineTo(-31, 8 * e); w.lineTo(-27, 0); w.close(); } Paint q = new Paint(Paint.ANTI_ALIAS_FLAG); q.setColor(0xFF261F1B); k.drawPath(w, q); kite = b; }
        to.set(-64 / 1.15f, -64 / 1.15f, 64 / 1.15f, 64 / 1.15f); c.drawBitmap(kite, null, to, p);
    }
    static void jet(Canvas c, Paint p) {
        if (jet == null) { Bitmap b = make(56, 48); Canvas k = new Canvas(b); k.translate(28, 24); k.scale(4, 4); Path w = new Path(); w.moveTo(-6, 0); w.lineTo(6, -1.2f); w.lineTo(6, 1.4f); w.close(); w.moveTo(-1, 0); w.lineTo(4, -5); w.lineTo(5.5f, -5); w.lineTo(3, 0); w.lineTo(5.5f, 5); w.lineTo(4, 5); w.close(); Paint q = new Paint(Paint.ANTI_ALIAS_FLAG); q.setColor(-1); k.drawPath(w, q); jet = b; }
        to.set(-7, -6, 7, 6); c.drawBitmap(jet, null, to, p);
    }
    /** A soft hill standing on this line, for the song's timeline. */
    static void hill(Canvas c, float x, float foot, float w, float h, Paint p) {
        if (hill == null) { Bitmap b = make(128, 48); int[] a = new int[128 * 48]; for (int i = 0; i < 128; i++) { double u = (i + .5) / 128 * 3.4 - 1.7, top = 48 - 47 * Math.exp(-u * u * 3.2); for (int j = 0; j < 48; j++) a[j * 128 + i] = (int) (255 * Math.max(0, Math.min(1, j + 1 - top))) << 24 | 0xFFFFFF; } b.setPixels(a, 0, 128, 0, 0, 128, 48); hill = b; }
        to.set(x - w * 1.7f, foot - h, x + w * 1.7f, foot); c.drawBitmap(hill, null, to, p);
    }
    /** The shadow of a cloud. */
    static void shade(Canvas c, float x, float y, float rx, float ry, Paint p) {
        if (shade == null) { Bitmap b = make(64, 64); int[] a = new int[4096]; for (int i = 0; i < 4096; i++) { double d = Math.hypot(i % 64 - 31.5, i / 64 - 31.5) / 31.5, v = d < .45 ? 158 + (87 - 158) * d / .45 : 87 * Math.max(0, 1 - (d - .45) / .55); a[i] = (int) v << 24 | 0x080E18; } b.setPixels(a, 0, 64, 0, 0, 64, 64); shade = b; }
        to.set(x - rx, y - ry, x + rx, y + ry); c.drawBitmap(shade, null, to, p);
    }
    /** Makes them ahead of time, away from the screen's own thread. */
    static void prepare() { Canvas c = new Canvas(make(8, 8)); Paint p = new Paint(); birds(); kite(c, p); jet(c, p); hill(c, 0, 0, 1, 1, p); shade(c, 0, 0, 1, 1, p); }
}
