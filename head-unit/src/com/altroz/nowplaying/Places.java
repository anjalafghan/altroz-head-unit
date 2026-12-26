package com.altroz.nowplaying;

import java.io.*;
import java.util.*;

/** Which scenery belongs to where the car is. Worked out on the unit alone; nothing is sent. Plain Java, tested on its own. */
class Places {
    static final String[] NAMES = {"mumbai", "navi", "lonavala", "pawna", "ghats", "goa"};
    /** As shown beside the date. */ static String title(String p) { switch (p) { case "mumbai": return "Mumbai"; case "navi": return "Navi Mumbai"; case "lonavala": return "Lonavala"; case "pawna": return "Pawna Lake"; case "ghats": return "Western Ghats"; case "goa": return "Goa"; default: return ""; } }
    /** The line of the Western Ghats from north to south: latitude, then longitude of the crest. */
    private static final double[] CREST = {20.2, 73.60, 19.70, 73.56, 19.34, 73.72, 19.07, 73.53, 18.76, 73.38, 18.45, 73.43, 17.92, 73.66, 17.40, 73.76, 16.80, 73.83, 16.40, 73.86, 15.95, 74.02, 15.40, 74.28, 14.90, 74.45, 14.00, 74.75};
    /** Empty for anywhere without scenery of its own. */
    static String at(double lat, double lon) {
        if (near(lat, lon, 18.67, 73.49) < 7.5 && near(lat, lon, 18.67, 73.49) < near(lat, lon, 18.752, 73.405)) return "pawna"; if (near(lat, lon, 18.752, 73.405) < 9) return "lonavala";
        if (lat > 14.88 && lat < 15.81 && lon > 73.6 && lon < crest(lat) - .02) return "goa";
        // Thane creek and the harbour divide the two cities.
        if (lat > 18.80 && lat < 19.185 && lon > (lat < 18.94 ? 72.87 : lat < 18.968 ? 72.93 : 72.972) && lon < 73.24) return "navi"; if (lat > 18.86 && lat < 19.52 && lon > 72.70 && lon < (lat > 19.185 ? 73.20 : 72.98)) return "mumbai";
        return Math.abs(lon - crest(lat)) < .195 && lat < 20.2 && lat > 14 ? "ghats" : "";
    }
    private static double crest(double lat) { for (int i = 0; i < CREST.length - 2; i += 2) if (lat <= CREST[i] && lat >= CREST[i + 2]) return CREST[i + 1] + (CREST[i + 3] - CREST[i + 1]) * (CREST[i] - lat) / (CREST[i] - CREST[i + 2]); return -999; }
    /** Kilometres, near enough at these latitudes. */
    private static double near(double a, double b, double c, double d) { return Math.hypot((a - c) * 110.6, (b - d) * 111.3 * Math.cos(Math.toRadians(c))); }

    /** Changes only while the car has stood still for a while, or when nothing is showing yet, so it never happens on the move. */
    private String now; private long still, seen;
    String now() { return now == null ? "" : now; }
    void begin(String kept) { if (now == null) now = kept; }
    /** True when the scenery should change. */
    boolean moved(double lat, double lon, float speed, long ms) { boolean woke = seen == 0 || ms - seen > 180000; seen = ms; /* the first look after the car was off may change it at once */ if (speed > 1) { still = 0; return false; } if (still == 0) still = Math.max(1, ms); String p = at(lat, lon); if (p.equals(now()) && now != null) return false; if (now != null && !woke && ms - still < 45000) return false; now = p; return true; }

    /** Where the open sky ends in each place, and how much shade its words need. */
    private static Map<String, float[]> facts; static float[] fact(String key) { return facts == null ? null : facts.get(key); }
    static void read(InputStream in) { if (facts != null) return; Map<String, float[]> m = new HashMap<>(); try (BufferedReader r = new BufferedReader(new InputStreamReader(in))) { for (String l; (l = r.readLine()) != null; ) { String[] a = l.split(" "); float[] v = new float[a.length - 1]; for (int i = 0; i < v.length; i++) v[i] = Float.parseFloat(a[i + 1]); m.put(a[0], v); } facts = m; } catch (IOException | RuntimeException e) { } }
}
