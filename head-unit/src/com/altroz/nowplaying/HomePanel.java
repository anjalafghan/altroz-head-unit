package com.altroz.nowplaying;

import android.content.Context;
import android.graphics.*;
import android.view.MotionEvent;
import java.util.*;

/** Clock, weather, song, speed and the shortcut bar, with no cards behind them. Redrawn only when something changes; the moving timeline is a separate little view. */
class HomePanel extends Base {
    /** Kept clear of the music page's own numbers, which start at 1. */ static final int SONG = 701, TOGGLE = 702, BACK = 703, FORWARD = 704, MIC = 705, SPEED = 706, DOCK = 710, AMBER = 0xFFFFC061; static final String[] NAMES = {"Maps", "Radio", "Bluetooth", "Apps", "Music", "Setting"};
    /** What to show when the phone plays a video of a song; empty otherwise. */ String name = "", by = ""; String clock = "", date = "", title = "", artist = "", speed = "0", scene = "", spot = "", heading = "", /** From the car itself: mileage, or that something needs a look. */ extra = "", extraNote = ""; int space; boolean on, spotify, gpsOff; Bitmap cover;
    private final Paint shade = new Paint(), q = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG); private final Path pin = new Path(), bar = new Path(), edge = new Path(); private final Typeface light = Typeface.create("sans-serif-light", 0), bold = Typeface.create("sans-serif", Typeface.BOLD), mid = Typeface.create("sans-serif-medium", 0);
    private final Shader foot = new LinearGradient(0, 506, 0, 600, 0x9E070A0F, 0xEB070A0F, Shader.TileMode.CLAMP), /** Without the blue, beside the black Drive screen. */ plainFoot = new LinearGradient(0, 506, 0, 600, 0xFF141413, 0xFF0C0C0C, Shader.TileMode.CLAMP);
    /** No cards: a shade without edges keeps the words readable, strongest at the screen's edge and gone before the car. Left, top and weather corner, set per scene so every text keeps a contrast of at least 4.5 (measured in the preview). */
    private Shader left, up, corner; private String shadeOf = "-"; private static final float[][] DEPTH = {{0.67f, 0.24f, 0.7f}, {0.58f, 0.3f, 0.64f}, {0.58f, 0.24f, 0.67f}, {0.21f, 0.16f, 0.12f}, {0.73f, 0.24f, 0.67f}, {0.67f, 0.27f, 0.67f}, {0.7f, 0.24f, 0.64f}, {0.73f, 0.3f, 0.64f}, {0.76f, 0.3f, 0.64f}, {0.73f, 0.24f, 0.52f}}; private static final List<String> SCENES = Arrays.asList("dawn", "day", "dusk", "night", "dawnwet", "daywet", "duskwet", "dawnrain", "dayrain", "duskrain");
    private static int[] fade(float a) { int[] c = new int[9]; for (int i = 0; i < 9; i++) { float t = i / 8f, e = t * t * (3 - 2 * t); c[i] = (int) (a * (1 - e) * 255) << 24 | 0x080C10; } return c; }
    private static float[] stops(float from) { float[] f = new float[9]; for (int i = 0; i < 9; i++) f[i] = from + (1 - from) * i / 8f; return f; }
    private void shades() {
        shadeOf = spot + scene; float[] d = spot.isEmpty() ? null : Places.fact(spot + "_" + scene); if (d == null) d = DEPTH[Math.max(0, SCENES.indexOf(scene))]; left = new LinearGradient(0, 0, 478, 0, fade(d[0]), stops(235 / 478f), Shader.TileMode.CLAMP); up = new LinearGradient(0, 0, 0, 170, fade(d[1]), stops(10 / 170f), Shader.TileMode.CLAMP);
        corner = new RadialGradient(0, 0, 150, fade(d[2]), stops(48 / 150f), Shader.TileMode.CLAMP); Matrix m = new Matrix(); m.setScale(2.3f, 1); m.postTranslate(985, 84); corner.setLocalMatrix(m);
    }
    HomePanel(Context c, Tap tap) {
        super(c, tap); hit.put(BACK, new RectF(58, 304, 136, 352)); hit.put(TOGGLE, new RectF(144, 304, 218, 352)); hit.put(FORWARD, new RectF(226, 304, 304, 352)); hit.put(SONG, new RectF(14, 132, 346, 238)); hit.put(MIC, new RectF(926, 428, 1016, 506)); hit.put(SPEED, new RectF(30, 420, 340, 506)); for (int i = 0; i < 6; i++) hit.put(DOCK + i, new RectF(i * 1024 / 6f + 8, 532, (i + 1) * 1024 / 6f - 8, 600));
        edge.moveTo(0, 516); edge.lineTo(286, 516); edge.lineTo(322, 528); edge.lineTo(702, 528); edge.lineTo(738, 516); edge.lineTo(1024, 516); bar.addPath(edge); bar.lineTo(1024, 600); bar.lineTo(0, 600); bar.close();
    }
    @Override boolean playing() { return on; }
    /** One part of the panel, kept by the graphics chip as a finished picture until its words change. */
    static class Part extends android.view.View { private final HomePanel all; final Rect at; private final int id; Part(HomePanel p, int id, int l, int t, int r, int b) { super(p.getContext()); all = p; this.id = id; at = new Rect(l, t, r, b); setLayerType(LAYER_TYPE_HARDWARE, null); } @Override protected void onDraw(Canvas c) { c.scale(getWidth() / (float) at.width(), getHeight() / (float) at.height()); c.translate(-at.left, -at.top); all.paint(c, id); } }
    /** Song and speed; the strip between; weather; shortcuts. They meet without overlapping. */
    final Part[] parts = {new Part(this, LEFT, 0, 0, 478, 506), new Part(this, STRIP, 478, 0, 617, 170), new Part(this, SKY, 617, 0, 1024, 250), new Part(this, VOICE, 926, 428, 1016, 506), new Part(this, BAR, 0, 506, 1024, 600)}; private static final int LEFT = 0, STRIP = 1, SKY = 2, VOICE = 3, BAR = 4;
    /** Only the part with the button in it is drawn again; everything else keeps its picture. */
    private int lit; @Override void touched() { removeCallbacks(late); boolean bar = pressed >= DOCK && pressed < DOCK + 6; /* The bar waits a moment: a finger there may be about to slide, and then nothing needs drawing. */ if (bar && lit != pressed) postDelayed(late, 90); else light(); }
    private final Runnable late = this::light; private void light() { int a = lit; lit = pressed; if (a == lit) return; button(a); button(lit); } private void button(int id) { if (id != 0) parts[id >= DOCK && id < DOCK + 6 ? BAR : id == MIC ? VOICE : LEFT].invalidate(); }
    @Override public void invalidate() { super.invalidate(); if (parts != null) for (Part q : parts) q.invalidate(); }
    /** Takes the taps on the shortcut bar, which stays in place on every desktop. */
    static class Dock extends android.view.View { private final HomePanel all; Dock(HomePanel p) { super(p.getContext()); all = p; } @Override public boolean onTouchEvent(MotionEvent e) { if (e.getActionMasked() == MotionEvent.ACTION_DOWN && e.getY() * 600 / getHeight() < 512) return false; all.onTouchBase(e); return true; } }
    /** Touches that miss a button belong to the car behind. */
    @Override public boolean onTouchEvent(MotionEvent e) {
        int a = e.getActionMasked(); float x = e.getX() * 1024 / getWidth(), y = e.getY() * 600 / getHeight();
        if (a == MotionEvent.ACTION_DOWN) { passed = false; far = 0; if (first != null) { first.recycle(); first = null; } int id = find(x, y); if (id == 0) return false; fromX = x; fromY = y; if (id < DOCK && behind != null) first = MotionEvent.obtain(e); return onTouchBase(e); }
        // A slide that happens to start on a button, such as the microphone, is still a slide: the button lets go and the car behind gets all of it.
        if (first != null && a == MotionEvent.ACTION_MOVE && Math.hypot(x - fromX, y - fromY) > 12) { MotionEvent c = MotionEvent.obtain(e); c.setAction(MotionEvent.ACTION_CANCEL); onTouchBase(c); c.recycle(); passed = true; behind.onTouchEvent(first); first.recycle(); first = null; }
        if (passed) {
            far = Math.max(far, (float) Math.hypot(x - fromX, y - fromY));
            // A finger that only wobbled meant the button, so the press still counts.
            if (a == MotionEvent.ACTION_UP && far < WOBBLE) { MotionEvent c = MotionEvent.obtain(e); c.setAction(MotionEvent.ACTION_CANCEL); behind.onTouchEvent(c); c.recycle(); passed = false; tapped(find(fromX, fromY), fromX, fromY); return true; }
            behind.onTouchEvent(e); return true;
        }
        return onTouchBase(e);
    }
    /** The scene, which owns slides and swipes. */ android.view.View behind; private MotionEvent first; private boolean passed; private float far; /** About 7 mm on the unit's glass; no volume step or song change happens within it. */ private static final float WOBBLE = 36; private float fromX, fromY;
    private void right(Canvas c, String s, float y, float size, int col, Typeface f) { t.setTypeface(f); t.setTextSize(size); t.setColor(col); c.drawText(s, 990 - t.measureText(s), y, t); }
    private void rim(Canvas c, Path p0, int col) { p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.2f); p.setColor(col); c.drawPath(p0, p); p.setStyle(Paint.Style.FILL); }
    /** The panel itself only takes touches; its parts show it. */
    @Override protected void onDraw(Canvas c) { }
    private void paint(Canvas c, int part) {
        if (!shadeOf.equals(spot + scene)) shades(); if (part == LEFT || part == BAR) { shade.setShader(left); c.drawRect(0, 0, 478, 540, shade); } if (part <= SKY) { shade.setShader(up); c.drawRect(0, 0, 1024, 170, shade); } if (part == SKY) { shade.setShader(corner); c.drawRect(617, 0, 1024, 250, shade); }
        if (part == LEFT) song(c); else if (part == SKY) weather(c); else if (part == VOICE) mic(c); else if (part == BAR) shortcuts(c);
    }
    /** The left side: clock, place, song, speed and trip. */
    private void song(Canvas c) {
        t.setShadowLayer(9, 0, 1, 0x99000000); int soft = 0xE6FFFFFF; int cut = clock.indexOf(' '); text(c, cut < 0 ? clock : clock.substring(0, cut), 34, 92, 80, -1, light, 400); if (cut > 0) { float after = 46 + t.measureText(clock.substring(0, cut)); text(c, clock.substring(cut + 1), after, 92, 27, -1, mid, 80); phone(c, after + 2); } text(c, date, 39, 124, 19, soft, mid, 420); if (!spot.isEmpty()) { q.setColor(0xFFFFBE5C); q.setAlpha(255); c.drawCircle(46, 401, 6.2f, q); pin.rewind(); pin.moveTo(40.3f, 403.5f); pin.lineTo(46, 413); pin.lineTo(51.7f, 403.5f); pin.close(); c.drawPath(pin, q); q.setColor(0xFF14181C); c.drawCircle(46, 401, 2.3f, q); q.setColor(-1); text(c, Places.title(spot), 60, 409, 19, soft, mid, 200); } if (!heading.isEmpty()) { float hx = spot.isEmpty() ? 39 : 72 + t.measureText(Places.title(spot)); text(c, heading, hx, 409, 19, AMBER, bold, 40); }
        // Song: cover, big title, timeline (its own small view) and three large buttons, straight on the scenery
        if (cover != null) { r.set(38, 156, 114, 232); c.drawBitmap(cover, null, r, q); } else { box(c, 38, 156, 76, 76, 14, 0x8014181C); p.setColor(0xCCFFFFFF); c.drawCircle(68, 206, 6.5f, p); c.drawRect(72, 179, 74.5f, 206, p); path.reset(); path.moveTo(72, 179); path.lineTo(89, 175); path.lineTo(89, 182); path.lineTo(72, 186); path.close(); c.drawPath(path, p); }
        boolean none = title.isEmpty(); text(c, none ? "Nothing playing" : name.isEmpty() ? title : name, 130, 190, none ? 25 : 31, -1, bold, 222); text(c, none ? "Tap to open Music" : name.isEmpty() ? artist : by, 131, 218, 19, pressed == SONG ? -1 : soft, mid, 220);
        for (int d = -1; d < 2; d += 2) { float x = 181 + d * 84; int col = pressed == (d < 0 ? BACK : FORWARD) ? AMBER : -1; for (int k = 0; k < 2; k++) { float g = k == 0 ? 1.5f : 0; p.setColor(k == 0 ? 0x66000000 : col); tri(c, x - (10 + g) * d, x + (10 + g) * d, 328 + g, 14 + g); c.drawRect((d > 0 ? x + 11 : x - 15) - g, 314 - g, (d > 0 ? x + 15 : x - 11) + g, 342 + 2 * g, p); } }
        for (int k = 0; k < 2; k++) { float g = k == 0 ? 1.5f : 0; p.setColor(k == 0 ? 0x66000000 : pressed == TOGGLE ? AMBER : -1); if (on) { c.drawRect(170 - g, 311 - g, 178 + g, 345 + 2 * g, p); c.drawRect(184 - g, 311 - g, 192 + g, 345 + 2 * g, p); } else tri(c, 168 - g, 198 + g, 328 + g, 18 + g); }
        // Speed and trip
        long m = Trip.seconds / 60; String avg = Trip.seconds < 60 ? "–" : "" + Math.round(Trip.metres / Trip.seconds * 3.6f), km = Trip.metres < 99950 ? String.format(java.util.Locale.US, "%.1f", Trip.metres / 1000) : "" + Math.round(Trip.metres / 1000); boolean wide = speed.length() > 2;
        int kmh = speed.isEmpty() || !Character.isDigit(speed.charAt(0)) ? 0 : Integer.parseInt(speed); text(c, speed, 36, 490, wide ? 72 : 86, kmh >= 120 ? 0xFFFF4A3D : kmh >= 80 ? 0xFFFF8A3A : AMBER, bold, 150); if (limit > 0 && kmh > 0) limit(c, wide ? 184 : 170, 436, kmh > limit + 5); if (!wide) text(c, "km/h", 45 + t.measureText(speed), 490, speed.length() > 1 ? 16 : 20, -1, bold, 60); if (gpsOff) { text(c, "GPS is off", 208, 462, 19, AMBER, bold, 130); text(c, "Tap to turn it on", 208, 488, 16, 0xE6FFFFFF, mid, 150); } else if (!extra.isEmpty()) { if (extraNote.startsWith("tap")) { text(c, extra, 208, 462, 19, AMBER, bold, 140); } else pair(c, 462, extra, extraNote); } else pair(c, 462, avg + " km/h", "average"); if (!gpsOff) pair(c, 490, km + " km", "trip, " + m / 60 + ":" + (m % 60 < 10 ? "0" : "") + m % 60); t.clearShadowLayer();
    }
    /** The mapped speed limit, or 0 where nobody has mapped one. */ int limit;
    private void limit(Canvas c, float x, float y, boolean over) { p.setShader(null); p.setStyle(Paint.Style.FILL); p.setColor(over ? 0xFFE5342B : -1); c.drawCircle(x, y, 19, p); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(4); p.setColor(over ? -1 : 0xFFE5342B); c.drawCircle(x, y, 16.5f, p); p.setStyle(Paint.Style.FILL); t.clearShadowLayer(); String s = "" + limit; t.setTypeface(bold); t.setTextSize(limit > 99 ? 14 : 17); t.setColor(over ? -1 : 0xFF14181C); c.drawText(s, x - t.measureText(s) / 2, y + 6, t); t.setShadowLayer(9, 0, 1, 0x99000000); }
    private void weather(Canvas c) {
        t.setShadowLayer(9, 0, 1, 0x99000000); int soft = 0xE6FFFFFF; if (!Weather.degrees.isEmpty()) { right(c, Weather.degrees, 70, 44, -1, body); right(c, Weather.words, 97, 18, -1, bold); if (Weather.soon > 0) { String w = "Rain in " + Weather.soon + " min"; right(c, w, 120, 16.5f, AMBER, bold); droplet(c, 990 - t.measureText(w) - 14, 105); } else right(c, Weather.detail, 120, 15, soft, mid); if (!Weather.air.isEmpty()) { right(c, Weather.air, 145, 15.5f, 0xF0FFFFFF, mid); p.setColor(Weather.airColor); c.drawCircle(990 - t.measureText(Weather.air) - 11, 139.5f, 4.5f, p); } } t.clearShadowLayer();
    }
    private void mic(Canvas c) {
        // The mic, nearest the driver: a soft dark disc keeps it readable on bright rock
        p.setColor(pressed == MIC ? 0xE6FFC061 : 0x8C0B0807); c.drawCircle(971, 467, 31, p); Bar.icon(c, Bar.MIC, 971, 467, 1.45f, pressed == MIC ? 0xFF170D08 : -1);
    }
    /** In the factory order. */
    private void shortcuts(Canvas c) {
        p.setColor(-1); p.setShader(space == 1 ? plainFoot : foot); c.drawPath(bar, p); p.setShader(null); rim(c, edge, 0x8CF3AE45); for (int i = 0; i < 3; i++) { p.setColor(i == 1 - space ? AMBER : 0x73FFFFFF); c.drawCircle(496 + i * 16, 536.5f, i == 1 - space ? 3.6f : 3, p); }
        for (int i = 0; i < 6; i++) { float x = (i + .5f) * 1024 / 6; if (lit == DOCK + i) box(c, x - 74, 533, 148, 64, 18, 0x26FFFFFF); icon(c, i, x, 555); t.setTypeface(body); t.setTextSize(16.5f); t.setColor(0xF0FFFFFF); c.drawText(NAMES[i], x - t.measureText(NAMES[i]) / 2, 590, t); }
    }
    /** The phone's own signal and battery, tucked above AM or PM. The number shows only when the phone gives it exactly. */
    private void phone(Canvas c, float x) {
        if (Live.battery < 0) return; float y = 59; int col = Live.low() ? AMBER : -1; if (Live.signal >= 0) for (int i = 0; i < 4; i++) { p.setColor(i < Live.signal ? -1 : 0x59FFFFFF); r.set(x + i * 5.5f, y - 3.5f - i * 2.8f, x + i * 5.5f + 3.6f, y + .5f); c.drawRoundRect(r, 1, 1, p); } else x -= 30;
        p.setColor(col); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.5f); r.set(x + 30, y - 12, x + 54, y + .5f); c.drawRoundRect(r, 3.5f, 3.5f, p); p.setStyle(Paint.Style.FILL); c.drawRect(x + 55.5f, y - 8, x + 57.5f, y - 3.5f, p); r.set(x + 32, y - 10, x + 32 + 20 * Math.max(.08f, Live.battery / 100f), y - 1.5f); c.drawRoundRect(r, 2, 2, p); if (Live.exact) text(c, Live.battery + "%", x + 62, y, 14.5f, col, bold, 60);
    }
    private void droplet(Canvas c, float x, float y) { path.reset(); path.moveTo(x, y); path.quadTo(x + 6.5f, y + 8, x + 5, y + 12); r.set(x - 5.2f, y + 5.3f, x + 5.2f, y + 15.7f); path.arcTo(r, 17, 146); path.quadTo(x - 6.5f, y + 8, x, y); path.close(); p.setColor(AMBER); c.drawPath(path, p); }
    private void pair(Canvas c, float y, String big, String small) { text(c, big, 208, y, 19, -1, bold, 100); text(c, small, 216 + t.measureText(big), y, 16, 0xE6FFFFFF, mid, 90); }
    /** The earlier line icons, drawn on a 24 grid and enlarged. */
    private void icon(Canvas c, int i, float x, float y) {
        p.setColor(-1); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.35f); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND); path.reset(); c.save(); c.translate(x - 18, y - 18); c.scale(1.5f, 1.5f);
        if (i == 0) { path.moveTo(12, 3); path.lineTo(20, 21); path.lineTo(12, 17); path.lineTo(4, 21); path.close(); }
        else if (i == 1) { path.addRect(4, 9, 20, 20, Path.Direction.CW); path.moveTo(6, 9); path.lineTo(17, 4); path.addCircle(9, 14.5f, 2.5f, Path.Direction.CW); path.moveTo(15, 13); path.lineTo(17, 13); }
        else if (i == 2) { path.moveTo(7, 7.5f); path.lineTo(17, 16.5f); path.lineTo(12, 21); path.lineTo(12, 3); path.lineTo(17, 7.5f); path.lineTo(7, 16.5f); }
        else if (i == 3) for (int k = 0; k < 4; k++) { float a = 4 + k % 2 * 10, b = 4 + k / 2 * 10; path.addRect(a, b, a + 6, b + 6, Path.Direction.CW); }
        else if (i == 4) { path.moveTo(9, 18); path.lineTo(9, 5); path.lineTo(20, 3); path.lineTo(20, 16); path.addCircle(6, 18, 3, Path.Direction.CW); path.addCircle(17, 16, 3, Path.Direction.CW); }
        else { path.addCircle(12, 12, 3, Path.Direction.CW); for (int k = 0; k < 8; k++) { double a = k * Math.PI / 4; path.moveTo(12 + 6 * (float) Math.cos(a), 12 + 6 * (float) Math.sin(a)); path.lineTo(12 + 9 * (float) Math.cos(a), 12 + 9 * (float) Math.sin(a)); } }
        c.drawPath(path, p); c.restore(); p.setStyle(Paint.Style.FILL);
    }

    /** Directions in a pill at the top, as on the music screen: small when the turn is far, larger when it is near, amber when it is time, with light along the edge of the side you turn to. */
    static class Island extends android.view.View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); private final android.text.TextPaint t = new android.text.TextPaint(Paint.ANTI_ALIAS_FLAG); private final RectF r = new RectF(); private final Typeface heavy = Typeface.create("sans-serif-black", 0), bold = Typeface.create("sans-serif", Typeface.BOLD), body = Typeface.create("sans-serif", 0); private float grow, seen; private Live.Turn last; private long drawn; private String voice;
        /** Words from the phone's assistant, such as "Siri is listening"; null when it has finished. A turn that is near still comes first. */
        void voice(String s) { voice = s; mark = Bar.MIC; removeCallbacks(quiet); invalidate(); }
        private int mark = Bar.MIC; private final Runnable quiet = () -> { voice = null; invalidate(); };
        /** A short word after a gesture, such as "Next song". */
        void note(int icon, String s) { note(icon, s, 1100); }
        void note(int icon, String s, long ms) { voice = s; mark = icon; invalidate(); removeCallbacks(quiet); postDelayed(quiet, ms); }
        /** One timer at a time, however often something else asks for a drawing. */ private final Runnable beat = () -> invalidate();
        Island(Context c) { super(c); }
        private float word(Canvas c, String s, float x, float y, float size, int col, Typeface f, float room) { t.setTypeface(f); t.setTextSize(size); t.setColor(col); if (t.measureText(s) > room) s = android.text.TextUtils.ellipsize(s, t, room, android.text.TextUtils.TruncateAt.END).toString(); c.drawText(s, x, y, t); return t.measureText(s); }
        @Override protected void onDraw(Canvas c) {
            Live.Turn n = Live.turn(); if (voice != null && (n == null || !n.soon())) { c.scale(getWidth() / 1024f, getHeight() / 600f); t.setTypeface(bold); t.setTextSize(21); float w = t.measureText(voice) + 92, x = 594 - w / 2; p.setColor(0xF20B0807); r.set(x, 16, x + w, 66); c.drawRoundRect(r, 25, 25, p); Bar.icon(c, mark, x + 33, 41, 1.05f, Road.AMBER); t.setColor(-1); c.drawText(voice, x + 62, 48, t); return; } if (n != null) last = n; if (last == null) return; long ms = android.os.SystemClock.uptimeMillis(); float dt = Math.min(1, (ms - drawn) / 1000f * 7); drawn = ms; float a = n == null ? 0 : 1, b = n != null && n.soon() ? 1 : 0; seen += (a - seen) * dt; grow += (b - grow) * dt; boolean busy = Math.abs(a - seen) > .01f || Math.abs(b - grow) > .01f; if (!busy) { seen = a; grow = b; if (n == null) { last = null; return; } }
            c.scale(getWidth() / 1024f, getHeight() / 600f); if (Road.glow(c, n, ms)) busy = true;
            Live.Turn d = last; boolean now = n != null && n.now(); float w = (d.metres < 0 ? 210 : 158) + grow * 250, h = 46 + grow * 24, x = 594 - w / 2, y = 16 - (1 - seen) * 80; int ink = now ? 0xFF170D08 : -1; p.setColor(0x55000000); r.set(x - 1, y + 2, x + w + 1, y + h + 5); c.drawRoundRect(r, h / 2, h / 2, p); p.setColor(now ? Road.AMBER : 0xF20B0807); r.set(x, y, x + w, y + h); c.drawRoundRect(r, h / 2, h / 2, p);
            float size = 26 + grow * 18; Road.arrow(c, d, x + 18 + grow * 4, y + (h - size) / 2, size, ink); float tx = x + 56 + grow * 20; String far = d.distance(); boolean plain = far.isEmpty(); tx += word(c, plain ? d.say : far, tx, y + h / 2 + 8 + (plain ? -1 : grow * 3.5f), plain ? 18 : 22 + grow * 11, ink, plain ? bold : heavy, plain ? x + w - 18 - tx : 130) + 16; if (grow > .55f) { int k = (int) ((grow - .55f) / .45f * 255) << 24 | ink & 0xFFFFFF; float room = x + w - 22 - tx; word(c, now ? d.say + " now" : d.say, tx, y + 31, 18, k, bold, room); word(c, d.road, tx, y + 54, 17, k, body, room); }
            if (grow > .9f && n != null && Live.sketch != null && Math.abs(Live.sketch.at - n.mark) < 3) sketch(c, Live.sketch, 594, 98);
            if (busy) postInvalidateOnAnimation(); else { removeCallbacks(beat); postDelayed(beat, Live.speed > 1 && n != null && n.metres >= 0 ? 400 : 2000); }
        }
    }

    /** The junction ahead as it lies, the way in at the bottom, with our way through it in amber. */
    private static final Path way = new Path(), tip = new Path(); private static final RectF card = new RectF(); private static final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
    static void sketch(Canvas c, Live.Sketch k, float cx, float top) {
        float z = 156, s = z / 2 / 80; card.set(cx - z / 2, top, cx + z / 2, top + z); ink.setStyle(Paint.Style.FILL); ink.setColor(0xE60B0807); c.drawRoundRect(card, 26, 26, ink); c.save(); way.rewind(); way.addRoundRect(card, 26, 26, Path.Direction.CW); c.clipPath(way); c.translate(cx, top + z * .56f); ink.setStyle(Paint.Style.STROKE); ink.setStrokeCap(Paint.Cap.ROUND); ink.setStrokeJoin(Paint.Join.ROUND);
        for (float[] l : k.roads) { ink.setColor(0xFF5E5A54); ink.setStrokeWidth(l[0] < 3 ? 9 : l[0] < 5 ? 7 : 5); way.rewind(); for (int i = 1; i + 1 < l.length; i += 2) if (i == 1) way.moveTo(l[i] * s, l[i + 1] * s); else way.lineTo(l[i] * s, l[i + 1] * s); c.drawPath(way, ink); }
        float[] w = k.way; int n = w.length; if (n >= 4) { way.rewind(); way.moveTo(w[0] * s, w[1] * s); for (int i = 2; i + 1 < n; i += 2) way.lineTo(w[i] * s, w[i + 1] * s); ink.setColor(Road.AMBER); ink.setStrokeWidth(9); c.drawPath(way, ink); float x = w[n - 2] * s, y = w[n - 1] * s; double a = Math.atan2(w[n - 1] - w[n - 3], w[n - 2] - w[n - 4]); ink.setStyle(Paint.Style.FILL); tip.rewind(); tip.moveTo(x + (float) Math.cos(a) * 15, y + (float) Math.sin(a) * 15); tip.lineTo(x + (float) Math.cos(a + 2.2) * 14, y + (float) Math.sin(a + 2.2) * 14); tip.lineTo(x + (float) Math.cos(a - 2.2) * 14, y + (float) Math.sin(a - 2.2) * 14); tip.close(); c.drawPath(tip, ink); } c.restore();
    }
    /** The volume while a finger slides it: one bar that fills towards the finger, with the number, gone soon after lifting. */
    static class Loudness extends android.view.View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); private final RectF r = new RectF(); private final Path horn = new Path(); private int level; private long until; private boolean held;
        Loudness(Context c) { super(c); horn.moveTo(28, 30); horn.lineTo(35, 30); horn.lineTo(45, 22); horn.lineTo(45, 50); horn.lineTo(35, 42); horn.lineTo(28, 42); horn.close(); p.setTypeface(Typeface.create("sans-serif-black", 0)); }
        void show(int v, boolean done) { level = v; held = !done; until = android.os.SystemClock.uptimeMillis() + 700; invalidate(); }
        @Override protected void onDraw(Canvas c) {
            long left = until - android.os.SystemClock.uptimeMillis(); float a = held ? 1 : Math.max(0, Math.min(1, left / 250f)); if (a <= 0) return; c.scale(getWidth() / 360f, getHeight() / 72f); int k = (int) (a * 255); float at = 8 + 344 * level / (float) Slide.TOP;
            p.setColor((int) (k * .92f) << 24 | 0x0B0807); r.set(4, 4, 356, 68); c.drawRoundRect(r, 32, 32, p); half(c, 8, at, k << 24 | 0xF4F1EC, k, 0x170D08, true); half(c, at, 352, 0, k, 0xFFFFFF, false); if (!held) postInvalidateDelayed(left > 250 ? left - 250 : 16);
        }
        /** Dark words on the filled part, light ones on the rest. */
        private void half(Canvas c, float from, float to, int fill, int k, int ink, boolean paint) { if (to <= from) return; c.save(); c.clipRect(from, 8, to, 64); if (paint) { p.setColor(fill); r.set(8, 8, 352, 64); c.drawRoundRect(r, 28, 28, p); } p.setColor(k << 24 | ink); c.drawPath(horn, p); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3); for (int i = 0; i < 2; i++) { float q = 8 + i * 7; r.set(46 - q, 36 - q, 46 + q, 36 + q); c.drawArc(r, -45, 90, false, p); } p.setStyle(Paint.Style.FILL); p.setTextSize(34); String s = "" + level; c.drawText(s, 332 - p.measureText(s), 48, p); c.restore(); }
    }

    /** The timeline: soft hills that rise behind the played part while music plays, and a knob to drag. Drawn on a 330x64 grid. */
    static class Wave extends android.view.View {
        interface Seek { void to(float part); }
        private static final float A = 24, B = 306, Y = 24; private static final float[] HILL = {.10f, .055f, 9, .62f, 1.3f, .20f, .10f, 6, .20f, .9f, .34f, .070f, 15, .72f, 1.05f, .44f, .11f, 9, .24f, .7f, .56f, .070f, 10, .80f, 1.5f, .70f, .10f, 12, .34f, 1.15f, .86f, .070f, 9, .60f, .85f};
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); private final android.text.TextPaint t = new android.text.TextPaint(Paint.ANTI_ALIAS_FLAG); private final Paint pic = new Paint(Paint.FILTER_BITMAP_FLAG); private final Seek seek; private boolean on, calm, held; private long base, at, length; private float finger; private final Swell swell = new Swell(Swell.SONG);
        Wave(Context c, Seek s) { super(c); seek = s; t.setTextSize(15); t.setColor(0xE6FFFFFF); t.setTypeface(Typeface.create("sans-serif-medium", 0)); t.setShadowLayer(7, 0, 1, 0x99000000); }
        void place(long ms, long total, boolean playing) { base = ms; at = android.os.SystemClock.elapsedRealtime(); length = total; on = playing; flow(); invalidate(); }
        /** The hills roll by their own clock, which stops whenever they do. */ private final Clock clock = new Clock(); private void flow() { clock.go(on && !held && !frozen && !calm, android.os.SystemClock.uptimeMillis()); }
        /** Driving: the hills keep still and only the time moves. */
        void calm(boolean c) { if (c != calm) { calm = c; flow(); invalidate(); } }
        /** Keeps still while its desktop moves or is out of sight. */ private boolean frozen; private final Runnable beat = () -> invalidate(); void frozen(boolean f) { if (f != frozen) { frozen = f; flow(); removeCallbacks(beat); if (!f) invalidate(); } }
        private long now() { return Math.max(0, Math.min(length, base + (on ? android.os.SystemClock.elapsedRealtime() - at : 0))); }
        @Override public boolean onTouchEvent(MotionEvent e) {
            float x = e.getX() * 330 / getWidth(); int a = e.getActionMasked(); if (a == MotionEvent.ACTION_DOWN) { if (length <= 0) return false; held = true; swell.hold(true); }
            finger = Math.max(0, Math.min(1, (x - A) / (B - A))); if (a == MotionEvent.ACTION_UP) { held = false; swell.hold(false); base = (long) (finger * length); at = android.os.SystemClock.elapsedRealtime(); seek.to(finger); } else if (a == MotionEvent.ACTION_CANCEL) { held = false; swell.hold(false); } flow(); invalidate(); return true;
        }
        @Override protected void onDraw(Canvas c) {
            c.scale(getWidth() / 330f, getHeight() / 64f); long ms = held ? (long) (finger * length) : now(); float f = length <= 0 ? 0 : ms / (float) length, k = A + (B - A) * f, s = (float) (clock.at(android.os.SystemClock.uptimeMillis()) / 1000);
            if (f > 0) { c.save(); c.clipRect(A, 0, k, Y + 1); for (int i = 0; i < HILL.length; i += 5) { float v = HILL[i + 4], x = A + (B - A) * (HILL[i] + .018f * (float) Math.sin(s * .5f * v + HILL[i] * 9)), h = HILL[i + 2] * (.68f + .32f * (float) Math.sin(s * v * 1.7f + HILL[i] * 20)) * (on ? 1 : .45f), w = (B - A) * HILL[i + 1]; if (x - w * 1.7f > k) continue; pic.setAlpha((int) (HILL[i + 3] * 255)); Art.hill(c, x, Y, w, h, pic); } c.restore(); }
            // Held, the line is thicker, the knob larger and the times bigger; it eases back when let go.
            boolean more = swell.step(); float g = swell.now(), n = 2 + 1.6f * g; t.setTextSize(15 * (1 + swell.by * g)); if (more) postInvalidateOnAnimation();
            p.setColor(0x59000000); c.drawRoundRect(A - 1, Y - n, B + 1, Y + n + 2, n + 1, n + 1, p); p.setColor(0x73FFFFFF); c.drawRoundRect(A, Y - n, B, Y + n, n, n, p); if (length > 0) { p.setColor(-1); c.drawRoundRect(A, Y - n, k, Y + n, n, n, p); c.drawCircle(k, Y, 8.5f + 3.4f * g, p); String l = "-" + time(length - ms); c.drawText(time(ms), A, 49 + 2 * g, t); c.drawText(l, B - t.measureText(l), 49 + 2 * g, t); }
            removeCallbacks(beat); if (on && !held && !frozen && isShown()) postDelayed(beat, calm ? 1000 : 66);
        }
    }
}
