package com.altroz.nowplaying;

import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.os.*;
import android.view.*;
import java.util.*;

/** When the ignition goes off: what this drive was, and goodbye. Gone after a few seconds, or as soon as the car wakes. */
public class Farewell extends Activity {
    static void show(Context c) { if (!Prefs.on(c, Prefs.HELP) || Trip.metres < 800 || Car.calling()) return; try { c.startActivity(new Intent(c, Farewell.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION)); } catch (RuntimeException e) { } }
    private final BroadcastReceiver on = new BroadcastReceiver() { @Override public void onReceive(Context c, Intent i) { finish(); } };
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN); registerReceiver(on, new IntentFilter("xy.android.acc.on")); new Handler().postDelayed(this::finish, 9000);
        long m = Math.max(1, Trip.seconds / 60); float km = Trip.metres / 1000, l = Obd.engine.litres; String[][] facts = {{km < 100 ? String.format(Locale.ENGLISH, "%.1f km", km) : Math.round(km) + " km", "driven"}, {m < 60 ? m + " min" : m / 60 + " h " + m % 60 + " min", "on the road"}, {Math.round(Trip.metres / Math.max(1, Trip.seconds) * 3.6f) + " km/h", "on average"}, l > .05f ? new String[]{"₹" + Math.round(Drives.cost(l)), "of petrol"} : null}; int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY); String bye = h >= 20 || h < 4 ? "Good night" : "Goodbye";
        setContentView(new View(this) { final Paint t = new Paint(Paint.ANTI_ALIAS_FLAG); final long from = SystemClock.uptimeMillis();
            void word(Canvas c, String s, float x, float y, float z, int col, String f, float a) { t.setTypeface(Typeface.create(f, 0)); t.setTextSize(z); t.setColor(col); t.setAlpha((int) (a * Color.alpha(col))); t.setTextAlign(Paint.Align.CENTER); c.drawText(s, x, y, t); }
            float ease(long wait) { float v = Math.max(0, Math.min(1, (SystemClock.uptimeMillis() - from - wait) / 700f)); return v * v * (3 - 2 * v); }
            @Override protected void onDraw(Canvas c) { c.scale(getWidth() / 1024f, getHeight() / 600f); c.drawColor(0xFF0B0A09); float a = ease(100); word(c, bye, 512, 218 - 14 * (1 - a) + 14, 76, -1, "sans-serif-light", a); int n = facts[3] == null ? 3 : 4; float w = 860f / n; for (int i = 0; i < n; i++) { float k = ease(500 + i * 180), x = 82 + w * (i + .5f); word(c, facts[i][0], x, 378 + 12 * (1 - k), 42, Road.AMBER, "sans-serif-medium", k); word(c, facts[i][1], x, 414 + 12 * (1 - k), 20, 0xB3FFFFFF, "sans-serif", k); } if (ease(500 + n * 180) < 1) postInvalidateOnAnimation(); }
            @Override public boolean onTouchEvent(MotionEvent e) { if (e.getActionMasked() == MotionEvent.ACTION_UP) finish(); return true; } });
    }
    @Override protected void onStop() { super.onStop(); finish(); } @Override protected void onDestroy() { super.onDestroy(); try { unregisterReceiver(on); } catch (RuntimeException e) { } }
}
