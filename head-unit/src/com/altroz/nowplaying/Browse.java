package com.altroz.nowplaying;

import android.content.Context;
import android.graphics.*;
import android.view.*;
import java.util.*;

/** What every browsing page shares: the dark page, the song bar along the bottom, the menu on the right, and rows of songs. */
abstract class Browse extends Base {
    interface Art { /** A picture the page itself shows, ready on the graphics chip. */ void get(String url, float w, float h, float round, Covers.Found<Bitmap> f); /** One that will be painted into a row. */ void row(String url, float w, float h, float round, Covers.Found<Bitmap> f); }
    static final int HOME = 200, LIBRARY = 201, SEARCH = 202, SETTINGS = 203, ARTIST = 204, ALBUM = 205, BACK = 206, LYRICS = 207, UPNEXT = 208, START = 210, MIXED = 211, FOLLOW = 212, KEEP = 213, FIND = 214, SORT = 215, TAB = 220, CARD = 230, TYPE = 240, CLEAR = 241, VIEW = 218, ITEM = 1000; /** Added to a song's number: its three dots. Small enough to be kept exactly among the touch places, which are floats. */ static final int MORE = 1 << 23;
    static final float END = 516, LEFT = 24, RIGHT = 930; 
    private static final int[] MENU = {HOME, LIBRARY, SEARCH, SETTINGS}, MARKS = {Bar.HOUSE, Bar.BOOKS, Bar.FIND, Bar.GEAR}; private static final float[] AT = {58, 142, 226, 551};
    final Screen from; final Art art; LowBar low; Strip strip; Part melt; final Typeface heavy = Typeface.create("sans-serif-black", 0), bold = Typeface.create("sans-serif", Typeface.BOLD);
    /** Places to press on the page itself, and on the piece that is being drawn now. */ private final Spots own = new Spots(); private Spots into = own; private View onto = this; private final Brush brush = new Brush(body, head);
    /** Pieces of a page that are kept as finished pictures, each drawn again only when it changed. */ final List<Part> kept = new ArrayList<>(); private final List<Spots> places = new ArrayList<>();
    final void keep(int l, int t, int r, int b) { final Spots s = new Spots(); places.add(s); final Part[] k = new Part[1]; kept.add(k[0] = new Part(getContext(), (id, c) -> { s.clear(); into = s; onto = k[0]; piece(c, id); into = own; onto = this; }, kept.size(), l, t, r, b, true)); }
    /** Draws one kept piece. */ void piece(Canvas c, int id) { }
    @Override public void setVisibility(int v) { super.setVisibility(v); if (kept != null) for (Part k : kept) k.setVisibility(v); }
    private final LinearGradient fade = new LinearGradient(0, 456, 0, 520, new int[]{Look.BG & 0xFFFFFF, 0x8C0E0D0F, Look.BG}, null, Shader.TileMode.CLAMP);

    Browse(Context c, Tap tap, Screen from, Art art) { super(c, tap); this.from = from; this.art = art; glide = new android.widget.OverScroller(c); setClickable(true); }
    /** Draws the page itself; touch areas are marked while drawing, so they always match what is seen. */
    abstract void page(Canvas c);
    /** Which menu mark is lit. */
    int here() { return 0; }
    /** False while the page uses the bottom for something else, such as keys. */
    boolean bar() { return true; }
    Spotify.Item item(int id) { id &= ~MORE; Spotify.Item i = own.item(id); for (int k = 0; i == null && k < places.size(); k++) i = places.get(k).item(id); return i == null && strip != null ? strip.item(id) : i; }
    int accent() { return Look.lift(from.accent); }

