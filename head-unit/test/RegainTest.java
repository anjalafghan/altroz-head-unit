package com.altroz.nowplaying;
/** Run on the Mac: when music is started again after Siri, with the moments from the car's own log. */
public class RegainTest {
    static int ok, bad; static void is(boolean a, String n) { if (a) ok++; else { bad++; System.out.println("WRONG " + n); } }
    static Regain start() { Regain r = new Regain(); r.playing(true, 0); r.link(true, 48188); r.playing(false, 48470); return r; }
    static boolean ever(Regain r, long from) { for (long t = from; t < from + 15000; t += 100) if (r.take(t)) return true; return false; }
    public static void main(String[] v) {
        Regain r = start(); r.playing(true, 55011); is(!r.take(55100), "nothing while it plays"); r.link(false, 55857); r.playing(false, 56260); is(r.due(56260) == 700, "waits a moment"); is(!r.take(56500), "not yet"); is(r.take(56960), "starts it again, first time in the car"); is(!r.take(57100), "only once"); r.playing(true, 57400); is(!ever(r, 57500), "then leaves it");
        r = start(); r.playing(true, 55000); r.playing(false, 55500); is(!r.take(56300), "not while the link is open"); r.link(false, 58000); is(!r.take(58500), "nor right after"); is(r.take(58700), "but then");
        r = start(); r.link(false, 60000); is(!ever(r, 60000), "asked Siri to pause: stays quiet");
        r = start(); r.playing(true, 55000); r.link(false, 55800); is(!ever(r, 55800), "the music simply goes on"); r.playing(false, 70000); is(!ever(r, 70000), "paused later on the phone");
        r = start(); r.playing(true, 55000); r.link(false, 55800); r.hand(); r.playing(false, 56500); is(!ever(r, 56500), "paused by hand");
        r = new Regain(); r.playing(true, 100000); r.playing(false, 101000); is(!ever(r, 101000), "a short listen without any call");
        r = start(); r.playing(true, 55000); r.link(false, 55800); long t = 56000; int n = 0; for (int i = 0; i < 6; i++) { r.playing(false, t); boolean got = false; for (long q = t; q < t + 3000; q += 100) if (r.take(q)) { got = true; n++; t = q; break; } if (!got) break; r.playing(true, t + 300); t += 800; } is(n == 2, "gives up after two tries, did " + n);
        System.out.println("Regain: " + ok + " right, " + bad + " wrong");
    }
}
