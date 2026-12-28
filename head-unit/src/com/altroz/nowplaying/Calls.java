package com.altroz.nowplaying;

import android.Manifest;
import android.bluetooth.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.PixelFormat;
import android.media.AudioManager;
import android.net.Uri;
import android.os.*;
import android.provider.*;
import android.util.Log;
import android.view.*;
import java.lang.reflect.Method;
import java.util.*;

/** Phone calls over the hands-free link, on our own screen. The unit's own call page stays underneath all the time, so whenever a button of ours has no effect ours steps aside and that one is there. Names and numbers are only shown, never written down. */
class Calls {
    static final String P = "android.bluetooth.headsetclient.", CALL = P + "profile.action.AG_CALL_CHANGED", SOUND = P + "profile.action.AUDIO_STATE_CHANGED", LINK = P + "profile.action.CONNECTION_STATE_CHANGED"; private static final int CAR_SIDE = 16, LATE = 3500;
    private static Calls me; private final Context app; private final Handler h = new Handler(Looper.getMainLooper()); private final WindowManager windows; private final AudioManager audio; final Ring ring = new Ring(); private BluetoothProfile link; private BluetoothDevice device; private CallView view; private boolean up, mini, muted, onPhone, keypad, aside, clear, hidden; private String typed = ""; private int asked; private String asking = "";
    private final Runnable shut = this::down, watch = this::watch, small = () -> { if (ring.talking() != null && ring.ringing() == null && !keypad && Live.turn() != null) shrink(true); };
    static void begin(Context c) { if (me == null) me = new Calls(c.getApplicationContext()); }
    /** Told when a full call page covers everything, or no longer does, so nothing is drawn beneath it. */ static Runnable covered; static boolean covering() { return me != null && me.up && !me.mini && !me.hidden; } private static boolean told; private static void tell() { if (told != covering()) { told = !told; if (covered != null) covered.run(); } }
    static boolean now() { return me != null && me.ring.any(); }
    private Calls(Context c) {
        app = c; windows = c.getSystemService(WindowManager.class); audio = c.getSystemService(AudioManager.class); IntentFilter f = new IntentFilter(CALL); f.addAction(SOUND); f.addAction(LINK); c.registerReceiver(new BroadcastReceiver() { @Override public void onReceive(Context x, Intent i) { heard(i); } }, f);
        BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter(); if (a != null) try { a.getProfileProxy(c, new BluetoothProfile.ServiceListener() { @Override public void onServiceConnected(int p, BluetoothProfile b) { link = b; already(); } @Override public void onServiceDisconnected(int p) { link = null; } }, CAR_SIDE); } catch (RuntimeException e) { log("no link: " + e); }
    }
    private static void log(String s) { Log.i("NowPlaying", "call: " + s); }

