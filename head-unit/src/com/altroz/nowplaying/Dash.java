package com.altroz.nowplaying;

import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.MotionEvent;
import java.text.SimpleDateFormat;
import java.util.*;

/** The second desktop: an instrument screen with four faces and a set-up page. The engine's speed runs along a wide arc, like a horizon, with the road speed beneath it. Without an adapter it lives from GPS.
 *  The arc is two finished pictures, one dark and one lit; moving it only changes where the lit one is cut off, which costs the unit almost nothing. */
class Dash extends Base implements Part.Painter {
    static final int DRIVE = 0, TRIP = 1, HEALTH = 2, SPORT = 3, SETUP = 4; private static final String[] FACES = {"Drive", "Trip", "Health", "Sport"};
    static final int FACE = 801, FIND = 810, FORGET = 811, DEVICE = 820, PRICE = 830, LITRES = 832, FULL = 834, PART = 835, SERVICE = 836, SONG = 840, MIC = 841, CHECK = 842, RESET = 843, JOY = 844;
    private static final int BG = 0xFF0C0C0D, GROOVE = 0xFF272726, CARD = 0xFF19191A, INK = 0xFFF3EFE8, SOFT = 0xFFABA79F, AMBER = Road.AMBER, RED = 0xFFFF5244, GREEN = 0xFF86D6A4; private static final float R = 910, CX = 512, CY = 994, THICK = 30, SWEEP = 31.2f;
    private static final int HEAD = 0, BODY = 1, ARC = 2, NUMBER = 3; final Part[] parts = {new Part(getContext(), this, HEAD, 0, 0, 1024, 72, true), new Part(getContext(), this, BODY, 0, 72, 1024, 512, true), new Part(getContext(), this, ARC, 24, 78, 1000, 244, false), new Part(getContext(), this, NUMBER, 300, 172, 724, 404, true)};
    private final Typeface cond = Typeface.create("sans-serif-condensed", Typeface.BOLD), mid = Typeface.create("sans-serif-medium", 0), bold = Typeface.create("sans-serif", Typeface.BOLD), plain = Typeface.create("sans-serif", 0); private final Engine e = Obd.engine; private final SimpleDateFormat day = new SimpleDateFormat("d MMM", Locale.ENGLISH);
    int face; String speed = "–", clock = "", title = "", artist = "", heading = ""; Bitmap cover; boolean on, moving; Scene.Hands hands; private boolean shown; /** Home knows the song, the clock and the speed already. */ HomePanel from; private boolean held; void hold(boolean h) { held = h; if (!h) { refresh(); parts[ARC].invalidate(); } }
    private Bitmap dark, lit; private boolean engineArc; private float arc, goal; private long stepAt; private String headIs = "", bodyIs = "", numberIs = ""; private long bodyAt;

    Dash(Context c, Tap tap) { super(c, tap); setBackgroundColor(BG); face = Math.min(SPORT, Prefs.num(c, "dashFace", 0)); }
    @Override protected void onDraw(Canvas c) { }
    void show(boolean s) { shown = s; Obd.eager(s && face != SETUP); e.timing = s && face == SPORT; if (s) { bodyAt = 0; refresh(); } else pair.stop(); }
    /** Out of sight but about to be seen: its figures are brought up to date once. */
    void peek() { if (shown || held) return; bodyAt = 0; shown = true; refresh(); shown = false; removeCallbacks(late); arc = goal; }
    void face(int f) { if (f == face) return; face = f; if (f != SETUP) Prefs.num(getContext(), "dashFace", f, true); if (f != SETUP) pair.stop(); show(shown); }
    void redraw() { headIs = bodyIs = numberIs = ""; bodyAt = 0; for (Part q : parts) q.invalidate(); }

    // ---- what changed? Each part is drawn again only when its own words did.
    private boolean live() { return linked() && Engine.has(e.rpm); } private boolean linked() { return Obd.state == Obd.LIVE || Obd.state == Obd.SILENT; }
    private final Runnable late = this::refresh;
    void refresh() {
        if (!shown || held) return; if (from != null) { title = from.name.isEmpty() ? from.title : from.name; artist = from.name.isEmpty() ? from.artist : from.by; cover = from.cover; on = from.on; clock = from.clock; speed = from.speed; heading = from.heading; } long now = SystemClock.elapsedRealtime(); boolean g = live(); if (g != engineArc) { engineArc = g; dark = lit = null; arc = 0; bodyIs = ""; }
        float v = Obd.fresh() ? e.kmh : digits(speed) ? Integer.parseInt(speed) : 0, to = g ? e.rpm / e.scale() : v / 160; to = Math.max(0, Math.min(1, to)); if (Math.abs(to - goal) > .0008f) { goal = to; if (face == DRIVE) parts[ARC].invalidate(); }
        int want = face == DRIVE ? VISIBLE : INVISIBLE; for (int i : new int[]{ARC, NUMBER}) if (parts[i].getVisibility() != want) parts[i].setVisibility(want);
        String s = speed + hint() + e.gear() + g; if (!s.equals(numberIs)) { numberIs = s; parts[NUMBER].invalidate(); } s = face + clock + Obd.state + (face == DRIVE ? "" : speed) + Weather.degrees + Drives.trouble(); if (!s.equals(headIs)) { headIs = s; parts[HEAD].invalidate(); }
        long pace = face == SPORT ? 120 : 450; if (now - bodyAt >= pace) { s = body(); if (!s.equals(bodyIs)) { bodyIs = s; bodyAt = now; parts[BODY].invalidate(); } } removeCallbacks(late); postDelayed(late, face == SPORT && e.race == Engine.GOING ? 120 : 1000);
    }
    private static boolean digits(String s) { return !s.isEmpty() && Character.isDigit(s.charAt(0)); }
    private String body() {
        String s = face + "|" + Obd.state + title + artist + on + (cover == null ? 0 : cover.hashCode()) + engineArc;
        if (face == DRIVE) return s + now() + average() + range() + km(e.metres) + rupees(e.litres) + degrees() + volts() + heading + Math.round(e.top) + coldEnd() + minutes(); if (face == TRIP) return s + moving + km(e.metres) + average() + rupees(e.litres) + e.score() + Drives.all.size() + minutes() + Math.round(e.top);
        if (face == HEALTH) return s + Obd.faults + Obd.maybe + Obd.scanned + degrees() + volts() + e.battery(SystemClock.elapsedRealtime()) + mix() + Math.round(Drives.service() / 10); if (face == SPORT) return s + e.race + Math.round(e.throttle) + Math.round(e.load) + Math.round(e.map / 2) + Math.round(e.pull * 4) + lights() + timer() + speed + e.best60 + e.best100;
        return s + Obd.name + found.size() + pair.said + Drives.price() + litres + Drives.service() + Drives.left() + e.correction + Obd.perSecond;
    }

