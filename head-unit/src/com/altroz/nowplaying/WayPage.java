package com.altroz.nowplaying;

import android.content.Context;
import android.graphics.*;
import java.util.*;

/** Where to? Home, Work, recent places and a search; then the route, with one large button to start. Typing is only for a parked car. */
class WayPage extends Base {
    static final int CLOSE = 980; private static final int FIND = 1000, HOME = 1001, WORK = 1002, HERE = 1003, SETHOME = 1004, SETWORK = 1005, GO = 1006, STOP = 1007, BACK = 1008, SEARCH = 1009, RUB = 1010, SPACE = 1011, CLEAR = 1012, AGAIN = 1013, RECENT = 1020, WITH = 1040, LOOK = 1050, VOICE = 1060, HIT = 1030, KEY = 1100;
    private static final String[] ROWS = {"1234567890", "qwertyuiop", "asdfghjkl", "zxcvbnm"}; private static final int INK = 0xFF1A1206, SOFT = 0xB3FFFFFF, CARD = 0x1AFFFFFF, LIT = 0x40FFFFFF;
    private final Guide g; private boolean typing, looking; private String words = "", note = "", setting = "", asks = ""; private List<Guide.Place> found = new ArrayList<>(), recent = new ArrayList<>(); private Guide.Place home, work; /** The map apps on this unit, ours last. */ private List<Integer> apps = new ArrayList<>(); boolean moving;
    WayPage(Context c, Tap tap) { super(c, tap); g = Guide.of(c); setBackgroundColor(0xFF0C0F13); }
    void open() { typing = looking = false; words = note = setting = ""; found.clear(); g.seen(this::fresh); g.done = () -> tap.on(CLOSE); g.listen(true); fresh(); }
    void shut() { g.seen(null); g.done = null; g.listen(false); }
    private void fresh() { if (g.offered != null) { found = new ArrayList<>(g.offered); note = found.isEmpty() ? g.offer : ""; words = ""; typing = looking = false; setting = ""; asks = found.isEmpty() ? "" : g.offer; g.offered = null; } apps = Way.there(getContext()); home = g.saved("home"); work = g.saved("work"); recent = g.recent(); invalidate(); }
    /** True when it had a step of its own to go back. */
    boolean back() { if (typing || !found.isEmpty() || !note.isEmpty()) { typing = false; found.clear(); note = setting = ""; invalidate(); return true; } if (g.state == Guide.READY || g.state == Guide.FAILED || g.state == Guide.ASKING) { g.stop(); return true; } return false; }
    private boolean trip() { return g.state != Guide.IDLE && !typing && found.isEmpty() && !looking && note.isEmpty(); }

    @Override void tapped(int id, float x, float y) {
        if (id == CLOSE) { if (!back()) tap.on(CLOSE); return; } if (id == STOP || id == BACK) { g.stop(); return; } if (id == AGAIN) { g.plan(g.to); return; } if (id == GO) { g.start(); if (g.state != Guide.ASKING) tap.on(CLOSE); return; }
        if (id >= WITH && id < WITH + 4) { g.use(id - WITH); invalidate(); return; } if (id >= LOOK && id < LOOK + 4) { Way.open(getContext(), id - LOOK); return; }
        if (id == VOICE) { Talk.flip(getContext()); invalidate(); return; }
        if (id == HOME || id == WORK) { Guide.Place p = id == HOME ? home : work; if (p != null) g.plan(p); else set(id == HOME ? "home" : "work"); } else if (id == SETHOME || id == SETWORK) set(id == SETHOME ? "home" : "work");
        else if (id == HERE) { if (g.here == null) note = "Waiting for the GPS"; else pick(new Guide.Place(setting.equals("home") ? "Home" : setting.equals("work") ? "Work" : "Saved place", "Saved where the car stood", g.here.getLatitude(), g.here.getLongitude())); }
        else if (id >= RECENT && id < RECENT + 4) g.plan(recent.get(id - RECENT)); else if (id >= HIT && id < HIT + 5) pick(found.get(id - HIT));
        else if (id == FIND) { if (!moving) { typing = true; found.clear(); note = ""; } } else if (id == RUB) { if (!words.isEmpty()) words = words.substring(0, words.length() - 1); } else if (id == CLEAR) words = ""; else if (id == SPACE) { if (!words.isEmpty() && !words.endsWith(" ")) words += " "; } else if (id >= KEY) { if (words.length() < 48) words += (char) (id - KEY); }
        else if (id == SEARCH && words.trim().length() > 1) { typing = false; looking = true; note = ""; g.find(words.trim(), (l, bad) -> { looking = false; found = l; note = bad; invalidate(); }); }
        invalidate();
    }
    private void set(String k) { if (moving) return; setting = k; words = ""; typing = true; found.clear(); note = ""; }
    private void pick(Guide.Place p) { if (!setting.isEmpty()) { g.save(setting, p); setting = ""; found.clear(); note = ""; typing = false; fresh(); return; } found.clear(); note = ""; typing = false; g.plan(p); }

