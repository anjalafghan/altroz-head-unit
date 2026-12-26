package com.altroz.nowplaying;

import java.util.*;

/** Writes Hindi and Punjabi words in English letters, the way people type them in a chat: "saare tainu", not "sārē tainūṁ". Urdu leaves out most vowels, so it cannot be done by rule and stays as it is. Plain Java, so it is tested on its own. */
final class Roman {
    private Roman() { }
    /** Both alphabets are laid out alike, so one table by place in the block serves for the two. */
    private static final String[] VOWEL = new String[128], SOUND = new String[128]; private static final int NONE = 0, SIGN = 0x4D, NUKTA = 0x3C, ADDAK = 0x71, TIPPI = 0x70;
    private static final Map<String, String> WHOLE = new HashMap<>();
    static {
        String[] v = {"05 a", "06 A", "07 i", "08 I", "09 u", "0A U", "0B R", "0D e", "0F e", "10 ai", "11 o", "13 o", "14 au", "3E A", "3F i", "40 I", "41 u", "42 U", "43 R", "45 e", "47 e", "48 ai", "49 o", "4B o", "4C au"}; for (String s : v) VOWEL[Integer.parseInt(s.substring(0, 2), 16)] = s.substring(3);
        String[] k = "k kh g gh n ch chh j jh n t th d dh n t th d dh n n p ph b bh m y r r l l l v sh sh s h".split(" "); for (int i = 0; i < k.length; i++) SOUND[0x15 + i] = k[i];
        String[] n = {"58 q", "59 kh", "5A g", "5B z", "5C d", "5D dh", "5E f", "5F y"}; for (String s : n) SOUND[Integer.parseInt(s.substring(0, 2), 16)] = s.substring(3);
        String[] w = {"वो wo", "वह woh", "यह yeh", "ये yeh", "वाला waala", "वाले waale", "वाली waali", "ਓ oh", "ओ oh", "ॐ Om", "ੴ Ik Onkar", "न na", "ਨ na", "व va", "ਗਿਆ gaya", "ਗਈ gayi", "ਕਿਉਂ kyon", "ਕਿਓਂ kyon", "ਪਿਆ peya", "ਹੁਣ hun"}; for (String s : w) { int i = s.indexOf(' '); WHOLE.put(s.substring(0, i), s.substring(i + 1)); }
    }
    private static boolean indic(char c) { return c >= 0x900 && c < 0x980 && c != 0x964 && c != 0x965 || c >= 0xA00 && c < 0xA80; }
    private static boolean arabic(char c) { return c >= 0x600 && c < 0x700 || c >= 0x750 && c < 0x780 || c >= 0xFB50 && c < 0xFE00 || c >= 0xFE70 && c < 0xFEFF; }
    static final int LATIN = 0, INDIC = 1, ARABIC = 2, OTHER = 3;
    /** Which letters most of these words are written in. */
    static int script(Iterable<String> lines) { int[] n = new int[4]; for (String s : lines) for (int i = 0; i < s.length(); i++) { char c = s.charAt(i); if (indic(c)) n[INDIC]++; else if (!Character.isLetter(c)) continue; else if (arabic(c)) n[ARABIC]++; else if (c < 0x250 || c >= 0x1E00 && c < 0x1F00) n[LATIN]++; else n[OTHER]++; } int all = n[0] + n[1] + n[2] + n[3]; if (all == 0 || n[LATIN] >= all * .85f) return LATIN; return n[INDIC] >= n[ARABIC] ? n[INDIC] >= n[OTHER] ? INDIC : OTHER : n[ARABIC] >= n[OTHER] ? ARABIC : OTHER; }
    /** An English translation rather than the sung words. */
    static boolean english(Iterable<String> lines) { int all = 0, hit = 0; for (String s : lines) for (String w : s.toLowerCase(Locale.ROOT).split("[^a-z']+")) { if (w.isEmpty()) continue; all++; if (ENGLISH.contains(w)) hit++; } return all > 0 && hit > all * .07f; }
    private static final Set<String> ENGLISH = new HashSet<>(Arrays.asList("the", "you", "and", "your", "of", "that", "with", "for", "my", "are", "will", "when", "this"));