    // ---- words and figures
    private static String km(float m) { return m < 99950 ? String.format(Locale.ENGLISH, "%.1f", m / 1000) : "" + Math.round(m / 1000); } private static String one(float f) { return Engine.has(f) ? String.format(Locale.ENGLISH, "%.1f", f) : "–"; }
    private String now() { float m = e.mileage(); return !Engine.has(m) ? "–" : m >= 40 ? "40+" : one(m); } private String average() { return one(e.average()); } private String rupees(float l) { return Engine.has(e.average()) || l > .05f ? "₹" + String.format(Locale.ENGLISH, "%,d", Math.round(Drives.cost(l))) : "–"; }
    private String range() { float r = Drives.range(); return Engine.has(r) ? "" + (r < 60 ? Math.round(r / 5) * 5 : Math.round(r / 10) * 10) : "–"; } private String degrees() { return Engine.has(e.coolant) ? Math.round(e.coolant) + "°" : "–"; } private String volts() { return one(Engine.has(e.volts) ? e.volts : face == HEALTH ? e.restVolts() : Float.NaN); }
    private String minutes() { long m = e.seconds / 60; return m < 60 ? m + " min" : m / 60 + " h " + m % 60 + " min"; } private int mean() { return e.seconds < 60 ? -1 : Math.round(e.metres / e.seconds * 3.6f); }
    private String mix() { float t = e.trimLong; return !Engine.has(t) ? "" : Math.abs(t) <= 10 ? "Normal" : t > 0 ? "A little lean" : "A little rich"; }
    private int hint() { return live() ? e.hot() ? 9 : e.advice : 0; }
    /** While the engine is cold, the end of the arc stays marked and gives way as it warms up. */
    private float coldEnd() { return !live() || !Engine.has(e.coolant) || e.coolant >= 75 ? 1 : Math.round(Math.max(.42f, .42f + (e.coolant - 20) / 55 * (e.redline() / e.scale() - .42f)) * 50) / 50f; }
    private void word(Canvas c, String s, float x, float y, float size, int col, Typeface f) { text(c, s, x, y, size, col, f, 1000); } private void ends(Canvas c, String s, float x, float y, float size, int col, Typeface f) { t.setTypeface(f); t.setTextSize(size); word(c, s, x - t.measureText(s), y, size, col, f); } private void middle(Canvas c, String s, float x, float y, float size, int col, Typeface f) { t.setTypeface(f); t.setTextSize(size); word(c, s, x - t.measureText(s) / 2, y, size, col, f); } private float wide(String s, float size, Typeface f) { t.setTypeface(f); t.setTextSize(size); return t.measureText(s); }
    /** A big figure with its unit after it. Returns where it ends. */
    private float figure(Canvas c, String v, String unit, float x, float y, float size, int col) { word(c, v, x, y, size, col, cond); float q = x + wide(v, size, cond); if (!unit.isEmpty()) { word(c, unit, q + size * .14f, y, Math.max(17, size * .36f), SOFT, mid); q += size * .14f + wide(unit, Math.max(17, size * .36f), mid); } return q; }
    private void small(Canvas c, String label, String v, String unit, float x, int col) { word(c, label, x, 449, 17.5f, SOFT, mid); figure(c, v, unit, x, 487, 34, col); }

