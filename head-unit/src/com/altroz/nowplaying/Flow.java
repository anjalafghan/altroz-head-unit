package com.altroz.nowplaying;

import android.content.Context;
import android.graphics.*;
import android.text.TextPaint;
import android.view.*;
import java.util.*;

/** Covers next to each other to swipe through, the middle one large and flat, the others turned away. Used for saved albums. */
class Flow extends View {
    interface Ear { void open(Spotify.Item i); /** Fewer than ten are left. */ void more(); }
    private static final float MID = 468, TOP = 20, SIZE = 244, NEXT = 192, STEP = 100; private static final int KEEP = 17;
    final Rect at = new Rect(0, 128, 936, 512); private final Browse.Art art; private final Ear ear; private List<Spotify.Item> items = new ArrayList<>(); private final Set<Spotify.Item> asked = new HashSet<>();
    private final Map<Spotify.Item, Bitmap> pictures = new LinkedHashMap<Spotify.Item, Bitmap>(32, .75f, true) { @Override protected boolean removeEldestEntry(Map.Entry<Spotify.Item, Bitmap> e) { if (size() <= KEEP) return false; asked.remove(e.getKey()); return true; } };
    private final Camera camera = new Camera(); private final Matrix turn = new Matrix(); private final Paint p = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG), dark = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG); private final RectF r = new RectF(); private final TextPaint t = new TextPaint(Paint.ANTI_ALIAS_FLAG); private final Typeface heavy = Typeface.create("sans-serif-black", 0), body = Typeface.create("sans-serif", 0); private Bitmap dim;
    private float pos, goal, downX, downY, lastX, speed; private boolean flowing, caught, lit;
    Flow(Context c, Browse.Art art, Ear ear) { super(c); this.art = art; this.ear = ear; camera.setLocation(0, 0, -12); Easel.run(() -> { Bitmap b = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888); b.eraseColor(0xFF000000); return Covers.card(b, 122, 7); }, b -> { dim = b; Upload.soon(b, null); }); setVisibility(INVISIBLE); }
    @Override public boolean hasOverlappingRendering() { return false; }
    /** The same list, longer or newer, keeps its place. */
    void set(List<Spotify.Item> l) { items = l; float end = Math.max(0, l.size() - 1); if (goal > end) pos = goal = end; if (getVisibility() == VISIBLE) invalidate(); }
    void start() { pos = goal = 0; } /** Lets the pictures go. */ void release() { pictures.clear(); asked.clear(); } int middle() { return Math.max(0, Math.min(items.size() - 1, Math.round(goal))); }
    private void wish(Spotify.Item i) { if (pictures.containsKey(i) || i.image == null || !asked.add(i)) return; art.get(i.image, SIZE, SIZE, 14, b -> { if (b == null) { postDelayed(() -> asked.remove(i), 20000); return; } if (!asked.contains(i)) return; pictures.put(i, b); if (getVisibility() == VISIBLE) invalidate(); }); }

    @Override public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX() * at.width() / getWidth(), y = e.getY() * at.height() / getHeight(); int a = e.getActionMasked(), n = items.size(); if (n == 0) return false;
        if (a == MotionEvent.ACTION_DOWN) { downX = lastX = x; downY = y; speed = 0; flowing = false; caught = Math.abs(goal - pos) > .12f; lit = !caught && Math.abs(x - MID) < SIZE / 2 && y < TOP + SIZE + 70; invalidate(); return true; }
        if (a == MotionEvent.ACTION_MOVE) { if (!flowing && Math.abs(x - downX) > 14) { flowing = true; lit = false; lastX = x; } if (!flowing) return true; speed = .6f * speed + .4f * (lastX - x); pos = goal = Math.max(-.3f, Math.min(n - .7f, pos + (lastX - x) / 150)); lastX = x; invalidate(); return true; }
        if (a != MotionEvent.ACTION_UP && a != MotionEvent.ACTION_CANCEL) return true; lit = false;
        if (flowing) goal = Math.max(0, Math.min(n - 1, Math.round(pos + speed / 6)));
        else if (!caught && a == MotionEvent.ACTION_UP && Math.abs(y - downY) < 30) { float d = x - MID; if (Math.abs(d) < SIZE / 2) ear.open(items.get(middle())); else goal = Math.max(0, Math.min(n - 1, middle() + (int) Math.signum(d) * (1 + (int) Math.max(0, (Math.abs(d) - NEXT - 40) / STEP)))); }
        else if (caught) goal = Math.max(0, Math.min(n - 1, Math.round(goal)));
        flowing = false; if (goal > n - 10) ear.more(); invalidate(); return true;
    }
    @Override protected void onDraw(Canvas c) {
        c.scale(getWidth() / (float) at.width(), getHeight() / (float) at.height()); int n = items.size(); if (n == 0) return; if (!flowing && pos != goal) { pos += (goal - pos) * .2f; if (Math.abs(goal - pos) < .004f) pos = goal; else postInvalidateOnAnimation(); }
        int mid = Math.max(0, Math.min(n - 1, Math.round(pos))); for (int k = 5; k > 0; k--) { card(c, mid - k); card(c, mid + k); } card(c, mid);
        Spotify.Item a = items.get(mid); middle(c, a.title, 306, 28, heavy, -1, 1.18f); middle(c, a.year.isEmpty() ? a.sub : a.sub + ", " + a.year, 336, 19, body, 0xC0FFFFFF, 1);
    }
    private void middle(Canvas c, String s, float y, float size, Typeface f, int col, float wide) { t.setTypeface(f); t.setTextSize(size); t.setTextScaleX(wide); t.setColor(col); s = Fit.cut(t, s, 760); c.drawText(s, MID - Fit.width(t, s) / 2, y, t); t.setTextScaleX(1); }
    private void card(Canvas c, int i) {
        if (i < 0 || i >= items.size()) return; Spotify.Item a = items.get(i); float d = i - pos, near = Math.max(-1, Math.min(1, d)), far = Math.abs(d), x = MID + near * NEXT + (d - near) * STEP; if (x < -130 || x > 1066) return; if (far < 5) wish(a);
        camera.save(); camera.rotateY(near * -52); camera.getMatrix(turn); camera.restore(); float z = (1 - .14f * Math.min(1, far)) * (lit && far < .5f ? .97f : 1); turn.postScale(z, z); c.save(); c.translate(x, TOP + SIZE / 2); c.concat(turn); Bitmap b = pictures.get(a); r.set(-SIZE / 2, -SIZE / 2, SIZE / 2, SIZE / 2);
        if (b != null) c.drawBitmap(b, null, r, p); else { Bar.piece(c, -SIZE / 2, -SIZE / 2, SIZE, SIZE, 14, 0xFF2A2A2E); Bar.icon(c, Bar.DISC, 0, 0, 5, 0x40FFFFFF); } if (far > .05f && dim != null) { dark.setAlpha((int) (Math.min(1, far) * 95)); c.drawBitmap(dim, null, r, dark); } c.restore();
    }
}
