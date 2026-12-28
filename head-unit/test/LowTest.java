package com.altroz.nowplaying;
import java.io.*; import java.util.*;
/** Run on the Mac: choosing channels, cutting questions up, and answers that arrive in pieces. */
public class LowTest {
    static int ok, bad; static void is(boolean a, String n) { if (a) ok++; else { bad++; System.out.println("WRONG " + n); } }
    static String u(String s) { return "0000" + s + "-0000-1000-8000-00805F9B34FB"; } static Low.Way w(String s, String i, boolean t, boolean h) { return new Low.Way(u(s), u(i), t, h); }
    public static void main(String[] v) throws Exception {
        List<Low.Way> l = new ArrayList<>(Arrays.asList(w("1800", "2a00", false, false), w("180f", "2a19", false, true), w("fff0", "fff1", false, true), w("fff0", "fff2", true, false))); Low.Way[] p = Low.pick(l); is(p != null && p[0].id.contains("fff1") && p[1].id.contains("fff2"), "usual one");
        p = Low.pick(Arrays.asList(w("ffe0", "ffe1", true, true))); is(p != null && p[0] == p[1], "one channel for both"); p = Low.pick(Arrays.asList(w("18f0", "2af1", true, false), w("18f0", "2af0", false, true))); is(p != null && p[0].id.contains("2af0") && p[1].id.contains("2af1"), "18f0"); p = Low.pick(Arrays.asList(w("fff0", "fff1", true, true))); is(p != null, "fff1 alone for both"); p = Low.pick(Arrays.asList(w("180f", "2a19", true, true), w("abc0", "abc1", false, true), w("abc0", "abc2", true, false))); is(p != null && p[0].id.contains("abc1"), "an unknown make"); is(Low.pick(Arrays.asList(w("1800", "2a00", true, false), w("180f", "2a19", false, true))) == null, "a watch or a phone is none"); is(Low.pick(new ArrayList<>()) == null, "nothing");
        is(Low.pieces("010C0D050F1142\r and more".getBytes(), 20).size() == 2 && Low.pieces(new byte[40], 20).size() == 2 && Low.pieces(new byte[0], 20).isEmpty(), "pieces of twenty");
        Low.Pipe q = new Low.Pipe(); new Thread(() -> { try { for (String s : new String[]{"41 0", "C 1A ", "", "F8\r\r>"}) { q.put(s.getBytes()); Thread.sleep(15); } Thread.sleep(30); q.close(); } catch (InterruptedException e) { } }).start(); StringBuilder b = new StringBuilder(); int c; while ((c = q.read()) >= 0) b.append((char) c); is(b.toString().equals("41 0C 1A F8\r\r>"), "pieces joined: " + b); is(q.read() == -1, "closed stays closed");
        Low.Pipe a = new Low.Pipe(); a.put(new byte[]{1, 2, 3}); a.read(); is(a.available() == 2, "how much is waiting"); a.put(new byte[]{(byte) 200}); a.read(); a.read(); is(a.read() == 200 && a.available() == 0, "bytes above 127");
        for (String n : new String[]{"MODAXE", "OBDII", "OBDBLE", "IOS-Vlink", "V-LINK", "Android-Vlink", "ELM327 v2.2", "Modaxe-BT"}) is(Elm.likely(n), "recognised " + n); for (String n : new String[]{"iPhone", "Redmi Note 11", "Galaxy Watch", null}) is(!Elm.likely(n), "not taken for one: " + n); System.out.println(ok + " right, " + bad + " wrong");
    }
}