    // ---- the arc
    private static float a(float part) { return (float) Math.toRadians(-SWEEP + 2 * SWEEP * part); } private static float ax(float part, float r) { return CX + r * (float) Math.sin(a(part)); } private static float ay(float part, float r) { return CY - r * (float) Math.cos(a(part)); }
    private Bitmap paintArc(boolean bright) {
        Bitmap b = Bitmap.createBitmap(976, 166, Bitmap.Config.ARGB_8888); Canvas c = new Canvas(b); c.translate(-24, -78); Paint k = new Paint(Paint.ANTI_ALIAS_FLAG); k.setStyle(Paint.Style.STROKE); k.setStrokeWidth(THICK); RectF o = new RectF(CX - R + THICK / 2, CY - R + THICK / 2, CX + R - THICK / 2, CY + R - THICK / 2); float red = engineArc ? e.redline() / e.scale() : 1; int[] col = bright ? new int[]{0xFFD98A2B, AMBER, 0xFFFFD796} : new int[]{GROOVE, GROOVE, GROOVE};
        k.setShader(new LinearGradient(24, 0, ax(red, R), 0, col, null, Shader.TileMode.CLAMP)); c.drawArc(o, -90 - SWEEP, 2 * SWEEP * red, false, k); k.setShader(null); if (red < 1) { k.setColor(bright ? RED : 0xFF55231E); c.drawArc(o, -90 - SWEEP + 2 * SWEEP * red + .25f, 2 * SWEEP * (1 - red) - .25f, false, k); }
        // Fine cuts, as on a watch bezel, make the movement readable at a glance.
        k.setColor(BG); k.setStrokeWidth(2); int n = engineArc ? (int) (e.scale() / 250) : 32; for (int i = 1; i < n; i++) { float f = i / (float) n; boolean big = engineArc ? i % 4 == 0 : i % 4 == 0; c.drawLine(ax(f, R + 1), ay(f, R + 1), ax(f, R - (big ? THICK + 1 : 9)), ay(f, R - (big ? THICK + 1 : 9)), k); }
        Bitmap h = b.copy(Bitmap.Config.HARDWARE, false); if (h == null) return b; b.recycle(); return h;
    }
    private void arc(Canvas c) {
        if (lit == null) lit = paintArc(true); long ms = SystemClock.uptimeMillis(); float dt = Math.min(.05f, (ms - stepAt) / 1000f); stepAt = ms; arc += (goal - arc) * (1 - (float) Math.exp(-dt * 11)); if (Math.abs(goal - arc) < .0012f) arc = goal; else if (!held && shown) parts[ARC].postInvalidateOnAnimation(); if (arc <= .002f) return;
        float x = ax(arc, R - THICK / 2); p.setShader(null); p.setColor(-1); c.save(); c.clipRect(24, 78, x, 244); c.drawBitmap(lit, 24, 78, p); c.restore(); float in = ax(arc, R - THICK - 8), out = ax(arc, R + 5); p.setColor(INK); p.setStrokeWidth(5); p.setStrokeCap(Paint.Cap.ROUND); c.drawLine(in, ay(arc, R - THICK - 8), out, ay(arc, R + 5), p);
    }

    @Override public void paint(int id, Canvas c) { if (id == ARC) arc(c); else if (id == NUMBER) number(c); else if (id == HEAD) head(c); else if (face == DRIVE) drive(c); else if (face == TRIP) trip(c); else if (face == HEALTH) health(c); else if (face == SPORT) sport(c); else setup(c); }
    private void zone(int id, float x, float y, float w, float h) { hit.put(id, new RectF(x, y, x + w, y + h)); }

    private void head(Canvas c) {
        float x = 28; for (int i = 0; i < 4; i++) { float w = wide(FACES[i], 21, bold) + 30; boolean me = face == i; if (me || pressed == FACE + i) box(c, x, 15, w, 42, 21, me ? 0xFF2B2926 : 0x14FFFFFF); word(c, FACES[i], x + 15, 43.5f, 21, me ? AMBER : 0xFFD0CCC5, bold); if (i == HEALTH && Drives.trouble()) { p.setColor(RED); c.drawCircle(x + w - 9, 23, 5, p); } x += w + 2; }
        if (face == SETUP) box(c, x, 15, 50, 42, 21, 0xFF2B2926); Bar.icon(c, Bar.GEAR, x + 25, 36, 1.35f, face == SETUP ? AMBER : 0xFFD0CCC5); p.setStyle(Paint.Style.FILL); p.setColor(Obd.state == Obd.LIVE ? GREEN : Obd.state == Obd.SILENT ? AMBER : 0xFF6A675F); c.drawCircle(x + 41, 23, 4.5f, p);
        float r = 990; ends(c, clock, r, 45, 24, INK, bold); r -= wide(clock, 24, bold) + 20; if (face != DRIVE) { ends(c, "km/h", r, 45, 18, SOFT, mid); r -= wide("km/h", 18, mid) + 7; ends(c, speed, r, 45, 36, AMBER, cond); } else if (!Weather.degrees.isEmpty()) ends(c, Weather.degrees, r, 45, 24, SOFT, mid);
    }
    private void heads() { float x = 28; for (int i = 0; i < 4; i++) { float w = wide(FACES[i], 21, bold) + 30; zone(FACE + i, x - 1, 8, w + 2, 56); x += w + 2; } zone(FACE + SETUP, x, 8, 60, 56); }
    /** Touch places follow the face that is open. */
    private void places() {
        hit.clear(); heads(); if (face == DRIVE) { zone(SONG, 36, 422, 330, 84); zone(MIC, 926, 428, 90, 78); if (!linked()) zone(FACE + 10, 690, 250, 310, 130); } else if (face == TRIP && !moving) zone(JOY, 372, 84, 134, 74); else if (face == HEALTH) { zone(CHECK, 40, 440, 230, 60); zone(SERVICE + 10, 560, 408, 430, 70); } else if (face == SPORT) zone(RESET, 44, 440, 220, 60);
        else if (face == SETUP) { zone(FIND, 40, 430, 210, 62); zone(FORGET, 262, 430, 190, 62); for (int i = 0; i < Math.min(4, found.size()); i++) zone(DEVICE + i, 40, 176 + i * 60, 430, 58); for (int i = 0; i < 2; i++) { zone(PRICE + i, 836 + i * 78, 96, 74, 62); zone(LITRES + i, 836 + i * 78, 182, 74, 62); zone(SERVICE + i, 836 + i * 78, 354, 74, 62); } zone(FULL, 536, 262, 220, 62); zone(PART, 768, 262, 222, 62); }
    }