    // ---- news from the phone
    private void heard(Intent i) {
        String a = String.valueOf(i.getAction()); BluetoothDevice d = i.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE); if (d != null) device = d; long now = SystemClock.elapsedRealtime();
        if (a.equals(LINK)) { if (i.getIntExtra(BluetoothProfile.EXTRA_STATE, -1) == BluetoothProfile.STATE_DISCONNECTED && ring.lost(now)) fresh(); return; }
        if (a.equals(SOUND)) { int s = i.getIntExtra(BluetoothProfile.EXTRA_STATE, -1); clear = i.getBooleanExtra(P + "extra.AUDIO_WBS", clear); onPhone = s == 0; if (ring.any()) { log("sound " + (s == 2 ? "in the car" + (clear ? ", HD" : "") : s == 0 ? "on the phone" : "moving")); fresh(); } return; }
        Object raw = null; try { raw = i.getParcelableExtra(P + "extra.CALL"); } catch (RuntimeException e) { log("unreadable: " + e); } if (raw != null) note(raw, now);
    }
    private void note(Object raw, long now) {
        int s = whole(raw, "getState"); String id = String.valueOf(get(raw, "getUUID")); if (id.equals("null")) id = "c" + whole(raw, "getId"); Object n = get(raw, "getNumber"), o = get(raw, "isOutgoing"); if (ring.heard(id, s, n == null ? "" : n.toString(), Boolean.TRUE.equals(o), raw, now)) { log("state " + s + ", " + ring.count() + " on the line"); changed(id); }
    }
    /** The app may start while somebody is already talking. */
    private void already() { try { for (BluetoothDevice d : link.getConnectedDevices()) { device = d; Object l = link.getClass().getMethod("getCurrentCalls", BluetoothDevice.class).invoke(link, d); if (l instanceof List) for (Object o : (List<?>) l) note(o, SystemClock.elapsedRealtime()); } } catch (ReflectiveOperationException | RuntimeException e) { log("no list of calls: " + e); } }
    private void changed(String id) {
        asked++; asking = ""; h.removeCallbacks(shut); if (!ring.any()) { if (muted) mute(false); keypad = false; typed = ""; onPhone = false; h.removeCallbacks(small); if (aside || !up) { down(); return; } if (mini) shrink(false); h.postDelayed(shut, ring.missed() ? 12000 : 2300); }
        else { Ring.One m = ring.main(); if (m.name.isEmpty() && m.number.length() > 1) name(m); if (ring.ringing() != null || ring.calling() != null) { aside = false; if (mini) shrink(false); keypad = false; } else { h.removeCallbacks(small); h.postDelayed(small, 6000); } }
        fresh();
    }
    /** The name from the contacts the phone has shared with the unit. */
    private void name(Ring.One o) {
        if (!Prefs.on(app, Prefs.WHO) || app.checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) return; String n = o.number;
        new Thread(() -> { String name = "", kind = ""; try (Cursor c = app.getContentResolver().query(Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(n)), new String[]{ContactsContract.PhoneLookup.DISPLAY_NAME, ContactsContract.PhoneLookup.TYPE, ContactsContract.PhoneLookup.LABEL}, null, null, null)) { if (c != null && c.moveToFirst()) { name = String.valueOf(c.getString(0)); kind = ContactsContract.CommonDataKinds.Phone.getTypeLabel(app.getResources(), c.getInt(1), c.getString(2)).toString(); } } catch (RuntimeException e) { log("no contacts: " + e.getClass().getSimpleName()); }
            String a = name, b = kind; h.post(() -> { if (a.isEmpty() || a.equals("null") || !n.equals(o.number)) return; o.name = a; o.kind = b; fresh(); }); }, "caller").start();
    }

    // ---- the screen
    private void fresh() {
        if (!ring.any() && ring.last == null || aside || !Prefs.on(app, Prefs.CALLS)) { down(); return; } if (!up && !show()) return; boolean names = Prefs.on(app, Prefs.WHO); CallView v = view; Ring.One m = ring.any() ? ring.main() : ring.last, o = ring.any() ? ring.other() : null;
        v.over = !ring.any(); v.how = ring.how; v.missed = v.over && ring.missed(); v.name = Ring.title(m, names); v.kind = !names ? "" : m.kind; v.phone = phone(); v.ringing = !v.over && ring.ringing() == m; v.calling = !v.over && ring.calling() == m; v.held = !v.over && ring.waiting() == m; v.since = v.over || v.ringing || v.calling ? 0 : m.since; v.lasted = v.over && m.answered ? ring.lastAt - m.since : 0; v.second = o == null ? "" : Ring.title(o, names) + (o.state == Ring.ACTIVE ? " is on the line" : " on hold");
        v.muted = muted; v.canMute = Prefs.on(app, Prefs.MUTE); v.onPhone = onPhone && !v.over; v.clear = clear; v.keypad = keypad; v.typed = typed; v.mini = mini; v.busy = !asking.isEmpty(); v.invalidate();
    }
    private String phone() { String n = null; try { n = device == null ? null : device.getName(); } catch (RuntimeException e) { } return n == null ? "Bluetooth" : n.toLowerCase(Locale.ENGLISH).contains("iphone") ? "iPhone" : n.length() > 18 ? n.substring(0, 17).trim() + "…" : n; }
    private WindowManager.LayoutParams size() { WindowManager.LayoutParams l = new WindowManager.LayoutParams(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS | WindowManager.LayoutParams.FLAG_FULLSCREEN | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED, PixelFormat.TRANSLUCENT); l.gravity = Gravity.TOP | Gravity.LEFT; l.setTitle("Altroz call"); if (mini) { float k = app.getResources().getDisplayMetrics().widthPixels / 1024f; l.width = Math.round(312 * k); l.height = Math.round(68 * k); l.x = Math.round(700 * k); l.y = Math.round(150 * k); l.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL; } return l; }
    private boolean show() { if (!Settings.canDrawOverlays(app)) { log("not allowed over other pages, the unit's own page is used"); return false; } try { view = new CallView(app, this::on); windows.addView(view, size()); up = true; hidden = false; h.removeCallbacks(watch); h.post(watch); tell(); return true; } catch (RuntimeException e) { log("could not show: " + e); return false; } }
    private void down() { h.removeCallbacks(shut); h.removeCallbacks(watch); mini = false; if (up) { up = false; try { windows.removeView(view); } catch (RuntimeException e) { } view = null; CallView.forget(); } if (!ring.any()) aside = false; tell(); }
    /** Reversing always comes first: the camera is never covered, however long the call. */
    private void watch() { if (!up) return; boolean r = Drive.inReverse(); if (r != hidden) { hidden = r; WindowManager.LayoutParams l = size(); if (r) l.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE; view.setVisibility(r ? View.GONE : View.VISIBLE); try { windows.updateViewLayout(view, l); } catch (RuntimeException e) { } tell(); log(r ? "out of the way for the camera" : "back after reversing"); } h.postDelayed(watch, 200); }
    private void shrink(boolean s) { if (!up || mini == s) return; mini = s; tell(); try { windows.updateViewLayout(view, size()); } catch (RuntimeException e) { } if (s && !ring.any()) return; if (s) try { app.startActivity(new Intent(app, HomeActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("space", "home")); } catch (RuntimeException e) { log("home did not open"); } fresh(); }

    // ---- the buttons
    /** From the steering wheel: answers whoever is ringing. False when nobody is. */ static boolean answer() { if (me == null || me.ring.ringing() == null) return false; me.on(CallView.ANSWER); return true; }
    /** The wheel has turned a call away through the unit itself; it was not missed. */ static void refused() { if (me != null && me.ring.ringing() != null) me.ring.refuse(me.ring.ringing()); }
    private void on(int id) {
        Ring.One m = ring.main(); if (id >= CallView.KEY) { char k = CallView.key(id); if (ask("sendDTMF", "a tone", (byte) k)) { typed += k; if (typed.length() > 18) typed = typed.substring(1); } fresh(); return; }
        if (id == CallView.SMALL) { h.removeCallbacks(small); shrink(true); } else if (id == CallView.BIG) { h.removeCallbacks(small); shrink(false); } else if (id == CallView.KEYPAD) { keypad = !keypad; typed = ""; fresh(); } else if (id == CallView.SHUT) down();
        else if (id == CallView.AGAIN) { String n = ring.last == null ? "" : ring.last.number; if (n.length() > 2 && !ask("dial", "ring back", n)) down(); else h.removeCallbacks(shut); if (up) h.postDelayed(shut, 8000); }
        else if (id == CallView.MUTE) { mute(!muted); fresh(); } else if (id == CallView.SOUND) { ask(onPhone ? "connectAudio" : "disconnectAudio", onPhone ? "sound to the car" : "sound to the phone"); }
        else if (m == null || !asking.isEmpty()) return;
        else if (id == CallView.DECLINE) { ring.refuse(m); must(ask("rejectCall", "decline"), Spoke.REJECT, "decline"); }
        else if (id == CallView.ANSWER) { boolean two = ring.talking() != null; must(ask("acceptCall", "answer", two ? Ring.HOLD : Ring.PLAIN), two ? null : Spoke.ACCEPT, "answer"); } else if (id == CallView.SWITCH) must(ask("acceptCall", "end the other and answer", Ring.END), null, "switch");
        else if (id == CallView.FINISH) must(ask("terminateCall", "end", m.raw), Spoke.REJECT, "end"); else if (id == CallView.SWAP) { boolean go = m.state == Ring.HELD || m.state == Ring.PARKED || ring.other() != null; must(go ? ask("acceptCall", "take the held one", ring.talking() != null ? Ring.HOLD : Ring.PLAIN) : ask("holdCall", "hold"), null, "hold"); }
    }
    /** The phone has to answer a button with news. If it does not, the unit's own page is asked, or simply shown. */
    private void must(boolean sent, String other, String what) {
        asking = what; int n = ++asked; if (!sent && other != null) { log(what + ": asking the unit's own app"); try { app.sendBroadcast(new Intent(other).setPackage("com.autochips.bluetooth")); } catch (RuntimeException e) { log("refused: " + e); } }
        h.postDelayed(() -> { if (asked != n || asking.isEmpty()) return; log(what + " had no effect, showing the unit's own page"); asking = ""; aside = true; down(); }, sent || other != null ? LATE : 150); fresh();
    }
    /** Turns the car's microphone off. Android says yes to this on every unit; whether the far end hears nothing must be tried once, which is why the button has to be switched on. */
    private void mute(boolean m) { try { audio.setMicrophoneMute(m); muted = audio.isMicrophoneMute(); } catch (RuntimeException e) { log("mute: " + e); muted = false; } log("microphone " + (muted ? "off" : "on")); }
    /** Calls one of the hands-free link's own functions, whichever way this unit's Android wants it. */
    private boolean ask(String what, String words, Object... more) {
        if (pretend(what)) return true; if (link == null || device == null) { log(words + ": no link"); return false; }
        for (Method m : link.getClass().getMethods()) if (m.getName().equals(what) && m.getParameterTypes().length == more.length + 1) try { Object[] a = new Object[more.length + 1]; a[0] = device; System.arraycopy(more, 0, a, 1, more.length); Object r = m.invoke(link, a); log(words + ": " + (r instanceof Boolean ? r : r == null ? "nothing" : "sent")); return r instanceof Boolean ? (Boolean) r : r != null; } catch (ReflectiveOperationException | RuntimeException e) { log(words + ": " + e + " " + e.getCause()); }
        log(words + ": this unit has no such function"); return false;
    }
    private static Object get(Object o, String m) { try { return o.getClass().getMethod(m).invoke(o); } catch (ReflectiveOperationException | RuntimeException e) { return null; } } private static int whole(Object o, String m) { Object v = get(o, m); return v instanceof Number ? ((Number) v).intValue() : -1; }

    // ---- only on the simulated unit: pretend calls, "id state number name"
    private boolean fake, deaf;
    static void pretend(Context c, String s) { if (!Build.PRODUCT.contains("sdk")) return; begin(c); Calls k = me; k.fake = true; String[] a = s.split("\\|"); if (a[0].equals("look")) { CallView.force = a[1]; return; } if (a[0].equals("deaf")) { k.deaf = a[1].equals("1"); return; } if (a[0].equals("sound")) { k.onPhone = a[1].equals("phone"); k.clear = true; k.fresh(); return; } if (a[0].equals("gone")) { k.ring.lost(SystemClock.elapsedRealtime()); k.changed(""); return; } if (k.ring.heard(a[0], Integer.parseInt(a[1]), a.length > 2 ? a[2] : "", false, null, SystemClock.elapsedRealtime())) { if (a.length > 3 && k.ring.main() != null) { k.ring.main().name = a[3]; k.ring.main().kind = "Mobile"; } k.changed(a[0]); } }
    private boolean pretend(String what) {
        if (!fake) return false; if (deaf) return true; Ring.One r = ring.ringing(), t = ring.talking(), w = ring.waiting(), m = ring.main(); long now = SystemClock.elapsedRealtime() + 200;
        h.postDelayed(() -> { if (what.equals("disconnectAudio") || what.equals("connectAudio")) { onPhone = what.startsWith("dis"); fresh(); return; } if (what.equals("dial")) { ring.heard("back", Ring.DIALING, "9876543210", true, null, now); changed("back"); return; } if (what.equals("acceptCall")) { if (t != null) ring.heard(t.id, Ring.HELD, null, false, null, now); Ring.One x = r != null ? r : w; if (x != null) ring.heard(x.id, Ring.ACTIVE, null, false, null, now); } else if (what.equals("holdCall") && t != null) ring.heard(t.id, Ring.HELD, null, false, null, now); else if (m != null && (what.equals("rejectCall") || what.equals("terminateCall"))) ring.heard(m.id, Ring.OVER, null, false, null, now); changed(""); }, 200); return true;
    }
}
