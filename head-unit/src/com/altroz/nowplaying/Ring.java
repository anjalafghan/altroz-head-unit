package com.altroz.nowplaying;

import java.util.*;

/** The calls on the connected phone: which one matters now, what can be done with it, and how the last one ended. Plain Java, tested on its own. */
class Ring {
    static final int ACTIVE = 0, HELD = 1, DIALING = 2, ALERTING = 3, INCOMING = 4, WAITING = 5, PARKED = 6, OVER = 7;
    /** Ways to take a call: the only one, keeping the other on hold, or ending the other. */ static final int PLAIN = 0, HOLD = 1, END = 2;
    static class One { String id = "", number = "", name = "", kind = ""; int state = -1; boolean out, answered; /** When it began to ring, and when somebody answered. */ long from, since; Object raw; }
    private final Map<String, One> all = new LinkedHashMap<>(); /** The call that has just ended, and in what way. */ One last; String how = ""; long lastAt; private String refused = "";

    /** News of one call. True when something to show has changed. */
    boolean heard(String id, int state, String number, boolean out, Object raw, long now) {
        One o = all.get(id); if (o == null) { if (state == OVER || state < 0) return false; if (all.isEmpty()) last = null; o = new One(); o.id = id; o.from = now; all.put(id, o); }
        boolean news = o.state != state; if (number != null && !number.isEmpty() && !number.equals(o.number)) { o.number = number; o.name = o.kind = ""; news = true; } o.out |= out || state == DIALING || state == ALERTING; if (raw != null) o.raw = raw; o.state = state;
        if (state == ACTIVE && !o.answered) { o.answered = true; o.since = now; } if (state != OVER) return news;
        all.remove(id); last = o; lastAt = now; how = o.answered ? "Call ended" : o.out ? "No answer" : refused.equals(id) ? "Declined" : "Missed call"; return true;
    }
    /** The phone has gone, and every call with it. */
    boolean lost(long now) { if (all.isEmpty()) return false; last = main(); lastAt = now; how = "Phone disconnected"; all.clear(); return true; }
    void refuse(One o) { refused = o.id; }
    boolean any() { return !all.isEmpty(); } int count() { return all.size(); }
    private One in(int... states) { for (int s : states) for (One o : all.values()) if (o.state == s) return o; return null; }
    One ringing() { return in(INCOMING, WAITING); } One talking() { return in(ACTIVE); } One waiting() { return in(HELD, PARKED); } One calling() { return in(DIALING, ALERTING); }
    /** The one the screen is about. */ One main() { One o = ringing(); if (o == null) o = calling(); if (o == null) o = talking(); if (o == null) o = waiting(); return o; }
    /** Somebody else on the line while this one is shown, or null. */ One other() { One m = main(); for (One o : all.values()) if (o != m) return o; return null; }
    /** Just missed: worth offering to ring back. */ boolean missed() { return last != null && how.equals("Missed call") && last.number.length() > 2; }
    static String clock(long ms) { long s = Math.max(0, ms / 1000); return s < 3600 ? String.format(Locale.ENGLISH, "%02d:%02d", s / 60, s % 60) : String.format(Locale.ENGLISH, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60); }
    /** "98765 43210" out of +919876543210; other numbers stay as they are. */
    static String neat(String n) { if (n == null) return ""; String d = n.replaceAll("[^0-9+]", ""); String k = d.startsWith("+91") ? d.substring(3) : d.length() == 11 && d.startsWith("0") ? d.substring(1) : d; return k.matches("[6-9][0-9]{9}") ? k.substring(0, 5) + " " + k.substring(5) : d; }
    /** What to call somebody: the name, else the number, else that it is hidden. */
    static String title(One o, boolean names) { if (o == null) return ""; if (!names) return "Private call"; if (!o.name.isEmpty()) return o.name; String n = neat(o.number); return n.length() > 1 ? n : "Hidden number"; }
}