    private void number(Canvas c) {
        float size = speed.length() > 2 ? 178 : 196; middle(c, speed, CX, 350, size, INK, cond); int h = hint(), g = e.gear(); String s = h == 9 ? "Too hot, stop safely" : h == Engine.UP ? "Shift up" : h == Engine.DOWN ? "Shift down" : h == Engine.COLD ? "Go easy, still cold" : "km/h"; int col = h == 9 ? RED : h == 0 ? SOFT : AMBER; float w = wide(s, 24, bold); boolean arrow = Math.abs(h) == 1; middle(c, s, CX + (arrow ? 15 : 0), 392, 24, col, h == 0 ? mid : bold);
        if (arrow) { float x = CX - w / 2 - 12; path.reset(); path.moveTo(x - 10, 384 + (h > 0 ? 4 : -4) - 0); path.lineTo(x, 384 - 8 * h); path.lineTo(x + 10, 384 + (h > 0 ? 4 : -4)); path.close(); p.setColor(AMBER); c.drawPath(path, p); }
        if (live() && g > 0) { box(c, 656, 292, 56, 60, 16, 0xFF24231F); middle(c, "" + g, 684, 338, 44, AMBER, cond); }
    }
    private void song(Canvas c) {
        if (pressed == SONG) box(c, 34, 420, 336, 86, 20, 0x14FFFFFF); if (cover != null) crop(c, cover, 44, 430, 66, 66, 12); else { box(c, 44, 430, 66, 66, 12, CARD); Bar.icon(c, Bar.DISC, 77, 463, 1.6f, SOFT); } boolean none = title.isEmpty(); text(c, none ? "Nothing playing" : title, 124, 460, 23, INK, bold, 238); text(c, none ? "Tap for Music" : artist, 124, 487, 18.5f, SOFT, mid, 238);
    }
    private void range(Canvas c) { float l = Drives.left(); ends(c, "Range", 980, 280, 18.5f, SOFT, mid); String r = range(); float u = wide("km", 19.5f, mid); ends(c, "km", 980, 334, 19.5f, SOFT, mid); ends(c, r, 980 - u - 8, 334, 54, INK, cond); box(c, 754, 348, 226, 9, 4.5f, GROOVE); if (Engine.has(l)) { float f = Math.min(1, l / Drives.TANK); box(c, 754, 348, Math.max(9, 226 * f), 9, 4.5f, f < .15f ? RED : AMBER); ends(c, (Drives.guessed() ? "about " : "") + Math.round(l) + " litres left", 980, 388, 19, SOFT, mid); } else ends(c, "Tell it when you fill up", 980, 388, 18.5f, SOFT, mid); }
    private void drive(Canvas c) {
        if (dark == null) dark = paintArc(false); p.setColor(-1); p.setShader(null); c.drawBitmap(dark, 24, 78, p); float cold = coldEnd(); int n = engineArc ? (int) (e.scale() / 1000) : 8; for (int i = 1; i < n; i++) { float f = i / (float) n; float r = R - THICK - 27; String s = engineArc ? "" + i : "" + i * 20; middle(c, s, ax(f, r), ay(f, r) + 7, 20, engineArc && f >= e.redline() / e.scale() ? RED : SOFT, mid); }
        if (cold < 1) { p.setColor(0xFF6FA8C9); for (float f = cold; f < e.redline() / e.scale(); f += .012f) c.drawCircle(ax(f, R + 8), ay(f, R + 8), 2.2f, p); }
        if (linked()) {
            word(c, "Mileage now", 44, 280, 18.5f, SOFT, mid); figure(c, now(), "km/l", 44, 334, 54, INK); float m = e.mileage(), av = e.average(); box(c, 44, 348, 226, 9, 4.5f, GROOVE); if (Engine.has(m)) box(c, 44, 348, Math.max(9, 226 * Math.min(1, m / 30)), 9, 4.5f, m >= (Engine.has(av) ? av : 15) ? GREEN : AMBER); if (Engine.has(av)) { box(c, 42 + 226 * Math.min(1, av / 30), 343, 4, 19, 2, INK); word(c, average() + " average", 44, 388, 19, SOFT, mid); }
            range(c); small(c, "This drive", km(e.metres), "km", 392, INK); small(c, "Fuel cost", rupees(e.litres), "", 522, INK); small(c, "Engine", degrees(), "", 662, e.hot() ? RED : e.cold() ? 0xFF8FC3E0 : INK); int b = e.battery(SystemClock.elapsedRealtime()); small(c, "Battery", volts(), "V", 774, b == Engine.NOT_CHARGING ? RED : e.running() ? INK : b == Engine.WEAK ? RED : b == Engine.FAIR ? AMBER : INK);
        } else {
            int v = mean(); word(c, "Average speed", 44, 280, 18.5f, SOFT, mid); figure(c, v < 0 ? "–" : "" + v, "km/h", 44, 334, 54, INK); word(c, "Top speed " + (e.top < 3 ? "–" : Math.round(e.top)), 44, 372, 19, SOFT, mid);
            if (Drives.tankSet() && Obd.state != Obd.SEEKING) range(c); else { box(c, 716, 256, 264, 118, 22, pressed == FACE + 10 ? 0xFF2B2926 : CARD); Bar.icon(c, Bar.CAR, 752, 296, 1.5f, AMBER); word(c, Obd.state == Obd.NONE ? "Connect adapter" : Obd.state == Obd.SEEKING ? "Looking for it" : "Adapter not found", 780, 303, 21, INK, bold); word(c, "Mileage, engine and", 736, 335, 17.5f, SOFT, mid); word(c, "fuel cost show here", 736, 357, 17.5f, SOFT, mid); }
            small(c, "This drive", km(e.metres), "km", 392, INK); small(c, "Driving time", minutes(), "", 542, INK); small(c, "Direction", heading.isEmpty() ? "–" : heading, "", 762, INK);
        }
        song(c); p.setColor(pressed == MIC ? AMBER : 0xFF26241F); c.drawCircle(971, 467, 31, p); Bar.icon(c, Bar.MIC, 971, 467, 1.45f, pressed == MIC ? 0xFF170D08 : INK);
    }

