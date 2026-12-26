package com.altroz.nowplaying;

import android.content.Context;
import android.graphics.*;
import android.view.*;
import java.util.*;

/**
 * Main page: lyrics on the left, a cover that melts into its own colour on the right, controls along the bottom.
 * This view itself lies on top and only takes touches. What is seen are separate layers, so a new lyric line moves nothing but the words.
 */
class Screen extends Base implements Part.Painter {
    static class Row { String title = "", artist = "", url, art; Bitmap img; /** The Spotify song, when it is one. */ Spotify.Song song; }
    static final int PLAY = 1, PREV = 2, NEXT = 3, HOME = 10, MAPS = 11, RADIO = 12, PHONE = 13, QUIET = 14, LOUD = 15, LIBRARY = 16, PLAYER = 17, SHEET = 18, SEEK = 19, LIKE = 20, SEEKLINE = 21, SCRUB = 22, SCRUBOFF = 23, LATER = 24, SOONER = 25, SETTINGS = 26, VOICE = 27, /** The pill at the top. */ DRIVE = 28, ROW = 100;
    final List<Row> rows = new ArrayList<>();
    String title = "", artist = "", album = "", speed = "", clock = "", listTitle = "Recently heard"; boolean playing, linked, liked, moving, shuffle; String repeat = "off", status = ""; long shift; float seekTo; long seekMs;
    /** The song's finished pictures and colours. */ Skin skin; Bitmap cover; int bg = tint(null, true), accent = tint(null, false), tone = Look.GREY, ink = Bar.FILL;
    private List<Lyrics.Line> lines; /** The same words as finished pictures; null while they are being laid out. */ private Words w; /** Pixels per unit. */ float k = 1; private float[] seenTop = new float[0], seenEnd = new float[0]; private int current = -1, before = -1; private long touched, stepAt; private float downX, downY; private boolean up, scrubbing; private final Typeface heavy = Typeface.create("sans-serif-black", 0);
    private static final float HEAD = 84, SUNG = 206, SMALL_GAP = 22, LARGE_GAP = 24, ROWS = 124; private static final long STEP = 320;

    static final int BACK = 0, WORDS = 1, DECK = 2; final Part back, words, deck; final Knob knob; final Dial dial; /** Stands in for the words of a song that has none. */ final Still still; private Dial hand;
    /** What stands beside the cover: the list; nothing yet, as the words are being looked for; the page without words; words. */ private static final int LIST = 0, LOOKING = 1, STILL = 2, SUNG_WORDS = 3, READ = 4; private int mood; private long posMs, posAt;
    Screen(Context c, Tap tap) {
        super(c, tap); area.set(30, HEAD, 590, 506); back = new Part(c, this, BACK, 0, 0, 1024, 600, false); words = new Part(c, this, WORDS, 30, (int) HEAD, 640, 508, false); deck = new Part(c, this, DECK, 24, 510, 1000, 588, true);
        knob = new Knob(c, Bar.VOLUME, Bar.TOP, Bar.CHIP, Bar.HIGH, Bar.ROUND, 1.24f); dial = new Dial(c, new RectF(Skin.LEFT, 0, 1024, Skin.FOOT), new RectF(600, 62, 1024, 506), 0, true, l -> knob.set(l)); still = new Still(c, this, l -> knob.set(l)); hand = dial; guest(false); paint();
    }
    /** Everything that is part of this page comes and goes with it. */
    @Override public void setVisibility(int v) { super.setVisibility(v); if (still == null) return; for (View x : new View[]{deck, knob}) x.setVisibility(v); if (v != VISIBLE) dial.setVisibility(INVISIBLE); settle(still); }
    /** Shows the pieces this song needs, and leaves out those that nobody would see. */
    void settle(Still s) { boolean on = getVisibility() == VISIBLE, no = mood == STILL; s.show(on && no); back.setVisibility(on && !s.covers() ? VISIBLE : INVISIBLE); words.setVisibility(on && !no ? VISIBLE : INVISIBLE); }
    private void mood(int m) {
        mood = m; name = Look.name(accent, Look.ink(getContext()), m == STILL); hand = m == STILL ? still.dial : dial; hit.put(PLAYER, m == STILL ? new RectF(Still.COVER) : new RectF(640, 84, 1024, 498)); back.invalidate(); words.invalidate(); settle(still);
    }
    /** The words are on their way: an empty place is calmer than a list that is gone a moment later. */
    void look() { if (mood == LIST) mood(LOOKING); }
    /** Nobody can be asked, so the list is back. */
    void unlook() { if (mood == LOOKING) mood(LIST); }
    /** They could not be fetched. */
    void lost() { still.say("The lyrics couldn't be loaded"); mood(STILL); }
    @Override public void invalidate() { super.invalidate(); if (deck == null) return; back.invalidate(); deck.invalidate(); if (still.on()) { still.front.invalidate(); still.run(); } if (!lyricsOn() || browsing()) words.invalidate(); }

