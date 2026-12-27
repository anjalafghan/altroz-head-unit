package com.altroz.nowplaying;

import android.content.*;
import android.os.SystemClock;
import java.io.*;
import java.util.*;

/** Keeps every drive, what the fuel cost, the tank and the next service, and speaks up when the car needs something. */
class Drives {
    static final float TANK = 37; private static final long PAUSE = 600000; private static Context app; private static final Engine e = Obd.engine; private static long saved, movedAt; private static String file = "drives.txt";
    static class One { long at, seconds; float km, litres, fuelled, top; int score = -1; float mileage() { return litres < .02f || fuelled < 500 ? Float.NaN : fuelled / 1000 / litres; } 
        static One read(String l) { try { String[] v = l.split(","); One o = new One(); o.at = Long.parseLong(v[0]); o.seconds = Long.parseLong(v[1]); o.km = Float.parseFloat(v[2]); o.litres = Float.parseFloat(v[3]); o.fuelled = Float.parseFloat(v[4]); o.top = Float.parseFloat(v[5]); o.score = Integer.parseInt(v[6]); return o; } catch (RuntimeException x) { return null; } }
    }
    static final List<One> all = new ArrayList<>();
    private static SharedPreferences p() { return Prefs.of(app); }

    static void begin(Context c) {
        app = c; all.clear(); try (BufferedReader r = new BufferedReader(new FileReader(new File(c.getFilesDir(), file)))) { for (String l; (l = r.readLine()) != null; ) { One o = One.read(l); if (o != null) all.add(o); } } catch (IOException x) { }
        String s = p().getString("driveNow", null); One o = s == null ? null : One.read(s); long gap = System.currentTimeMillis() - p().getLong("driveNowAt", 0); e.begin(System.currentTimeMillis());
        if (o != null) { if (gap >= 0 && gap < PAUSE) { e.resume(o.at, o.seconds, o.km * 1000, o.litres, o.fuelled, o.top, s.split(",")); movedAt = System.currentTimeMillis(); } else keep(o); }
    }
    private static String line() { return String.format(Locale.ROOT, "%d,%d,%.3f,%.4f,%.0f,%.0f,%d,%d,%d,%d,%d", e.begunAt, e.seconds, e.metres / 1000, e.litres, e.fuelled, e.top, e.score(), e.hardGo, e.hardStop, e.idle, e.revved); }
    /** A finished drive as the file keeps it. */
    static String row(One x) { return String.format(Locale.ROOT, "%d,%d,%.3f,%.4f,%.0f,%.0f,%d", x.at, x.seconds, x.km, x.litres, x.fuelled, x.top, x.score); }
    private static void keep(One o) { p().edit().remove("driveNow").apply(); if (o.km < .5f) return; all.add(o); while (all.size() > 400) all.remove(0); try (FileWriter w = new FileWriter(new File(app.getFilesDir(), file))) { for (One x : all) w.write(row(x) + "\n"); } catch (IOException x) { } }

    /** Once a second, on the main thread. */
    static void second() {
        long wall = System.currentTimeMillis(), now = SystemClock.elapsedRealtime(); boolean moving = e.running() || Live.speed > 1.5f; if (moving) movedAt = wall; else if (e.metres > 0 && movedAt > 0 && wall - movedAt > PAUSE) { One o = One.read(line()); if (o != null) keep(o); e.begin(wall); told.clear(); }
        if (now - saved > 20000) { saved = now; float[] t = e.take(); SharedPreferences.Editor w = p().edit(); if (t[0] > 0) { w.putFloat("tankUsed", p().getFloat("tankUsed", 0) + t[1] + (t[0] - t[2]) / 1000 / typical()).putFloat("tankKnown", p().getFloat("tankKnown", 0) + t[2] / 1000).putFloat("tankKm", p().getFloat("tankKm", 0) + t[0] / 1000); if (p().contains("service")) w.putFloat("service", p().getFloat("service", 0) - t[0] / 1000); } if (e.metres > 50) w.putString("driveNow", line()).putLong("driveNowAt", wall); if (Engine.has(e.restVolts())) w.putFloat("restVolts", e.restVolts()); if (Engine.has(e.best60)) w.putFloat("best60", e.best60); if (Engine.has(e.best100)) w.putFloat("best100", e.best100); if (e.gears.length > 0) { StringBuilder s = new StringBuilder(); for (int i = 0; i < Engine.BINS; i++) s.append(i == 0 ? "" : ",").append(e.seen[i]); w.putString("gears", s.toString()); } w.apply(); }
        warn(now);
    }

