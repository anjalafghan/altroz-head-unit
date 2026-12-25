package com.altroz.nowplaying;

import android.graphics.*;

/** Everything a song needs to be drawn, made once and away from the screen: its colours, and its cover already melted into the page. Changing song is then only a matter of swapping pictures. */
class Skin {
    static final int LEFT = 470, FOOT = 508, COVER = 500, TINY = 46, CARD = 222;
    /** The right side of the lyrics page, finished: page colour, cover, fades. */ Bitmap back;
    /** The cover for the full player, for Up next, and the small one in the bar. */ Bitmap cover, card, tiny;
    int bg, accent, tone; private boolean rich; /** All its pictures have been handed over. */ boolean up; private boolean early;
    /** Never on the main thread: takes a normal picture of any size. */
    static Skin make(Bitmap src, float k, boolean rich) {
        Skin s = new Skin(); s.rich = rich; s.tone = Look.rich(src); s.accent = Base.tint(src, false); s.bg = rich ? s.tone : Base.tint(src, true); int none = s.bg & 0xFFFFFF;
        Bitmap b = Bitmap.createBitmap(Math.max(1, Math.round((1024 - LEFT) * k)), Math.max(1, Math.round(FOOT * k)), Bitmap.Config.ARGB_8888); Canvas c = new Canvas(b); c.scale(k, k); c.translate(-LEFT, 0); c.drawColor(s.bg); Paint p = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
        int n = Math.min(src.getWidth(), src.getHeight()), x = (src.getWidth() - n) / 2, y = (src.getHeight() - n) / 2; c.drawBitmap(src, new Rect(x, y, x + n, y + n), new RectF(LEFT, -24, LEFT + 560, 536), p);
        p.setShader(new LinearGradient(LEFT, 0, 790, 0, new int[]{s.bg, none | 0xF2000000, none | 0xC2000000, none | 0x6E000000, none | 0x24000000, none}, null, Shader.TileMode.CLAMP)); c.drawRect(LEFT, 0, 1024, FOOT, p);
        p.setShader(new LinearGradient(0, 300, 0, 500, new int[]{none, none | 0x33000000, none | 0x94000000, none | 0xE0000000, s.bg}, null, Shader.TileMode.CLAMP)); c.drawRect(LEFT, 300, 1024, FOOT, p);
        s.back = b; s.cover = Covers.fit(src, Math.round(COVER * k), Math.round(COVER * k), 18 * k); s.card = Covers.card(src, Math.round(CARD * k), 12 * k); s.tiny = Covers.fit(src, Math.round(TINY * k), Math.round(TINY * k), 14 * k); return s;
    }
    /** Puts the pictures on the graphics chip before they are shown: first what the lyrics page needs, then the rest, each in a frame of its own. */
    void raise(Runnable then) { up = true; Upload.first(tiny, null); Upload.first(back, then); Upload.soon(card, null); Upload.soon(cover, null); }
    /** For one of the next songs: what is seen first when its turn comes. */
    void ahead() { if (up || early) return; early = true; Upload.soon(back, null); Upload.soon(tiny, null); }
    /** The same song after the page colour was changed in the settings. */
    Skin again(float k, boolean rich) { if (rich == this.rich) return this; return make(cover, k, rich); }
}
