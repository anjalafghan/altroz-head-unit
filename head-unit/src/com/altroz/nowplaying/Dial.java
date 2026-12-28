package com.altroz.nowplaying;

import android.content.Context;
import android.graphics.*;
import android.view.*;

/** Volume by sliding up or down anywhere on the cover; sideways is always a song. It counts how far the finger moves, never where it is, so there is nothing to aim at. Shows the level over the cover while it changes. */
class Dial extends View {
    private final Slide slide = new Slide(); private final RectF zone, area; private final float round; private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG); private final RectF r = new RectF(); private int ink = Bar.FILL, finger = -1, said = -1; private boolean watching, locked, fresh; private final boolean melts;
    interface Moved { void on(int level); } private final Moved moved; private String number = "";
    /** Area is what it covers, on the 1024x600 grid; zone is where a finger may start. */
    Dial(Context c, RectF area, RectF zone, float round, boolean melts, Moved m) { super(c); this.area = area; this.zone = zone; this.round = round; this.melts = melts; moved = m; setVisibility(INVISIBLE); p.setTypeface(Typeface.create("sans-serif-black", 0)); p.setTextAlign(Paint.Align.CENTER); }
    void look(int ink) { this.ink = ink; }
    boolean starts(float x, float y) { return zone.contains(x, y); }
    /** True once, at the moment the slide takes over, so other gestures can be let go. */
    boolean took() { boolean f = fresh; fresh = false; return f; }
    boolean holds() { return locked; }

    /** Give it every touch of the page first. True while the slide owns the finger. */
    boolean touch(MotionEvent e, View on) {
        float kx = 1024f / on.getWidth(), ky = 600f / on.getHeight(); int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN) { locked = fresh = false; float x = e.getX() * kx, y = e.getY() * ky; watching = zone.contains(x, y); if (!watching) return false; finger = e.getPointerId(0); int l = Volume.shown(getContext()); watching = l >= 0; if (!watching) return false; raise(); said = l; slide.begin(x, y, l, true); on.requestUnbufferedDispatch(e); return false; }
        if (!watching && !locked) return false;
        if (a == MotionEvent.ACTION_MOVE) {
            int i = e.findPointerIndex(finger); if (i < 0) return locked; for (int h = 0, n = e.getHistorySize(); h < n; h++) slide.move(e.getHistoricalX(i, h) * kx, e.getHistoricalY(i, h) * ky); slide.move(e.getX(i) * kx, e.getY(i) * ky);
            if (!locked) { if (slide.lost()) { watching = false; slide.end(); return false; } if (!slide.on()) return false; locked = fresh = true; appear(); }
            follow(); return true;
        }
        if (a == MotionEvent.ACTION_POINTER_UP && e.getPointerId(e.getActionIndex()) == finger) { finger = -1; if (locked) leave(); watching = false; slide.end(); return locked; }
        if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) { boolean was = locked; int i = e.findPointerIndex(finger);
            // Where the finger left counts too, so a quick slide does not lose its last step.
            if (was && a == MotionEvent.ACTION_UP && i >= 0) { slide.move(e.getX(i) * kx, e.getY(i) * ky); follow(); } if (was && finger >= 0) leave(); watching = locked = false; finger = -1; slide.end(); return was; }
        return locked;
    }
    // The ten digits and the cover's melting edge, painted once and away from the screen.
    private static final float SIZE = 150, ROOM = 12; private static Bitmap[] digits; private static float[] widths; private static float scale = 1; private static boolean asked;
    static void prepare(float k) {
        if (asked) return; asked = true; scale = k; Easel.run(() -> { melt(); Paint q = new Paint(Paint.ANTI_ALIAS_FLAG); q.setTypeface(Typeface.create("sans-serif-black", 0)); q.setTextSize(SIZE); q.setColor(-1); Bitmap[] b = new Bitmap[10]; float[] w = new float[10];
            for (int i = 0; i < 10; i++) { String s = String.valueOf(i); w[i] = q.measureText(s); b[i] = Bitmap.createBitmap((int) Math.ceil((w[i] + 2 * ROOM) * k), (int) Math.ceil((112 + 2 * ROOM) * k), Bitmap.Config.ALPHA_8); Canvas c = new Canvas(b[i]); c.scale(k, k); c.drawText(s, ROOM, ROOM + 110, q); } widths = w; return b; }, b -> { digits = b; raise(); });
    }
    /** Has them on the graphics chip before the slide begins. */
    private static void raise() { if (digits == null) return; for (Bitmap b : digits) Upload.soon(b, null); Upload.soon(melt(), null); }
    private void number(Canvas c, float mid, float base) {
        p.setColor(-1); if (digits == null) { p.setTextSize(SIZE); c.drawText(number, mid, base, p); return; } float x = mid; for (int i = 0; i < number.length(); i++) x -= widths[number.charAt(i) - '0'] / 2;
        for (int i = 0; i < number.length(); i++) { int d = number.charAt(i) - '0'; Bitmap b = digits[d]; r.set(x - ROOM, base - 110 - ROOM, x - ROOM + b.getWidth() / scale, base - 110 - ROOM + b.getHeight() / scale); c.drawBitmap(b, null, r, p); x += widths[d]; }
    }
    private void follow() { if (slide.level() == said) return; said = slide.level(); Hints.used(Hints.LOUD); Volume.to(getContext(), said); show(said); moved.on(said); }
    private void appear() { show(said); animate().cancel(); setAlpha(1); setVisibility(VISIBLE); }
    private void leave() { animate().alpha(0).setStartDelay(700).setDuration(180).withEndAction(() -> { if (!locked) setVisibility(INVISIBLE); }); }
    private void show(int level) { number = String.valueOf(level); said = level; invalidate(); }

    /** Where the cover shows through the page: nothing at the left and at the foot, all of it elsewhere. Worked out once, small, and stretched. */
    private static volatile Bitmap melt; private static final int MW = 139, MH = 127;
    private static Bitmap melt() {
        if (melt != null) return melt; byte[] a = new byte[MW * MH]; for (int y = 0; y < MH; y++) for (int x = 0; x < MW; x++) { float l = smooth((x / (MW - 1f) - .10f) / .42f), f = smooth((1 - y / (MH - 1f)) / .24f); a[y * MW + x] = (byte) Math.round(255 * l * f); }
        Bitmap b = Bitmap.createBitmap(MW, MH, Bitmap.Config.ALPHA_8); b.copyPixelsFromBuffer(java.nio.ByteBuffer.wrap(a)); return melt = b;
    }
    private static float smooth(float v) { v = Math.max(0, Math.min(1, v)); return v * v * (3 - 2 * v); }
    /** One colour over the cover, between two level lines. */
    private void shape(Canvas c, float from, float to, int color) { if (to <= from) return; r.set(0, 0, area.width(), area.height()); p.setColor(color); c.save(); c.clipRect(0, from, area.width(), to); if (melts) c.drawBitmap(melt(), null, r, p); else c.drawRoundRect(r, round, round, p); c.restore(); }
    @Override public boolean hasOverlappingRendering() { return false; }
    @Override protected void onDraw(Canvas c) {
        float w = area.width(), h = area.height(); c.scale(getWidth() / w, getHeight() / h); float foot = melts ? h * .9f : h, edge = foot - foot * Math.max(0, Math.min(Knob.STEPS, said)) / Knob.STEPS; shape(c, 0, h, 0x5A000000); shape(c, edge, h, (ink & 0xFFFFFF) | 0x73000000); if (edge < foot - 3) shape(c, edge, edge + 4, ink);
        number(c, w * (melts ? .58f : .5f), h * .5f + 52);
    }
}
