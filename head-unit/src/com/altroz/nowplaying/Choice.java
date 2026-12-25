package com.altroz.nowplaying;

import android.content.Context;
import android.graphics.*;
import android.view.MotionEvent;

/** What can be done with one song: four large buttons over whatever page is open. A touch beside them closes it. */
class Choice extends Base {
    static final int OFF = 720, FIRST = 721, LAST = 722, REMOVE = 723, ALBUM = 724, ARTIST = 725; private static final float X = 222, W = 580, Y = 132, H = 316;
    Spotify.Song song; /** It is one of the songs to come. */ boolean coming; Bitmap picture; int page = Look.CARD; private int second = LAST; private final Typeface bold = Typeface.create("sans-serif", Typeface.BOLD);
    Choice(Context c, Tap tap) { super(c, tap); setClickable(true); setVisibility(INVISIBLE); }
    void open(Spotify.Song s, boolean coming) { song = s; this.coming = coming; picture = null; second = coming ? REMOVE : LAST; hit.clear(); int[] id = {FIRST, second, ALBUM, ARTIST}; for (int i = 0; i < 4; i++) if (i < 2 || (i == 2 ? s.albumId : s.artistId) != null) hit.put(id[i], new RectF(X + 20 + i % 2 * 274, Y + 126 + i / 2 * 88, X + 286 + i % 2 * 274, Y + 204 + i / 2 * 88)); setVisibility(VISIBLE); invalidate(); }
    @Override int find(float x, float y) { int id = super.find(x, y); return id != 0 ? id : x < X || x > X + W || y < Y || y > Y + H ? OFF : 0; }
    @Override protected void onDraw(Canvas c) {
        if (song == null) return; c.scale(getWidth() / 1024f, getHeight() / 600f); c.drawColor(0xA6000000); for (int i = 4; i > 0; i--) Bar.piece(c, X - i * 4, Y - i * 3, W + i * 8, H + i * 8, 34 + i * 3, 0x16000000); Bar.piece(c, X, Y, W, H, 34, page);
        if (picture != null) c.drawBitmap(picture, null, set(X + 22, Y + 20, 88, 88), p); else { Bar.piece(c, X + 22, Y + 20, 88, 88, 14, 0x24FFFFFF); Bar.icon(c, Bar.DISC, X + 66, Y + 64, 2.2f, 0x59FFFFFF); } text(c, song.title, X + 130, Y + 60, 25, -1, bold, 424); text(c, song.artist, X + 130, Y + 90, 19, 0xB8FFFFFF, body, 424);
        int[] id = {FIRST, second, ALBUM, ARTIST}, mark = {Bar.SOON, coming ? Bar.CLOSE : Bar.PLUS, Bar.DISC, Bar.PERSON}; String[] name = {"Play next", coming ? "Remove" : "Add to queue", "Album", "Artist"};
        for (int i = 0; i < 4; i++) { RectF b = hit.get(id[i]); float x = X + 20 + i % 2 * 274, y = Y + 126 + i / 2 * 88; boolean has = b != null; Bar.piece(c, x, y, 266, 78, 22, pressed == id[i] ? 0x40FFFFFF : 0x1CFFFFFF); Bar.icon(c, mark[i], x + 36, y + 39, 1.35f, has ? -1 : 0x4DFFFFFF); text(c, name[i], x + 66, y + 46, 21, has ? -1 : 0x4DFFFFFF, bold, 190); }
    }
}
