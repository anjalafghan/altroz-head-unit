package com.altroz.nowplaying;

import java.text.Normalizer;
import java.util.*;
import java.util.regex.*;

/** Works out the real song from a video's title and channel, as YouTube gives them. Plain Java, so it can be tested on its own. */
class Tidy {
    /** What the title seems to say. The artist is empty when only a record label or an unknown channel is named; names holds every other name in the title, such as singers, actors and the film. */
    static class Guess { String title = "", other = "", artist = ""; final List<String> names = new ArrayList<>(); }
    /** One song from the catalogue. */
    static class Song { String title = "", artist = "", album = "", cover = ""; long length; }
    private static final Pattern NOISE = Pattern.compile("(?i)\\b(?:full|official|original|latest|new|hd|hq|4k|8k|uhd|1080p|720p)?\\s*(?:(?:music|lyrical|lyrics?|video|audio|full|hd|4k)\\s+)*(?:video songs?|full songs?|songs? video|music video|lyrics? video|lyrical video|official video|official audio|audio song|lyrical song|title track video|visuali[sz]er|with lyrics|lyrical|lyrics|jukebox|full video|full audio|video|audio|4k|8k|uhd|hd|hq|1080p|720p)\\b|(?i)\\bremastered(?: \\d{4})?\\b|(?i)\\b(?:official|exclusive)\\b|(?i)\\b(?:romantic|sad|hit|dance|party|item|love|hindi|punjabi|bollywood|old|superhit|evergreen)(?: (?:hindi|punjabi|bollywood|old|love|sad|hit))* songs?\\b");
    private static final Pattern LABEL = Pattern.compile("(?i)t-?series|sony ?music|zee ?music|saregama|\\btips\\b|\\byrf\\b|yash raj|speed records|shemaroo|\\bultra\\b|\\beros\\b|\\bvenus\\b|desi music|times music|rajshri|gaane|goldmines|white hill|geet mp3|aditya music|lahari|think music|bollywood|\\brecords\\b|\\bmusic\\b.*\\b(?:india|company|hub|world|official)\\b|jukebox|\\bsongs\\b|lyrics|\\bfilms?\\b|entertainment|studios?\\b|filmi ?gaane");
    static String plain(String s) { return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{InCombiningDiacriticalMarks}", "").toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{M}\\p{N}]", ""); }
    private static String clean(String s) { s = NOISE.matcher(s).replaceAll(" ").replaceAll("[\\[(]\\s*[\\])]", " ").replaceAll("\\s+", " "); return s.replaceAll("^[\\s:,.\\-–—~\"'“”]+|[\\s:,.\\-–—~\"'“”]+$", ""); }

    static Guess read(String title, String channel) {
        Guess g = new Guess(); String c = channel == null ? "" : channel.replaceAll("(?i)\\s*-\\s*topic$|\\s*official(?: channel)?$", "").replaceAll("(?i)vevo$", "").trim(); if (!c.isEmpty() && !LABEL.matcher(c).find()) g.artist = c;
        String t = title.replaceAll("#\\S+", " ").replaceAll("[\\uD83C-\\uDBFF][\\uDC00-\\uDFFF]|[\\u2600-\\u27BF\\uFE0F]", " ").replaceAll("(?i)^\\s*(?:full |official )?(?:lyrical|video|audio|full song|full video|video song|song|lyrics)(?: song| video)?\\s*[:|]\\s*", "").trim();
        Matcher f = Pattern.compile("(?i)[\\[(]?\\b(?:feat|ft)\\.? ([^\\])|]+)[\\])]?").matcher(t); if (f.find()) { name(g, f.group(1)); t = f.replaceAll(" "); }
        // Text in brackets is a version or a film: a name to check against, never the title.
        Matcher b = Pattern.compile("[\\[(]([^\\])]*)[\\])]").matcher(t); while (b.find()) name(g, clean(b.group(1)).replaceAll("(?i)^from\\s+", "")); t = b.replaceAll(" ");
        Matcher q = Pattern.compile("^\\s*[\"“]([^\"”]{2,60})[\"”](.*)$").matcher(t); String first; if (q.find()) { first = q.group(1); name(g, clean(q.group(2).split("[|｜•]")[0])); String[] rest = q.group(2).split("[|｜•]"); for (int i = 1; i < rest.length; i++) name(g, clean(rest[i])); }
        else { String[] p = t.split("\\s*[|｜•]\\s*|\\s+//\\s+"); first = p.length == 0 ? t : p[0]; int from = 1; while (clean(first).isEmpty() && from < p.length) first = p[from++]; for (int i = from; i < p.length; i++) name(g, clean(p[i])); }
        String[] d = first.split("\\s+[-–—:]\\s+|:\\s+", 2); String l = clean(d[0]), r = d.length > 1 ? clean(d[1].split("\\s+[-–—]\\s+")[0]) : ""; if (d.length > 1) for (String s : d[1].split("\\s+[-–—]\\s+|,")) name(g, clean(s));
        if (r.isEmpty()) g.title = l; else if (l.isEmpty()) g.title = r;
        else if (!g.artist.isEmpty() && (same(l, g.artist) || c.replace(" ", "").equalsIgnoreCase(l.replace(" ", "")))) { g.title = r; g.artist = l; } else { g.title = l; g.other = r.split(",")[0].trim(); name(g, l); }
        if (g.title.isEmpty()) g.title = title.trim(); return g;
    }
    private static void name(Guess g, String s) { for (String p : s.split("\\s*[,&/]\\s*|\\s+(?:x|and|feat\\.?|ft\\.?)\\s+")) { p = clean(p).replaceAll("(?i)^(?:singers?|music|film|movie|lyrics?|starring|artists?|composer)\\s*[:-]\\s*", ""); if (plain(p).length() > 2 && p.length() < 50 && !g.names.contains(p)) g.names.add(p); } }
    private static boolean same(String a, String b) { String x = plain(a), y = plain(b); return !x.isEmpty() && !y.isEmpty() && (x.contains(y) || y.contains(x)); }

    /** What to look up, best first. */
    static List<String> searches(Guess g) { LinkedHashSet<String> s = new LinkedHashSet<>(); if (!g.artist.isEmpty()) s.add(g.title + " " + g.artist); if (!g.other.isEmpty()) s.add(g.title + " " + g.other); else if (g.artist.isEmpty() && !g.names.isEmpty()) s.add(g.title + " " + g.names.get(0)); s.add(g.title); return new ArrayList<>(s); }
    /** The catalogue song this video is, or null when nothing agrees on both the title and at least one name. Length only settles ties, since videos often run longer. */
    static Song pick(Guess g, List<Song> found, long ms) {
        Song best = null; double top = 0; for (Song s : found) {
            String t = plain(s.title.replaceAll("[\\[(].*?[\\])]", "").replaceAll("(?i)\\s+-\\s+.*$", "")), who = plain(s.artist), al = plain(s.album); boolean a = !t.isEmpty() && t.equals(plain(g.title)), b = !g.other.isEmpty() && t.equals(plain(g.other)), near = !a && !b && t.length() > 3 && (plain(g.title).startsWith(t) || t.startsWith(plain(g.title)) && plain(g.title).length() > 4); if (!a && !b && !near) continue;
            int agree = 0; if (!g.artist.isEmpty() && same(s.artist, g.artist)) agree += 3; List<String> names = new ArrayList<>(g.names); if (b) names.add(g.title); if (a && !g.other.isEmpty()) names.add(g.other); for (String n : names) { String p = plain(n); if (p.length() < 3 || p.equals(t)) continue; if (who.contains(p) || p.contains(who) && who.length() > 3) agree += 2; else if (al.contains(p) || p.contains(al) && al.length() > 4) agree += 2; }
            if (agree == 0) continue; double gap = ms > 0 && s.length > 0 ? Math.abs(ms - s.length) / 1000.0 : 60, k = (near ? 4 : 8) + Math.min(agree, 8) - Math.min(gap, 90) / 30 - (s.title.matches("(?i).*(remix|lofi|lo-fi|slowed|cover|karaoke|instrumental|reprise|unplugged|mashup).*") && !g.names.toString().matches("(?i).*(remix|lofi|lo-fi|slowed|cover|karaoke|instrumental|reprise|unplugged|mashup).*") ? 4 : 0); if (k > top) { top = k; best = s; } }
        return best;
    }
}
