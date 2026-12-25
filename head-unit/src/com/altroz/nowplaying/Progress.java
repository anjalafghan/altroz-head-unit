package com.altroz.nowplaying;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** Large progress block with the times inside. Redraws once a second, or while a finger drags it. */
class Progress extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); private long at, len; private float wide = Bar.LINE_W; private int chip = 0xFF1D1D25, ink = Bar.FILL; float scrub = -1;
    Progress(Context c) { super(c); p.setTypeface(Typeface.create("sans-serif", Typeface.BOLD)); }
    void set(long a, long l) { if (l > 0) a = Math.min(a, l); if (a / 1000 != at / 1000 || l != len) { at = a; len = l; invalidate(); } }
    void look(int bg, int light) { int c = Bar.chip(bg); if (chip != c || ink != light) { chip = c; ink = light; invalidate(); } }
    void wide(float w) { if (w != wide) { wide = w; invalidate(); } }
    void scrub(float f) { if (f != scrub) { scrub = f; invalidate(); } }
    @Override protected void onDraw(Canvas c) {
        float W = wide, H = Bar.HIGH; c.scale(getWidth() / W, getHeight() / H); Bar.piece(c, 0, 0, W, H, Bar.ROUND, chip); if (len <= 0) return;
        long now = scrub >= 0 ? (long) (scrub * len) : at; float w = W * now / len; Bar.part(c, 0, 0, W, H, Bar.ROUND, 0, 0, w, H, ink);
        p.setTextSize(scrub >= 0 ? 25 : 20); float base = H / 2 + p.getTextSize() * .35f; String a = Base.time(now), b = Base.time(len); float end = W - 22 - p.measureText(b);
        // Each time is drawn twice and cut at the fill's edge: light on the button, dark on the white.
        c.save(); c.clipRect(w, 0, W, H); p.setColor(-1); c.drawText(a, 22, base, p); c.drawText(b, end, base, p); c.restore();
        c.save(); c.clipRect(0, 0, w, H); p.setColor(Bar.INK); c.drawText(a, 22, base, p); c.drawText(b, end, base, p); c.restore();
    }
}
