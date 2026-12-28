package com.altroz.nowplaying;

import android.bluetooth.*;
import android.content.*;
import android.os.*;
import android.util.Log;
import java.io.*;
import java.net.*;
import java.util.*;

/** The line to the OBD2 adapter. One quiet thread asks, the engine model listens. It only ever reads (see Elm), gives way to calls, and tries less and less often when the adapter is not there, because every try costs the music a little radio time. */
class Obd {
    static final int NONE = 0, SEEKING = 1, WAITING = 2, SILENT = 3, LIVE = 4; static final boolean SIM = Build.PRODUCT.contains("sdk");
    static final Engine engine = new Engine(); static volatile int state = NONE; static volatile String name = ""; static volatile int perSecond; /** Confirmed faults, and ones the car has seen once. */ static volatile List<String> faults = Collections.emptyList(), maybe = Collections.emptyList(); static volatile boolean scanned;
    interface Seen { void engine(); }
    private static final List<Seen> watchers = new ArrayList<>(); private static final Handler main = new Handler(Looper.getMainLooper()); private static Context app; private static Thread worker; private static volatile boolean asleep, eager, rescan; private static volatile Link link; private static volatile long heardAt; private static final Object nap = new Object();
    private static final UUID SERIAL = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");

    static void begin(Context c) { if (app != null) return; app = c.getApplicationContext(); SharedPreferences p = Prefs.of(app); engine.fuel = p.getInt("fuelKind", Engine.PETROL); engine.correction = p.getFloat("fuelFix", 1); engine.restVolts(p.getFloat("restVolts", Engine.NONE)); engine.best60 = p.getFloat("best60", Engine.NONE); engine.best100 = p.getFloat("best100", Engine.NONE); String g = p.getString("gears", ""); String[] n = g.split(","); if (n.length == Engine.BINS) { for (int i = 0; i < n.length; i++) engine.seen[i] = Integer.parseInt(n[i]); engine.sort(); } Drives.begin(app); start(); main.postDelayed(second, 1000); }
    static void watch(Seen s) { if (!watchers.contains(s)) watchers.add(s); } static void unwatch(Seen s) { watchers.remove(s); }
    /** The Drive screen is open, so numbers should come as fast as they can. */
    static void eager(boolean on) { eager = on; if (on) wake(); }
    /** The road speed comes from the car itself right now. */
    static boolean fresh() { return state == LIVE && SystemClock.elapsedRealtime() - heardAt < 2500 && Engine.has(engine.kmh); }
    /** Speed from GPS, for when there is no adapter. */
    static void gps(float metresPerSecond) { if (!fresh() && (state != LIVE || !Engine.has(engine.kmh))) { engine.at(metresPerSecond * 3.6f, SystemClock.elapsedRealtime()); } }
    static void asleep(boolean on) { asleep = on; if (on) { Link l = link; if (l != null) l.close(); } else { misses = 0; start(); wake(); } }
    static void check() { rescan = true; }

    // ---- which adapter
    static String address() { return app == null ? null : Prefs.of(app).getString("obdAt", null); }
    static void choose(String address, String called) { Prefs.of(app).edit().putString("obdAt", address).putString("obdName", called).remove("obdLow").apply(); name = called; misses = 0; Link l = link; if (l != null) l.close(); start(); wake(); }
    static void forget() { Prefs.of(app).edit().remove("obdAt").remove("obdName").remove("obdLow").putBoolean("obdNo", true).apply(); name = ""; Link l = link; if (l != null) l.close(); }
    /** An adapter that was paired on the unit's own Bluetooth page is taken up without asking. */
    private static String find() {
        String a = address(); if (a != null) { name = Prefs.of(app).getString("obdName", "Adapter"); return a; } if (SIM) { name = "Pretend adapter"; return "sim"; } BluetoothAdapter b = BluetoothAdapter.getDefaultAdapter(); if (b == null || Prefs.of(app).getBoolean("obdNo", false)) return null;
        try { BluetoothDevice phone = Phone.device(); for (BluetoothDevice d : b.getBondedDevices()) if (Elm.likely(d.getName()) && !d.equals(phone)) { choose(d.getAddress(), d.getName()); return d.getAddress(); } } catch (RuntimeException e) { } return null;
    }

