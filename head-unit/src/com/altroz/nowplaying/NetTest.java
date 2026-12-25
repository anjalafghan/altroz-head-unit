package com.altroz.nowplaying;

import android.app.Activity;
import android.bluetooth.*;
import android.content.*;
import android.graphics.*;
import android.net.wifi.WifiManager;
import android.os.*;
import android.view.*;
import java.util.*;

/** The real test of internet over Bluetooth, run in the car. Each step must truly happen before the next is tried; the first one that fails says what to do. */
public class NetTest extends Activity {
    private static final int WAIT = 0, BUSY = 1, YES = 2, NO = 3; private static final String[] STEP = {"Phone connected", "Unit's Wi-Fi is off", "Unit can ask for internet", "Phone shares its internet", "Unit received an address", "Data comes through", "Lyrics service answers", "Speed"};
    private final int[] now = new int[8]; private final String[] said = new String[8]; private final Handler h = new Handler(); private Tether tether; private Page page; private Thread run; private volatile boolean stop; private String verdict = "", advice = ""; private boolean pass;

    @Override protected void onCreate(Bundle b) { super.onCreate(b); getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); setContentView(page = new Page(this)); }
    @Override protected void onStart() { super.onStart(); Phone.begin(this); tether = new Tether(this); begin(false); }
    @Override protected void onStop() { super.onStop(); stop = true; tether.close(); Phone.end(this); }
    private void begin(boolean fresh) { stop = true; if (run != null) run.interrupt(); Arrays.fill(now, WAIT); Arrays.fill(said, ""); verdict = fresh ? "Restarting Bluetooth" : "Testing"; advice = ""; pass = false; page.invalidate(); stop = false; Tether.note("---- test started" + (fresh ? ", Bluetooth restarted first" : "")); run = new Thread(() -> test(fresh), "net test"); run.start(); }
    private void set(int i, int s, String w) { h.post(() -> { now[i] = s; said[i] = w; page.invalidate(); }); if (s >= YES) Tether.note("test: " + STEP[i] + (s == YES ? " yes " : " NO ") + w); }
    private void end(boolean ok, String v, String a) { Tether.note("---- " + v); h.post(() -> { pass = ok; verdict = v; advice = a; page.invalidate(); }); }
    private interface Is { boolean so(); } /** Waits for something to become true. */
    private boolean until(int i, int seconds, Is q) throws InterruptedException { for (int s = 0; s < seconds * 2; s++) { if (stop) throw new InterruptedException(); if (q.so()) return true; if (s % 2 == 0) set(i, BUSY, "waiting " + (seconds - s / 2) + " s"); Thread.sleep(500); } return q.so(); }

    private void test(boolean fresh) { try {
        if (fresh) { h.post(() -> Tether.cycle("you asked", true)); Thread.sleep(5000); }
        if (!until(0, fresh ? 70 : 25, () -> Phone.device() != null || Tether.SIM)) { set(0, NO, "none"); end(false, "No phone is connected", "Connect your phone to the car's Bluetooth, then test again."); return; } String name = null; try { name = Phone.device().getName(); } catch (RuntimeException e) { } set(0, YES, name == null ? "yes" : name);
        if (Tether.wifi()) { set(1, BUSY, "switching it off"); try { getApplicationContext().getSystemService(WifiManager.class).setWifiEnabled(false); } catch (RuntimeException e) { } if (!until(1, 12, () -> !Tether.wifi())) { set(1, NO, "still on"); end(false, "The unit's Wi-Fi is still on", "Switch Wi-Fi off in the unit's settings. With both on, the answers get lost."); return; } } set(1, YES, "off");
        if (until(2, 6, PhoneLink::ready)) { set(2, YES, "Altroz Link app"); set(3, YES, "through the app"); set(4, YES, "not needed"); fetch(true); return; }
        if (!until(2, 60, Tether::service)) { set(2, NO, "service missing"); end(false, "The unit's sharing service did not start", "Press \"Restart Bluetooth and test\". If it fails again, send me a photo of this page."); return; } set(2, YES, "ready");
        if (!until(3, 75, () -> Tether.network() != null)) { boolean asked = Tether.trouble.equals("phone refuses") || Tether.state == Tether.TRYING; set(3, NO, asked ? "refused" : Tether.trouble); end(false, asked ? "Your phone did not share its internet" : "The unit could not ask your phone", asked ? "iPhone: Settings, Personal Hotspot, turn on Allow Others to Join, stay on that page, and test again." : "Press \"Restart Bluetooth and test\"."); return; } set(3, YES, "connected");
        if (!until(4, 20, () -> Tether.address() != null)) { set(4, NO, "none"); end(false, "Connected, but no address came", "Turn Personal Hotspot off and on again on the phone, then test again."); return; } set(4, YES, Tether.address()); fetch(false);
    } catch (InterruptedException e) { } }
    private byte[] load(boolean app, String u, int max) throws java.io.IOException { return app ? PhoneLink.fetch(u, max) : Tether.get(u, max); }
    private void fetch(boolean app) throws InterruptedException {
        int ok = 0; long sum = 0, worst = 0; for (int i = 0; i < 6; i++) { if (stop) return; set(5, BUSY, (i + 1) + " of 6"); long t = SystemClock.elapsedRealtime(); try { load(app, app ? "https://lrclib.net/api/search?q=zzqx" + i : "http://connectivitycheck.gstatic.com/generate_204", 65536); ok++; long ms = SystemClock.elapsedRealtime() - t; sum += ms; worst = Math.max(worst, ms); } catch (java.io.IOException e) { Tether.note("test: miss, " + e.getMessage()); } Thread.sleep(700); }
        if (ok < 4) { set(5, NO, ok + " of 6 arrived"); end(false, ok == 0 ? "Connected, but nothing comes through" : "The connection drops too much", "Check that the phone itself has internet. Then turn Personal Hotspot off and on, and test again."); return; } set(5, YES, ok + " of 6, about " + sum / ok + " ms");
        long t = SystemClock.elapsedRealtime(); set(6, BUSY, "asking"); try { byte[] b = load(app, "https://lrclib.net/api/search?track_name=Blinding%20Lights&artist_name=The%20Weeknd", 200000); set(6, YES, (SystemClock.elapsedRealtime() - t) + " ms"); } catch (java.io.IOException e) { set(6, NO, "" + e.getMessage()); end(false, "Internet works, but the lyrics service does not answer", "This is usually temporary. Covers and music still work."); return; }
        set(7, BUSY, "measuring"); double kb = 0; try { t = SystemClock.elapsedRealtime(); int n = 0; for (int i = 0; i < 3; i++) n += load(app, "https://itunes.apple.com/search?country=IN&entity=song&limit=50&term=arijit" + (i == 0 ? "" : "%20" + (char) ('a' + i)), 400000).length; kb = n / 1.024 / Math.max(1, SystemClock.elapsedRealtime() - t); } catch (java.io.IOException e) { Tether.note("test: speed " + e.getMessage()); } boolean slow = kb < 8; set(7, slow ? NO : YES, kb <= 0 ? "failed" : Math.round(kb) + " KB a second");
        end(!slow, slow ? "It works, but it is very slow" : "Internet over Bluetooth works", slow ? "Move the phone closer to the unit, or check its signal." : "Lyrics, covers and weather will load. Now try \"Restart Bluetooth and test\" to prove it comes back by itself.");
    }

    /** One plain page: steps on the left, the answer and two buttons on the right. Easy to photograph. */
    private class Page extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); private final android.text.TextPaint t = new android.text.TextPaint(Paint.ANTI_ALIAS_FLAG); private final RectF r = new RectF(); private final Typeface bold = Typeface.create("sans-serif", Typeface.BOLD), body = Typeface.create("sans-serif", 0); private int down; Page(Context c) { super(c); }
        private void word(Canvas c, String s, float x, float y, float z, int col, Typeface f, float room) { t.setTypeface(f); t.setTextSize(z); t.setColor(col); c.drawText(android.text.TextUtils.ellipsize(s, t, room, android.text.TextUtils.TruncateAt.END).toString(), x, y, t); }
        private void block(Canvas c, String s, float x, float y, float z, int col, Typeface f, int room) { t.setTypeface(f); t.setTextSize(z); t.setColor(col); c.save(); c.translate(x, y); android.text.StaticLayout.Builder.obtain(s, 0, s.length(), t, room).build().draw(c); c.restore(); }
        @Override protected void onDraw(Canvas c) {
            c.scale(getWidth() / 1024f, getHeight() / 600f); c.drawColor(0xFF101114); word(c, "Internet over Bluetooth", 40, 54, 28, -1, bold, 500);
            for (int i = 0; i < 8; i++) { float y = 82 + i * 60; int col = now[i] == YES ? 0xFF7ED67E : now[i] == NO ? 0xFFFF6B5E : now[i] == BUSY ? 0xFFFFC061 : 0xFF44474F; p.setColor(col); c.drawCircle(58, y + 26, 13, p); p.setColor(0xFF101114); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3.2f); p.setStrokeCap(Paint.Cap.ROUND); if (now[i] == YES) { c.drawLine(52, y + 26, 56, y + 31, p); c.drawLine(56, y + 31, 64, y + 21, p); } else if (now[i] == NO) { c.drawLine(53, y + 21, 63, y + 31, p); c.drawLine(63, y + 21, 53, y + 31, p); } p.setStyle(Paint.Style.FILL); word(c, STEP[i], 88, y + 24, 21, now[i] == WAIT ? 0xFF8A8D96 : -1, bold, 380); word(c, said[i], 88, y + 46, 17, col == 0xFF44474F ? 0xFF8A8D96 : col, body, 400); }
            block(c, verdict, 540, 84, 31, pass ? 0xFF7ED67E : advice.isEmpty() ? 0xFFFFC061 : 0xFFFF8A7E, bold, 444); block(c, advice, 540, 172, 20, 0xFFE4E5E9, body, 444);
            word(c, "While driving: " + (Tether.all() == 0 ? "no checks yet" : Tether.good() + " of " + Tether.all() + " checks worked"), 540, 308, 18, 0xFFB9BBC2, body, 440); List<String> s = Tether.story(); for (int i = 0; i < 4 && i < s.size(); i++) word(c, s.get(s.size() - 1 - i), 540, 336 + i * 23, 15, 0xFF8A8D96, body, 444);
            button(c, 1, "Restart Bluetooth and test", 442, 0xFFFFC061, 0xFF170D08); button(c, 2, "Test again", 516, 0xFF24262D, -1);
        }
        private void button(Canvas c, int id, String s, float y, int fill, int ink) { p.setColor(down == id ? 0xFFFFFFFF : fill); r.set(540, y, 984, y + 60); c.drawRoundRect(r, 30, 30, p); t.setTypeface(bold); t.setTextSize(21); t.setColor(down == id ? 0xFF170D08 : ink); c.drawText(s, 762 - t.measureText(s) / 2, y + 38, t); }
        @Override public boolean onTouchEvent(MotionEvent e) { float x = e.getX() * 1024 / getWidth(), y = e.getY() * 600 / getHeight(); int id = x < 530 ? 0 : y >= 436 && y < 508 ? 1 : y >= 510 && y < 582 ? 2 : 0, a = e.getActionMasked(); if (a == MotionEvent.ACTION_DOWN) down = id; else if (a == MotionEvent.ACTION_UP) { if (id != 0 && id == down) begin(id == 1); down = 0; } else if (a == MotionEvent.ACTION_CANCEL || id != down) down = 0; invalidate(); return true; }
    }
}
