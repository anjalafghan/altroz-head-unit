package com.altroz.nowplaying;

import java.util.*;

/** Checks how questions are packed, how patient the link is, the fill-up sums and the words for faults. */
public class ObdTest {
    static int right, wrong; static void check(String s, boolean ok, Object got) { if (ok) right++; else { wrong++; System.out.println("WRONG " + s + ": " + got); } }
    public static void main(String[] a) {
        BitSet all = new BitSet(); all.set(1, 0x60); int[] fuel = {0x04, 0x11, 0x0B, 0x10, 0x5E, 0x44, 0x03}, slow = {0x05, 0x0F, 0x2F, 0x42, 0x46, 0x5C, 0x06, 0x07, 0x33}, rare = {0x01, 0x31, 0x51};
        for (int[] g : new int[][]{fuel, slow, rare}) { Set<Integer> seen = new HashSet<>(); for (String q : Elm.pack(g, all, true)) { int n = 1; for (int i = 2; i < q.length(); i += 2) { int p = Integer.parseInt(q.substring(i, i + 2), 16); seen.add(p); n += 1 + Elm.length(p); } check("one short frame " + q, n <= 7, n); check("allowed " + q, Elm.allowed(q), q); } check("nothing left out", seen.size() == g.length, seen); }
        check("one at a time", Elm.pack(fuel, all, false).size() == 7, Elm.pack(fuel, all, false)); BitSet few = new BitSet(); few.set(4); few.set(0x0B); check("only what the car has", Elm.pack(fuel, few, true).equals(Arrays.asList("01040B")), Elm.pack(fuel, few, true));
        int last = 0; for (int i = 0; i < 20; i++) { check("ever more patient", Elm.patience(i) >= last, i); last = Elm.patience(i); } check("five minutes at most", last == 300, last);
        for (String s : new String[]{"OBDII", "OBD Advanced", "V-LINK", "vgate iCar Pro", "ELM327", "OBD2"}) check("an adapter: " + s, Elm.likely(s), s); for (String s : new String[]{"iPhone", "Redmi Note 11", "CAR-BT", null, "AirPods Pro"}) check("not an adapter: " + s, !Elm.likely(s), s);
        check("first correction in full", Math.abs(Engine.correct(22, 20, false) - 1.1f) < .001, ""); check("later ones by half", Math.abs(Engine.correct(22, 20, true) - 1.05f) < .001, ""); check("never wild", Engine.correct(40, 6, false) == 1.7f && Engine.correct(5.5f, 30, false) == .6f, "");
        check("misfire", Faults.title("P0301").equals("Cylinder 1 is misfiring") && Faults.level("P0301") == 1, Faults.title("P0301")); check("stop for these", Faults.level("P0217") == 2 && Faults.level("P0524") == 2 && Faults.level("P0300") == 2, ""); check("fine for these", Faults.level("P0420") == 0 && Faults.level("P0455") == 0, "");
        for (String s : new String[]{"P0199", "P0399", "P0499", "P0599", "P0699", "P0799", "P1234", "P2999", "B1234", "C0561", "U0299", "P3000"}) check("always some words " + s, Faults.title(s).length() > 8 && Faults.advice(s).length() > 8, Faults.title(s));
        Drives.One o = Drives.One.read("1766700000000,1860,12.400,0.8400,12100,86,91,1,2,30,4"); check("a drive is read back", o != null && o.km == 12.4f && o.score == 91 && Math.abs(o.mileage() - 14.4f) < .1, o); check("a broken line is skipped", Drives.One.read("abc,1") == null, "");
        System.out.println(right + " right, " + wrong + " wrong");
    }
}
