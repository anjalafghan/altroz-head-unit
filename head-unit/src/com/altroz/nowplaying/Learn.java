package com.altroz.nowplaying;

import java.util.*;

/** How long this driver really takes, against what the route service says: by kind of road and time of day, and by name for roads driven often. Plain Java; kept as one short text on the unit and nowhere else. */
class Learn {
    /** Busy mornings and evenings, the day between, and the night. */ static int part(int hour) { return hour >= 8 && hour < 11 || hour >= 17 && hour < 21 ? 0 : hour >= 6 && hour < 23 ? 1 : 2; }
    static int band(double kmh) { return kmh < 45 ? 0 : kmh < 75 ? 1 : 2; }
    private static final double[] START = {1 / .62, 1 / .65, 1 / .85}; private static final int ROADS = 150;
    private static class Fact { double ratio, km; } private final LinkedHashMap<String, Fact> known = new LinkedHashMap<>(64, .75f, true);
    /** The real time for a piece the service says takes this long. */
    double real(double metres, double seconds, String road, int hour) {
        if (seconds <= 0) return 0; int b = band(metres / seconds * 3.6), p = part(hour); double r = START[b]; Fact f = known.get(b + "" + p); if (f != null) r = mix(r, f, 15); f = road.isEmpty() ? null : known.get(p + road); if (f != null) r = mix(r, f, 4); return seconds * r;
    }
    /** Trusts what was learned more with every kilometre. */
    private static double mix(double r, Fact f, double half) { double w = f.km / (f.km + half); return r * (1 - w) + f.ratio * w; }
    /** One stretch driven. Long stops and impossible times teach nothing. */
    void drove(double metres, double said, double took, String road, int hour) {
        if (metres < 400 || said <= 0 || took <= 0) return; double r = took / said; if (r < .5 || r > 6 || took > said * 2 + 900) return; int b = band(metres / said * 3.6), p = part(hour); add(b + "" + p, r, metres / 1000, 60); if (!road.isEmpty() && road.length() < 40 && road.indexOf('|') < 0) add(p + road, r, metres / 1000, 12);
        while (known.size() > ROADS) { Iterator<Map.Entry<String, Fact>> i = known.entrySet().iterator(); Map.Entry<String, Fact> e = i.next(); while (e.getKey().length() == 2 && i.hasNext()) e = i.next(); i.remove(); }
    }
    private void add(String k, double r, double km, double most) { Fact f = known.get(k); if (f == null) { f = new Fact(); known.put(k, f); } f.ratio = (f.ratio * f.km + r * km) / (f.km + km); f.km = Math.min(most, f.km + km); }
    String text() { StringBuilder s = new StringBuilder(); for (Map.Entry<String, Fact> e : known.entrySet()) s.append(e.getKey()).append('|').append(Math.round(e.getValue().ratio * 1000)).append('|').append(Math.round(e.getValue().km * 100)).append('\n'); return s.toString(); }
    void read(String s) { known.clear(); if (s != null) for (String l : s.split("\n")) { String[] p = l.split("\\|"); if (p.length == 3) try { Fact f = new Fact(); f.ratio = Integer.parseInt(p[1]) / 1000.0; f.km = Integer.parseInt(p[2]) / 100.0; if (f.ratio > .3 && f.ratio < 7) known.put(p[0], f); } catch (NumberFormatException e) { } } }
}