    static String line(String s) {
        StringBuilder out = new StringBuilder(); int i = 0; boolean first = true; while (i < s.length()) {
            char c = s.charAt(i); if (c == 0x964 || c == 0x965) { i++; continue; } if (c == 0x200C || c == 0x200D) { i++; continue; } if (!indic(c)) { out.append(c); if (Character.isLetter(c)) first = false; i++; continue; }
            int e = i; while (e < s.length() && (indic(s.charAt(e)) || s.charAt(e) == 0x200C || s.charAt(e) == 0x200D)) e++; String w = word(s.substring(i, e).replaceAll("[\u200C\u200D]", "")); if (first && !w.isEmpty()) { w = Character.toUpperCase(w.charAt(0)) + w.substring(1); first = false; } out.append(w); i = e;
        } return out.toString().trim();
    }
    /** One beat of a word: the consonants before its vowel, the vowel, and a nose sound after it. */
    private static final class Beat { String c = "", v; boolean plain, nose, twice, joined; }
    static String word(String w) {
        String whole = WHOLE.get(w); if (whole != null) return whole; boolean punjabi = false; List<Beat> l = new ArrayList<>(); Beat b = null; boolean join = false, twice = false; StringBuilder digits = new StringBuilder();
        for (int i = 0; i < w.length(); i++) {
            char ch = w.charAt(i); if (ch >= 0xA00) punjabi = true; int k = ch & 0x7F; if (k >= 0x66 && k <= 0x6F) { digits.append((char) ('0' + k - 0x66)); continue; }
            if (k == NUKTA) { if (b != null) b.c = dotted(b.c); continue; } if (k == SIGN) { join = true; continue; } if (ch == 0xA71) { twice = true; continue; }
            if (k == 1 || k == 2 || ch == 0xA70) { if (b != null) b.nose = true; continue; } if (SOUND[k] != null && VOWEL[k] == null) {
                String c = SOUND[k]; if (ch == 0x0933 || ch == 0x0934) c = "l"; if (join && b != null) { b.c = b.c + (c.equals("v") ? "w" : c); b.joined = true; join = false; if (b.c.equals("ksh")) b.c = "ksh"; if (b.c.equals("jn")) b.c = "gy"; continue; }
                b = new Beat(); b.c = c; b.plain = true; b.twice = twice; twice = false; l.add(b); continue; }
            if (VOWEL[k] == null) continue; if (k >= 0x3E && b != null && b.plain) { b.v = VOWEL[k]; b.plain = false; } else { b = new Beat(); b.v = VOWEL[k]; l.add(b); }
        }
        if (l.isEmpty()) return digits.toString(); int n = l.size();
        // The unwritten "a": said after most consonants, but not at the end of a word, nor between two beats that have vowels of their own.
        for (Beat x : l) if (x.plain) x.v = "a"; Beat end = l.get(n - 1); if (end.plain && n > 1 && !end.nose && !(end.joined && end.c.endsWith("y"))) end.v = null;
        for (int i = n - 2; i > 0; i--) { Beat p = l.get(i - 1), x = l.get(i), q = l.get(i + 1); if (!x.plain || x.nose || x.joined || q.joined || q.twice || q.v == null || q.c.isEmpty() || p.v == null || p.nose && !p.v.equals("I") && !p.v.equals("A")) continue; if (x.twice && !(q.c.equals("d") || q.c.equals("n"))) continue; x.v = null; }
        StringBuilder o = new StringBuilder(); for (int i = 0; i < n; i++) {
            Beat x = l.get(i), q = i + 1 < n ? l.get(i + 1) : null, p = i > 0 ? l.get(i - 1) : null; boolean last = q == null; String c = x.c;
            if (x.twice && x.v != null && !c.isEmpty()) c = c.startsWith("ch") ? "c" + c : c.charAt(0) + c;
            if (c.isEmpty() && p != null && p.v != null) { char z = o.length() == 0 ? ' ' : o.charAt(o.length() - 1); // two vowels meeting
                if ((x.v.equals("i") || x.v.equals("I")) && q != null && q.c.isEmpty() && "A".equals(q.v)) { x.v = ""; }
                else if (x.v.equals("A") && (p.v.equals("i") || p.v.equals("I") || p.v.isEmpty())) { if (p.v.equals("i") && z == 'i' && o.length() > 1) o.setLength(o.length() - 1); c = "y"; }
                else if ((x.v.equals("I") || x.v.equals("e")) && (z == 'a')) c = "y"; }
            o.append(c); if (x.v != null) o.append(say(x, q, last, punjabi)); if (x.nose) { boolean lip = q != null && !q.c.isEmpty() && "pbm".indexOf(q.c.charAt(0)) >= 0; if (last && punjabi && "U".equals(x.v)) { } else if (last && "e".equals(x.v) && !punjabi) { o.setLength(o.length() - 1); o.append("ein"); } else o.append(lip ? "m" : "n"); }
        }
        String s = o.toString();
        // An "h" colours the short vowel before it: kehna, rehta, behn, oh.
        s = s.replaceAll("ah(?=[bcdfgjklmnpqrstvwxz])", "eh"); if (punjabi) { s = s.replaceAll("ahi(?=[bcdfgjklmnpqrstvwxyz])", "eh").replaceAll("(?<![aeiou])ih", "eh"); if (s.endsWith("uh") && l.size() <= 2) s = s.substring(0, s.length() - 2) + "oh"; }
        return s + digits;
    }
    private static String say(Beat x, Beat q, boolean last, boolean punjabi) {
        switch (x.v) { case "A": return last && !x.nose ? "a" : "aa"; case "I": return last || q != null && q.c.isEmpty() ? "i" : "ee"; case "U": return last && (!x.nose || punjabi) || q != null && q.c.isEmpty() ? "u" : "oo"; case "R": return "ri"; default: return x.v; }
    }
    private static String dotted(String c) { for (String e : new String[]{"ph", "k", "j"}) if (c.length() > e.length() && c.endsWith(e)) return c.substring(0, c.length() - e.length()) + dotted(e); switch (c) { case "k": return "q"; case "j": return "z"; case "ph": return "f"; case "s": return "sh"; case "l": return "l"; default: return c; } }
}
