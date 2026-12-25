package com.altroz.nowplaying;

import android.graphics.*;

/** The bottom bar's shapes, shades and icons, measured from the user's reference pictures. One icon unit is one pixel there. */
final class Bar {
    private Bar() { }
    static final float TOP = 516, HIGH = 64, ROUND = 22, GAP = 7;
    /** Left edge and width of each piece on the 1024 grid. */
    static final float SHEET = 30, LINE = 93, LINE_W = 456, SHUFFLE = 556, KEYS = 619, KEY_W = 62, REPEAT = 812, VOLUME = 875, SPEAK = 938, CHIP = 56; /** The heart is put away for now; the liking code stays. */ static final boolean HEARTS = false;
    static final int FILL = 0xFFF0F0F2, INK = 0xFF0D0D0D, PINK = 0xFFFD5B77;
    static final int UP = 1, SHUF = 2, REP = 3, LOVE = 4, SOUND = 5, PLAY = 6, PAUSE = 7, NEXT = 8, PREV = 9, MIC = 10, LIST = 11, CLOCK = 12, CHART = 13, FIND = 14, GEAR = 15, CAR = 16, HOUSE = 17, PERSON = 18, DISC = 19, BOOKS = 20, BACK = 21, TICK = 22, CLOSE = 23, ERASE = 24, DOWN = 25, QUEUE = 26, DOTS = 27, GRIP = 28, SOON = 29, PLUS = 30, GRID = 31, FLOW = 32;
    /** The main thread and the painter each hold their own pen; the shapes never change. */
    private static final class Pen { final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); final RectF r = new RectF(); Pen() { p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND); } } private static final Pen main = new Pen(), painter = new Pen(); private static Pen pen() { return Easel.here() ? painter : main; }
    private static final Path wind = new Path(), play = new Path(), shuffle = new Path(), hook = new Path(), heart = new Path(), cone = new Path(), near = new Path(), far = new Path(), up = new Path();
    static {
        poly(wind, true, -8.3f, -5.4f, 0, 0, -8.3f, 5.4f); poly(wind, true, 0, -5.4f, 8.3f, 0, 0, 5.4f); poly(play, true, -5.2f, -7.6f, 7.4f, 0, -5.2f, 7.6f); poly(up, false, -6, 3, 0, -3, 6, 3);
        // One strand runs over; the other has a gap where they cross.
        shuffle.moveTo(-8.8f, -4.6f); shuffle.lineTo(-6.2f, -4.6f); shuffle.cubicTo(-1.2f, -4.6f, .2f, 4.7f, 5.2f, 4.7f); shuffle.lineTo(8.4f, 4.7f); poly(shuffle, false, 5.1f, 1.2f, 8.8f, 4.7f, 5.1f, 8.2f);
        shuffle.moveTo(1.8f, -2.6f); shuffle.cubicTo(2.9f, -4, 4, -4.6f, 5.6f, -4.6f); shuffle.lineTo(8.4f, -4.6f); poly(shuffle, false, 5.1f, -8.1f, 8.8f, -4.6f, 5.1f, -1.1f);
        shuffle.moveTo(-8.8f, 4.7f); shuffle.lineTo(-6.2f, 4.7f); shuffle.cubicTo(-4.3f, 4.7f, -3, 4.2f, -1.8f, 2.8f);
        hook.moveTo(-7.7f, -.6f); hook.lineTo(-7.7f, -1.5f); hook.arcTo(new RectF(-7.7f, -5.5f, .3f, 2.5f), 180, 90, false); hook.lineTo(7.6f, -5.5f); poly(hook, false, 4.5f, -8.9f, 8, -5.5f, 4.5f, -2.1f);
        heart.moveTo(0, 6.2f); heart.cubicTo(-9.6f, -.1f, -7.6f, -6.2f, -3.7f, -6.2f); heart.cubicTo(-2, -6.2f, -.7f, -5.3f, 0, -3.9f); heart.cubicTo(.7f, -5.3f, 2, -6.2f, 3.7f, -6.2f); heart.cubicTo(7.6f, -6.2f, 9.6f, -.1f, 0, 6.2f); heart.close();
        poly(cone, true, -7.8f, -2.7f, -4.4f, -2.7f, -.4f, -5.8f, -.4f, 5.8f, -4.4f, 2.7f, -7.8f, 2.7f);
        near.moveTo(2.6f, -3.2f); near.cubicTo(4.6f, -1.3f, 4.6f, 1.3f, 2.6f, 3.2f); far.moveTo(6, -6.2f); far.cubicTo(9.8f, -2.8f, 9.8f, 2.8f, 6, 6.2f);
    }
    // Line icons for the pages, written as plain drawing commands.
    private static final Path[] lines = new Path[33];
    static {
        lines[MIC] = drawn("M-3 -4.6 C-3 -8.6 3 -8.6 3 -4.6 L3 -.4 C3 3.6 -3 3.6 -3 -.4 Z M-6 -1 C-6 7.4 6 7.4 6 -1 M0 5.6 L0 8.2 M-2.8 8.2 L2.8 8.2"); lines[LIST] = drawn("M-7.3 -5.5 L3.7 -5.5 M-7.3 0 L3.7 0 M-7.3 5.4 L.3 5.4 M4.9 3.3 L8.5 5.4 L4.9 7.6 Z");
        lines[CLOCK] = drawn("M0 -4.2 L0 0 L3 2"); lines[CLOCK].addCircle(0, 0, 7.6f, Path.Direction.CW); lines[CHART] = drawn("M-6 7 L-6 0 M0 7 L0 -7 M6 7 L6 -3"); lines[FIND] = drawn("M3.6 3.6 L7.4 7.4"); lines[FIND].addCircle(-.8f, -.8f, 6, Path.Direction.CW);
        lines[GEAR] = drawn("M-1.6 -8 L1.6 -8 L2.2 -5.6 L4.2 -4.5 L6.5 -5.2 L8.1 -2.4 L6.4 -.9 L6.4 .9 L8.1 2.4 L6.5 5.2 L4.2 4.5 L2.2 5.6 L1.6 8 L-1.6 8 L-2.2 5.6 L-4.2 4.5 L-6.5 5.2 L-8.1 2.4 L-6.4 .9 L-6.4 -.9 L-8.1 -2.4 L-6.5 -5.2 L-4.2 -4.5 L-2.2 -5.6 Z"); lines[GEAR].addCircle(0, 0, 2.8f, Path.Direction.CW);
        lines[HOUSE] = drawn("M-7 -1 L0 -7.3 L7 -1 L7 6.2 C7 6.9 6.7 7.2 6 7.2 L2.4 7.2 L2.4 2.2 L-2.4 2.2 L-2.4 7.2 L-6 7.2 C-6.7 7.2 -7 6.9 -7 6.2 Z"); lines[PERSON] = drawn("M-7 7.4 C-7 1.6 7 1.6 7 7.4"); lines[PERSON].addCircle(0, -3.6f, 3.6f, Path.Direction.CW); lines[DISC] = new Path(); lines[DISC].addCircle(0, 0, 7.6f, Path.Direction.CW); lines[DISC].addCircle(0, 0, 1.8f, Path.Direction.CW);
        lines[BOOKS] = drawn("M-6.5 -7 L-6.5 7 M-1.5 -7 L-1.5 7 M3 -6.6 L7 6.8"); lines[BACK] = drawn("M3 -6 L-3 0 L3 6"); lines[TICK] = drawn("M-6 0 L-2 4 L6 -4.5"); lines[CLOSE] = drawn("M-5 -5 L5 5 M5 -5 L-5 5"); lines[ERASE] = drawn("M-3.5 -6 L7 -6 C8 -6 8.5 -5.5 8.5 -4.5 L8.5 4.5 C8.5 5.5 8 6 7 6 L-3.5 6 L-9 0 Z M0 -2.4 L4.8 2.4 M4.8 -2.4 L0 2.4"); lines[DOWN] = drawn("M-6 -3 L0 3 L6 -3"); lines[QUEUE] = lines[LIST];
        lines[GRIP] = drawn("M-7 -3.2 L7 -3.2 M-7 3.2 L7 3.2"); lines[SOON] = drawn("M-1.5 -5.5 L7.5 -5.5 M-1.5 0 L7.5 0 M-7.5 5.4 L7.5 5.4 M-7.6 -5.6 L-4 -2.8 L-7.6 0 Z"); lines[PLUS] = drawn("M0 -6.5 L0 6.5 M-6.5 0 L6.5 0"); lines[GRID] = drawn("M-7 -7 L-1.6 -7 L-1.6 -1.6 L-7 -1.6 Z M1.6 -7 L7 -7 L7 -1.6 L1.6 -1.6 Z M-7 1.6 L-1.6 1.6 L-1.6 7 L-7 7 Z M1.6 1.6 L7 1.6 L7 7 L1.6 7 Z"); lines[FLOW] = drawn("M-4 -6 L4 -6 L4 6 L-4 6 Z M-8 -4 L-8 4 M8 -4 L8 4");
        lines[CAR] = drawn("M-8 5.3 L-8 1 L-6 -4 C-5.7 -5 -5.2 -5.4 -4.2 -5.4 L4.2 -5.4 C5.2 -5.4 5.7 -5 6 -4 L8 1 L8 5.3 Z M-7.6 .4 L7.6 .4 M-4.9 2.9 L-4.3 2.9 M4.3 2.9 L4.9 2.9 M-5.8 5.6 L-5.8 7.2 M5.8 5.6 L5.8 7.2");
    }
    private static Path drawn(String s) {
        Path a = new Path(); java.util.Scanner q = new java.util.Scanner(s.replaceAll("([MLCZ])", " $1 ")).useLocale(java.util.Locale.ROOT); float[] v = new float[6];
        while (q.hasNext()) { char k = q.next().charAt(0); for (int i = 0, n = k == 'Z' ? 0 : k == 'C' ? 6 : 2; i < n; i++) v[i] = Float.parseFloat(q.next()); if (k == 'M') a.moveTo(v[0], v[1]); else if (k == 'L') a.lineTo(v[0], v[1]); else if (k == 'C') a.cubicTo(v[0], v[1], v[2], v[3], v[4], v[5]); else a.close(); }
        return a;
    }
    private static void poly(Path a, boolean close, float... v) { a.moveTo(v[0], v[1]); for (int i = 2; i < v.length; i += 2) a.lineTo(v[i], v[i + 1]); if (close) a.close(); }
    private static void line(Canvas c, Path a, float w) { Paint p = pen().p; p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(w); c.drawPath(a, p); }
    /** Filled with a thin line around it, which softens the corners. */
    private static void solid(Canvas c, Path a, float w) { Paint p = pen().p; p.setStyle(Paint.Style.FILL_AND_STROKE); p.setStrokeWidth(w); c.drawPath(a, p); }

    /** A button's shade: the page colour with 22% black. Very dark pages need a little more to show. */
    static int chip(int bg) { float k = Math.max(Color.red(bg), Math.max(Color.green(bg), Color.blue(bg))) > 95 ? .78f : .64f; return Color.rgb((int) (Color.red(bg) * k), (int) (Color.green(bg) * k), (int) (Color.blue(bg) * k)); }
    static int lit(int chip) { return Color.rgb(Color.red(chip) + (255 - Color.red(chip)) / 5, Color.green(chip) + (255 - Color.green(chip)) / 5, Color.blue(chip) + (255 - Color.blue(chip)) / 5); }
    static void piece(Canvas c, float x, float y, float w, float h, float round, int color) { Pen k = pen(); Paint p = k.p; RectF r = k.r; p.setStyle(Paint.Style.FILL); p.setColor(color); r.set(x, y, x + w, y + h); c.drawRoundRect(r, round, round, p); }
    /** Colours one part of a rounded piece, with a straight inner edge and smooth outer corners. */
    static void part(Canvas c, float x, float y, float w, float h, float round, float left, float top, float right, float bottom, int color) {
        if (right <= left || bottom <= top) return; c.save(); c.clipRect(left, top, right, bottom); piece(c, x, y, w, h, round, color); c.restore();
    }
    static void icon(Canvas c, int id, float x, float y, float k, int color) {
        Paint p = pen().p; c.save(); c.translate(x, y); c.scale(id == PREV ? -k : k, k); p.setColor(color);
        if (id == NEXT || id == PREV) solid(c, wind, .5f); else if (id == PLAY) solid(c, play, 1.6f); else if (id == LOVE) solid(c, heart, .6f); else if (id == -LOVE) line(c, heart, 1.7f); else if (id == UP) line(c, up, 1.9f); else if (id == SHUF) line(c, shuffle, 1.9f);
        else if (id == PAUSE) { p.setStyle(Paint.Style.FILL); c.drawRoundRect(-7.1f, -8.9f, -2.4f, 8.9f, 1.3f, 1.3f, p); c.drawRoundRect(2.4f, -8.9f, 7.1f, 8.9f, 1.3f, 1.3f, p); }
        else if (id == DOTS) { p.setStyle(Paint.Style.FILL); for (int i = -1; i < 2; i++) c.drawCircle(0, i * 5.6f, 1.75f, p); } else if (id >= MIC) line(c, lines[id], 1.9f);
        else if (id == REP) { line(c, hook, 1.9f); c.rotate(180); line(c, hook, 1.9f); }
        c.restore();
    }
    /** Speaker with no, one or two waves. */
    static void sound(Canvas c, float x, float y, float k, int color, float level) { Paint p = pen().p; c.save(); c.translate(x, y); c.scale(k, k); p.setColor(color); solid(c, cone, .8f); if (level > .02f) line(c, near, 1.9f); if (level > .5f) line(c, far, 1.9f); c.restore(); }
    /** The small mark under a button that is switched on. */
    static void dot(Canvas c, float x, float y, int color) { Paint p = pen().p; p.setStyle(Paint.Style.FILL); p.setColor(color); c.drawCircle(x, y, 2.6f, p); }
}
