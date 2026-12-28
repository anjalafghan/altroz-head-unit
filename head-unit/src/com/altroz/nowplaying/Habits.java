package com.altroz.nowplaying;

import java.util.*;

/** Remembers where drives began and ended, and says where this one usually goes. Plain Java, tested on its own; what it knows never leaves the unit. */
class Habits {
    static final int KEEP = 200; static final long OLD = 90L * 86400000; private static final double SAME = 300;
    static class Drive { double la, lo, ta, to; long from, till; }
    static class Guess { double la, lo; int minutes, times; }
    final List<Drive> drives = new ArrayList<>(); private final TimeZone zone; Habits(TimeZone z) { zone = z; }
    static double gap(double a, double b, double c, double d) { return Math.hypot((c - a) * 110574, (d - b) * 111320 * Math.cos(Math.toRadians(a))); }
    /** One finished drive. Very short ones say nothing about where someone goes. */
    boolean drove(double la, double lo, long from, double ta, double to, long till) { if (gap(la, lo, ta, to) < 600 || till - from < 120000 || till - from > 8 * 3600000L) return false; Drive d = new Drive(); d.la = la; d.lo = lo; d.ta = ta; d.to = to; d.from = from; d.till = till; drives.add(d); while (drives.size() > KEEP) drives.remove(0); return true; }
    private int hourly(long t, boolean day) { Calendar c = Calendar.getInstance(zone); c.setTimeInMillis(t); int w = c.get(Calendar.DAY_OF_WEEK); return day ? w == Calendar.SATURDAY || w == Calendar.SUNDAY ? 1 : 0 : c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE); }
    /** The usual end of a drive from here at this hour on this kind of day: at least three times, and clearly more often than anywhere else. Null when there is none. */
    Guess next(double la, double lo, long now) {
        List<Drive> l = new ArrayList<>(); int m = hourly(now, false), k = hourly(now, true); for (Drive d : drives) { if (now - d.from > OLD || now < d.from || gap(la, lo, d.la, d.lo) > SAME || hourly(d.from, true) != k) continue; int far = Math.abs(hourly(d.from, false) - m); if (Math.min(far, 1440 - far) <= 90) l.add(d); }
        List<Drive> best = new ArrayList<>(); for (Drive a : l) { List<Drive> g = new ArrayList<>(); for (Drive b : l) if (gap(a.ta, a.to, b.ta, b.to) <= SAME) g.add(b); if (g.size() > best.size()) best = g; }
        if (best.size() < 3 || best.size() < l.size() * .6) return null; Guess g = new Guess(); long[] t = new long[best.size()]; for (int i = 0; i < t.length; i++) { Drive d = best.get(i); g.la += d.ta / t.length; g.lo += d.to / t.length; t[i] = d.till - d.from; } Arrays.sort(t); g.minutes = Math.max(1, Math.round(t[t.length / 2] / 60000f)); g.times = t.length; return g;
    }
    String text() { StringBuilder b = new StringBuilder(); for (Drive d : drives) b.append(String.format(Locale.ENGLISH, "%.5f,%.5f,%d,%.5f,%.5f,%d;", d.la, d.lo, d.from / 1000, d.ta, d.to, d.till / 1000)); return b.toString(); }
    void read(String s) { drives.clear(); for (String x : s.split(";")) { String[] a = x.split(","); if (a.length == 6) try { drove(Double.parseDouble(a[0]), Double.parseDouble(a[1]), Long.parseLong(a[2]) * 1000, Double.parseDouble(a[3]), Double.parseDouble(a[4]), Long.parseLong(a[5]) * 1000); } catch (NumberFormatException e) { } } }
}
