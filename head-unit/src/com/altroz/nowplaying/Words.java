package com.altroz.nowplaying;

import android.graphics.*;
import android.text.*;
import java.util.List;

/**
 * A song's lyrics as finished pictures: every line small, and large for when it is sung. The pictures hold only the shape of the letters; the colour is given when
 * they are shown. Lines are painted a few ahead, so a new line needs no letters the graphics chip has not seen.
 */
final class Words {
    static final int SMALL = 0, LARGE = 1; private static final float PAD = 10; /** Where lines written from right to left begin. */ static final float RIGHT = 562;
    final int count; /** Heights of the lines, small and large; 0 for a large one that is not painted yet. */ final float[][] high; /** Where each small line starts, one after the other; the last is the end. */ final float[] top;
    private final List<Lyrics.Line> lines; private final float k; private final TextPaint[] pen = new TextPaint[2]; private final Bitmap[][] pic; private final boolean[][] asked; private final boolean[] rtl; private boolean closed; private final Runnable news;
    private static final class Made { Bitmap b; float high; }

    static void make(List<Lyrics.Line> l, float gap, float k, Runnable news, Covers.Found<Words> f) { Easel.run(() -> new Words(l, gap, k, news), f); }
    private Words(List<Lyrics.Line> l, float gap, float k, Runnable news) {
        lines = l; count = l.size(); this.k = k; this.news = news; high = new float[2][count]; top = new float[count + 1]; pic = new Bitmap[2][count]; asked = new boolean[2][count]; rtl = new boolean[count];
        for (int i = 0; i < 2; i++) { TextPaint t = pen[i] = new TextPaint(Paint.ANTI_ALIAS_FLAG); t.setTypeface(Typeface.create("sans-serif-black", 0)); t.setTextScaleX(1.1f); t.setTextSize(i == SMALL ? 26 : 46); if (i == LARGE) t.setLetterSpacing(-.01f); t.setColor(-1); }
        float y = 0; for (int i = 0; i < count; i++) { top[i] = y; y += (high[SMALL][i] = bare(i) ? l.get(i).till > 0 ? 30 : 2 : lay(i, SMALL).getHeight()) + gap; } top[count] = y;
        // A stretch of music stands on the side of the words around it.
        for (int i = 1; i < count; i++) if (bare(i)) rtl[i] = rtl[i - 1]; for (int i = count - 2; i >= 0 && bareUpTo(i); i--) rtl[i] = rtl[i + 1];
    }
    private boolean bareUpTo(int i) { for (int n = 0; n <= i; n++) if (!bare(n)) return false; return true; }
    /** Written from right to left, like Urdu and Arabic. */ boolean rtl(int i) { return rtl[i]; }
    private StaticLayout lay(int i, int size) { String s = lines.get(i).text; StaticLayout.Builder b = StaticLayout.Builder.obtain(s, 0, s.length(), pen[size], size == SMALL ? 510 : 540).setIncludePad(false); if (size == LARGE) b.setLineSpacing(0, .96f).setMaxLines(4).setEllipsize(TextUtils.TruncateAt.END); StaticLayout l = b.build(); rtl[i] = l.getParagraphDirection(0) == Layout.DIR_RIGHT_TO_LEFT; return l; }
    private Made paint(int i, int size) {
        StaticLayout l = lay(i, size); float from = Float.MAX_VALUE, to = 0; for (int n = 0; n < l.getLineCount(); n++) { from = Math.min(from, l.getLineLeft(n)); to = Math.max(to, l.getLineRight(n)); } float w = Math.max(1, to - from); Made m = new Made(); m.high = l.getHeight();
        m.b = Bitmap.createBitmap((int) Math.ceil((w + 2 * PAD) * k), (int) Math.ceil((m.high + 2 * PAD) * k), Bitmap.Config.ALPHA_8); Canvas c = new Canvas(m.b); c.scale(k, k); c.translate(PAD - from, PAD); l.draw(c); return m;
    }
    /** Nothing to paint: an empty line between verses, or a stretch of music, which the page draws as dots. */
    private boolean bare(int i) { return lines.get(i).text.isEmpty(); }
    void close() { closed = true; }
    /** Gets ready what is seen around this line, and the next three as large ones; lets go of what is far away. */
    void near(int at, int sung) {
        for (int i = 0; i < count; i++) { if (i >= at - 5 && i <= at + 11) ask(i, SMALL); else if (i < at - 14 || i > at + 24) drop(i, SMALL); if (i < sung - 6 || i > sung + 8) drop(i, LARGE); }
        for (int i = Math.max(0, sung - 1); i <= Math.min(count - 1, sung + 3); i++) ask(i, LARGE);
    }
    private void drop(int i, int size) { if (pic[size][i] != null) { pic[size][i] = null; asked[size][i] = false; } }
    private void ask(int i, int size) {
        if (asked[size][i]) return; asked[size][i] = true; if (bare(i)) { if (size == LARGE) high[size][i] = 46; return; }
        Easel.run(() -> closed ? null : paint(i, size), m -> { if (m == null || closed) return; Upload.soon(m.b, () -> { if (closed) return; pic[size][i] = m.b; high[size][i] = m.high; news.run(); }); });
    }
    boolean ready(int i, int size) { return pic[size][i] != null || bare(i); }
    /** Height to leave for a line; a large one that is still being painted counts as small. */
    float high(int i, int size) { float h = high[size][i]; return h > 0 ? h : high[SMALL][i]; }
    private final RectF r = new RectF();
    /** Puts a line in place, in the paint's colour. */
    void draw(Canvas c, int i, int size, float x, float y, Paint p) {
        Bitmap b = pic[size][i]; if (b == null) b = pic[SMALL][i]; if (b == null) return; if (rtl[i]) x = RIGHT - b.getWidth() / k + 2 * PAD; r.set(x - PAD, y - PAD, x - PAD + b.getWidth() / k, y - PAD + b.getHeight() / k); c.drawBitmap(b, null, r, p);
    }
}
