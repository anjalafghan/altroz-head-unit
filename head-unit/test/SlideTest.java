package com.altroz.nowplaying;
import java.util.*;
/** Run on the Mac: finger movements, and the exact volume steps each must give. */
public class SlideTest {
    static int ok, bad; static void is(int a, int b, String n) { if (a == b) ok++; else { bad++; System.out.println("WRONG " + n + ": got " + a + ", wanted " + b); } }
    static Slide go(int from, boolean both, float... xy) { Slide s = new Slide(); s.begin(xy[0], xy[1], from, both); for (int i = 2; i < xy.length; i += 2) s.move(xy[i], xy[i + 1]); return s; }
    /** A straight movement in small samples, resting at the end as a finger does. */
    static float[] line(float x0, float y0, float x1, float y1, int n) { float[] a = new float[(n + 4) * 2]; for (int i = 0; i < n + 4; i++) { float f = Math.min(1, i / (float) n); a[i * 2] = x0 + (x1 - x0) * f; a[i * 2 + 1] = y0 + (y1 - y0) * f; } return a; }
    static float[] join(float[]... p) { int n = 0; for (float[] a : p) n += a.length; float[] o = new float[n]; n = 0; for (float[] a : p) { System.arraycopy(a, 0, o, n, a.length); n += a.length; } return o; }
    public static void main(String[] v) {
        for (int n : new int[]{4, 10, 40, 200}) for (int d = 1; d <= 9; d++) { float t = 14 + d * 24 + 1; is(go(12, false, line(600, 300, 600 + t, 300, n)).level(), 12 + d, "right " + d + " in " + n); is(go(12, false, line(900, 300, 900 - t, 300, n)).level(), 12 - d, "left " + d + " in " + n); is(go(12, false, line(300, 90, 300 + t, 90, n)).level(), 12 + d, "same from anywhere"); }
        is(go(12, false, line(600, 300, 612, 302, 8)).level(), 12, "a tap that wobbles"); is(go(12, false, line(600, 300, 612, 302, 8)).on() ? 1 : 0, 0, "a tap is not a slide"); is(go(12, false, line(600, 300, 636, 300, 9)).level(), 12, "just short of one step"); is(go(12, false, line(600, 300, 639, 300, 9)).level(), 13, "just one step");
        Slide up = go(12, false, line(600, 400, 610, 200, 20)); is(up.lost() ? 1 : 0, 1, "upwards is not volume"); is(up.level(), 12, "upwards changes nothing"); is(go(12, false, line(600, 300, 700, 380, 20)).on() ? 1 : 0, 1, "slightly slanted still counts"); is(go(12, false, line(600, 300, 680, 390, 20)).lost() ? 1 : 0, 1, "steep is not volume");
        is(go(12, false, join(line(600, 300, 663, 300, 10), line(663, 300, 663, 560, 20), line(663, 560, 711, 560, 10))).level(), 16, "drifting down half way does not matter");
        // shaking by 6 around a step's edge must not flicker
        Slide s = new Slide(); s.begin(600, 300, 12); int flips = 0, last = 12; Random r = new Random(5); for (int i = 0; i < 400; i++) { float x = i < 20 ? 600 + i * 3.1f : 664 + (r.nextFloat() - .5f) * 11; int l = s.move(x, 300 + (r.nextFloat() - .5f) * 12); if (l != last) { flips++; last = l; } } is(flips, 2, "steady on a rough road"); is(last, 14, "rough road level");
        s = new Slide(); s.begin(600, 300, 12); int most = 0; for (int i = 0; i < 30; i++) most = Math.max(most, s.move(i == 17 ? 700 : 600 + Math.min(i, 20) * 2, 300)); is(most, 13, "one wild sample is ignored");
        is(go(12, false, line(100, 300, 1000, 300, 60)).level(), 22, "never more than ten louder at once"); is(go(12, false, line(1000, 300, 100, 300, 60)).level(), 0, "all the way down in one go"); is(go(27, false, line(100, 300, 900, 300, 60)).level(), 30, "stops at the top");
        is(go(12, false, join(line(100, 300, 1000, 300, 60), line(1000, 300, 994 - 24, 300, 10))).level(), 21, "turning back at the limit works at once"); is(go(2, false, join(line(900, 300, 500, 300, 30), line(500, 300, 500 + 30, 300, 10))).level(), 1, "turning back at silence works at once");
        is(go(12, false, join(line(600, 300, 711, 300, 20), line(711, 300, 711 - 20, 300, 10))).level(), 15, "a little back"); is(go(12, false, join(line(600, 300, 711, 300, 20), line(711, 300, 600 + 14, 300, 20))).level(), 12, "back to the start point");
        is(go(12, true, line(700, 400, 700, 400 - 14 - 24 * 5 - 1, 20)).level(), 17, "upright: up is louder"); is(go(12, true, line(700, 200, 700, 200 + 14 + 24 * 5 + 1, 20)).level(), 7, "upright: down is quieter"); is(go(12, true, line(500, 300, 700, 310, 20)).lost() ? 1 : 0, 1, "upright: sideways is not volume"); is(go(12, true, line(700, 100, 760, 100 + 14 + 24 * 6 + 1, 20)).level(), 6, "upright: a slanted thumb still works"); is(go(12, true, line(700, 500, 700, 40, 30)).level(), 22, "upright: never more than ten louder");
        Slide e = go(12, false, line(600, 300, 663, 300, 10)); e.end(); e.move(900, 300); is(e.level(), 14, "nothing after lifting");
        System.out.println(ok + " right, " + bad + " wrong"); if (bad > 0) System.exit(1);
    }
}