    // ---- money and tank
    static float price() { return p().getFloat("price", 104); } static void price(float v) { p().edit().putFloat("price", Math.max(50, Math.min(200, v))).apply(); }
    static float cost(float litres) { return litres * price(); }
    /** Litres in the tank: from the car if it tells, else counted down from the last full tank; NaN when neither is known. */
    static float left() { if (Engine.has(e.level)) return e.level / 100 * TANK; return p().getBoolean("tankSet", false) ? Math.max(0, p().getFloat("tankHad", TANK) - p().getFloat("tankUsed", 0)) : Float.NaN; }
    static boolean guessed() { return !Engine.has(e.level); }
    /** What the last tank really gave, from the pump and the distance; NaN before two full tanks. */
    static float lastTank() { return p().getFloat("tankGave", Float.NaN); }
    /** For counting fuel where nothing measures it. */
    private static float typical() { float u = usual(); return Engine.has(u) ? u : 14; }
    static boolean tankSet() { return p().getBoolean("tankSet", false); }
    /** Mileage over about the last hundred kilometres. */
    static float usual() { float km = e.fuelled / 1000, l = e.litres; for (int i = all.size() - 1; i >= 0 && km < 100; i--) if (Engine.has(all.get(i).mileage())) { km += all.get(i).fuelled / 1000; l += all.get(i).litres; } return km < 2 || l < .1f ? lastTank() : km / l; }
    static float range() { return left() * (tankSet() ? typical() : usual()); }
    /** After filling to the brim, the pump shows what was really used, so the sums are put right. Returns the correction made, in percent. */
    static int filled(float litres, boolean full) {
        SharedPreferences s = p(); float used = s.getFloat("tankUsed", 0), went = s.getFloat("tankKm", 0), fix = 1; boolean known = s.getBoolean("tankSet", false) && s.getBoolean("tankFull", false); SharedPreferences.Editor w = s.edit();
        if (full) { if (known && went > 60 && litres > 5) { float gave = went / litres; if (gave > 6 && gave < 32) w.putFloat("tankGave", gave); } if (known && used > 5 && litres > 5 && s.getFloat("tankKnown", 0) > went * .8f) { fix = Engine.correct(litres, used, s.getBoolean("fixedOnce", false)); e.correction = Math.max(.5f, Math.min(2, e.correction * fix)); w.putFloat("fuelFix", e.correction).putBoolean("fixedOnce", true); } w.putFloat("tankHad", TANK).putFloat("tankUsed", 0).putFloat("tankKm", 0).putFloat("tankKnown", 0).putBoolean("tankSet", true).putBoolean("tankFull", true); }
        else if (s.getBoolean("tankSet", false)) w.putFloat("tankHad", Math.min(TANK + used, s.getFloat("tankHad", TANK) + litres)).putBoolean("tankFull", false); w.apply(); return Math.round((fix - 1) * 100);
    }

    /** Kilometres to the next service, or NaN if not set. */
    static float service() { return p().contains("service") ? p().getFloat("service", 0) : Float.NaN; }
    static void service(float km) { p().edit().putFloat("service", Math.max(0, Math.min(20000, km))).apply(); }

    /** Totals since a moment: kilometres, litres, rupees, drives. */
    static float[] since(long from) { float km = 0, l = 0; int n = 0; for (One o : all) if (o.at >= from) { km += o.km; l += o.litres; n++; } if (e.metres > 500 && e.begunAt >= from) { km += e.metres / 1000; l += e.litres; n++; } return new float[]{km, l, cost(l), n}; }
    static long monday() { Calendar c = day(); c.setFirstDayOfWeek(Calendar.MONDAY); c.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY); return c.getTimeInMillis(); } static long first() { Calendar c = day(); c.set(Calendar.DAY_OF_MONTH, 1); return c.getTimeInMillis(); }
    private static Calendar day() { Calendar c = Calendar.getInstance(); c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0); return c; }

    // ---- speaking up, one thing at a time, and never over a turn
    private static final Set<String> told = new HashSet<>(); private static final ArrayDeque<String[]> queue = new ArrayDeque<>(); private static long saidAt, hotAt;
    private static void once(String key, String what, String more) { if (told.add(key)) queue.add(new String[]{what, more}); }
    private static void warn(long now) {
        if (Obd.state == Obd.LIVE || Obd.state == Obd.SILENT) {
            if (e.hot()) { if (now - hotAt > 60000) { hotAt = now; queue.addFirst(new String[]{"Engine too hot", "Stop safely and switch it off"}); } }
            int b = e.battery(now); if (b == Engine.NOT_CHARGING) once("charge", "Battery isn't charging", "Drive to a garage, don't switch off"); else if (b == Engine.WEAK && e.running() && e.seconds > 20) once("weak", "Battery is weak", "Have it tested soon");
            if (Obd.scanned) { Set<String> old = p().getStringSet("faultsTold", Collections.emptySet()); Set<String> is = new HashSet<>(Obd.faults); if (!is.equals(old)) { List<String> n = new ArrayList<>(Obd.faults); n.removeAll(old); String worst = null; for (String f : n) if (worst == null || Faults.level(f) > Faults.level(worst)) worst = f; if (worst != null) queue.add(new String[]{n.size() == 1 ? Faults.title(worst) : n.size() + " new faults", Faults.advice(worst)}); p().edit().putStringSet("faultsTold", is).apply(); } }
            if (e.running() && e.seconds > 60) { float r = range(); if (r == r && r < 50) once("fuel", "Fuel for about " + Math.max(0, Math.round(r / 5) * 5) + " km", "Time to fill up"); }
        }
        float s = service(); if (s == s && s < 500 && e.metres > 1000) once("service", s <= 0 ? "Service is due" : "Service in " + Math.round(s / 10) * 10 + " km", "Book it when you can");
        if (!queue.isEmpty() && now - saidAt > 9500 && Live.turn() == null && !Drive.quiet()) { saidAt = now; String[] q = queue.poll(); Drive.say(q[0], q[1], 8500); }
    }
    static boolean trouble() { return Obd.scanned && !Obd.faults.isEmpty() || e.hot(); }
}
