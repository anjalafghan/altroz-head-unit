package com.altroz.nowplaying;

import android.content.Context;
import android.graphics.*;

/** Simple sunset page for when there is no internet. Works with any phone, over Bluetooth only. */
class CalmPage extends Base {
    static final int TEST = 90; String title = "", artist = ""; boolean playing; long at, length; private Bitmap scene;

    CalmPage(Context c, Tap tap) {
        super(c, tap); setClickable(true);
        int[] id = {Screen.QUIET, Screen.PREV, Screen.PLAY, Screen.NEXT, Screen.LOUD}; for (int i = 0; i < 5; i++) hit.put(id[i], new RectF(222 + i * 126, 368, 300 + i * 126, 446));
        int[] low = {Screen.HOME, Screen.RADIO, Screen.PHONE}; for (int i = 0; i < 3; i++) hit.put(low[i], new RectF(302 + i * 144, 526, 434 + i * 144, 574)); hit.put(Screen.VOICE, new RectF(Bar.SPEAK, 516, 1024, 600)); hit.put(TEST, new RectF(262, 6, 762, 64));
    }
    private static void sunset(Canvas c, float w, float h, float sunX, float sunY, float sunR) {
        Paint q = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        q.setShader(new LinearGradient(0, 0, 0, h * .6f, new int[]{0xFFC4672C, 0xFF9C4A26, 0xFF4A2A22}, null, Shader.TileMode.CLAMP)); c.drawRect(0, 0, w, h, q);
        q.setShader(new RadialGradient(sunX, sunY, sunR * 5, 0x88FF8A3C, 0, Shader.TileMode.CLAMP)); c.drawRect(0, 0, w, h, q); q.setShader(null);
        q.setColor(0xFFFFA052); c.drawCircle(sunX, sunY, sunR, q);
        int[] col = {0xFF2B1B18, 0xFF191113, 0xFF0C090B}; Path d = new Path();
        for (int i = 0; i < 3; i++) { float y = h * (.56f + i * .13f), a = h * .035f; d.reset(); d.moveTo(0, y); d.cubicTo(w * .3f, y - a * (i == 1 ? -1 : 2), w * .6f, y + a * (i == 1 ? -2 : 1), w, y - a); d.lineTo(w, h); d.lineTo(0, h); d.close(); q.setColor(col[i]); c.drawPath(d, q); }
    }
    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        scene = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); Canvas c = new Canvas(scene); c.scale(w / 1024f, h / 600f); sunset(c, 1024, 600, 540, 318, 34);
        Paint q = new Paint(Paint.ANTI_ALIAS_FLAG); RectF g = new RectF(172, 72, 852, 480);
        q.setShader(new LinearGradient(0, 72, 0, 480, 0x45FFFFFF, 0x2EFFFFFF, Shader.TileMode.CLAMP)); c.drawRoundRect(g, 40, 40, q); q.setShader(null);
        q.setStyle(Paint.Style.STROKE); q.setStrokeWidth(1.5f); q.setColor(0x4DFFFFFF); c.drawRoundRect(g, 40, 40, q);
        Path clip = new Path(); clip.addRoundRect(new RectF(212, 108, 344, 240), 22, 22, Path.Direction.CW); c.save(); c.clipPath(clip); c.translate(212, 108); sunset(c, 132, 132, 66, 72, 9); c.restore(); scene.prepareToDraw();
    }
    @Override public boolean onTouchEvent(android.view.MotionEvent e) { return swipe(e, e.getY() * 600 / getHeight() < 508) || super.onTouchEvent(e); }
    @Override void tapped(int id, float x, float y) { if (id == TEST) getContext().startActivity(new android.content.Intent(getContext(), NetTest.class).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)); else super.tapped(id, x, y); }
    /** Why there is no internet, in words that say what to do. */
    private static String why() { String w = Tether.trouble; return w.equals("phone refuses") ? "Turn on Personal Hotspot on your phone" : w.equals("Wi-Fi is on") ? "The unit's Wi-Fi is on but has no internet" : w.equals("no data") ? "Connected, but no data yet" : w.equals("no phone connected") ? "No phone connected" : "Getting internet from your phone"; }
    @Override boolean soft(int id) { return id == 0; }
    @Override boolean playing() { return playing; }
    @Override protected void onDraw(Canvas c) {
        settle();
        if (scene != null) c.drawBitmap(scene, 0, 0, null);
        c.scale(getWidth() / 1024f, getHeight() / 600f); boolean has = !title.isEmpty(); int soft = 0xFFDDD5D0;
        String no = why() + "  \u00B7  Test"; t.setTypeface(body); t.setTextSize(18); float nw = t.measureText(no); box(c, 512 - nw / 2 - 22, 16, nw + 44, 40, 20, pressed == TEST ? 0x66FFFFFF : 0x40000000); text(c, no, 512 - nw / 2, 42, 18, 0xFFFFD9AE, body, 480);
        float size = 42; String big = has ? title : "Nothing playing"; t.setTypeface(head); t.setTextSize(size); while (size > 28 && t.measureText(big) > 430) t.setTextSize(--size);
        text(c, big, 374 + slide * .5f, 172, size, -1, head, 440); text(c, has ? artist : "Play a song on your phone", 374 + slide * .5f, 212, 23, soft, body, 440);
        if (length > 0) { text(c, time(at), 216, 292, 18, -1, body, 100); String e = "-" + time(Math.max(0, length - at)); t.setTextSize(18); text(c, e, 808 - t.measureText(e), 292, 18, -1, body, 100);
            box(c, 216, 312, 592, 6, 3, 0x77FFFFFF); float w = 592f * Math.min(at, length) / length; box(c, 216, 312, Math.max(6, w), 6, 3, -1); p.setColor(-1); c.drawCircle(216 + w, 315, 9, p); }
        c.save(); c.scale(1.5f, 1.5f, 261, 407); speaker(c, 261, 407, false, pressed == Screen.QUIET ? 0xFFFFC08A : -1); c.restore(); c.save(); c.scale(1.5f, 1.5f, 765, 407); speaker(c, 765, 407, true, pressed == Screen.LOUD ? 0xFFFFC08A : -1); c.restore();
        p.setColor(pressed == Screen.PREV ? 0xFFFFC08A : -1); skip(c, 387, 407, -1, 20); p.setColor(pressed == Screen.NEXT ? 0xFFFFC08A : -1); skip(c, 639, 407, 1, 20);
        p.setColor(pressed == Screen.PLAY ? 0xFFFFC08A : -1); if (playing) pause(c, 513, 407, 24); else tri(c, 496, 540, 407, 26);
        String[] n = {"Home", "Radio", "Phone"}; int[] id = {Screen.HOME, Screen.RADIO, Screen.PHONE};
        for (int i = 0; i < 3; i++) { RectF b = hit.get(id[i]); box(c, b.left, b.top, b.width(), b.height(), 24, pressed == id[i] ? 0x55FFFFFF : 0x24FFFFFF); t.setTypeface(body); t.setTextSize(16); text(c, n[i], b.centerX() - t.measureText(n[i]) / 2, 556, 16, -1, body, 120); }
        Bar.piece(c, Bar.SPEAK, 516, 56, 64, 22, pressed == Screen.VOICE ? 0x55FFFFFF : 0x24FFFFFF); Bar.icon(c, Bar.MIC, Bar.SPEAK + 28, 548, 1.3f, -1); flash(c);
    }
}
