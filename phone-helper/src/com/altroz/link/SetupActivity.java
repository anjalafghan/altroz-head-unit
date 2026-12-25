package com.altroz.link;

import android.app.*;
import android.bluetooth.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.*;

/** Four steps, once. After that the app never needs opening. */
public class SetupActivity extends Activity {
    private LinearLayout page; private final Handler h = new Handler(); private final Runnable again = new Runnable() { @Override public void run() { draw(); h.postDelayed(this, 2000); } }; private String shown = "";
    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    @Override protected void onCreate(Bundle b) { super.onCreate(b); ScrollView s = new ScrollView(this); s.setFitsSystemWindows(true); page = new LinearLayout(this); page.setOrientation(LinearLayout.VERTICAL); page.setPadding(dp(22), dp(28), dp(22), dp(28)); s.addView(page); setContentView(s); }
    @Override protected void onResume() { super.onResume(); shown = ""; again.run(); } @Override protected void onPause() { super.onPause(); h.removeCallbacks(again); }
    private boolean reading() { String s = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners"); return s != null && s.contains(getPackageName() + "/"); }
    private String carName() { String a = Listener.prefs(this).getString("car", null); if (a == null) return null; try { String n = BluetoothAdapter.getDefaultAdapter().getRemoteDevice(a).getName(); return n == null ? a : n; } catch (RuntimeException e) { return a; } }
    private void draw() {
        boolean read = reading(), free = getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName()), auto = Listener.prefs(this).getBoolean("auto", false); String car = carName(), now = read + "" + free + auto + car + Listener.status; if (now.equals(shown)) return; shown = now; page.removeAllViews();
        text("Altroz Link", 30, -1, true, 0); text("Shows this phone's map directions, battery and song on the car screen. Do these four steps once.", 17, 0xFFB9BBC2, false, 8);
        step(1, "Choose the car", car == null ? "Pick the car's Bluetooth name. Only that car can ever read from this phone." : "Sending only to " + car, car != null, v -> pick());
        step(2, "Allow directions", read ? "Allowed" : "Turn on Altroz Link in the list. It opens map directions only, never messages. If the switch is grey: open this app's info page, tap the three dots at the top, then \"Allow restricted settings\", and come back.", read, v -> open(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        step(3, "Keep it ready", free ? "Allowed" : "Lets the phone keep the link open in your pocket.", free, v -> open(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getPackageName()))));
        step(4, "Turn on Autostart", auto ? "Done" : "On Redmi phones, find Altroz Link in this list and turn it on, so it works after a restart.", auto, v -> { Listener.prefs(this).edit().putBoolean("auto", true).apply(); if (!open(new Intent().setComponent(new ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")))) open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))); });
        text(read && car != null ? Listener.status : "Not ready yet", 18, read && car != null && Listener.status.startsWith("Connected") ? 0xFF7ED67E : 0xFFFFC061, true, 26);
    }
    private boolean open(Intent i) { try { startActivity(i); return true; } catch (ActivityNotFoundException | SecurityException e) { return false; } }
    private TextView text(String s, int size, int col, boolean bold, int top) { TextView t = new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(col); if (bold) t.setTypeface(Typeface.DEFAULT_BOLD); t.setPadding(0, dp(top), 0, 0); page.addView(t); return t; }
    private void step(int n, String title, String sub, boolean done, View.OnClickListener go) {
        LinearLayout b = new LinearLayout(this); b.setOrientation(LinearLayout.VERTICAL); b.setPadding(dp(18), dp(16), dp(18), dp(16)); GradientDrawable g = new GradientDrawable(); g.setCornerRadius(dp(18)); g.setColor(done ? 0xFF17231A : 0xFF1C1E24); b.setBackground(g); LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); p.topMargin = dp(14); page.addView(b, p);
        TextView a = new TextView(this); a.setText((done ? "\u2713  " : n + ".  ") + title); a.setTextSize(20); a.setTypeface(Typeface.DEFAULT_BOLD); a.setTextColor(done ? 0xFF8FE08F : -1); b.addView(a); TextView c = new TextView(this); c.setText(sub); c.setTextSize(16); c.setTextColor(0xFFB9BBC2); c.setPadding(0, dp(4), 0, 0); b.addView(c); b.setOnClickListener(go);
    }
    private void pick() {
        BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter(); List<BluetoothDevice> l = new ArrayList<>(); try { if (a != null) l.addAll(a.getBondedDevices()); } catch (SecurityException e) { } if (l.isEmpty()) { Toast.makeText(this, "Turn on Bluetooth and pair this phone with the car first", Toast.LENGTH_LONG).show(); return; }
        String[] n = new String[l.size()]; for (int i = 0; i < n.length; i++) n[i] = l.get(i).getName() == null ? l.get(i).getAddress() : l.get(i).getName(); new AlertDialog.Builder(this).setTitle("Which one is the car?").setItems(n, (d, i) -> { Listener.prefs(this).edit().putString("car", l.get(i).getAddress()).apply(); shown = ""; draw(); }).show();
    }
}