    /** True for a phone without the owner's Spotify. Shuffle, repeat and the heart cannot work there, so the rest gets their room. */
    /** The real song when the phone plays a video of it; empty when the phone's own words are right. */
    String shown = "", by = ""; String name() { return shown.isEmpty() ? title : shown; } String singer() { return shown.isEmpty() ? artist : by; }
    boolean guest; /** A finger can move the song along. */ boolean movable; float lineW = Bar.LINE_W, keysX = Bar.KEYS, keyW = Bar.KEY_W;
    final void guest(boolean on) {
        guest = on; keyW = on ? 84 : Bar.KEY_W; keysX = on ? Bar.VOLUME - Bar.GAP - 3 * keyW : Bar.KEYS; lineW = on ? keysX - Bar.GAP - Bar.LINE : Bar.LINE_W; hit.clear(); float y = Bar.TOP; hit.put(PLAYER, mood == STILL ? new RectF(Still.COVER) : new RectF(640, 84, 1024, 498)); hit.put(SEEK, new RectF(Bar.LINE, y, Bar.LINE + lineW, y + Bar.HIGH));
        int[] id = {VOICE, SHEET, PREV, PLAY, NEXT, PlayerPage.SHUFFLE, PlayerPage.REPEAT}; float[] x = {Bar.SPEAK, Bar.SHEET, keysX, keysX + keyW, keysX + 2 * keyW, Bar.SHUFFLE, Bar.REPEAT}; for (int i = 0; i < (on ? 5 : 7); i++) hit.put(id[i], new RectF(x[i], y, i == 0 ? 1024 : x[i] + (i > 1 && i < 5 ? keyW : Bar.CHIP), 600)); invalidate();
    }
    /** Swaps in a finished song, or none. */
    void setSkin(Skin s) { skin = s; cover = s == null ? null : s.cover; bg = s == null ? tint(null, true) : s.bg; accent = s == null ? tint(null, false) : s.accent; tone = s == null ? Look.GREY : s.tone; still.skin(s); paint(); }
    /** Applies the song colour chosen in the settings. */
    int name = -1, sung = -1; void paint() { int how = Look.ink(getContext()); ink = Look.ink(accent, how); name = Look.name(accent, how, mood == STILL); sung = Look.words(accent, how); knob.look(bg, Bar.chip(bg), ink, Bar.INK); dial.look(ink); still.dial.look(ink); invalidate(); words.invalidate(); }

    /** What stands in the list when nothing comes. */ String none() { return linked ? repeat.equals("track") ? "This song is on repeat" : "Nothing comes after this song" : "Songs you play will show here"; }