    private static synchronized void start() { if (app == null || asleep || worker != null && worker.isAlive()) return; worker = new Thread(Obd::run, "obd"); worker.setDaemon(true); worker.setPriority(Thread.NORM_PRIORITY - 1); worker.start(); }
    private static void wake() { synchronized (nap) { nap.notifyAll(); } }
    private static void rest(long ms) { synchronized (nap) { try { nap.wait(ms); } catch (InterruptedException e) { } } }
    private static int misses;
    private static void run() {
        while (!asleep) {
            String a = find(); if (a == null) { set(NONE); rest(20000); continue; } if (Car.calling()) { rest(5000); continue; }
            set(SEEKING); Link l = null; boolean was = false;
            try { l = new Link(a); link = l; if (asleep) break; talk(l); } catch (IOException | RuntimeException e) { Log.i("NowPlaying", "obd: " + e.getMessage()); was = l != null && l.spoke; }
            if (l != null) l.close(); link = null; engine.silent(); misses = was ? 0 : misses + 1; set(WAITING); if (!asleep) rest(was ? 3000 : Elm.patience(misses) * 1000L);
        }
        set(address() == null && !SIM ? NONE : WAITING);
    }
    private static void set(int s) { if (state == s) return; state = s; Log.i("NowPlaying", "obd: " + new String[]{"no adapter", "looking for " + name, "not there", "adapter ready, car asleep", "live"}[s]); tell(); }

    /** One connection. Every question waits for its answer; if none comes in time the connection is dropped, as these adapters rarely recover by themselves. */
    private static class Link {
        InputStream in; OutputStream out; private Closeable socket; volatile long until; boolean spoke; private final StringBuilder b = new StringBuilder();
        Link(String a) throws IOException {
            if (a.equals("sim")) { Socket s = new Socket(); s.connect(new InetSocketAddress("10.0.2.2", 35000), 2000); s.setTcpNoDelay(true); socket = s; in = s.getInputStream(); out = s.getOutputStream(); return; }
            BluetoothAdapter t = BluetoothAdapter.getDefaultAdapter(); if (t == null || !t.isEnabled()) throw new IOException("Bluetooth is off"); BluetoothDevice d = t.getRemoteDevice(a); if (t.isDiscovering()) t.cancelDiscovery(); BluetoothSocket s = null; IOException last = null; int kind = d.getType(); boolean low = kind == BluetoothDevice.DEVICE_TYPE_LE || Prefs.of(app).getBoolean("obdLow", false); if (low) { Low w = low(d); in = w.in; out = w.out; return; }
            for (int way = 0; way < 3 && s == null; way++) { BluetoothSocket k = null; try { k = way == 0 ? d.createRfcommSocketToServiceRecord(SERIAL) : way == 1 ? d.createInsecureRfcommSocketToServiceRecord(SERIAL) : (BluetoothSocket) d.getClass().getMethod("createRfcommSocket", int.class).invoke(d, 1); socket = k; k.connect(); s = k; } catch (IOException e) { last = e; if (k != null) k.close(); } catch (ReflectiveOperationException | RuntimeException e) { last = new IOException("" + e); } if (misses > 2) break; }
            // Not reachable the ordinary way: a "4.0" adapter may only know the low-energy one.
            if (s == null && kind != BluetoothDevice.DEVICE_TYPE_CLASSIC && misses < 4) try { Low w = low(d); in = w.in; out = w.out; Prefs.of(app).edit().putBoolean("obdLow", true).apply(); return; } catch (IOException e) { Log.i("NowPlaying", "obd: " + e.getMessage()); }
            if (s == null) throw last; in = s.getInputStream(); out = s.getOutputStream();
        }
        private Low low(BluetoothDevice d) throws IOException { Log.i("NowPlaying", "obd: trying the low-energy way"); Low w = new Low(app, d); socket = w; return w; }
        void close() { Closeable s = socket; if (s != null) try { s.close(); } catch (IOException e) { } }
        String ask(String q, long wait) throws IOException {
            if (!Elm.allowed(q)) throw new IOException("not a question: " + q); until = SystemClock.elapsedRealtime() + wait; main.postDelayed(late, wait + 100); try { while (in.available() > 0) in.read(); out.write((q + "\r").getBytes("US-ASCII")); out.flush(); b.setLength(0); while (true) { int c = in.read(); if (c < 0) throw new IOException("the adapter hung up"); if (c == '>') break; if (c != 0 && b.length() < 4096) b.append((char) c); } spoke = true; return b.toString(); } finally { until = 0; main.removeCallbacks(late); }
        }
        private final Runnable late = () -> { if (until != 0 && SystemClock.elapsedRealtime() >= until) { Log.i("NowPlaying", "obd: no answer in time"); close(); } };
        Elm.Reply car(String q, long wait) throws IOException { return Elm.read(ask(q, wait), q); }
    }

    private static final int[] FUEL = {0x04, 0x11, 0x0B, 0x10, 0x5E, 0x44, 0x03}, SLOW = {0x05, 0x0F, 0x2F, 0x42, 0x46, 0x5C, 0x06, 0x07, 0x33}, RARE = {0x01, 0x31, 0x51};

