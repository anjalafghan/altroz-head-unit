package com.altroz.nowplaying;

import java.util.*;

/** One route and where the car is on it. Plain Java, so whole drives can be replayed on a computer. Lengths in metres. */
class Route {
    static class Step { /** Metres from the start of the route. */ float at; int way, exit; String say = "", road = ""; }
    static final int ON = 0, UNSURE = 1, OFF = 2, ARRIVED = 3;
    /** Further than this from the road is not on it, before the GPS's own doubt is added. */
    private static final float NEAR = 32, BEHIND = 60, AHEAD = 400;
    final double[] lat, lon; final float[] cum; final List<Step> steps = new ArrayList<>(); final float length; private final double kx;
    /** Metres done, and how far the last place was from the road. */ float pos; float aside; private int out; private long outSince; private boolean begun; /** The furthest it has been; well behind that is the wrong way. */ private float top; private long seen; private float jump = -1; private int jumps;

    Route(double[] lat, double[] lon) {
        this.lat = lat; this.lon = lon; kx = 111320 * Math.cos(Math.toRadians(lat[0])); cum = new float[lat.length]; double s = 0; for (int i = 1; i < lat.length; i++) { s += Math.hypot((lon[i] - lon[i - 1]) * kx, (lat[i] - lat[i - 1]) * 110574); cum[i] = (float) s; } length = (float) s;
    }
    /** The road line as the service packs it, six decimals. */
    static double[][] line(String p) {
        double[] a = new double[p.length()], o = new double[p.length()]; int n = 0, i = 0; long y = 0, x = 0;
        while (i < p.length()) { long[] d = new long[2]; for (int k = 0; k < 2; k++) { long r = 0; int sh = 0, b; do { b = p.charAt(i++) - 63; r |= (long) (b & 31) << sh; sh += 5; } while (b >= 32 && i < p.length()); d[k] = (r & 1) != 0 ? ~(r >> 1) : r >> 1; } y += d[0]; x += d[1]; a[n] = y / 1e6; o[n++] = x / 1e6; }
        return new double[][]{Arrays.copyOf(a, n), Arrays.copyOf(o, n)};
    }

    private int from;
    /** Adds what the service calls a manoeuvre, in order; those that need nothing from the driver are left out. */
    void add(String type, String turn, int exit, String road, double la, double lo) {
        int k = from; float best = 1e9f; for (int i = from; i < lat.length; i++) { float d = (float) Math.hypot((lon[i] - lo) * kx, (lat[i] - la) * 110574); if (d < best - .5f) { best = d; k = i; } if (d < 1.5f) break; } if (best < 60) from = k; else k = from;
        if (type.equals("depart") || type.equals("new name") && !(turn.equals("left") || turn.equals("right") || turn.startsWith("sharp") || turn.equals("uturn")) || type.equals("notification") || type.startsWith("exit ") || type.equals("merge") && !turn.startsWith("sharp")) return; boolean ring = type.equals("roundabout") || type.equals("rotary"), end = type.equals("arrive");
        int way = end ? Live10.ARRIVE : ring ? Live10.ROUND : way(turn); boolean ahead = way == Live10.STRAIGHT && (type.equals("turn") || type.equals("end of road")); if (way == Live10.STRAIGHT && !ahead && !type.equals("fork") && !type.endsWith(" ramp")) return;
        Step s = new Step(); s.at = end ? length : cum[k]; s.way = way; s.exit = ring ? exit : 0; s.road = road == null ? "" : road; s.say = end ? "Arrive" : ahead ? "Go straight" : type.equals("on ramp") ? "Take the ramp" + aim(way) : type.equals("off ramp") ? "Take the exit" + aim(way) : ring ? exit > 0 ? "Roundabout, exit " + exit : "Roundabout" : type.equals("fork") ? way == Live10.STRAIGHT ? "Keep straight" : side(way) < 0 ? "Keep left" : "Keep right" : words(way); steps.add(s);
    }
    static int way(String t) { switch (t == null ? "" : t) { case "left": return 2; case "right": return 3; case "slight left": return 4; case "slight right": return 5; case "sharp left": return 6; case "sharp right": return 7; case "uturn": return 8; default: return 1; } }
    private static String aim(int w) { return side(w) < 0 ? " left" : side(w) > 0 ? " right" : ""; }
    /** The service counts on empty roads at the limit. In Indian traffic town streets take over half as long again, highways somewhat longer. A rough figure, still without live traffic. */
    static double real(double metres, double seconds) { if (seconds <= 0) return 0; double v = metres / seconds * 3.6; return seconds / (v < 45 ? .62 : v < 75 ? .65 : .85); }
    static int side(int w) { return w == 2 || w == 4 || w == 6 ? -1 : w == 3 || w == 5 || w == 7 || w == 8 ? 1 : 0; }
    static String words(int w) { return new String[]{"", "Continue", "Turn left", "Turn right", "Slight left", "Slight right", "Sharp left", "Sharp right", "Make a U-turn", "Roundabout", "Arrive"}[w]; }
    /** The same numbers as Live, repeated so this file stands alone. */
    private static class Live10 { static final int STRAIGHT = 1, ROUND = 9, ARRIVE = 10; }

