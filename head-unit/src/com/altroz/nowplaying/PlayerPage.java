package com.altroz.nowplaying;

import android.content.Context;
import android.graphics.*;
import android.text.*;
import android.view.MotionEvent;

/** Clean full-screen player: a large cover, the title, and the largest controls in the app. */
class PlayerPage extends PullPage {
    static final int CLOSE = 40, SHUFFLE = 41, REPEAT = 42, SEEK = 43, CREDIT = 44, PEEK = 45, SETTLE = 46;
    private static final float X = 588, W = 396, LINE = 300, KEYS = 382, SOUND = 484, SW = W - 72;
    String title = "", artist = ""; boolean playing, linked, liked, shuffle; String repeat = "off"; Bitmap cover;
    long at, length; int volume = -1; float seekTo; private float scrub = -1, soundX; private int accent = PAPER, page = tint(null, true), from, sent; private boolean sliding; private final Swell line = new Swell(Swell.SONG), loud = new Swell(); private final Typeface heavy = Typeface.create("sans-serif-black", 0), bold = Typeface.create("sans-serif", Typeface.BOLD);

    PlayerPage(Context c, Tap tap) {
        super(c, tap, CLOSE); RectF at = new RectF(44, 50, 544, 550); dial = new Dial(c, at, at, 18, false, this::setVolume); guest(false);
    }
    /** Without the owner's Spotify there is no shuffle, repeat or heart; the main keys take the whole width. */
    private boolean guest; boolean movable; String source = "";
    final void guest(boolean on) {
        guest = on; hit.clear(); hit.put(Screen.VOICE, new RectF(920, SOUND, 1000, 600)); if (on) { hit.put(CLOSE, new RectF(928, 30, 984, 86)); int[] k = {Screen.PREV, Screen.PLAY, Screen.NEXT}; for (int i = 0; i < 3; i++) hit.put(k[i], new RectF(X + 6 + i * 132, KEYS, X + 126 + i * 132, KEYS + 76)); invalidate(); return; }
        hit.put(CLOSE, new RectF(928, 30, 984, 86)); hit.put(CREDIT, new RectF(X, 44, 860, 76));
        hit.put(SHUFFLE, new RectF(X, KEYS, 652, KEYS + 76)); hit.put(Screen.PREV, new RectF(664, KEYS, 742, KEYS + 76)); hit.put(Screen.PLAY, new RectF(752, KEYS, 822, KEYS + 76)); hit.put(Screen.NEXT, new RectF(832, KEYS, 908, KEYS + 76)); hit.put(REPEAT, new RectF(920, KEYS, 984, KEYS + 76)); invalidate();
    }
void setSkin(Skin s) { cover = s == null ? null : s.cover; accent = s == null ? PAPER : s.accent; page = s == null ? tint(null, true) : s.bg; paint(); }
    void paint() { if (dial != null) dial.look(Look.ink(accent, Look.ink(getContext()))); invalidate(); }
    /** Volume by sliding on the cover, as on the main page. */ final Dial dial;
    private static boolean onLine(float x, float y) { return x > X - 16 && x < X + W + 16 && y > LINE - 12 && y < LINE + 72; }
    private static boolean onSound(float x, float y) { return x > X - 16 && x < X + SW + 4 && y > SOUND - 8; }
    @Override boolean canPull(float x, float y) { return !onLine(x, y) && y < SOUND - 8 && !dial.starts(x, y); }
    /** Song line and volume follow the finger from anywhere near them. */
    @Override public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX() * 1024 / getWidth(), y = e.getY() * 600 / getHeight(); int a = e.getActionMasked();
        if (dial.touch(e, this)) { if (dial.took()) { MotionEvent c = MotionEvent.obtain(e); c.setAction(MotionEvent.ACTION_CANCEL); super.onTouchEvent(c); c.recycle(); } return true; }
        if (a == MotionEvent.ACTION_DOWN && onSound(x, y)) { sliding = true; loud.hold(true); invalidate(); soundX = x; int l = Volume.shown(getContext()); from = l >= 0 ? l : volume; sent = from; return true; }
        if (sliding) {
            if (a == MotionEvent.ACTION_MOVE && from >= 0) { int to = Math.max(0, Math.min(Math.min(Knob.STEPS, from + Slide.RISE), from + Math.round((x - soundX) / (SW / Knob.STEPS)))); if (to != sent) { sent = volume = to; Volume.to(getContext(), to); invalidate(); } }
            else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) { sliding = false; loud.hold(false); invalidate(); } return true;
        }
        if (a == MotionEvent.ACTION_DOWN && length > 0 && onLine(x, y)) { if (!movable) { tap.on(SEEK); return true; } scrub = 0; }
        if (scrub < 0) return swipe(e, y < SOUND - 8 && !onLine(x, y)) || super.onTouchEvent(e);
        scrub = seekTo = Math.max(0, Math.min(1, (x - X) / W)); if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) { scrub = -1; if (a == MotionEvent.ACTION_UP) tap.on(SEEK); }
        line.hold(scrub >= 0); invalidate(); return true;
    }
    void setVolume(int v) { if (!sliding && v != volume) { volume = v; invalidate(); } }

    @Override protected void onDraw(Canvas c) {
        if (line.step() | loud.step()) postInvalidateOnAnimation();
        c.scale(getWidth() / 1024f, getHeight() / 600f); c.drawColor(page); int chip = Bar.chip(page), how = Look.ink(getContext()), ink = Look.ink(accent, how), name = Look.name(accent, how, false), off = linked ? 0xB3FFFFFF : 0x40FFFFFF; boolean has = !title.isEmpty(); Bar.piece(c, 482, 10, 60, 5, 2.5f, 0x80FFFFFF);
        for (int i = 4; i > 0; i--) Bar.piece(c, 44 - i * 3, 54 - i, 500 + i * 6, 500 + i * 6, 24 + i * 3, 0x12000000); if (cover != null) c.drawBitmap(cover, null, set(44, 50, 500, 500), p); else { Bar.piece(c, 44, 50, 500, 500, 24, chip); Bar.icon(c, Bar.DISC, 294, 300, 9, 0x59FFFFFF); }
        text(c, linked ? "Playing from Spotify" : source.isEmpty() ? "Playing from the phone" : "Playing from " + source, X, 66, 18, 0xBFFFFFFF, body, 320); Bar.piece(c, 928, 30, 56, 56, 20, pressed == CLOSE ? Bar.lit(chip) : chip); Bar.icon(c, Bar.DOWN, 956, 58, 1.3f, -1);
        String big = has ? title : "Nothing playing"; float size = 40; t.setTypeface(heavy); t.setTextScaleX(1.15f); t.setTextSize(size); while (size > 26 && t.measureText(big) > 326 * (size <= 34 ? 1.85f : 1)) t.setTextSize(--size); t.setColor(name);
        StaticLayout l = StaticLayout.Builder.obtain(big, 0, big.length(), t, 330).setMaxLines(2).setEllipsize(TextUtils.TruncateAt.END).setIncludePad(false).build(); c.save(); c.translate(X, 222 - l.getHeight()); l.draw(c); c.restore(); t.setTextScaleX(1);
        text(c, has ? artist : "Play a song on your phone", X, 258, 22, name & 0xFFFFFF | 0xE6000000, body, 330);
        float g = 8 * line.now(), gy = line.side(60), lx = X - g, ly = LINE - gy, lw = W + 2 * g, lh = 60 + 2 * gy, lr = 21 * (1 + line.by * line.now()); Bar.piece(c, lx, ly, lw, lh, lr, chip);
        if (length > 0) { long now = scrub >= 0 ? (long) (scrub * length) : Math.min(at, length); float w = lw * now / length, z = 20 + 8 * line.now(), base = LINE + 30 + z * .35f, in = 20 + g; Bar.part(c, lx, ly, lw, lh, lr, lx, ly, lx + w, ly + lh, ink); String s = time(now), e = time(length); t.setTypeface(bold); t.setTextSize(z); float ex = lx + lw - in - t.measureText(e);
            c.save(); c.clipRect(lx + w, ly, lx + lw, ly + lh); text(c, s, lx + in, base, z, -1, bold, 200); text(c, e, ex, base, z, -1, bold, 200); c.restore(); c.save(); c.clipRect(lx, ly, lx + w, ly + lh); text(c, s, lx + in, base, z, Bar.INK, bold, 200); text(c, e, ex, base, z, Bar.INK, bold, 200); c.restore(); }
        float m = KEYS + 38; boolean mix = linked && shuffle, again = linked && !repeat.equals("off"); if (!guest) { Bar.piece(c, X, KEYS, 64, 76, 23, pressed == SHUFFLE ? Bar.lit(chip) : chip); Bar.icon(c, Bar.SHUF, X + 32, m, 1.4f, mix ? -1 : off); if (mix) Bar.dot(c, X + 32, m + 25, -1); Bar.piece(c, 920, KEYS, 64, 76, 23, pressed == REPEAT ? Bar.lit(chip) : chip); Bar.icon(c, Bar.REP, 952, m, 1.4f, again ? -1 : off); if (again) Bar.dot(c, 952, m + 25, -1); if (again && repeat.equals("track")) { t.setTypeface(heavy); t.setTextSize(12); t.setColor(-1); c.drawText("1", 952 - t.measureText("1") / 2, m + 4.3f, t); } }
        float kx = guest ? X : 660, kw = guest ? 132 : 84; Bar.piece(c, kx, KEYS, kw * 3, 76, 23, ink); int[] key = {Screen.PREV, Screen.PLAY, Screen.NEXT}, mark = {Bar.PREV, playing ? Bar.PAUSE : Bar.PLAY, Bar.NEXT}; for (int i = 0; i < 3; i++) { if (pressed == key[i]) Bar.piece(c, kx + 4 + i * kw, KEYS + 4, kw - 8, 68, 19, 0x1F000000); Bar.icon(c, mark[i], kx + kw / 2 + i * kw, m, i == 1 ? 1.95f : 1.7f, Bar.INK); }
        Bar.piece(c, 920, SOUND, 64, 56, 20, pressed == Screen.VOICE ? Bar.lit(chip) : chip); Bar.icon(c, Bar.MIC, 952, SOUND + 28, 1.4f, -1); float q = 4 * loud.now(), qy = loud.side(56), sx = X - q, sy = SOUND - qy, sw = SW + 2 * q, sh = 56 + 2 * qy, sr = 20 * (1 + loud.by * loud.now()), sk = 1.35f * (1 + loud.by * loud.now()), level = Math.max(0, Math.min(1, volume / (float) Knob.STEPS)), edge = sx + sw * level, show = volume < 0 ? 1 : level; Bar.piece(c, sx, sy, sw, sh, sr, chip); Bar.part(c, sx, sy, sw, sh, sr, sx, sy, edge, sy + sh, ink);
        c.save(); c.clipRect(edge, sy, sx + sw, sy + sh); Bar.sound(c, X + 32, SOUND + 28, sk, -1, show); c.restore(); c.save(); c.clipRect(sx, sy, edge, sy + sh); Bar.sound(c, X + 32, SOUND + 28, sk, Bar.INK, show); c.restore();
    }
}