    // ---- touch
    /** Moves the places along with what is drawn. */ float shift;
    void zone(int id, float x, float y, float w, float h) { into.add(id, null, x, y + shift, w, h); }
    void zone(Spotify.Item i, float x, float y, float w, float h) { into.add(i.key, i, x, y + shift, w, h); }
    @Override int find(float x, float y) {
        int b = bar() && low != null ? low.find(x, y) : -1; if (b >= 0) return b; b = here && strip != null ? strip.find(x, y) : -1; if (b >= 0) return b;
        for (Spots s : places) if ((b = s.find(x, y)) >= 0) return b; return Math.max(0, own.find(x, y));
    }
    @Override public boolean onTouchEvent(MotionEvent e) {
        if (bar() && low != null && low.touch(e.getActionMasked(), e.getX() * 1024 / getWidth(), e.getY() * 600 / getHeight())) return true;
        int a = e.getActionMasked(); if (a == MotionEvent.ACTION_DOWN) { removeCallbacks(hold); holding = false; holdX = e.getX(); holdY = e.getY(); } else if (holding) return true;
        touching = true; try { boolean b = drag(e) || super.onTouchEvent(e); if (a == MotionEvent.ACTION_DOWN && pressed >= ITEM && pressed < MORE && songs(item(pressed))) postDelayed(hold, 480); else if (a != MotionEvent.ACTION_DOWN && pressed == 0) removeCallbacks(hold); return b; } finally { touching = false; }
    }
    /** A finger held on a song does the same as its three dots. */
    private boolean holding; private float holdX, holdY; private final Runnable hold = () -> { int id = pressed; if (id < ITEM || !isShown()) return; MotionEvent c = MotionEvent.obtain(0, 0, MotionEvent.ACTION_CANCEL, holdX, holdY, 0); onTouchEvent(c); c.recycle(); holding = true; tap.on(id | MORE); };
    /** Something that can be put in the queue. */
    private boolean songs(Spotify.Item i) { return i != null && i.uri != null && i.kind.equals("track") && !from.guest; }
    // ---- the list. A page says what it has; the shared strip shows it.
    int rows() { return 0; } /** Height of a row, and of what scrolls along above the rows. */ float rowHigh() { return 62; } float headHigh() { return 0; }
    /** Where the list may be seen; null when this page has none. */ RectF view() { return null; } /** Free room after the last row. */ float after() { return 28; } boolean thumb() { return false; }
    /** Draws what is above the rows, counted from its own top. */ void head(Canvas c) { }
    /** What a row shows. */ Slip slip(int row) { return null; } /** Its first song or tile, to tell whether a finished picture still belongs there. */ Spotify.Item what(int row) { return null; }
    final void paint(Strip.Head h, Canvas c) { into = h.spots; onto = h; shift = 0; head(c); into = own; onto = this; shift = 0; }
    /** The light behind what is pressed. */
    final void glow(Canvas c, Slip s) {
        if (pressed == 0 || !s.has(pressed)) return; if (pressed >= MORE) { boolean t = s.kind == Slip.TRACK; Bar.piece(c, (t ? 905 : s.x1 - 25) - 21, t ? 5 : 9, 42, 42, 21, 0x2EFFFFFF); return; } if (s.kind == Slip.SONG) Bar.piece(c, s.x, 0, s.x1 - s.x, 59, 15, 0x2EFFFFFF); else if (s.kind == Slip.TRACK) Bar.piece(c, 366, 0, 564, 50, 14, 0x2EFFFFFF);
        else for (int i = 0; i < s.items.length; i++) if (s.items[i].key == pressed) Bar.piece(c, 21 + i * 183, -7, 182, 230, 18, 0x1FFFFFFF);
    }
    /** The song or tile at this point of a row, or 0. */
    final int hit(Slip s, float x, float y) {
        if (s.kind != Slip.TILES) return s.items[0].uri != null && x >= s.x && x < s.x1 ? s.more && x >= s.x1 - 50 ? s.items[0].key | MORE : s.items[0].key : 0; int i = (int) Math.floor((x - 22) / 183); return i >= 0 && i < s.items.length && x < 22 + i * 183 + 180 && y < 222 ? s.items[i].key : 0;
    }
    final Slip song(Spotify.Item i, int number, float x, float x1, String under) { Slip s = new Slip(Slip.SONG, 1); s.number = number; s.x = x; s.x1 = x1; fill(s, 0, i, under, 47, 8); lights(s); return s; }
    final Slip track(Spotify.Item i, int number) { Slip s = new Slip(Slip.TRACK, 1); s.number = number; s.x = 366; s.x1 = 930; s.items[0] = i; lights(s); return s; }
    /** Five covers next to each other; under is what stands below the name: 0 who, 1 the year, 2 both. */
    final Slip tiles(List<Spotify.Item> l, int row, int under) { int n = Math.min(5, l.size() - row * 5); Slip s = new Slip(Slip.TILES, n); for (int i = 0; i < n; i++) { Spotify.Item a = l.get(row * 5 + i); fill(s, i, a, under == 1 ? a.year : under == 2 && !a.year.isEmpty() ? a.sub + ", " + a.year : a.sub, 168, a.kind.equals("artist") ? 84 : 14); } return s; }
    private void lights(Slip s) { s.on = playing(s.items[0]); s.playing = from.playing; s.accent = s.on ? accent() : 0; s.more = songs(s.items[0]); }
    private void fill(Slip s, int n, Spotify.Item i, String under, float w, float round) { s.items[n] = i; s.under[n] = under; s.art[n] = i.img; if (i.img != null) keep(i); else if (!i.asked && address(i, w) != null) { if (rushing()) s.waits = true; else { i.asked = true; art.row(address(i, w), w, w, round, b -> { i.img = b; arrived(i, null); }); } } }
    private static String address(Spotify.Item i, float w) { return w <= 60 && i.small != null ? i.small : w > 300 && i.large != null ? i.large : i.image; }
    /** A cover has come: whatever shows it is drawn again, nothing else. */
    private void arrived(Spotify.Item i, View on) { if (!here) return; if (strip != null) strip.arrived(i.key); boolean own = on == this || this.own.holds(i.key); for (int k = 0; k < kept.size(); k++) if (kept.get(k) == on || places.get(k).holds(i.key)) kept.get(k).invalidate(); if (on instanceof Strip.Head) on.invalidate(); if (own) super.invalidate(); }
    private boolean here, touching; private int lit;
    /** Becomes the page that is seen, or stops being it. */
    void shown(boolean on) { here = on; stop(); if (!on) return; settle(true); }
    /** Fits the list to what the page holds now. */
    private void settle(boolean fresh) {
        if (!here || strip == null) return; RectF v = view(); if (v == null) { strip.hide(); melt.setVisibility(INVISIBLE); return; } scrollMax = Math.max(0, headHigh() + rows() * rowHigh() + after() - v.height()); if (scroll > scrollMax) scroll = scrollMax;
        strip.show(this, v, headHigh(), rowHigh(), rows()); strip.to(scroll, scrollMax, thumb()); if (fresh) strip.refresh(); int m = bar() ? VISIBLE : INVISIBLE; if (melt.getVisibility() != m) melt.setVisibility(m);
    }
    /** A finger only relights what it presses; anything else means the page has news. */
    @Override public void invalidate() {
        if (own == null) { super.invalidate(); return; } if (low != null) low.press(bar() ? pressed : 0); if (here && touching) { if (lit != pressed) { relight(lit); relight(pressed); lit = pressed; } return; }
        super.invalidate(); if (!here) return; lit = pressed; for (Part k : kept) k.invalidate(); if (strip != null) settle(true); news();
    }
    /** The page has news, for pieces of its own. */ void news() { }
    private void relight(int id) { if (id == 0) return; if (own.holds(id)) super.invalidate(); for (int k = 0; k < kept.size(); k++) if (places.get(k).holds(id)) kept.get(k).invalidate(); if (strip != null) strip.refresh(id); }
    /** What a tap sets off is news for the page, not part of the touch. */
    @Override void tapped(int id, float x, float y) { boolean was = touching; touching = false; try { super.tapped(id, x, y); } finally { touching = was; } }
    private final android.widget.OverScroller glide; private VelocityTracker pace; private boolean dragging, caught; private float fromY, lastY; private final Runnable step = this::step; private static final float SLOP = 8;
    private void stop() { glide.abortAnimation(); removeCallbacks(step); }
    /** One frame of a fling: Android's own scroller says where, the rows are moved there. */
    private void step() { if (!glide.computeScrollOffset()) { rested(); return; } scrollTo(glide.getCurrY() * 600f / getHeight()); if (glide.isFinished()) rested(); else postOnAnimation(step); }
    private void rested() { quick = 0; strip.rest(); }
    private float quick; private long movedAt;
    /** Moves the list. Nothing is drawn again. */
    @Override void scrollTo(float s) {
        float was = scroll; scroll = Math.max(0, Math.min(scrollMax, s)); if (strip != null && here && scroll != was) strip.to(scroll, scrollMax, thumb()); long n = android.os.SystemClock.uptimeMillis(), d = n - movedAt; if (d > 0) { quick = d > 100 ? 0 : Math.abs(scroll - was) / d; movedAt = n; } if (scroll != was) moved();
    }
    /** Called after the list moved, to fetch more in time. */ void moved() { }
    private boolean rushing() { return quick > 2.2f && !glide.isFinished(); }
    /** True while the list has the finger. */
    private boolean drag(MotionEvent e) {
        float y = e.getY() * 600 / getHeight(), x = e.getX() * 1024 / getWidth(); int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN) { dragging = false; caught = !glide.isFinished(); stop(); if (caught) rested(); if (pace != null) { pace.recycle(); pace = null; } if (strip == null || scrollMax <= 0 || !strip.inside(x, y) || bar() && y > END) { boolean c = caught; caught = false; return false; } pace = VelocityTracker.obtain(); pace.addMovement(e); fromY = lastY = y; requestUnbufferedDispatch(e); return caught; }
        if (pace == null) return false; pace.addMovement(e);
        if (a == MotionEvent.ACTION_MOVE) { if (!dragging && Math.abs(y - fromY) > SLOP) { dragging = true; lastY = fromY + Math.signum(y - fromY) * SLOP; if (!caught) { MotionEvent c = MotionEvent.obtain(e); c.setAction(MotionEvent.ACTION_CANCEL); super.onTouchEvent(c); c.recycle(); } } if (dragging) { scrollTo(scroll + lastY - y); lastY = y; } return dragging || caught; }
        if (a != MotionEvent.ACTION_UP && a != MotionEvent.ACTION_CANCEL) return dragging || caught; boolean had = dragging || caught; if (dragging && a == MotionEvent.ACTION_UP) { pace.computeCurrentVelocity(1000); float v = pace.getYVelocity(), k = getHeight() / 600f; if (Math.abs(v) > 50) { glide.fling(0, Math.round(scroll * k), 0, Math.round(-v), 0, 0, 0, Math.round(scrollMax * k)); postOnAnimation(step); } else rested(); } pace.recycle(); pace = null; dragging = caught = false; return had;
    }
    @Override protected void onDraw(Canvas c) {
        own.clear(); c.scale(getWidth() / 1024f, getHeight() / 600f); c.drawColor(Look.BG); page(c);
        for (int i = from.guest ? 3 : 0; i < 4; i++) { boolean on = here() == MENU[i]; if (on || pressed == MENU[i]) Bar.piece(c, 952, AT[i] - 28, 56, 56, 18, 0x21FFFFFF); Bar.icon(c, MARKS[i], 980, AT[i], 1.45f, on ? -1 : 0xA8FFFFFF); zone(MENU[i], 936, AT[i] - 42, 88, 84); }
    }
    // ---- shared pieces
    /** Same as every page's text, but remembers the measuring. */
    @Override void text(Canvas c, String s, float x, float base, float size, int color, Typeface f, float max) { t.setTypeface(f); t.setTextSize(size); t.setColor(color); c.drawText(Fit.cut(t, s, max), x, base, t); }
    float wide(String s, float size, Typeface f) { t.setTypeface(f); t.setTextSize(size); return Fit.width(t, s); }
    void right(Canvas c, String s, float x, float base, float size, int col, Typeface f) { text(c, s, x - wide(s, size, f), base, size, col, f, 400); }
    void middle(Canvas c, String s, float x, float base, float size, int col, Typeface f, float max) { float w = Math.min(max, wide(s, size, f)); text(c, s, x - w / 2, base, size, col, f, max + 1); }
    /** The broad, heavy lettering of the headings. */
    void big(Canvas c, String s, float x, float base, float size, int col, float max) { t.setTextScaleX(1.2f); text(c, s, x, base, size, col, heavy, max); t.setTextScaleX(1); }
    /** Shrinks a heading a little before cutting it off. */
    void fit(Canvas c, String s, float x, float base, float size, float least, float max) { t.setTextScaleX(1.2f); while (size > least && wide(s, size, heavy) > max) size--; t.setTextScaleX(1); big(c, s, x, base, size, -1, max); }
    void title(Canvas c, String s, float x, float base) { t.setTextScaleX(1.08f); text(c, s, x, base, 21, -1, bold, 400); t.setTextScaleX(1); }
    float pill(Canvas c, int id, String s, int mark, boolean white, float x, float y, float h) {
        float w = wide(s, 19, bold) + 66; boolean down = pressed == id; Bar.piece(c, x, y, w, h, h / 2, white ? down ? 0xFFC9C9CD : 0xFFF4F4F6 : down ? 0x40FFFFFF : 0x21FFFFFF); Bar.icon(c, mark, x + 28, y + h / 2, 1.1f, white ? Bar.INK : -1); text(c, s, x + 45, y + h / 2 + 7, 19, white ? Bar.INK : -1, bold, 200); zone(id, x - 4, y - 6, w + 8, h + 12); return x + w + 10;
    }
    float round(Canvas c, int id, int mark, float x, float y, float size, int col) { Bar.piece(c, x, y, size, size, size / 2, pressed == id ? 0x40FFFFFF : 0x1FFFFFFF); Bar.icon(c, mark, x + size / 2, y + size / 2, 1.2f, col); zone(id, x - 5, y - 6, size + 10, size + 12); return x + size + 10; }
    /** Asks for a picture once, in the size it is shown, and shows a plain shape until it arrives. Nothing is asked for while a list is flung past. */
    void pic(Canvas c, Spotify.Item i, float x, float y, float w, float h, float round) {
        String u = address(i, w); if (i.img == null && !i.asked && u != null) { final View on = onto; if (on instanceof Strip.Head && rushing()) ((Strip.Head) on).waits = true; else { i.asked = true; art.get(u, w, h, round, b -> { i.img = b; arrived(i, on); }); } }
        if (i.img != null) { keep(i); c.drawBitmap(i.img, null, set(x, y, w, h), p); } else { Bar.piece(c, x, y, w, h, round, 0x17FFFFFF); if (w > 60 && i.image == null) Bar.icon(c, i.kind.equals("artist") ? Bar.PERSON : Bar.DISC, x + w / 2, y + h / 2, w / 40, 0x59FFFFFF); }
    }
    /** A finished picture at its own size. */
    void place(Canvas c, Bitmap b, float x, float y, float w, float h) { c.drawBitmap(b, null, set(x, y, w, h), p); }
    // Pictures seen longest ago are let go; they come back from storage when scrolled to again.
    private static final int ROOM = 6 << 20; private static int held; private static final LinkedHashMap<Spotify.Item, Integer> pictures = new LinkedHashMap<>(128, .75f, true);
    private static void keep(Spotify.Item i) {
        if (pictures.get(i) != null) return; int size = i.img.getWidth() * i.img.getHeight() * 4; pictures.put(i, size); held += size;
        for (Iterator<Map.Entry<Spotify.Item, Integer>> x = pictures.entrySet().iterator(); held > ROOM && pictures.size() > 40 && x.hasNext(); ) { Map.Entry<Spotify.Item, Integer> e = x.next(); held -= e.getValue(); e.getKey().img = null; e.getKey().asked = false; x.remove(); }
    }
    /** Lets every picture go, when the unit asks for memory. */
    static void release() { for (Spotify.Item i : pictures.keySet()) { i.img = null; i.asked = false; } pictures.clear(); held = 0; }
    boolean playing(Spotify.Item i) { return !from.title.isEmpty() && i.kind.equals("track") && i.title.equalsIgnoreCase(from.title) && Covers.mainArtist(i.sub).equalsIgnoreCase(Covers.mainArtist(from.artist)); }
    void waves(Canvas c, float x, float y, int col) { brush.waves(c, x, y, col, from.playing); }
    /** One song in the head of a list, drawn like a row. Rows are 62 high. */
    void row(Canvas c, Spotify.Item i, int n, float y, float x, float x1, String under) { Slip s = song(i, n, x, x1, under); c.save(); c.translate(0, y); glow(c, s); brush.draw(c, s); c.restore(); if (i.uri != null) zone(i, x, y, x1 - x, 62); if (s.more) into.add(i.key | MORE, i, x1 - 50, y + shift, 50, 62); }
    void tile(Canvas c, Spotify.Item i, float x, float y, float w, String under) { boolean man = i.kind.equals("artist"); if (pressed == i.key) Bar.piece(c, x - 7, y - 7, w + 14, w + 62, 18, 0x1FFFFFFF); pic(c, i, x, y, w, w, man ? w / 2 : 14); brush.tile(c, i, i.img, under, x, y, w); zone(i, x - 6, y - 6, w + 12, w + 60); }
    /** The last rows melt away above the bar; its own layer, drawn once. */
    void melt(Canvas c) { RectF v = view(); if (v == null) return; p.setColor(-1); p.setShader(fade); c.drawRect(v.left, 456, 936, 600, p); p.setShader(null); }
    void note(Canvas c, String s, float x, float y, float max) { text(c, s, x, y, 19, 0xB3FFFFFF, body, max); }
    /** The tabs of a page; returns nothing, marks TAB + n. */
    void tabs(Canvas c, String[] names, int on, float x, float base) { for (int i = 0; i < names.length; i++) { float w = wide(names[i], 21, head); text(c, names[i], x, base, 21, i == on ? -1 : pressed == TAB + i ? 0xE6FFFFFF : 0x9EFFFFFF, head, 300); if (i == on) Bar.piece(c, x, base + 11, w, 3, 1.5f, Bar.FILL); zone(TAB + i, x - 15, base - 34, w + 32, 56); x += w + 34; } }
}