    private static void talk(Link l) throws IOException {
        l.ask("ATZ", 6000); for (String s : new String[]{"ATE0", "ATL0", "ATS0", "ATH0", "ATAT1", "ATSP0"}) l.ask(s, 3000); long quiet = 0;
        while (!asleep) {
            volts(l); Elm.Reply r = l.car("0100", 12000); if (r.state != Elm.GOOD || r.parts.isEmpty()) {
                // Ignition off: the engine stands still, and the battery shows its resting voltage.
                engine.silent(); engine.value(0x0C, new int[]{0, 0}); volts(l); set(SILENT); tell(); if (quiet == 0) quiet = SystemClock.elapsedRealtime(); rest(SystemClock.elapsedRealtime() - quiet > 600000 ? 30000 : 8000); continue; }
            quiet = 0; BitSet can = new BitSet(); for (int from = 0; from <= 0x60; from += 0x20) { if (from > 0) { if (!can.get(from)) break; r = l.car(String.format(Locale.ROOT, "01%02X", from), 4000); } int at = from; Elm.values(r, (pid, b) -> { if (pid == at) Elm.offers(at, b, can); }); }
            set(LIVE); live(l, can);
        }
    }
    private static void live(Link l, BitSet can) throws IOException {
        int[] got = {0}; if (!can.get(0x0D)) can.set(0x0D); if (!can.get(0x0C)) can.set(0x0C); boolean together = Elm.values(l.car("010C0D", 4000), engine::value) == 2; String[] quick = together ? new String[]{"010C0D"} : new String[]{"010D", "010C"}; List<String> fuel = Elm.pack(FUEL, can, together), slow = Elm.pack(SLOW, can, together), rare = Elm.pack(RARE, can, together); Log.i("NowPlaying", "obd: " + can.cardinality() + " values offered, together=" + together);
        List<String> first = new ArrayList<>(rare); first.addAll(slow); first.addAll(fuel); int bad = 0, n = 0, s = 0; long slowAt = 0, rareAt = 0, voltAt = 0, faultAt = 0, countAt = SystemClock.elapsedRealtime(); int count = 0; scanned = false; for (String q : first) Elm.values(l.car(q, 3000), engine::value);
        while (!asleep) {
            long now = SystemClock.elapsedRealtime(); got[0] = 0; for (String q : quick) { Elm.values(l.car(q, 3000), (pid, b) -> { engine.value(pid, b); if (pid == 0x0D) { long t = SystemClock.elapsedRealtime(); heardAt = t; engine.at(b[0], t); got[0]++; } }); }
            if (got[0] == 0) { if (++bad >= 4) { set(SILENT); return; } rest(300); continue; } bad = 0; count++; if (now - countAt > 2000) { perSecond = Math.round(count * 1000f / (now - countAt)); count = 0; countAt = now; }
            if (!fuel.isEmpty()) Elm.values(l.car(fuel.get(n++ % fuel.size()), 3000), engine::value);
            if (!slow.isEmpty() && now - slowAt > 5000 / slow.size()) { slowAt = now; Elm.values(l.car(slow.get(s++ % slow.size()), 3000), engine::value); } else if (now - rareAt > 30000) { rareAt = now; int before = engine.warned; for (String q : rare) Elm.values(l.car(q, 3000), engine::value); if (engine.warned != before) faultAt = 0; }
            else if (now - voltAt > 10000 && !can.get(0x42)) { voltAt = now; volts(l); } else if (rescan || faultAt == 0 || now - faultAt > 300000) { rescan = false; faultAt = now; Elm.Reply a = l.car("03", 5000), b = l.car("07", 5000); if (a.state != Elm.CONFUSED && a.state != Elm.NO_CAR) { faults = Elm.faults(a); List<String> m = Elm.faults(b); m.removeAll(faults); maybe = m; scanned = true; } }
            tell(); if (!eager) rest(400);
        }
    }
    private static void volts(Link l) throws IOException { float v = Elm.volts(l.ask("ATRV", 3000)); if (Engine.has(v)) engine.volts = v; }

    private static volatile boolean told; private static void tell() { if (told) return; told = true; main.postDelayed(() -> { told = false; for (Seen s : new ArrayList<>(watchers)) s.engine(); }, eager ? 30 : 200); }
    /** Bookkeeping, once a second. */
    private static final Runnable second = new Runnable() { @Override public void run() { main.postDelayed(this, 1000); if (!asleep) start(); Drives.second(); JoyCar.second(app); } };
}
