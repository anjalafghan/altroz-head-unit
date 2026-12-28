package com.altroz.nowplaying;

import android.content.*;
import android.graphics.*;
import android.os.SystemClock;
import android.text.*;
import android.view.*;
import java.util.*;

/** The call screen: who it is, and two wide buttons, over the night bridge. Shrinks to a small pill while a call goes on. Only draws; Calls decides. */
class CallView extends View {
    static final int ANSWER = 1, DECLINE = 2, FINISH = 3, MUTE = 4, SOUND = 5, KEYPAD = 6, SWAP = 7, SMALL = 8, BIG = 9, SWITCH = 10, SHUT = 11, AGAIN = 12, KEY = 20;
    interface Tap { void on(int id); }
    private static final int NIGHT = 0xFF070C10, SAGE = 0xFFB5E0CC, CORAL = 0xFFFF776D, INK = 0xFF050B0B, AMBER = 0xFFFFCD89, CREAM = 0xFFFAF9F5, GREY = 0xFFC2C7CA; private static final String KEYS = "123456789*0#";
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG); private final TextPaint t = new TextPaint(Paint.ANTI_ALIAS_FLAG); private final RectF r = new RectF(); private final Path path = new Path(); private final Typeface plain = Typeface.create("sans-serif", 0), medium = Typeface.create("sans-serif-medium", 0); private final LinkedHashMap<Integer, RectF> hit = new LinkedHashMap<>(); private int down; private static Bitmap back; private static String shown = ""; private boolean own; private int night = NIGHT, mood = -1; private float light = 1; private ColorMatrixColorFilter filter; private long came;
    private final Tap tap; private final Runnable beat = this::invalidate;
    /** What to show; Calls fills these in. */ String name = "", kind = "", phone = "", how = "", second = "", typed = ""; boolean ringing, calling, held, over, missed, muted, canMute, onPhone, keypad, mini, clear, busy; long since, lasted;
    CallView(Context c, Tap tap) { super(c); this.tap = tap; picture(c); }

    private float word(Canvas c, String s, float x, float y, float z, int col, Typeface f, float room) { t.setTypeface(f); t.setTextSize(z); t.setColor(col); if (room > 0 && t.measureText(s) > room) s = TextUtils.ellipsize(s, t, room, TextUtils.TruncateAt.END).toString(); c.drawText(s, x, y, t); return t.measureText(s); }
    private void box(Canvas c, float x, float y, float w, float h, float round, int col) { p.setShader(null); p.setStyle(Paint.Style.FILL); p.setColor(col); r.set(x, y, x + w, y + h); c.drawRoundRect(r, round, round, p); }
    private void edge(Canvas c, float x, float y, float w, float h, float round, int col) { p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.4f); p.setColor(col); r.set(x, y, x + w, y + h); c.drawRoundRect(r, round, round, p); p.setStyle(Paint.Style.FILL); }
    private void zone(int id, float x, float y, float w, float h) { hit.put(id, new RectF(x, y, x + w, y + h)); }

    /** The place, hour and weather outside, as on Home; the moonlit bridge for a clear night in Mumbai. */
    private void picture(Context c) {
        android.location.Location l = new android.location.Location(""); SharedPreferences b = Prefs.of(c); l.setLatitude(b.getFloat("lat", 19.1f)); l.setLongitude(b.getFloat("lon", 73f)); String set = force != null ? force.split(":")[1] : Night.scene(l, System.currentTimeMillis()), spot = force != null ? force.split(":")[0] : Prefs.on(c, Prefs.PLACES) ? b.getString("spot", "") : ""; boolean wet = force == null && Weather.rain >= .2f; if (Prefs.on(c, Prefs.DATE) && !set.equals("night")) set = "dusk"; if (wet && !set.equals("night")) set += Weather.rain < .45f ? "wet" : "rain";
        own = spot.equals("mumbai") && set.equals("night") && !wet; light = set.startsWith("day") ? .94f : set.startsWith("dawn") ? .94f : 1; if (set.endsWith("wet") || set.endsWith("rain")) light = Math.min(1, light + .06f); night = own ? NIGHT : set.endsWith("rain") || set.endsWith("wet") ? 0xFF0B1216 : set.startsWith("day") ? 0xFF0B1F2C : set.equals("dawn") ? 0xFF14100F : set.equals("dusk") ? 0xFF150C0F : 0xFF060A14; tone = set.equals("dawn") || set.equals("dusk") ? 0xFFF3C9A4 : set.startsWith("day") ? 0xFFBFE0EC : SAGE;
        String f = own ? "call.webp" : "home/" + (spot.isEmpty() ? set + "_far.jpg" : spot + "_" + set + ".jpg"), f2 = "home/" + set + "_far.jpg"; if (f.equals(shown) && back != null) return; shown = f; back = null; android.content.res.AssetManager m = c.getAssets();
        new Thread(() -> { Bitmap got = null; for (String n : new String[]{f, f2}) try (java.io.InputStream i = m.open(n)) { BitmapFactory.Options o = new BitmapFactory.Options(); o.inPreferredConfig = Bitmap.Config.ARGB_8888; got = BitmapFactory.decodeStream(i, null, o); if (got != null) break; } catch (java.io.IOException | OutOfMemoryError e) { } Bitmap g = got; post(() -> { if (!shown.equals(f)) return; back = g; came = SystemClock.uptimeMillis(); invalidate(); }); }, "call picture").start();
    }
    /** For checking the pictures on the simulated unit: "place:scene". */ static String force; private int tone = SAGE;
    /** The memory goes back once nobody is talking any more. */ static void forget() { back = null; shown = ""; }
    /** Bright while it rings, calmer while talking, faded when held or over. */
    private void mood() { int m = over ? 3 : held ? 2 : ringing || calling ? 0 : 1; if (m == mood) return; mood = m; float k = light * (m == 0 ? 1 : m == 1 ? .86f : m == 2 ? .55f : .6f); ColorMatrix a = new ColorMatrix(), b = new ColorMatrix(); a.setSaturation(m == 2 ? .45f : m == 3 ? .22f : 1); b.setScale(k, k, k, 1); a.postConcat(b); filter = new ColorMatrixColorFilter(a); }

    // ---- small pictures, on a 24 by 24 square
    private static final Path LIFT = new Path(), LAY = new Path(), MIC = new Path(), CAR = new Path(), PHONE = new Path(), PAUSE = new Path(), TURN = new Path(), DOWN = new Path(), TOOTH = new Path();
    static {
        LIFT.moveTo(7, 3); LIFT.cubicTo(6, 3, 3, 5, 3, 7); LIFT.cubicTo(3, 13, 11, 21, 17, 21); LIFT.cubicTo(19, 21, 21, 18, 21, 17); LIFT.cubicTo(21, 16.2f, 16.5f, 13.2f, 15.7f, 13.4f); LIFT.lineTo(13.6f, 15.4f); LIFT.cubicTo(11.6f, 14.4f, 9.6f, 12.4f, 8.6f, 10.4f); LIFT.lineTo(10.6f, 8.3f); LIFT.cubicTo(10.8f, 7.5f, 7.8f, 3, 7, 3); LIFT.close();
        LAY.moveTo(1.3f, 14.2f); LAY.cubicTo(1.3f, 6.5f, 22.7f, 6.5f, 22.7f, 14.2f); LAY.cubicTo(22.7f, 16.6f, 18.7f, 16.7f, 16.9f, 15.7f); LAY.cubicTo(16.1f, 15.3f, 16.55f, 13.1f, 16, 12.8f); LAY.cubicTo(14, 11.9f, 10, 11.9f, 8, 12.8f); LAY.cubicTo(7.45f, 13.1f, 7.9f, 15.3f, 7.1f, 15.7f); LAY.cubicTo(5.3f, 16.7f, 1.3f, 16.6f, 1.3f, 14.2f); LAY.close();
        MIC.addRoundRect(new RectF(9, 2, 15, 15), 3, 3, Path.Direction.CW); MIC.moveTo(5, 10); MIC.lineTo(5, 11); MIC.arcTo(new RectF(5, 4, 19, 18), 180, -180); MIC.lineTo(19, 10); MIC.moveTo(12, 18); MIC.lineTo(12, 22); MIC.moveTo(8, 22); MIC.lineTo(16, 22);
        CAR.moveTo(3, 17); CAR.lineTo(3, 12); CAR.lineTo(5.5f, 6); CAR.lineTo(18.5f, 6); CAR.lineTo(21, 12); CAR.lineTo(21, 17); CAR.close(); CAR.moveTo(3, 12); CAR.lineTo(21, 12); CAR.moveTo(5, 17); CAR.lineTo(5, 19.5f); CAR.moveTo(19, 17); CAR.lineTo(19, 19.5f); CAR.moveTo(6.5f, 14.5f); CAR.lineTo(8, 14.5f); CAR.moveTo(16, 14.5f); CAR.lineTo(17.5f, 14.5f);
        PHONE.addRoundRect(new RectF(6.5f, 2, 17.5f, 22), 2.6f, 2.6f, Path.Direction.CW); PHONE.moveTo(10.5f, 5); PHONE.lineTo(13.5f, 5); PAUSE.moveTo(8.5f, 5); PAUSE.lineTo(8.5f, 19); PAUSE.moveTo(15.5f, 5); PAUSE.lineTo(15.5f, 19);
        TURN.moveTo(3, 8.5f); TURN.lineTo(20, 8.5f); TURN.lineTo(15.5f, 4); TURN.moveTo(21, 15.5f); TURN.lineTo(4, 15.5f); TURN.lineTo(8.5f, 20); DOWN.moveTo(5, 9); DOWN.lineTo(12, 16); DOWN.lineTo(19, 9); TOOTH.moveTo(6.5f, 7); TOOTH.lineTo(17.5f, 16.5f); TOOTH.lineTo(12, 21); TOOTH.lineTo(12, 3); TOOTH.lineTo(17.5f, 7.5f); TOOTH.lineTo(6.5f, 17);
    }
    private void pic(Canvas c, Path q, float x, float y, float size, int col, boolean full, boolean struck) { c.save(); c.translate(x - size / 2, y - size / 2); c.scale(size / 24, size / 24); p.setShader(null); p.setColor(col); p.setStyle(full ? Paint.Style.FILL : Paint.Style.STROKE); p.setStrokeWidth(1.6f); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND); c.drawPath(q, p); if (struck) c.drawLine(3, 2.5f, 21, 21.5f, p); c.restore(); p.setStyle(Paint.Style.FILL); }

    @Override protected void onDraw(Canvas c) {
        hit.clear(); removeCallbacks(beat); if (mini) { pill(c); return; } c.scale(getWidth() / 1024f, getHeight() / 600f); c.drawColor(night); if (back != null) { mood(); int in = (int) Math.min(255, (SystemClock.uptimeMillis() - came) * 255 / 260 + 20); p.setShader(null); p.setColor(-1); p.setAlpha(in); p.setColorFilter(filter); if (own) { r.set(320, 68, 1024, 464); c.drawBitmap(back, null, r, p); } else { part.set(0, 0, back.getWidth(), back.getHeight() * 452 / 600); r.set(0, 0, 1024, 464); c.drawBitmap(back, part, r, p); } p.setColorFilter(null); p.setAlpha(255); shade(c); if (in < 255) postInvalidateOnAnimation(); }
        top(c); int tint = over ? 0xFFB0B9BC : muted ? AMBER : tone; if (ringing || calling) { float q = SystemClock.uptimeMillis() % 1500 / 1500f; p.setColor(tint & 0xFFFFFF | (int) (130 * (1 - q)) << 24); c.drawCircle(66, 151, 6 + 15 * q, p); postInvalidateDelayed(50); } p.setColor(tint); c.drawCircle(66, 151, 6, p); t.setLetterSpacing(.2f); word(c, state().toUpperCase(Locale.ENGLISH), 92, 158.5f, 21, tint, medium, 480); t.setLetterSpacing(-.05f);
        float z = 141; t.setTypeface(plain); t.setTextSize(z); float room = keypad ? 480 : 590, w = t.measureText(name); while (w > room - 4 && z > 58) { z = Math.max(58, Math.min(z - 1, z * room / w)); t.setTextSize(z); w = t.measureText(name); } word(c, name, 56 - z * .02f, 244 + z * .32f + (141 - z) * .1f, z, CREAM, plain, room); t.setLetterSpacing(0);
        float y = 346, x = 62; for (String s : facts()) { if (x > 62) { word(c, "·", x + 10, y, 25, GREY, plain, 0); x += 30; } x += word(c, s, x, y, 25.5f, s.equals(second) ? AMBER : GREY, plain, 500 - x + 62); }
        box(c, 39, 450.5f, 946, 1.6f, 0, 0xFF677076); box(c, 39, 449.6f, 56, 2.8f, 1, tint);
        if (keypad) pad(c); else if (!over) side(c); if (over) { if (missed) { button(c, SHUT, 39, "Close", null, 0xFF181D20, CREAM, true); button(c, AGAIN, 528, "Call back", LIFT, SAGE, INK, false); } else button(c, SHUT, 528, "Close", null, 0xFF1B2428, 0xFFE1E9E7, false); return; }
        if (ringing) { button(c, DECLINE, 39, "Decline", LAY, 0xFF181D20, CORAL, true); button(c, ANSWER, 528, "Answer", LIFT, SAGE, INK, false); }
        else { if (canMute && !calling) button(c, MUTE, 39, muted ? "Unmute" : "Mute", MIC, 0xFF181D20, muted ? AMBER : CREAM, true); else button(c, SOUND, 39, onPhone ? "Use the car" : "Use the phone", onPhone ? CAR : PHONE, 0xFF181D20, CREAM, true); button(c, FINISH, 528, calling ? "Cancel" : "End call", LAY, CORAL, INK, false); }
        if (since > 0 || Live.turn() != null) postDelayed(beat, 1000 - (since > 0 ? (SystemClock.elapsedRealtime() - since) % 1000 : 0));
    }
    private String state() { return over ? how : ringing ? second.isEmpty() ? "Incoming call" : "Second call" : calling ? "Calling" : held ? "On hold" : muted ? "Mic muted" : onPhone ? "On your phone" : "On call"; }
    private List<String> facts() { List<String> l = new ArrayList<>(); if (keypad && !typed.isEmpty()) { l.add(typed); return l; } if (over && lasted > 0) l.add(Ring.clock(lasted)); else if (since > 0) l.add(Ring.clock(SystemClock.elapsedRealtime() - since)); else if (!kind.isEmpty()) l.add(kind); if (!phone.isEmpty()) l.add(ringing || over || calling || onPhone ? phone : clear ? "Car audio, HD" : "Car audio"); if (!second.isEmpty()) l.add(second); return l; }
    private final Rect part = new Rect(); private Shader left, foot, head;
    private void shade(Canvas c) {
        int n = night, o = n & 0xFFFFFF; if (left == null) { left = own ? new LinearGradient(320, 0, 520, 0, n, o, Shader.TileMode.CLAMP) : new LinearGradient(0, 0, 1024, 0, new int[]{n, o | 0xEB000000, o | 0x70000000, o}, new float[]{0, .32f, .62f, .92f}, Shader.TileMode.CLAMP); foot = new LinearGradient(0, own ? 380 : 340, 0, own ? 466 : 456, own ? new int[]{o, n} : new int[]{o, o | 0xB3000000, n}, null, Shader.TileMode.CLAMP); head = new LinearGradient(0, own ? 67 : 0, 0, own ? 130 : 150, own ? n : o | 0xA6000000, o, Shader.TileMode.CLAMP); }
        float x = own ? 319 : 0; p.setColor(-1); p.setShader(left); c.drawRect(x, own ? 66 : 0, own ? 520 : 1024, 466, p); p.setShader(foot); c.drawRect(x, own ? 380 : 340, 1024, 467, p); p.setShader(head); c.drawRect(x, own ? 66 : 0, 1024, own ? 130 : 150, p); p.setShader(null);
    }
    /** Along the top: a way to make it small, the next turn, and the time. */
    private void top(Canvas c) {
        if (!ringing && !over && !calling) { box(c, 34, 22, 52, 52, 26, down == SMALL ? 0xFF2A3338 : 0xFF151C20); pic(c, DOWN, 60, 48, 24, CREAM, false, false); zone(SMALL, 0, 0, 200, 104); word(c, "joy", 100, 56, 26, CREAM, medium, 0); } else word(c, "joy", 50, 52, 27, CREAM, medium, 0);
        Live.Turn n = Live.turn(); if (n != null) { String s = n.distance(); if (s.isEmpty()) s = n.say; t.setTypeface(medium); t.setTextSize(27); float w = Math.min(260, t.measureText(s)) + 46, x = 512 - w / 2; Road.arrow(c, n, x, 28, 32, Road.AMBER); word(c, s, x + 46, 53, 27, CREAM, medium, 260); }
        Calendar k = Calendar.getInstance(); String h = String.format(Locale.ENGLISH, "%d:%02d %s", k.get(Calendar.HOUR) == 0 ? 12 : k.get(Calendar.HOUR), k.get(Calendar.MINUTE), k.get(Calendar.AM_PM) == 0 ? "AM" : "PM"); t.setTypeface(plain); t.setTextSize(26); float w = t.measureText(h); word(c, h, 976 - w, 52, 26, CREAM, plain, 0); pic(c, TOOTH, 976 - w - 30, 43, 27, CREAM, false, false);
    }
    private void button(Canvas c, int id, float x, String s, Path q, int fill, int ink, boolean line) { float w = 457, y = 478, h = 93; boolean wait = busy && id != SHUT; box(c, x, y, w, h, 46, fill); if (line) edge(c, x, y, w, h, 46, ink == AMBER ? AMBER : 0xFF505659); if (down == id) box(c, x, y, w, h, 46, 0x33000000); t.setTypeface(medium); t.setTextSize(31); float tw = t.measureText(s), full = tw + (q == null ? 0 : 68), at = x + (w - full) / 2; if (q != null) { pic(c, q, at + 23, y + h / 2, 46, ink, q == LIFT || q == LAY, q == MIC && !muted); at += 68; } word(c, s, at, y + 57, 31, ink, medium, 0); if (wait) box(c, x, y, w, h, 46, 0x66070C10); zone(id, x - 20, y - 14, w + 32, h + 36); }
    /** The smaller choices, over the water on the right. */
    private void side(Canvas c) {
        List<Object[]> l = new ArrayList<>(); if (ringing) { if (!second.isEmpty()) l.add(new Object[]{SWITCH, "End & answer", LIFT}); } else if (!calling) { if (canMute) l.add(new Object[]{SOUND, onPhone ? "Use the car" : "Use the phone", onPhone ? CAR : PHONE}); l.add(new Object[]{KEYPAD, "Keypad", null}); l.add(new Object[]{SWAP, !second.isEmpty() ? "Swap" : held ? "Go on" : "Hold", !second.isEmpty() ? TURN : held ? LIFT : PAUSE}); }
        float gap = 122, x = 985 - 48 - (l.size() - 1) * gap; for (Object[] o : l) { int id = (Integer) o[0]; p.setShader(null); p.setColor(down == id ? 0xE6323C41 : 0xD9161D21); c.drawCircle(x, 356, 40, p); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.4f); p.setColor(0xFF59636A); c.drawCircle(x, 356, 40, p); p.setStyle(Paint.Style.FILL); if (o[2] == null) dots(c, x, 356); else pic(c, (Path) o[2], x, 356, 34, CREAM, o[2] == LIFT, false); t.setTypeface(medium); t.setTextSize(18); String s = (String) o[1]; word(c, s, x - t.measureText(s) / 2, 423, 18, CREAM, medium, 0); zone(id, x - gap / 2, 300, gap, 142); x += gap; }
    }
    private void dots(Canvas c, float x, float y) { p.setColor(CREAM); for (int i = 0; i < 9; i++) c.drawCircle(x + (i % 3 - 1) * 11, y + (i / 3 - 1) * 11, 3.1f, p); }
    private void pad(Canvas c) { box(c, 566, 92, 420, 348, 28, 0xF20C1317); for (int i = 0; i < 12; i++) { float x = 578 + i % 3 * 133, y = 103 + i / 3 * 66; box(c, x, y, 128, 60, 18, down == KEY + i ? 0xFF3A464C : 0xFF1A2227); String s = KEYS.substring(i, i + 1); t.setTypeface(medium); t.setTextSize(31); word(c, s, x + 64 - t.measureText(s) / 2, y + 41, 31, CREAM, medium, 0); zone(KEY + i, x - 2, y - 3, 133, 66); } box(c, 578, 369, 394, 60, 18, down == KEYPAD ? 0xFF3A464C : 0xFF10181C); t.setTypeface(medium); t.setTextSize(21); word(c, "Hide keypad", 775 - t.measureText("Hide keypad") / 2, 406, 21, SAGE, medium, 0); zone(KEYPAD, 566, 367, 420, 73); }
    static char key(int id) { return KEYS.charAt(id - KEY); }
    /** While it is small: who, how long, and a way to end it. Tapping the rest makes it large again. */
    private void pill(Canvas c) {
        float k = getHeight() / 68f, w = getWidth() / k; c.scale(k, k); box(c, 2, 2, w - 4, 64, 32, 0xF7070C10); edge(c, 2, 2, w - 4, 64, 32, muted ? AMBER : 0xFF3F5A50); p.setColor(muted ? AMBER : SAGE); c.drawCircle(28, 34, 6, p); word(c, name, 46, 32, 20, CREAM, medium, w - 130); word(c, since > 0 ? (held ? "On hold, " : muted ? "Muted, " : "") + Ring.clock(SystemClock.elapsedRealtime() - since) : state(), 46, 54, 17, GREY, plain, w - 130); p.setColor(down == FINISH ? 0xFFC95C54 : CORAL); c.drawCircle(w - 36, 34, 26, p); pic(c, LAY, w - 36, 33, 32, INK, true, false); zone(BIG, 0, 0, w - 72, 68); zone(FINISH, w - 72, 0, 72, 68); postDelayed(beat, 1000);
    }
    @Override public boolean onTouchEvent(MotionEvent e) {
        float k = mini ? 68f / getHeight() : 0, x = mini ? e.getX() * k : e.getX() * 1024 / getWidth(), y = mini ? e.getY() * k : e.getY() * 600 / getHeight(); int a = e.getActionMasked(), at = 0; for (Map.Entry<Integer, RectF> h : hit.entrySet()) if (h.getValue().contains(x, y)) at = h.getKey();
        if (a == MotionEvent.ACTION_DOWN) { down = at; invalidate(); } else if (a == MotionEvent.ACTION_UP) { int was = down; down = 0; invalidate(); if (was != 0 && was == at) { performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY); tap.on(was); } } else if (a == MotionEvent.ACTION_CANCEL) { down = 0; invalidate(); } return true;
    }
}
