package com.altroz.nowplaying;

import java.util.*;

/** The language of an ELM327 adapter: what may be asked and how to read the answers. Plain logic, tested on its own. It can only ask; anything that would change the car is refused here. */
final class Elm {
    private Elm() { }
    private static final Set<String> SETUP = new HashSet<>(Arrays.asList("ATZ", "ATE0", "ATL0", "ATS0", "ATH0", "ATM0", "ATSP0", "ATAT1", "ATAT2", "ATRV", "ATI", "ATDPN", "ATPC"));
    /** Reading live values (01), what was stored with a fault (02), faults (03, 07, 0A) and car information (09). Clearing faults (04) and every control command are missing on purpose. */
    static boolean allowed(String s) { return SETUP.contains(s) || s.matches("0[12]([0-9A-F]{2}){1,6}") || s.matches("0[37A]") || s.matches("09[0-9A-F]{2}"); }

    static final int GOOD = 0, NOTHING = 1, NO_CAR = 2, CONFUSED = 3;
    static class Reply { int state = GOOD; String text = ""; /** Each answer starts with its mode plus 0x40. */ final List<int[]> parts = new ArrayList<>(); }

    /** Reads everything that came before the ">" sign. */
    static Reply read(String raw, String asked) {
        Reply r = new Reply(); StringBuilder all = new StringBuilder(), more = null; int size = 0;
        for (String l : raw.replace('\0', ' ').split("[\r\n]+")) {
            String s = l.trim().toUpperCase(Locale.ROOT), q = s.replace(" ", ""); if (q.isEmpty() || q.equals(asked)) continue; if (q.startsWith("SEARCHING")) { q = q.replaceFirst("SEARCHING\\.*", ""); if (q.isEmpty()) continue; }
            if (q.startsWith("BUSINIT")) { if (q.contains("ERROR")) { r.state = NO_CAR; return r; } continue; }
            if (q.contains("UNABLETOCONNECT") || q.contains("CANERROR") || q.contains("BUSERROR") || q.contains("LVRESET")) { r.state = NO_CAR; return r; }
            if (q.contains("NODATA")) { if (r.parts.isEmpty() && more == null) r.state = NOTHING; continue; }
            if (q.equals("?") || q.contains("STOPPED") || q.contains("BUFFERFULL") || q.contains("DATAERROR") || q.contains("<RXERROR") || q.contains("FBERROR") || q.contains("BUSBUSY") || q.startsWith("ERR")) { r.state = CONFUSED; continue; }
            if (all.length() > 0) all.append(' '); all.append(s);
            if (q.matches("[0-9A-F]{3}")) { finish(r, more, size); more = new StringBuilder(); size = Integer.parseInt(q, 16); continue; }
            if (q.matches("[0-9A-F]:[0-9A-F]+")) { if (more != null) more.append(q.substring(2)); continue; }
            if (q.length() % 2 == 0 && q.matches("[0-9A-F]+")) add(r, q, q.length() / 2);
        }
        finish(r, more, size); r.text = all.toString(); if (!r.parts.isEmpty()) r.state = GOOD; return r;
    }
    private static void finish(Reply r, StringBuilder more, int size) { if (more != null && more.length() >= size * 2) add(r, more.toString(), size); }
    private static void add(Reply r, String hex, int size) { int[] b = new int[size]; for (int i = 0; i < size; i++) b[i] = Integer.parseInt(hex.substring(i * 2, i * 2 + 2), 16); if (size > 0 && b[0] >= 0x41 && b[0] <= 0x4A) r.parts.add(b); }

    /** How many bytes each live value has; 0 for one this app does not know. */
    static int length(int pid) {
        switch (pid) { case 0x00: case 0x20: case 0x40: case 0x60: case 0x01: return 4; case 0x03: case 0x0C: case 0x10: case 0x1F: case 0x21: case 0x31: case 0x42: case 0x44: case 0x5E: return 2;
            case 0x04: case 0x05: case 0x06: case 0x07: case 0x0B: case 0x0D: case 0x0E: case 0x0F: case 0x11: case 0x2F: case 0x33: case 0x46: case 0x51: case 0x5C: return 1; default: return 0; }
    }
    interface Got { void value(int pid, int[] bytes); }
    /** Splits an answer to one or several live values. A broken tail is dropped, never guessed. */
    static int values(Reply r, Got to) {
        int n = 0; for (int[] b : r.parts) if (b[0] == 0x41) for (int i = 1; i < b.length; ) { int pid = b[i], k = length(pid); if (k == 0 || i + 1 + k > b.length) break; to.value(pid, Arrays.copyOfRange(b, i + 1, i + 1 + k)); n++; i += 1 + k; } return n;
    }
    /** Which values the car offers, from its answers to 00, 20, 40 and 60. */
    static void offers(int from, int[] b, BitSet into) { for (int i = 0; i < 32; i++) if ((b[i / 8] >> 7 - i % 8 & 1) == 1) into.set(from + i + 1); }

    /** Fault codes such as P0301. Newer cars put the number of codes first; older ones send three at a time, filled up with zeros. */
    static List<String> faults(Reply r) {
        List<String> l = new ArrayList<>(); for (int[] b : r.parts) if (b[0] == 0x43 || b[0] == 0x47 || b[0] == 0x4A) for (int i = b.length % 2 == 0 ? 2 : 1; i + 1 < b.length; i += 2) { if (b[i] == 0 && b[i + 1] == 0) continue; String s = "PCBU".charAt(b[i] >> 6) + String.format(Locale.ROOT, "%d%X%02X", b[i] >> 4 & 3, b[i] & 15, b[i + 1]); if (!l.contains(s)) l.add(s); } return l;
    }
    /** The voltage from an answer such as "12.4V", or NaN. */
    static float volts(String s) { java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d{1,2}\\.\\d{1,2})V?").matcher(s); if (!m.find()) return Float.NaN; float v = Float.parseFloat(m.group(1)); return v > 5 && v < 18 ? v : Float.NaN; }

    // ---- the link's own manners
    /** Packs values together so that each answer fits one short frame; one at a time for adapters or cars that cannot do that. */
    static List<String> pack(int[] pids, BitSet offered, boolean together) { List<String> l = new ArrayList<>(); StringBuilder s = new StringBuilder(); int size = 1; for (int p : pids) { if (!offered.get(p)) continue; int k = 1 + Elm.length(p); if (s.length() > 0 && (size + k > 7 || !together)) { l.add("01" + s); s.setLength(0); size = 1; } s.append(String.format(Locale.ROOT, "%02X", p)); size += k; } if (s.length() > 0) l.add("01" + s); return l; }
    /** Names these adapters usually have. */
    static boolean likely(String n) { return n != null && n.toLowerCase(Locale.ROOT).matches(".*(obd|elm ?327|v-?link|vgate|icar|veepeak|viecar|konnwei|scantool|modaxe).*"); }
    /** Seconds until the next try: soon at first, then ever more rarely. */
    static int patience(int misses) { return misses < 3 ? 6 : misses < 6 ? 20 : misses < 10 ? 60 : 300; }
}
