package com.altroz.nowplaying;

import android.graphics.*;
import android.text.TextPaint;

/** Draws a row of the lists. One belongs to the main thread and one to the painter; they share nothing that changes. */
final class Brush {
    private final TextPaint t = new TextPaint(Paint.ANTI_ALIAS_FLAG); private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG); private final RectF r = new RectF(); private final Typeface body, head, bold = Typeface.create("sans-serif", Typeface.BOLD); private static final int SOFT = 0xA0FFFFFF;
    Brush(Typeface body, Typeface head) { this.body = body; this.head = head; }
    private void text(Canvas c, String s, float x, float base, float size, int color, Typeface f, float max) { t.setTypeface(f); t.setTextSize(size); t.setColor(color); c.drawText(Fit.cut(t, s, max), x, base, t); }
    private float wide(String s, float size, Typeface f) { t.setTypeface(f); t.setTextSize(size); return Fit.width(t, s); }
    private void right(Canvas c, String s, float x, float base, float size) { text(c, s, x - wide(s, size, head), base, size, SOFT, head, 400); }
    private void middle(Canvas c, String s, float x, float base, float size, int col, Typeface f, float max) { float w = Math.min(max, wide(s, size, f)); text(c, s, x - w / 2, base, size, col, f, max + 1); }
    void waves(Canvas c, float x, float y, int col, boolean playing) { p.setShader(null); p.setStyle(Paint.Style.FILL); p.setColor(col); for (int i = 0; i < 5; i++) { float q = playing ? i == 0 || i == 4 ? 4 : i == 1 ? 9 : i == 2 ? 6 : 10 : 2.5f; r.set(x + (i - 2) * 5 - 1.3f, y - q, x + (i - 2) * 5 + 1.3f, y + q); c.drawRoundRect(r, 1.3f, 1.3f, p); } }
    private void picture(Canvas c, Spotify.Item i, Bitmap b, float x, float y, float w, float round) {
        if (b != null) { p.setShader(null); p.setColor(-1); r.set(x, y, x + w, y + w); c.drawBitmap(b, null, r, p); } else { Bar.piece(c, x, y, w, w, round, 0x17FFFFFF); if (w > 60 && i.image == null) Bar.icon(c, i.kind.equals("artist") ? Bar.PERSON : Bar.DISC, x + w / 2, y + w / 2, w / 40, 0x59FFFFFF); }
    }
    /** The whole row, counted from its own top. */
    void draw(Canvas c, Slip s) { if (s.kind == Slip.SONG) song(c, s); else if (s.kind == Slip.TRACK) track(c, s); else for (int i = 0; i < s.items.length; i++) tile(c, s.items[i], s.art[i], s.under[i], 28 + i * 183, 0, 168); }
    /** Number or moving bars, cover, title over artist, length. */
    private void song(Canvas c, Slip s) {
        Spotify.Item a = s.items[0]; float x = s.x, x1 = s.x1, tx = x + 14; if (s.on) Bar.piece(c, x, 0, x1 - x, 59, 15, 0x14FFFFFF); if (s.number > 0) { if (s.on) waves(c, x + 26, 30, s.accent, s.playing); else middle(c, String.valueOf(s.number), x + 26, 36, 18, SOFT, head, 46); tx = x + 54; }
        picture(c, a, s.art[0], tx, 6, 47, 8); tx += 64; String d = a.ms > 0 ? Base.time(a.ms) : "", under = s.under[0]; float w = d.isEmpty() ? 0 : wide(d, 17.5f, head), end = s.more ? x1 - 48 : x1 - 16; if (s.more) Bar.icon(c, Bar.DOTS, x1 - 25, 30, 1.15f, 0xA0FFFFFF); if (w > 0) right(c, d, end, 37, 17.5f);
        float max = end - 20 - w - tx; boolean one = under == null || under.isEmpty(); text(c, a.title, tx, one ? 37 : 27, 20.5f, a.uri == null ? 0x73FFFFFF : s.on ? s.accent : -1, bold, max); if (!one) text(c, under, tx, 49, 16.5f, SOFT, body, max);
    }
    /** A song to come: cover, title over artist, the dots and the handle. */
    void next(Canvas c, String title, String artist, Bitmap b, boolean free) {
        if (b != null) { p.setShader(null); p.setColor(-1); r.set(10, 7, 60, 57); c.drawBitmap(b, null, r, p); } else Bar.piece(c, 10, 7, 50, 50, 8, 0x24FFFFFF); float max = free ? 376 : 484; boolean one = artist == null || artist.isEmpty(); text(c, title, 76, one ? 39 : 29, 21, -1, bold, max); if (!one) text(c, artist, 76, 51, 17, 0xB8FFFFFF, body, max); if (free) { Bar.icon(c, Bar.DOTS, 491, 32, 1.25f, 0xB3FFFFFF); Bar.icon(c, Bar.GRIP, 546, 32, 1.35f, 0xD9FFFFFF); }
    }
    /** A song on its album: no cover, and only the guests are named. */
    private void track(Canvas c, Slip s) {
        Spotify.Item a = s.items[0]; if (s.on) Bar.piece(c, 366, 0, 564, 50, 14, 0x1AFFFFFF); if (s.on) waves(c, 398, 26, s.accent, s.playing); else middle(c, String.valueOf(s.number), 398, 33, 18, SOFT, head, 50);
        if (s.more) Bar.icon(c, Bar.DOTS, 905, 26, 1.15f, 0xA0FFFFFF); right(c, Base.time(a.ms), s.more ? 880 : 914, 33, 17.5f); float w = Math.min(400, wide(a.title, 21, bold)); text(c, a.title, 432, 33, 21, s.on ? s.accent : -1, bold, 402); int f = a.sub.indexOf(", "); if (f > 0 && 446 + w < (s.more ? 760 : 800)) text(c, "with " + a.sub.substring(f + 2), 444 + w, 33, 16, SOFT, body, (s.more ? 812 : 846) - 444 - w);
    }
    /** A picture with its name below: square for albums and playlists, round for artists. */
    void tile(Canvas c, Spotify.Item i, Bitmap b, String under, float x, float y, float w) {
        boolean man = i.kind.equals("artist"); picture(c, i, b, x, y, w, man ? w / 2 : 14);
        if (man) { middle(c, i.title, x + w / 2, y + w + 25, 18, -1, head, w); middle(c, under, x + w / 2, y + w + 46, 15.5f, SOFT, body, w); } else { text(c, i.title, x + 1, y + w + 25, 18, -1, head, w); text(c, under, x + 1, y + w + 46, 15.5f, SOFT, body, w); }
    }
}