    private void trip(Canvas c) {
        word(c, "This drive", 44, 116, 20, SOFT, mid); figure(c, km(e.metres), "km", 44, 200, 92, INK); int v = mean(); word(c, minutes() + (v < 0 ? "" : ",  " + v + " km/h on average") + (e.top < 3 ? "" : ",  top " + Math.round(e.top)), 44, 236, 19.5f, SOFT, mid);
        word(c, "Mileage", 44, 292, 18.5f, SOFT, mid); figure(c, average(), "km/l", 44, 342, 50, INK); word(c, "Fuel cost", 268, 292, 18.5f, SOFT, mid); figure(c, rupees(e.litres), "", 268, 342, 50, INK);
        int s = e.score(); box(c, 40, 372, 452, 122, 22, CARD); word(c, "Smooth driving", 60, 408, 18.5f, SOFT, mid); String z = s < 0 ? "–" : "" + s; word(c, z, 60, 470, 62, s < 0 ? SOFT : s >= 85 ? GREEN : s >= 65 ? AMBER : RED, cond); float x = 82 + wide(z, 62, cond); word(c, s < 0 ? "Shows after two kilometres" : e.tip(), x, 446, 20, INK, bold); word(c, s < 0 ? "" : e.hardGo + " hard starts, " + e.hardStop + " hard stops", x, 473, 18, SOFT, mid);
        if (!moving) { box(c, 386, 92, 106, 56, 28, pressed == JOY ? 0xFF3A3731 : 0xFF2B2926); middle(c, "Joy", 439, 129, 24, GREEN, bold); }
        // The last twelve drives
        List<Drives.One> l = Drives.all; int n = Math.min(12, l.size()); boolean fuel = false; for (int i = l.size() - n; i < l.size(); i++) if (Engine.has(l.get(i).mileage())) fuel = true; word(c, n == 0 ? "Your drives" : fuel ? "Mileage of your last drives" : "Length of your last drives", 556, 116, 20, SOFT, mid);
        if (n == 0) { box(c, 556, 136, 428, 190, 22, CARD); middle(c, "Each drive is kept here", 770, 226, 22, INK, bold); middle(c, "after ten minutes parked", 770, 254, 19, SOFT, mid); }
        else { float max = 0; for (int i = l.size() - n; i < l.size(); i++) { float q = fuel ? l.get(i).mileage() : l.get(i).km; if (Engine.has(q)) max = Math.max(max, q); } float w = 428f / 12, base = 296; for (int i = 0; i < n; i++) { Drives.One o = l.get(l.size() - n + i); float q = fuel ? o.mileage() : o.km, bx = 984 - (n - i) * w; boolean last = i == n - 1; if (!Engine.has(q)) { box(c, bx + 5, base - 4, w - 10, 4, 2, GROOVE); continue; } float h = Math.max(8, 128 * q / max); box(c, bx + 4, base - h, w - 8, h, 7, last ? AMBER : 0xFF5E4C2C); if (last || q == max) middle(c, one(q), bx + w / 2, base - h - 9, 18, last ? AMBER : SOFT, bold); }
            word(c, day.format(new Date(l.get(l.size() - n).at)), 984 - n * w + 4, 322, 17.5f, SOFT, mid); if (n > 3) ends(c, day.format(new Date(l.get(l.size() - 1).at)), 980, 322, 17.5f, SOFT, mid); }
        for (int i = 0; i < 2; i++) { float[] q = Drives.since(i == 0 ? Drives.monday() : Drives.first()); float y = 372 + i * 64; box(c, 552, y, 432, 58, 18, CARD); word(c, i == 0 ? "This week" : "This month", 572, y + 36, 19, SOFT, mid); word(c, Math.round(q[0]) + " km", 710, y + 38, 26, INK, cond); ends(c, q[1] < .05f ? Math.round(q[3]) + (q[3] == 1 ? " drive" : " drives") : "₹" + String.format(Locale.ENGLISH, "%,d", Math.round(q[2])), 964, y + 38, 26, INK, cond); }
    }