    // ---- drawing; every shape also says where it can be touched
    private void button(Canvas c, int id, float x, float y, float w, float hi, String s, float size, boolean strong) { Bar.piece(c, x, y, w, hi, hi / 3, strong ? pressed == id ? 0xFFFFD699 : Road.AMBER : pressed == id ? LIT : CARD); t.setTypeface(bold); t.setTextSize(size); t.setColor(strong ? INK : -1); c.drawText(s, x + w / 2 - t.measureText(s) / 2, y + hi / 2 + size * .36f, t); hit.put(id, new RectF(x, y, x + w, y + hi)); }
    private final Typeface bold = Typeface.create("sans-serif-medium", 0);
    private void row(Canvas c, int id, float x, float y, float w, Guide.Place p) { Bar.piece(c, x, y, w, 72, 20, pressed == id ? LIT : CARD); float d = g.far(p); String s = d < 0 ? "" : d < 1000 ? Math.round(d / 10) * 10 + " m" : d < 100000 ? Math.round(d / 100) / 10f + " km" : Math.round(d / 1000) + " km"; t.setTypeface(body); t.setTextSize(19); float sw = t.measureText(s); text(c, s, x + w - 20 - sw, y + 44, 19, SOFT, body, 200); text(c, p.name, x + 22, y + (p.where.isEmpty() ? 44 : 32), 23, -1, bold, w - 70 - sw); if (!p.where.isEmpty()) text(c, p.where, x + 22, y + 58, 17, SOFT, body, w - 70 - sw); hit.put(id, new RectF(x, y, x + w, y + 72)); }
    private void place(Canvas c, int id, int change, float x, String name, Guide.Place p) { Bar.piece(c, x, 184, 300, 110, 26, pressed == id ? LIT : CARD); text(c, name, x + 24, 232, 30, -1, bold, 160); text(c, p == null ? "Tap to set" : p.name.equals(name) || p.name.isEmpty() ? p.where : p.name, x + 24, 266, 18, SOFT, body, 252); hit.put(id, new RectF(x, 184, x + (p == null ? 300 : 196), 294)); if (p != null && !moving) { text(c, "Change", x + 214, 228, 17, pressed == change ? -1 : Road.AMBER, bold, 90); hit.put(change, new RectF(x + 204, 184, x + 300, 294)); } }
    @Override protected void onDraw(Canvas c) {
        c.scale(getWidth() / 1024f, getHeight() / 600f); hit.clear(); hit.put(CLOSE, new RectF(920, 8, 1016, 84)); cross(c, 960, 48); if (moving) typing = false;
        if (trip()) { route(c); return; } String title = setting.equals("home") ? "Where is home?" : setting.equals("work") ? "Where is work?" : !asks.isEmpty() && !found.isEmpty() ? asks : "Where to?"; text(c, title, 44, 60, 32, -1, head, 700);
        Bar.piece(c, 40, 92, 944, 66, 24, moving ? 0x12FFFFFF : typing ? 0x33FFFFFF : pressed == FIND ? LIT : 0x24FFFFFF); Bar.icon(c, Bar.FIND, 78, 125, 1.3f, moving ? 0x66FFFFFF : -1); text(c, moving ? "Searching opens again when you stop" : words.isEmpty() ? "Search for a place or road" : words, 112, 134, 25, words.isEmpty() || moving ? SOFT : -1, body, 760); if (!moving) hit.put(FIND, new RectF(40, 92, 890, 158)); if (typing && !words.isEmpty()) { Bar.icon(c, Bar.CLOSE, 946, 125, 1.2f, SOFT); hit.put(CLEAR, new RectF(900, 92, 984, 158)); }
        if (typing) { keys(c); return; } if (looking) { text(c, "Searching", 44, 220, 24, SOFT, body, 500); return; }
        if (!found.isEmpty() || !note.isEmpty()) { if (!note.isEmpty()) text(c, note, 44, 220, 24, SOFT, body, 900); for (int i = 0; i < found.size(); i++) row(c, HIT + i, 40, 176 + i * 80, 944, found.get(i)); return; }
        place(c, HOME, SETHOME, 40, "Home", home); place(c, WORK, SETWORK, 362, "Work", work); Bar.piece(c, 684, 184, 300, 110, 26, pressed == HERE ? LIT : CARD); text(c, "Save this spot", 708, 232, 26, -1, bold, 260); text(c, g.here == null ? "Waiting for the GPS" : "To come back here later", 708, 266, 18, SOFT, body, 260); hit.put(HERE, new RectF(684, 184, 984, 294));
        if (recent.isEmpty()) text(c, "Places you go to will show here", 44, 360, 21, SOFT, body, 900); else for (int i = 0; i < recent.size(); i++) row(c, RECENT + i, 40 + i % 2 * 482, 318 + i / 2 * 84, 462, recent.get(i));
        float bx = 984; for (int w : new int[]{Way.GOOGLE, Way.ORGANIC, Way.MAPPLS}) if (apps.contains(w)) { button(c, LOOK + w, bx - 118, 494, 118, 56, Way.NAMES[w], 19, false); bx -= 126; }
        String at = Post.address(); if (!at.isEmpty()) text(c, "Send to car from your iPhone: " + at, 44, 540, 18, SOFT, body, bx - 64); credit(c);
    }
    private void credit(Canvas c) { text(c, "Routes and places: OpenStreetMap contributors. Wrong road? openstreetmap.org/fixthemap", 44, 574, 15, 0x80FFFFFF, body, 940); }
    private void keys(Canvas c) {
        for (int r = 0; r < 4; r++) { String s = ROWS[r]; float w = 92, x = 512 - (s.length() * w + (r == 3 ? w * 1.6f : 0)) / 2, y = 176 + r * 82; for (int i = 0; i < s.length(); i++) { int id = KEY + s.charAt(i); Bar.piece(c, x + i * w + 4, y, w - 8, 72, 18, pressed == id ? 0x66FFFFFF : 0x21FFFFFF); String k = s.substring(i, i + 1).toUpperCase(Locale.ENGLISH); t.setTypeface(bold); t.setTextSize(28); t.setColor(-1); c.drawText(k, x + i * w + w / 2 - t.measureText(k) / 2, y + 46, t); hit.put(id, new RectF(x + i * w + 6, y + 10, x + i * w + w - 6, y + 62)); }
            if (r == 3) { float q = x + s.length() * w + 4; Bar.piece(c, q, y, w * 1.6f - 8, 72, 18, pressed == RUB ? 0x66FFFFFF : 0x33FFFFFF); Bar.icon(c, Bar.ERASE, q + w * .8f - 4, y + 36, 1.6f, -1); hit.put(RUB, new RectF(q + 2, y + 10, q + w * 1.6f - 10, y + 62)); } }
        button(c, HERE, 40, 508, 240, 74, setting.isEmpty() ? "Save this spot" : "Use this spot", 22, false); button(c, SPACE, 292, 508, 420, 74, "space", 20, false); button(c, SEARCH, 724, 508, 260, 74, "Search", 26, true);
    }
    private void route(Canvas c) {
        boolean going = g.state == Guide.GOING; Guide.Place p = g.to; if (p == null) return; text(c, g.state == Guide.ARRIVED ? "You have arrived" : going ? "On the way to" : "Route to", 44, 60, 24, SOFT, body, 500); text(c, p.name, 44, 128, 46, -1, head, 860); text(c, p.via.isEmpty() ? p.where : "Through " + p.via.size() + (p.via.size() == 1 ? " stop" : " stops") + " from your phone", 44, 164, 21, p.via.isEmpty() ? SOFT : Road.AMBER, body, 860);
        if (!going && g.state != Guide.ARRIVED && apps.size() > 1) { float x = 900 - apps.size() * 134; for (int w : apps) { button(c, WITH + w, x, 26, 126, 54, Way.NAMES[w], 20, w == g.with); x += 134; } }
        if (!going && g.with != Way.OWN) { float d = g.far(p); if (d >= 0) { text(c, (d < 1000 ? Math.round(d / 10) * 10 + " m" : d < 100000 ? Math.round(d / 100) / 10f + " km" : Math.round(d / 1000) + " km"), 44, 262, 60, Road.AMBER, head, 400); text(c, "in a straight line", 46, 296, 20, SOFT, body, 400); } text(c, "Opens in " + Way.NAMES[g.with] + (g.with == Way.MAPPLS ? "" : " Maps"), 44, 370, 28, -1, head, 900); text(c, Way.SAYS[g.with], 44, 406, 21, SOFT, body, 900); button(c, BACK, 40, 470, 300, 92, "Cancel", 27, false); button(c, GO, 356, 470, 628, 92, g.startsIn > 0 ? "Start (" + g.startsIn + ")" : "Start", 34, true); return; }
        if (g.route == null) { text(c, g.state == Guide.FAILED || !g.trouble.isEmpty() ? g.trouble : "Finding the way", 44, 260, 28, -1, body, 900); button(c, BACK, 40, 470, 300, 92, "Cancel", 27, false); if (g.state == Guide.FAILED) button(c, AGAIN, 356, 470, 628, 92, "Try again", 30, true); return; }
        float far = going ? g.route.togo() : g.route.length; int min = Math.max(1, Math.round((going ? g.left() : g.seconds) / 60f)); String s = far < 1000 ? Math.round(far / 10) * 10 + " m" : far < 100000 ? Math.round(far / 100) / 10f + " km" : Math.round(far / 1000) + " km"; text(c, s, 44, 262, 60, Road.AMBER, head, 400); t.setTypeface(head); t.setTextSize(60); float mx = Math.max(330, 84 + t.measureText(s)); String m = min < 60 ? min + " min" : min / 60 + " h " + min % 60 + " min"; text(c, m, mx, 262, 60, -1, head, 420); text(c, "rough, no live traffic", mx + 2, 296, 20, SOFT, body, 300);
        int n = 0; for (Route.Step k : g.route.steps) { if (going && k.at < g.route.pos - 6) continue; if (n == 3) break; int d = Math.round(k.at - (going ? g.route.pos : 0)); text(c, (d < 1000 ? Math.max(0, Math.round(d / 10f) * 10) + " m" : Math.round(d / 100f) / 10f + " km"), 44, 350 + n * 36, 21, SOFT, body, 120); text(c, k.say + (k.road.isEmpty() || k.way == Live.ARRIVE ? "" : ", " + k.road), 160, 350 + n * 36, 22, -1, body, 800); n++; }
        if (going) button(c, STOP, 40, 470, 944, 92, "Stop directions", 28, false); else { button(c, BACK, 40, 470, 300, 92, "Cancel", 27, false); button(c, GO, 356, 470, 628, 92, g.startsIn > 0 ? "Start (" + g.startsIn + ")" : "Start", 34, true); }
        if (g.with == Way.OWN) button(c, VOICE, 804, 214, 180, 58, Talk.failed() ? "No voice" : Talk.on(getContext()) ? "Voice on" : "Voice off", 20, Talk.on(getContext()) && !Talk.failed());
        if (!g.trouble.isEmpty()) text(c, g.trouble, 44, 452, 18, Road.AMBER, body, 900); else credit(c);
    }
}
