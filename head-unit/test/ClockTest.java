package com.altroz.nowplaying;
import java.util.*;
/** Run on the Mac: whatever pauses the scene, it must go on from where it stopped. */
public class ClockTest {
    static int ok, bad; static void is(boolean a, String n) { if (a) ok++; else { bad++; System.out.println("WRONG " + n); } }
    public static void main(String[] v) {
        Clock c = new Clock(); is(c.at(5000) == 0, "nothing moves before it starts"); c.go(true, 5000); is(c.at(5000) == 0, "starts at the beginning");
        double was = c.at(9000); is(Math.abs(was - (4000 - 225)) < 1, "runs as fast as real time"); c.go(false, 9000); is(c.at(9000) == was, "stops at once"); is(c.at(60000) == was, "stays put for 51 seconds");
        c.go(true, 60000); is(c.at(60000) == was, "goes on from the same picture"); is(c.at(60016) - was < 1, "picks up gently"); is(Math.abs(c.at(61000) - c.at(60900) - 100) < .01, "back to full speed"); c.go(true, 61000); is(Math.abs(c.at(61100) - c.at(61000) - 100) < .01, "going twice changes nothing");
        Random r = new Random(7); c = new Clock(); long t = 0; double last = 0; boolean on = false; int jumps = 0, back = 0; for (int i = 0; i < 20000; i++) { int step = r.nextInt(50) == 0 ? r.nextInt(8000) : 16; if (step > 16 && on) step = 16; t += step; double n = c.at(t); if (n - last > step + .01 || n - last > 16.01) jumps++; if (n < last) back++; last = n; if (r.nextInt(25) == 0) { on = !on; c.go(on, t); if (Math.abs(c.at(t) - n) > 1e-6) jumps++; } }
        is(jumps == 0, "never jumps, in 20000 pictures with random pauses"); is(back == 0, "never runs backwards"); System.out.println("Clock: " + ok + " right, " + bad + " wrong");
    }
}