    private void health(Canvas c) {
        List<String> f = Obd.faults; boolean known = Obd.scanned; int worst = 0; for (String q : f) worst = Math.max(worst, Faults.level(q)); if (e.hot()) worst = 2; boolean bad = !f.isEmpty() || e.hot(); int col = !known ? 0xFF6A675F : bad ? worst == 2 ? RED : AMBER : GREEN; p.setStyle(Paint.Style.FILL); p.setColor(col); c.drawCircle(84, 134, 38, p); if (known && !bad) Bar.icon(c, Bar.TICK, 84, 134, 2.6f, 0xFF0F1A13); else middle(c, known ? "!" : "?", 84, 153, 54, 0xFF17120A, cond);
        word(c, !known ? "Not checked yet" : e.hot() ? "Engine too hot" : bad ? f.size() == 1 ? "One thing to look at" : f.size() + " things to look at" : "Everything looks fine", 142, 130, 32, INK, bold); word(c, !known ? linked() ? Obd.state == Obd.SILENT ? "Switch the ignition on" : "Checking the car now" : "Needs the adapter" : bad ? "Faults the car has stored" : "No faults stored in the car", 142, 160, 19, SOFT, mid);
        float y = 194; int n = 0; for (String q : f) { if (n++ == 3) break; int k = Faults.level(q); box(c, 40, y, 480, 74, 18, CARD); box(c, 40, y + 16, 5, 42, 2.5f, k == 2 ? RED : k == 1 ? AMBER : GREEN); text(c, Faults.title(q), 62, y + 32, 21.5f, INK, bold, 370); text(c, Faults.advice(q), 62, y + 59, 18, SOFT, mid, 440); ends(c, q, 502, y + 32, 17.5f, SOFT, mid); y += 80; }
        if (known && f.isEmpty()) { box(c, 40, y, 480, 112, 18, CARD); List<String> m = Obd.maybe; word(c, m.isEmpty() ? "Nothing on the way either" : "Keep an eye on this", 62, y + 42, 21.5f, INK, bold); text(c, m.isEmpty() ? "No faults waiting to be confirmed" : Faults.title(m.get(0)) + " (" + m.get(0) + ")", 62, y + 72, 18.5f, SOFT, mid, 440); if (e.sinceClear > 0) word(c, String.format(Locale.ENGLISH, "%,d", e.sinceClear) + " km since faults were last cleared", 62, y + 98, 17.5f, SOFT, mid); }
        box(c, 40, 442, 220, 56, 28, pressed == CHECK ? 0xFF3A3731 : 0xFF2B2926); middle(c, linked() ? "Check again" : "Connect adapter", 150, 477, 20, AMBER, bold); if (f.size() > 3) word(c, "and " + (f.size() - 3) + " more", 280, 477, 19, SOFT, mid);
        int b = e.battery(SystemClock.elapsedRealtime()); String[] was = {"No reading yet", "Healthy", "Getting weaker", "Weak, have it tested", "Not charging"}; row(c, 0, "Battery", was[b], volts() + " V", b == 0 ? SOFT : b == 1 ? GREEN : b == 2 ? AMBER : RED);
        boolean h = Engine.has(e.coolant); row(c, 1, "Engine temperature", !h ? "No reading yet" : e.hot() ? "Too hot" : e.coolant < 60 ? "Warming up" : "Normal", degrees(), !h ? SOFT : e.hot() ? RED : GREEN); String x = mix(); row(c, 2, "Fuel and air", x.isEmpty() ? "No reading yet" : x, Engine.has(e.trimLong) ? (e.trimLong > 0 ? "+" : "") + Math.round(e.trimLong) + "%" : "–", x.isEmpty() ? SOFT : x.equals("Normal") ? GREEN : AMBER);
        float s = Drives.service(); boolean set = Engine.has(s); row(c, 4, "Next service", !set ? "Tap to set it" : s <= 0 ? "Due now" : s < 500 ? "Book it soon" : "Counted as you drive", set ? String.format(Locale.ENGLISH, "%,d", Math.round(Math.max(0, s) / 10) * 10) + " km" : "–", !set ? SOFT : s < 500 ? AMBER : GREEN); float o = Drives.left(); row(c, 3, "Fuel", !Engine.has(o) ? "Tell it when you fill up" : Drives.guessed() ? "Counted from your last fill" : "From the car's own gauge", Engine.has(o) ? Math.round(o) + " l" : "–", !Engine.has(o) ? SOFT : o < 5 ? RED : GREEN);
    }
    private void row(Canvas c, int i, String name, String note, String v, int col) { float y = 88 + i * 84; box(c, 552, y, 432, 76, 18, CARD); p.setColor(col); c.drawCircle(576, y + 38, 6, p); word(c, name, 598, y + 33, 21, INK, bold); word(c, note, 598, y + 59, 18, SOFT, mid); ends(c, v, 964, y + 48, 30, INK, cond); }