    /** A turn is due here or was just now; away from turns a gap is more likely a hairpin and a slow GPS. */ private boolean turnBy(float m) { for (Step s : steps) if (Math.abs(s.at - m) < 60) return true; return false; }
    private float hitAt, hitAside; private int leaving; private float leftAt, driven; private boolean stuck;
    /** Which way the car points, or NaN when it is too slow to tell. */ private float head = Float.NaN;
    /** How far a piece of the road points away from the car, 0 to 180; 0 when the car's own direction is unknown. */
    private float turned(int i) { if (Float.isNaN(head)) return 0; double dx = (lon[i] - lon[i - 1]) * kx, dy = (lat[i] - lat[i - 1]) * 110574; if (dx == 0 && dy == 0) return 0; double d = Math.abs(Math.toDegrees(Math.atan2(dx, dy)) - head) % 360; return (float) (d > 180 ? 360 - d : d); }
    /** The same for the road around a mark, taking the best piece, as a car in a bend points along neither. */
    private float turnedNear(float m) { float best = 180; int i = Arrays.binarySearch(cum, Math.max(0, m - 30)); i = Math.max(1, i < 0 ? -i - 1 : i); for (; i < cum.length && cum[i - 1] <= m + 30; i++) best = Math.min(best, turned(i)); return best; }
    /** The nearest point of the road between two marks. Where the road doubles back, runs beside itself or crosses itself, the part that points the car's way and lies closest to where the car should be by now wins. */
    private void nearest(double la, double lo, float a, float b, float expect, float weight) {
        hitAside = 1e9f; float best = 1e9f; int i = Arrays.binarySearch(cum, a); i = Math.max(1, i < 0 ? -i - 1 : i); double px = lo * kx, py = la * 110574;
        for (; i < cum.length && cum[i - 1] <= b; i++) { double x0 = lon[i - 1] * kx, y0 = lat[i - 1] * 110574, dx = lon[i] * kx - x0, dy = lat[i] * 110574 - y0, l = dx * dx + dy * dy, t = l == 0 ? 0 : Math.max(0, Math.min(1, ((px - x0) * dx + (py - y0) * dy) / l)); float d = (float) Math.hypot(px - x0 - t * dx, py - y0 - t * dy); float m = cum[i - 1] + (float) t * (cum[i] - cum[i - 1]), score = d + weight * Math.abs(m - expect) + Math.max(0, turned(i) - 50) * .5f; if (score < best) { best = score; hitAside = d; hitAt = m; } }
    }
    int at(double la, double lo, float doubt, float speed, long now) { return at(la, lo, doubt, speed, Float.NaN, now); }
    /** A new place from the GPS: its doubt in metres, the car's speed in metres a second, its direction in degrees or NaN, and the time in ms. */
    int at(double la, double lo, float doubt, float speed, float bearing, long now) {
        head = speed > 3 ? bearing : Float.NaN; boolean knows = !Float.isNaN(head);
        float shaky = Math.min(40, Math.max(0, doubt - 8) * 2), near = NEAR + shaky; float gone = begun ? speed * Math.min(90, (now - seen) / 1000f) : 0; seen = now; nearest(la, lo, begun ? Math.max(0, pos - BEHIND) : 0, Math.min(length, begun ? pos + AHEAD + gone : 1500), pos + gone, .15f);
        float was = aside; aside = hitAside; float bend = knows ? turnedNear(hitAt) : 0; boolean astray = bend > 65;
        // Straight on where the road turned: the gap grows with every place, long before it is wide.
        if (knows && begun && aside > was + 3) { if (leaving++ == 0) { leftAt = pos; driven = 0; } driven += gone; stuck = hitAt - leftAt < driven * .5f; } else leaving = 0;
        if (leaving >= 3 && stuck && aside > (turnBy(pos) ? 24 : 42) + shaky) { if (out++ == 0) outSince = now; out = Math.max(out, 3); return OFF; }
        if (knows && bend < 25) near += 15;
        if (hitAside <= near) { if (!astray && (knows || hitAt > top - 55)) { pos = hitAt; top = knows ? pos : Math.max(top, pos); begun = true; out = 0; jumps = 0; return length - pos < 25 ? ARRIVED : ON; } }
        // Perhaps further along the same route, after a short cut; it has to hold for three places in a row.
        else if (begun) { float mine = hitAside; nearest(la, lo, pos + AHEAD, length, 0, 0); if (hitAside < 20 && (!knows || turnedNear(hitAt) < 50)) { jumps = jump >= 0 && Math.abs(hitAt - jump) < 150 ? jumps + 1 : 1; jump = hitAt; if (jumps >= 3) { pos = top = hitAt; out = jumps = 0; return ON; } } else jumps = 0; aside = mine; }
        // Pointing another way than the road is a surer sign than being beside it, and shows seconds sooner.
        if (speed < 1.5f) return UNSURE; if (out++ == 0) outSince = now; return astray ? out >= (shaky > 10 ? 4 : 3) && now - outSince >= 2000 ? OFF : UNSURE : out >= 4 && now - outSince >= 4000 ? OFF : UNSURE;
    }
    /** Where a mark on the route lies. */
    double[] place(float m) { int i = Arrays.binarySearch(cum, m); i = Math.max(1, Math.min(cum.length - 1, i < 0 ? -i - 1 : i)); double t = Math.max(0, Math.min(1, (m - cum[i - 1]) / Math.max(.01, cum[i] - cum[i - 1]))); return new double[]{lat[i - 1] + t * (lat[i] - lat[i - 1]), lon[i - 1] + t * (lon[i] - lon[i - 1])}; }
    /** The step to show now, or null after the last. One just passed stays for a moment. */
    Step next() { return next(pos); } Step next(float p) { for (Step s : steps) if (s.at > p - 6) return s; return null; }
    /** Stretches as the service timed them: where each ends, its seconds and its road. */ final List<float[]> parts = new ArrayList<>(); final List<String> on = new ArrayList<>();
    Step after(Step s) { int i = steps.indexOf(s) + 1; return i > 0 && i < steps.size() ? steps.get(i) : null; }
    int metres(Step s) { return Math.max(0, Math.round(s.at - pos)); }
    /** The road's name, with the turn that follows at once: ", then left". */
    String road(Step s) { Step n = after(s); if (n == null || n.at - s.at > 120) return s.road; String t = n.way == 10 ? "then arrive" : n.way == 9 ? "then roundabout" : side(n.way) < 0 ? "then left" : side(n.way) > 0 ? "then right" : ""; return t.isEmpty() ? s.road : s.road.isEmpty() ? t : s.road + ", " + t; }
    float togo() { return Math.max(0, length - pos); }
}
