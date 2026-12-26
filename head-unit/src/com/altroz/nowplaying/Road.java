package com.altroz.nowplaying;

import android.graphics.*;

/** Draws directions the same way on every screen: the arrow, and the light along the edge of the side you turn to. */
class Road {
    static final int AMBER = 0xFFFFC061; private static final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG), fill = new Paint(), pic = new Paint(Paint.FILTER_BITMAP_FLAG); private static final Path[] shape = new Path[11]; private static final RectF r = new RectF(); private static final Shader[] edge = new Shader[2]; private static final Matrix m = new Matrix(); private static int tinted; private static ColorFilter tint;
    static { line.setStyle(Paint.Style.STROKE); line.setStrokeCap(Paint.Cap.ROUND); line.setStrokeJoin(Paint.Join.ROUND); }
    private static Path path(int way) {
        if (shape[way] != null) return shape[way]; Path p = new Path(); int w = way == Live.SLIGHT_LEFT ? Live.SLIGHT_RIGHT : way == Live.SHARP_LEFT ? Live.SHARP_RIGHT : way == Live.LEFT ? Live.RIGHT : way;
        if (w == Live.RIGHT) { p.moveTo(28, 92); p.lineTo(28, 52); p.quadTo(28, 34, 46, 34); p.lineTo(82, 34); p.moveTo(60, 10); p.lineTo(86, 34); p.lineTo(60, 58); }
        else if (w == Live.SLIGHT_RIGHT) { p.moveTo(34, 92); p.lineTo(34, 62); p.quadTo(34, 50, 43, 41); p.lineTo(72, 14); p.moveTo(44, 12); p.lineTo(74, 12); p.lineTo(74, 42); }
        else if (w == Live.SHARP_RIGHT) { p.moveTo(28, 92); p.lineTo(28, 26); p.quadTo(28, 12, 39, 22); p.lineTo(76, 62); p.moveTo(78, 32); p.lineTo(78, 64); p.lineTo(46, 64); }
        else if (w == Live.UTURN) { p.moveTo(26, 92); p.lineTo(26, 38); p.quadTo(26, 14, 50, 14); p.quadTo(74, 14, 74, 38); p.lineTo(74, 72); p.moveTo(54, 54); p.lineTo(74, 76); p.lineTo(94, 54); }
        else if (w == Live.ROUND) { p.moveTo(50, 97); p.lineTo(50, 76); p.addArc(26, 28, 74, 76, 90, 180); p.moveTo(50, 28); p.lineTo(50, 9); p.moveTo(31, 26); p.lineTo(50, 7); p.lineTo(69, 26); }
        else if (w == Live.ARRIVE) { p.addCircle(50, 38, 24, Path.Direction.CW); p.moveTo(33, 56); p.lineTo(50, 90); p.lineTo(67, 56); p.addCircle(50, 38, 5, Path.Direction.CW); }
        else { p.moveTo(50, 92); p.lineTo(50, 16); p.moveTo(24, 42); p.lineTo(50, 14); p.lineTo(76, 42); }
        if (w != way) { m.setScale(-1, 1, 50, 0); p.transform(m); } return shape[way] = p;
    }
    /** The arrow in a square of this size. Uses the map app's own picture when the phone sent it. */
    static void arrow(Canvas c, Live.Turn t, float x, float y, float size, int color) { if (t.note) { Bar.icon(c, Bar.CAR, x + size / 2, y + size / 2, size / 24f, color); return; }
        if (t.icon != null && t.way == Live.UNKNOWN) { if (tint == null || tinted != color) { tinted = color; tint = new PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN); } pic.setColorFilter(tint); r.set(x, y, x + size, y + size); c.drawBitmap(t.icon, null, r, pic); return; }
        c.save(); c.translate(x, y); c.scale(size / 100, size / 100); line.setColor(color); if (t.way == Live.ROUND) { line.setStrokeWidth(10); line.setAlpha(Color.alpha(color) * 42 / 100); c.drawArc(26, 28, 74, 76, -72, 144, false, line); line.setAlpha(Color.alpha(color)); } line.setStrokeWidth(t.way == Live.ROUND ? 11 : 13); c.drawPath(path(t.way), line); c.restore();
    }
    /** Light along the left or right edge of a 1024x600 page: faint from 300 m, strong and pulsing at the turn. Returns true while it needs redrawing. */
    static boolean glow(Canvas c, Live.Turn t, long ms) {
        if (t == null || t.side() == 0 || t.closeness() < .25f) return false; float z = (t.closeness() - .25f) / .75f, w = 60 + z * 190, a = t.now() ? .70f + .30f * (.5f + .5f * (float) Math.sin(ms / 1000.0 * 6)) : .16f + z * .46f; int k = t.side() > 0 ? 1 : 0;
        if (edge[k] == null) edge[k] = new LinearGradient(0, 0, 1, 0, new int[]{0xFFFFB242, 0x6BFFB242, 0x00FFB242}, new float[]{0, .35f, 1}, Shader.TileMode.CLAMP);
        m.setScale(k == 1 ? -w : w, 1); m.postTranslate(k == 1 ? 1024 : 0, 0); edge[k].setLocalMatrix(m); fill.setShader(edge[k]); fill.setAlpha((int) (a * 255)); if (k == 1) c.drawRect(1024 - w, 0, 1024, 600, fill); else c.drawRect(0, 0, w, 600, fill);
        fill.setShader(null); fill.setColor(AMBER); fill.setAlpha((int) (Math.min(1, a + .2f) * 255)); if (k == 1) c.drawRect(1018, 0, 1024, 600, fill); else c.drawRect(0, 0, 6, 600, fill); return t.now();
    }
}