    /** How many of the twelve shift lights burn; past ten they turn red. */
    private int lights() { if (!live()) return 0; float f = (e.rpm / e.redline() - .5f) / .5f; return Math.max(0, Math.min(12, Math.round(f * 12))); }
    private String timer() { int r = e.race; if (r == Engine.GOING && !Engine.has(e.to100)) return one(Math.max(0, SystemClock.elapsedRealtime() - e.goAt) / 1000f); return Engine.has(e.to100) ? one(e.to100) : Engine.has(e.to60) ? one(e.to60) : "0.0"; }
    private void sport(Canvas c) {
        int n = lights(); for (int i = 0; i < 12; i++) box(c, 44 + i * 78.7f, 90, 70, 20, 10, i < n ? i >= 10 ? RED : i >= 7 ? AMBER : GREEN : GROOVE);
        int r = e.race; String[] say = {"Stop the car to get ready", "Ready, go when it's safe", "Going", "Done"}; boolean ready = linked() || r != Engine.REST; middle(c, timer(), CX, 318, 170, r == Engine.READY ? GREEN : INK, cond); middle(c, "seconds", CX, 354, 21, SOFT, mid); middle(c, say[r], CX, 396, 25, r == Engine.READY ? GREEN : r == Engine.GOING ? AMBER : INK, bold); middle(c, "Only on a closed road", CX, 484, 18.5f, SOFT, mid);
        for (int i = 0; i < 2; i++) { float y = 152 + i * 134; word(c, i == 0 ? "0 to 60" : "0 to 100", 44, y + 18, 19.5f, SOFT, mid); float now = i == 0 ? e.to60 : e.to100, best = i == 0 ? e.best60 : e.best100; figure(c, one(now), "s", 44, y + 72, 54, INK); word(c, Engine.has(best) ? "Best " + one(best) : "No best time yet", 44, y + 100, 18.5f, Engine.has(best) ? AMBER : SOFT, mid); }
        box(c, 44, 442, 212, 56, 28, pressed == RESET ? 0xFF3A3731 : 0xFF2B2926); middle(c, "Clear best times", 150, 477, 19.5f, AMBER, bold);
        boolean turbo = Engine.has(e.map) && e.map > 118 || turboSeen; if (turbo) turboSeen = true; float base = Engine.has(e.baro) ? e.baro : 100; meter(c, 0, "Pedal", Engine.has(e.throttle) ? Math.round(e.throttle) + "%" : "–", e.throttle / 100); meter(c, 1, "Engine effort", Engine.has(e.load) ? Math.round(e.load) + "%" : "–", e.load / 100); if (turbo) meter(c, 2, "Turbo", one(Math.max(0, e.map - base) / 100) + " bar", (e.map - base) / 120); else meter(c, 2, "Air pulled in", Engine.has(e.map) ? Math.round(e.map) + " kPa" : "–", e.map / 105); float g = e.pull / 9.81f; meter(c, 3, g < -.03f ? "Slowing" : "Pull", String.format(Locale.ENGLISH, "%.2f g", Math.abs(g)), Math.abs(g) / .5f);
    }
    private boolean turboSeen; private void meter(Canvas c, int i, String name, String v, float f) { float y = 152 + i * 82; word(c, name, 736, y + 18, 19.5f, SOFT, mid); ends(c, v, 980, y + 20, 27, INK, cond); box(c, 736, y + 34, 244, 14, 7, GROOVE); if (Engine.has(f) && f > .02f) box(c, 736, y + 34, Math.max(14, 244 * Math.min(1, f)), 14, 7, AMBER); }

    // ---- set-up: the adapter on the left, money and service on the right
    float litres = 20; final List<String[]> found = new ArrayList<>(); final Pair pair = new Pair(this);
    private void setup(Canvas c) {
        String[] s = {"No adapter yet", "Looking for it", "Not in reach", "Ready, ignition is off", "Connected to the car"}; word(c, "Adapter", 44, 116, 20, SOFT, mid); text(c, s[Obd.state], 44, 148, 27, Obd.state == Obd.LIVE ? GREEN : INK, bold, 430); String sub = !pair.said.isEmpty() ? pair.said : Obd.state == Obd.NONE ? "Plug it in, switch the ignition on," : Obd.name + (Obd.state == Obd.LIVE ? ",  " + Obd.perSecond + " readings a second" : "");
        if (found.isEmpty()) { text(c, sub, 44, 184, 19, SOFT, mid, 440); if (Obd.state == Obd.NONE && pair.said.isEmpty()) word(c, "then tap Find.", 44, 210, 19, SOFT, mid); box(c, 40, 252, 440, 152, 20, CARD); word(c, "It only reads", 62, 290, 20, INK, bold); word(c, "The app never changes anything in the", 62, 320, 18, SOFT, mid); word(c, "car and never clears a fault. Unplug the", 62, 346, 18, SOFT, mid); word(c, "adapter if the car will stand for days.", 62, 372, 18, SOFT, mid); }
        else for (int i = 0; i < Math.min(4, found.size()); i++) { String[] d = found.get(i); float y = 176 + i * 60; box(c, 40, y, 440, 54, 16, pressed == DEVICE + i ? 0xFF3A3731 : CARD); text(c, d[1], 60, y + 35, 21, INK, bold, 260); ends(c, Elm.likely(d[1]) ? "Looks right" : "Tap to use", 462, y + 34, 17.5f, Elm.likely(d[1]) ? GREEN : SOFT, mid); }
        pill(c, FIND, pair.busy ? "Stop" : "Find", 44, 434, 200); if (Obd.address() != null) pill(c, FORGET, "Forget it", 262, 434, 200); else if (found.isEmpty() && pair.said.isEmpty() && !linked()) word(c, "Pairing code 1234", 262, 470, 18.5f, SOFT, mid);
        line(c, 88, "Petrol price", "₹" + String.format(Locale.ENGLISH, "%.1f", Drives.price()) + " a litre", PRICE); line(c, 174, "Filled up", one(litres) + " litres", LITRES); pill(c, FULL, "To the brim", 540, 266, 212); pill(c, PART, "Only partly", 772, 266, 212);
        float k = Drives.service(); line(c, 346, "Next service in", Engine.has(k) ? String.format(Locale.ENGLISH, "%,d km", Math.round(k / 10) * 10) : "Not set", SERVICE); int fix = Math.round((e.correction - 1) * 100); float gave = Drives.lastTank(); if (Engine.has(gave)) { word(c, "Your last tank gave " + one(gave) + " km/l", 540, 456, 19, INK, bold); word(c, fix == 0 ? "From the pump and the distance" : "Mileage corrected by " + (fix > 0 ? "+" : "") + fix + "%", 540, 482, 18, SOFT, mid); } else { word(c, "Fill to the brim twice in a row and it", 540, 456, 18, SOFT, mid); word(c, "learns your real mileage", 540, 482, 18, SOFT, mid); }
    }
    private void pill(Canvas c, int id, String s, float x, float y, float w) { box(c, x, y, w, 54, 27, pressed == id ? 0xFF3A3731 : 0xFF2B2926); middle(c, s, x + w / 2, y + 34.5f, 20, AMBER, bold); }
    private void line(Canvas c, float y, String name, String v, int id) { box(c, 536, y, 448, 78, 20, CARD); word(c, name, 556, y + 32, 18.5f, SOFT, mid); word(c, v, 556, y + 62, 26, INK, cond); for (int i = 0; i < 2; i++) { float x = 836 + i * 78; box(c, x, y + 12, 66, 54, 16, pressed == id + i ? 0xFF4A463E : 0xFF2B2926); p.setColor(AMBER); c.drawRect(x + 23, y + 37.5f, x + 43, y + 40.5f, p); if (i == 1) c.drawRect(x + 31.5f, y + 29, x + 34.5f, y + 49, p); } }