    // ---- lyrics
    /** Keeps the timing buttons up a little longer after a tap on one. */
    void hold() { touched = now(); words.invalidate(); }
    private static long now() { return android.os.SystemClock.uptimeMillis(); }
    boolean lyricsOn() { return lines != null && !lines.isEmpty(); }
    void setLyrics(List<Lyrics.Line> l) {
        int kind = Lyrics.kind(l); lines = l == null || l.isEmpty() ? null : kind == Lyrics.TIMED ? Lyrics.breaks(l) : l; posMs = 0; posAt = 0; if (w != null) w.close(); w = null; stepAt = 0; current = before = -1; scroll = 0; scrollMax = 0; touched = 0;
        if (lines != null) { final List<Lyrics.Line> mine = lines; seenTop = new float[lines.size()]; seenEnd = new float[lines.size()]; Words.make(mine, SMALL_GAP, k, words::invalidate, x -> { if (x == null || lines != mine) return; w = x; scrollMax = mood == READ ? Math.max(0, READ_TOP + w.top[w.count] - 470) : w.top[w.count]; if (mood != READ && !browsing()) scroll = current < 0 ? 0 : w.top[current]; near(); words.invalidate(); }); }
        if (l != null && lines == null) still.say(kind == Lyrics.MUTE ? "Instrumental" : "No lyrics for this song"); mood(l == null ? LIST : lines == null ? STILL : kind == Lyrics.PLAIN ? READ : SUNG_WORDS);
    }
    /** Has the lines painted that are seen now, and the next three. */
    private void near() { if (w == null) return; int at = Math.max(0, current); if (mood == READ || browsing()) { at = 0; while (at < w.count - 1 && w.top[at + 1] <= scroll) at++; } w.near(at, mood == READ ? -99 : Math.max(0, current)); }
    /** Lights up the line being sung; returns milliseconds until the next one, or -1. */
    long follow(long ms) {
        if (lines == null || lines.isEmpty() || mood == READ) return -1; posMs = ms; posAt = now(); if (current >= 0 && current < lines.size() && lines.get(current).till > 0) words.invalidate(); int n = -1; while (n + 1 < lines.size() && lines.get(n + 1).at <= ms + 150) n++;
        if (n != current) { before = current; stepAt = n == current + 1 ? now() : 0; current = n; if (!browsing() && w != null) scroll = n < 0 ? 0 : w.top[n]; near(); words.invalidate(); }
        return n + 1 < lines.size() ? Math.max(30, lines.get(n + 1).at - ms - 150) : -1;
    }
    /** True for a few seconds after a finger scrolled the lyrics. */
    private boolean browsing() { return now() - touched < 4000; }
    @Override void scrollTo(float s) { scroll = Math.max(0, Math.min(scrollMax, s)); touched = now(); near(); words.invalidate(); }