    // ---- touch: the same hands as on every screen. Up and down for volume, sideways for the song, two taps to pause.
    private final Slide slide = new Slide(); private int was;
    @Override boolean soft(int id) { return id == 0 || id == SONG; } @Override boolean playing() { return on; }
    @Override public boolean onTouchEvent(MotionEvent m) {
        int a = m.getActionMasked(); float x = m.getX() * 1024 / getWidth(), y = m.getY() * 600 / getHeight(); if (a == MotionEvent.ACTION_DOWN) { if (y > 512) return false; places(); int v = hands == null || face == SETUP ? -1 : hands.volume(); if (v >= 0) slide.begin(x, y, v, true); else slide.end(); requestUnbufferedDispatch(m); }
        else if (a == MotionEvent.ACTION_MOVE && slide.going()) { boolean had = slide.on(); int v = slide.level(); for (int i = 0; i < m.getHistorySize(); i++) slide.move(m.getHistoricalX(0, i) * 1024 / getWidth(), m.getHistoricalY(0, i) * 600 / getHeight()); slide.move(x, y); if (slide.on()) { if (!had) { MotionEvent k = MotionEvent.obtain(m); k.setAction(MotionEvent.ACTION_CANCEL); swipe(k, false); onTouchBase(k); k.recycle(); marks(); } if (!had || slide.level() != v) hands.volume(slide.level(), false); return true; } }
        else if (slide.on() && slide.going()) { if (a == MotionEvent.ACTION_UP) slide.move(x, y); slide.end(); hands.volume(slide.level(), true); return true; } if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) slide.end();
        boolean b = swipe(m, face != SETUP) || onTouchBase(m); marks(); return b;
    }
    private void marks() { if (pressed == was) return; was = pressed; parts[HEAD].invalidate(); parts[BODY].invalidate(); }
    /** The page's own buttons; true when the tap was for one of them. */
    boolean own(int id) {
        if (id == JOY) {
            if (!moving && !Car.calling() && !Drive.inReverse())
                getContext().startActivity(new android.content.Intent(getContext(), ExportDrive.class));
            return true;
        }
        if (id >= FACE && id <= FACE + SETUP) face(id - FACE); else if (id == FACE + 10) face(SETUP); else if (id == CHECK) { if (linked()) { Obd.check(); Obd.scanned = false; } else face(SETUP); } else if (id == SERVICE + 10) face(SETUP); else if (id == RESET) { e.best60 = e.best100 = e.to60 = e.to100 = Engine.NONE; Prefs.of(getContext()).edit().remove("best60").remove("best100").apply(); }
        else if (id == FIND) { if (pair.busy) pair.stop(); else pair.look(); } else if (id == FORGET) { Obd.forget(); found.clear(); pair.said = ""; } else if (id >= DEVICE && id < DEVICE + 4 && id - DEVICE < found.size()) pair.take(found.get(id - DEVICE)); else if (id == PRICE || id == PRICE + 1) Drives.price(Drives.price() + (id == PRICE ? -.5f : .5f)); else if (id == LITRES || id == LITRES + 1) litres = Math.max(1, Math.min(Drives.TANK + 3, litres + (id == LITRES ? -.5f : .5f)));
        else if (id == FULL || id == PART) { int fix = Drives.filled(litres, id == FULL); Drive.say(id == FULL ? "Tank is full" : Drives.guessed() && !Engine.has(Drives.left()) ? "Fill to the brim once first" : one(litres) + " litres added", fix == 0 ? "" : "Mileage corrected by " + (fix > 0 ? "+" : "") + fix + "%", 4000); } else if (id == SERVICE || id == SERVICE + 1) { float s = Drives.service(); Drives.service(!Engine.has(s) ? 7500 : Math.round(s / 500) * 500 + (id == SERVICE ? -500 : 500)); } else return false; redraw(); refresh(); return true;
    }
}