    // ---- touch
    @Override public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX() * 1024 / getWidth(), y = e.getY() * 600 / getHeight(); int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN) hand = mood == STILL ? still.dial : dial; if (hand.touch(e, this)) { if (hand.took()) { up = false; MotionEvent c = MotionEvent.obtain(e); c.setAction(MotionEvent.ACTION_CANCEL); super.onTouchEvent(c); c.recycle(); } return true; }
        if (knob.touch(a, x, y)) return true;
        if (a == MotionEvent.ACTION_DOWN && x > Bar.LINE - 3 && x < Bar.LINE + lineW + 3 && y > 508) { if (!movable) { tap.on(SEEK); return true; } scrubbing = true; }
        if (scrubbing) { seekTo = Math.max(0, Math.min(1, (x - Bar.LINE) / lineW)); if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) scrubbing = false; tap.on(a == MotionEvent.ACTION_UP ? SEEK : a == MotionEvent.ACTION_CANCEL ? SCRUBOFF : SCRUB); return true; }
        // Sideways changes the song everywhere above the bar; up and down on the cover is the volume.
        if (swipe(e, y < 508)) { up = false; follow(); return true; }
        if (a == MotionEvent.ACTION_DOWN) { follow(); downX = x; downY = y; up = !hand.starts(x, y) && !(lyricsOn() && area.contains(x, y)) && !(y > 508 && x > Bar.SPEAK - 6); }
        if (up && a == MotionEvent.ACTION_MOVE && downY - y > 36 && downY - y > 1.5f * Math.abs(x - downX)) { up = false; MotionEvent c = MotionEvent.obtain(e); c.setAction(MotionEvent.ACTION_CANCEL); super.onTouchEvent(c); c.recycle(); tap.on(SHEET); return true; }
        return super.onTouchEvent(e);
    }
    /** The words go along with a song swipe; only their layer is moved. */
    private void follow() { float x = slide * getWidth() / 1024f; words.setTranslationX(x); still.front.setTranslationX(x); }
    @Override int find(float x, float y) {
        if (y < 64 && x > 330 && x < 694 && !(mood == SUNG_WORDS && browsing())) return DRIVE;
        if (mood == SUNG_WORDS && browsing() && y > 78 && y < 136 && x > 318 && x < 596) return x < 456 ? LATER : SOONER;
        if (mood != STILL && area.contains(x, y)) {
            if (mood == READ || mood == LOOKING) return 0; if (lyricsOn()) { for (int i = 0; i < seenEnd.length; i++) if (seenEnd[i] > 0 && y >= seenTop[i] - 8 && y < seenEnd[i] + 8) return movable ? SEEKLINE + 1000 * (i + 1) : 0; return 0; }
            int i = (int) ((y - ROWS) / 67) + 1; return linked && y > ROWS && i < Math.min(rows.size(), 6) ? ROW + i : 0;
        }
        return super.find(x, y);
    }
    @Override boolean soft(int id) { return id == 0 || id == PLAYER || id > ROW; }
    @Override boolean playing() { return playing; }
    @Override void tapped(int id, float x, float y) { if (id > 1000) { seekMs = lines.get(id / 1000 - 1).at; touched = 0; words.invalidate(); id = SEEKLINE; } super.tapped(id, x, y); }

    // ---- drawing
    /** Only what lies above everything: the sign after a double tap, and easing a swipe back. */
    @Override protected void onDraw(Canvas c) { if (slide != 0) { settle(); follow(); } c.scale(getWidth() / 1024f, getHeight() / 600f); flash(c); }
    @Override public void paint(int part, Canvas c) { if (part == BACK) back(c); else if (part == WORDS) { if (mood == READ) read(c); else if (lyricsOn()) lyrics(c); else if (mood != LOOKING) list(c); } else deck(c); }
    private final RectF place = new RectF(Skin.LEFT, 0, 1024, Skin.FOOT); private final Paint plain = new Paint(Paint.FILTER_BITMAP_FLAG);
    /** A word on what is wrong, when something is. */
    void status(Canvas c) { if (!status.isEmpty()) { p.setColor(Road.AMBER); c.drawCircle(49, 38, 4.5f, p); text(c, status, 62, 44, 17, Road.AMBER, body, 220); } }
    private void back(Canvas c) {
        c.drawColor(bg); if (mood == STILL) { return; } if (skin != null) c.drawBitmap(skin.back, null, place, plain); else Bar.icon(c, Bar.DISC, 800, 236, 11, 0x1FFFFFFF); boolean has = !title.isEmpty(); status(c);
        String a = has ? name() : "Nothing playing", b = has ? singer() : "Play a song on your phone"; float z = 28; t.setTextScaleX(1.08f); t.setTypeface(heavy); t.setTextSize(z); while (z > 21 && Fit.width(t, a) > 372) t.setTextSize(--z); a = Fit.cut(t, a, 372); t.setColor(name); c.drawText(a, 994 - Fit.width(t, a), 463, t); t.setTextScaleX(1);
        t.setTypeface(head); t.setTextSize(20); t.setColor(name & 0xFFFFFF | 0xE6000000); b = Fit.cut(t, b, 372); c.drawText(b, 994 - Fit.width(t, b), 490, t);
    }
    private void deck(Canvas c) {
        float y = Bar.TOP, h = Bar.HIGH, m = y + h / 2, k = 1.24f, half = Bar.CHIP / 2; int chip = Bar.chip(bg), off = linked ? 0xB3FFFFFF : 0x40FFFFFF; Bar.piece(c, Bar.SHEET, y, Bar.CHIP, h, Bar.ROUND, pressed == SHEET ? Bar.lit(chip) : chip); Bar.icon(c, Bar.UP, Bar.SHEET + half, m, k, -1);
        if (!guest) {
            float[] at = {Bar.SHUFFLE, Bar.REPEAT}; int[] who = {PlayerPage.SHUFFLE, PlayerPage.REPEAT}; for (int i = 0; i < 2; i++) Bar.piece(c, at[i], y, Bar.CHIP, h, Bar.ROUND, pressed == who[i] ? Bar.lit(chip) : chip); boolean on = linked && shuffle, again = linked && !repeat.equals("off");
            Bar.icon(c, Bar.SHUF, Bar.SHUFFLE + half, m, k, on ? -1 : off); if (on) Bar.dot(c, Bar.SHUFFLE + half, m + 22.5f, -1); Bar.icon(c, Bar.REP, Bar.REPEAT + half, m, k, again ? -1 : off); if (again) Bar.dot(c, Bar.REPEAT + half, m + 22.5f, -1);
            if (again && repeat.equals("track")) { t.setTypeface(heavy); t.setTextSize(11); t.setColor(-1); c.drawText("1", Bar.REPEAT + half - t.measureText("1") / 2, m + 4, t); }
        }
        Bar.piece(c, Bar.SPEAK, y, Bar.CHIP, h, Bar.ROUND, pressed == VOICE ? Bar.lit(chip) : chip); Bar.icon(c, Bar.MIC, Bar.SPEAK + half, m, 1.3f, -1);
        Bar.piece(c, keysX, y, keyW * 3, h, Bar.ROUND, ink); int[] key = {PREV, PLAY, NEXT}, mark = {Bar.PREV, playing ? Bar.PAUSE : Bar.PLAY, Bar.NEXT};
        for (int i = 0; i < 3; i++) { float x = keysX + keyW * i; if (pressed == key[i]) Bar.piece(c, x + 4, y + 4, keyW - 8, h - 8, Bar.ROUND - 4, 0x1F000000); Bar.icon(c, mark[i], x + keyW / 2, m, k * (i == 1 ? 1.24f : 1.12f), Bar.INK); }
    }

    private static final float READ_TOP = 142;
    /** Words without their moments: a page to scroll by hand. */
    private void read(Canvas c) {
        Arrays.fill(seenEnd, 0); if (w == null) return; float in = 108 - scroll; if (in > 60) text(c, "These words have no timing, so scroll to read", 44, in, 17, Math.max(0, (int) (0xB0 * Math.min(1, (in - 84) / 24))) << 24 | 0xFFFFFF, body, 520);
        for (int i = 0; i < w.count; i++) { float y = READ_TOP + w.top[i] - scroll; if (y + w.high(i, Words.SMALL) < HEAD) continue; if (y > 508) break; line(c, i, Words.SMALL, y, 226); }
    }
    /** A stretch of music: three dots that fill one after the other until the words come back. */
    private void dots(Canvas c, int i, int size, float y, float alpha) {
        Lyrics.Line l = lines.get(i); boolean big = size == Words.LARGE; float ms = posMs + (playing && posAt > 0 ? now() - posAt : 0), part = Math.max(0, Math.min(1, (ms - l.at) / Math.max(1, l.till - l.at))) * 3, gap = big ? 34 : 18; p.setShader(null);
        for (int n = 0; n < 3; n++) { float f = big ? Math.max(0, Math.min(1, part - n)) : 1; p.setColor(sung & 0xFFFFFF | (int) (alpha * (.3f + .7f * f)) << 24); float in = (big ? 10 : 5) + n * gap; c.drawCircle(w.rtl(i) ? Words.RIGHT - in : 44 + in, y + (big ? 24 : 15), big ? 7.5f + 2.5f * f : 4, p); }
    }
    private static float mix(float a, float b, float e) { return a + (b - a) * e; }
    /** The part of a step that lies between these two moments, 0 to 1. */
    private static float span(float e, float from, float to) { return Math.max(0, Math.min(1, (e - from) / (to - from))); }
    private void lyrics(Canvas c) {
        Arrays.fill(seenEnd, 0); if (w == null) return; final int small = Words.SMALL, large = Words.LARGE;
        if (browsing()) {
            for (int i = 0; i < w.count; i++) { float y = SUNG + w.top[i] - scroll; if (y + w.high(i, small) < HEAD) continue; if (y > 508) break; line(c, i, small, y, i == current ? 255 : 130); } words.postInvalidateDelayed(Math.max(50, touched + 4010 - now()));
            for (int i = 0; i < 2; i++) { box(c, 324 + i * 134, 86, 126, 46, 23, pressed == LATER + i ? 0xFF55555E : darker(bg)); String n = i == 0 ? "Later" : "Sooner"; t.setTypeface(body); t.setTextSize(18); text(c, n, 387 + i * 134 - Fit.width(t, n) / 2, 115, 18, -1, body, 110); }
            if (shift != 0) text(c, String.format(Locale.ROOT, "%+.1f s", shift / 1000f), 250, 115, 17, 0xB3FFFFFF, body, 70); return;
        }
        // Each line exists small and large, painted before it is needed. A step only moves them and changes how bright they are; nothing is resized.
        float z = stepAt == 0 ? 1 : Math.min(1, (now() - stepAt) / (float) STEP), e = 1 - (1 - z) * (1 - z) * (1 - z); int n = Math.max(0, current), q = before; boolean moves = z < 1 && current >= 0;
        float now = current < 0 ? 0 : w.high(n, large) + LARGE_GAP, was = moves && q >= 0 ? w.high(q, large) + LARGE_GAP : 0;
        if (current >= 0) { float y = moves ? mix(SUNG + was, SUNG, e) : SUNG; if (moves && z < .22f) line(c, n, small, y, (int) (158 * (1 - span(z, 0, .22f)))); line(c, n, large, y, moves ? (int) (255 * span(z, .24f, .8f)) : 255); }
        // Below: they rise by what the new line took from them.
        float rise = moves ? mix(was + w.high(n, small) + SMALL_GAP - now, 0, e) : 0, y = SUNG + now + rise; for (int i = current < 0 ? 0 : n + 1; i < w.count && y < 508; i++) { line(c, i, small, y, i == n + 1 && !moves ? 158 : i == n + 1 ? (int) mix(122, 158, e) : 122); y += w.high(i, small) + SMALL_GAP; }
        // Above: the line just sung shrinks away into the row before it.
        y = SUNG; for (int i = n - 1; current >= 0 && i >= 0 && y > HEAD; i--) { float h = w.high(i, small) + SMALL_GAP; y -= h; float at = moves ? y + w.high(n - 1, small) * (1 - e) + SMALL_GAP * (1 - e) : y; if (moves && i == q) { if (z < .26f) line(c, i, large, at, (int) (255 * (1 - span(z, 0, .26f)))); line(c, i, small, at, (int) (107 * span(z, .3f, 1))); } else line(c, i, small, at, 107); }
        if (z < 1) words.postInvalidateOnAnimation(); else { stepAt = 0; Lyrics.Line l = current < 0 ? null : lines.get(current); /* no more often than an eye can tell */ if (playing && l != null && l.till > 0) { words.removeCallbacks(creep); words.postDelayed(creep, Math.max(100, Math.min(1000, (l.till - l.at) / 90))); } }
    }
    private final Runnable creep = this::creep; private void creep() { words.invalidate(); }
    private final Paint tint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private void line(Canvas c, int i, int size, float y, int alpha) {
        float h = w.high(i, size), edge = Math.max(0, Math.min(1, Math.min((y + h - HEAD) / 60, (508 - y) / 80))); seenTop[i] = y; seenEnd[i] = y + h; float a = edge * alpha; if (a <= 2) return; if (lines.get(i).till > 0) { dots(c, i, size, y, a); return; } tint.setColor(sung & 0xFFFFFF | (int) a << 24); w.draw(c, i, size, 44, y, tint);
    }
    private void list(Canvas c) {
        boolean has = !title.isEmpty(); text(c, rows.size() < 2 ? "" : listTitle, 44, 108, 20, 0xC7FFFFFF, head, 400);
        for (int i = 1; i < Math.min(6, rows.size()); i++) { Row a = rows.get(i); float y = ROWS + (i - 1) * 67; if (pressed == ROW + i) box(c, 34, y - 1, 520, 64, 14, 0x1FFFFFFF);
            if (a.img != null) c.drawBitmap(a.img, null, set(44, y + 5, 52, 52), p); else box(c, 44, y + 5, 52, 52, 7, Bar.chip(bg));
            t.setTextScaleX(1.06f); text(c, a.title, 112, y + 29, 21.5f, -1, heavy, 400); t.setTextScaleX(1); text(c, a.artist, 112, y + 52, 17, 0xB8FFFFFF, body, 400); }
        if (rows.size() < 2) { t.setTextScaleX(1.1f); text(c, has ? "No lyrics for this song" : "Ready when you are", 44, 240, 34, ink, heavy, 520); t.setTextScaleX(1); text(c, has ? "The words show here when there are any" : "Play something on your phone and it shows here", 44, 276, 20, 0xB8FFFFFF, body, 500); }
    }
    /** Same as every page's text, but remembers the measuring. */
    @Override void text(Canvas c, String s, float x, float base, float size, int color, Typeface f, float max) { t.setTypeface(f); t.setTextSize(size); t.setColor(color); c.drawText(Fit.cut(t, s, max), x, base, t); }
}
