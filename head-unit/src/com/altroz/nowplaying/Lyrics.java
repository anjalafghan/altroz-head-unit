package com.altroz.nowplaying;

import android.os.*;
import java.io.*;
import java.net.URLEncoder;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;
import org.json.*;

/** Time-synced lyrics from LRCLIB, found by the title and artist the phone sends over Bluetooth. The last 300 songs stay on the unit, so a song heard before has its words without any signal. */
class Lyrics {
    static class Line { long at; String text; /** For a stretch of music without singing: when the next words come. */ long till; }
    /** A song's words and what is known about them. */
    static final class Text extends ArrayList<Line> { final int kind; Text(int kind) { this.kind = kind; } }
    /** Words with their moments; words alone; an instrumental; nothing found. */ static final int TIMED = 0, PLAIN = 1, MUTE = 2, NONE = 3;
    static int kind(List<Line> l) { return l instanceof Text ? ((Text) l).kind : l == null || l.isEmpty() ? NONE : TIMED; }
    interface Found { void on(List<Line> lines); }
    private static final Pattern STAMP = Pattern.compile("\\[(\\d+):(\\d+(?:\\.\\d+)?)\\]");
    private final ExecutorService worker = Executors.newSingleThreadExecutor(), quiet = Executors.newSingleThreadExecutor(); private final Handler main = new Handler(Looper.getMainLooper());
    private final Map<String, List<Line>> seen = Collections.synchronizedMap(new LinkedHashMap<String, List<Line>>(16, .75f, true) { @Override protected boolean removeEldestEntry(Map.Entry<String, List<Line>> e) { return size() > 160; } }); private final Map<String, Long> spans = Collections.synchronizedMap(new HashMap<>());
    private final File dir; private static final int KEPT = 300; private static final long DAY = 86400000L;
    Lyrics(android.content.Context c) { dir = new File(c.getCacheDir(), "words"); dir.mkdirs(); }
    void clear() { seen.clear(); quiet.execute(() -> { File[] fs = dir.listFiles(); if (fs != null) for (File f : fs) f.delete(); }); }
    /** Only what is already here; null when that is nothing. */
    void kept(String title, String artist, long ms, Found f) { if (worker.isShutdown()) return; worker.execute(() -> { String key = plain(title) + "|" + plain(Covers.mainArtist(artist)); List<Line> a = abc ? recall(key + ABC, ms, false) : null; if (a == null) { a = recall(key, ms, false); if (abc && foreign(a)) a = null; } final List<Line> l = a; main.post(() -> { lost = false; f.on(l); }); }); }
    /** True, during a reply, when the lyrics could not be fetched, as opposed to there being none. */
    boolean lost; /** Show words in English letters where that can be done. */ volatile boolean abc = true; private static final String ABC = "|abc";
    private static List<String> said(List<Line> l) { List<String> s = new ArrayList<>(); for (Line x : l) s.add(x.text); return s; }
    private static boolean foreign(List<Line> l) { return l != null && !l.isEmpty() && Roman.script(said(l)) != Roman.LATIN; }
    /** The same words and moments in English letters; words that cannot be done by rule stay as they are. */
    static List<Line> spelled(List<Line> l) { if (l == null || Roman.script(said(l)) != Roman.INDIC) return l; Text out = new Text(kind(l)); for (Line x : l) { Line y = new Line(); y.at = x.at; y.till = x.till; y.text = Roman.line(x.text); out.add(y); } return out; }
    void close() { worker.shutdownNow(); quiet.shutdownNow(); }

    void find(String title, String artist, long ms, Found f) { find(worker, title, artist, ms, f); }
    /** The same for a later song, without holding up the one that is playing. */
    void later(String title, String artist, long ms, Found f) { find(quiet, title, artist, ms, f); }
    private void find(ExecutorService lane, String title, String artist, long ms, Found f) {
        if (lane.isShutdown()) return;
        lane.execute(() -> {
            boolean missed = false; String key = plain(title) + "|" + plain(Covers.mainArtist(artist)); final boolean en = abc, waits = lane == quiet; List<Line> l = en ? recall(key + ABC, ms, false) : null; final boolean done = l != null; if (l == null) l = recall(key, ms, false); Hit seenAll = null;
            if (l == null) try {
                String clean = clean(title); if (clean.isEmpty()) clean = title;
                // The exact song is a few KB; the search it replaces makes the unit unpack up to half a megabyte.
                String who = Covers.mainArtist(artist); Hit h = new Hit(); if (ms > 0) exact(h, clean, who, ms, waits);
                if (h.timed == null) pick(h, ask("track_name=" + enc(clean) + "&artist_name=" + enc(who), waits), clean, artist, ms); if (h.timed != null && h.asked) seenAll = h;
                if (h.timed == null && !h.mute) pick(h, ask("track_name=" + enc(clean), waits), clean, artist, ms);
                l = h.best(); keep(key, l, ms);
            } catch (Exception e) { android.util.Log.w("NowPlaying", "lyrics: " + e); l = recall(key, ms, true); if (l == null) { l = new ArrayList<>(); missed = true; } }
            // Somebody's own spelling is better than one made by rule, and for Urdu it is the only one.
            if (en && !done && foreign(l)) { try { Hit h = seenAll; if (h == null) { h = new Hit(); String clean = clean(title); if (clean.isEmpty()) clean = title; pick(h, ask("track_name=" + enc(clean) + "&artist_name=" + enc(Covers.mainArtist(artist)), waits), clean, artist, ms); } l = h.latin != null ? h.latin : spelled(l); keep(key + ABC, l, ms); } catch (Exception e) { android.util.Log.w("NowPlaying", "lyrics, other letters: " + e); l = spelled(l); } }
            final List<Line> out = l; final boolean bad = missed; main.post(() -> { lost = bad; f.on(out); });
        });
    }
    // One small file a song: the length it was found for, then a line each. A song without lyrics is remembered for a week.
    private File file(String key) throws Exception { return new File(dir, new java.math.BigInteger(1, java.security.MessageDigest.getInstance("SHA-1").digest(key.getBytes("UTF-8"))).toString(16)); }
    /** Words found for another length are for another version, so they do not count. When nothing better can be had, a missing length is forgiven. */
    private static boolean fits(long had, long ms, boolean easy) { return ms <= 0 || had > 0 && Math.abs(had - ms) <= 4000 || had <= 0 && easy; }
    private List<Line> recall(String key, long ms, boolean easy) {
        List<Line> l = seen.get(key); Long had = spans.get(key); if (l != null && fits(had == null ? 0 : had, ms, easy)) return l;
        try { File f = file(key); if (!f.exists()) return null; long now = System.currentTimeMillis(), age = now - f.lastModified(); BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(f), "UTF-8")); long span; int kind; try { String h = r.readLine(); int cut = h.indexOf('\t'); span = Long.parseLong(cut < 0 ? h : h.substring(0, cut)); kind = cut < 0 ? TIMED : h.charAt(cut + 1) - '0'; l = new Text(kind); for (String s; (s = r.readLine()) != null; ) { int t = s.indexOf('\t'); Line x = new Line(); x.at = Long.parseLong(s.substring(0, t)); x.text = s.substring(t + 1); l.add(x); } } finally { r.close(); }
            // Looked for again now and then, as others keep adding words. One without words from before the kind was noted is looked for at once.
            if (kind == TIMED && l.isEmpty() || kind == NONE && age > 7 * DAY || kind == PLAIN && age > 30 * DAY || kind == MUTE && age > 60 * DAY) { f.delete(); return null; } if (!fits(span, ms, easy)) return null; if (kind == TIMED && age > 3600000L) f.setLastModified(now); seen.put(key, l); spans.put(key, span); return l;
        } catch (Exception e) { return null; }
    }
    private void keep(String key, List<Line> l, long ms) {
        seen.put(key, l); spans.put(key, ms); try { File t = File.createTempFile("new", "", dir); try (Writer w = new OutputStreamWriter(new FileOutputStream(t), "UTF-8")) { int kind = kind(l); w.write(ms + (kind == TIMED ? "" : "\t" + kind) + "\n"); for (Line x : l) w.write(x.at + "\t" + x.text.replace('\n', ' ') + "\n"); } t.renameTo(file(key)); File[] fs = dir.listFiles(); if (fs == null || fs.length <= KEPT) return; Arrays.sort(fs, (a, b) -> Long.compare(a.lastModified(), b.lastModified())); for (int i = 0; i < fs.length - KEPT; i++) fs[i].delete(); } catch (Exception e) { android.util.Log.w("NowPlaying", "lyrics: " + e); }
    }
    private static String plain(String s) { return s.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{M}\\p{N}]", ""); }

    /** The best that was found so far for one song. */
    private static final class Hit {
        List<Line> timed, words, /** The same song sung in English letters. */ latin; double gap = 1e9, far = 1e9, near = 1e9; boolean mute, asked;
        /** Words that fit in length count for more than somebody's mark that there are none; words from another version do not. */
        List<Line> best() { return timed != null ? timed : words != null && far <= 4 ? words : mute ? new Text(MUTE) : words != null ? words : new Text(NONE); }
    }
    private static String clean(String title) { return title.replaceAll("(?i)\\s*[(\\[].*?[)\\]]|\\s+-\\s+(from|remaster|original|male|female|radio).*$", "").trim(); }
    /** Needs the title, one of the artists and the length to agree, so a different version is not followed. Words without moments may come from another version of the very same title. */
    private static void pick(Hit h, JSONArray a, String title, String artist, long ms) throws JSONException {
        String t = plain(title); h.asked = true; for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.getJSONObject(i); String name = o.optString("trackName"); if (!plain(name).contains(t)) continue;
            boolean who = false; String oa = plain(o.optString("artistName")); for (String n : artist.split(",|&")) { String p = plain(n); if (!p.isEmpty() && (oa.contains(p) || p.contains(oa) && !oa.isEmpty())) who = true; } if (!who) continue;
            weigh(h, o, ms > 0 ? Math.abs(o.optDouble("duration", 0) - ms / 1000.0) : 0, plain(clean(name)).equals(t));
        }
    }
    private static void weigh(Hit h, JSONObject o, double g, boolean same) {
        if (g <= 4 && g < h.near && !o.isNull("syncedLyrics")) { List<Line> l = lines(o.optString("syncedLyrics")); if (l != null && !foreign(l) && !Roman.english(said(l))) { h.latin = l; h.near = g; } }
        if (g <= 4 && g < h.gap && !o.isNull("syncedLyrics")) { List<Line> l = lines(o.optString("syncedLyrics")); if (l != null) { h.timed = l; h.gap = g; } } if (g <= 4 && o.optBoolean("instrumental")) h.mute = true;
        if (g < h.far && (g <= 4 || same)) { List<Line> l = bare(o.isNull("plainLyrics") ? o.isNull("syncedLyrics") ? "" : o.optString("syncedLyrics") : o.optString("plainLyrics")); if (l != null) { h.words = l; h.far = g; } }
    }
    private static void exact(Hit h, String title, String artist, long ms, boolean waits) throws Exception {
        String s = read("get?track_name=" + enc(title) + "&artist_name=" + enc(artist) + "&duration=" + Math.round(ms / 1000.0), waits); if (s != null) weigh(h, new JSONObject(s), 0, true);
    }
    /** Words alone, with one empty line between verses. Null when there are hardly any. */
    static List<Line> bare(String all) {
        Text out = new Text(PLAIN); int full = 0; for (String row : all.split("\n")) { String s = row.replaceAll("\\[[\\d:.]*\\]", "").trim(); boolean gap = s.isEmpty() || s.equals("\u266A"); if (gap && (out.isEmpty() || out.get(out.size() - 1).text.isEmpty())) continue; Line l = new Line(); l.text = gap ? "" : s; out.add(l); if (!gap) full++; }
        while (!out.isEmpty() && out.get(out.size() - 1).text.isEmpty()) out.remove(out.size() - 1); return full < 3 ? null : out;
    }
    private static final long WAIT = 5000, LONG = 8000;
    /** The same lines, with every long stretch of music as a line of its own: before the first words, at a note sign, or well after a line has been sung. */
    static List<Line> breaks(List<Line> l) {
        List<Line> out = new ArrayList<>(); if (l.isEmpty()) return out; if (l.get(0).at >= WAIT + 1000 && !note(l.get(0))) out.add(rest(0, l.get(0).at));
        for (int i = 0; i < l.size(); i++) {
            Line x = l.get(i); int n = i + 1; if (note(x)) while (n < l.size() && note(l.get(n))) n++; if (n >= l.size()) { out.add(x); continue; } long next = l.get(n).at;
            if (note(x)) { long at = out.isEmpty() ? 0 : x.at; if (next - at >= WAIT) out.add(rest(at, next)); else out.add(x); i = n - 1; continue; }
            out.add(x); long sung = Math.max(3500, Math.min(7000, 1500 + 90L * x.text.length())); if (next - x.at - sung >= LONG) out.add(rest(x.at + sung, next));
        }
        return out;
    }
    private static boolean note(Line l) { return l.text.equals("\u266A"); }
    private static Line rest(long at, long till) { Line l = new Line(); l.at = at; l.till = till; l.text = ""; return l; }
    private static List<Line> lines(String synced) {
        List<Line> out = new Text(TIMED);
        for (String row : synced.split("\n")) {
            Matcher m = STAMP.matcher(row); List<Long> at = new ArrayList<>(); int end = 0;
            while (m.find() && m.start() == end) { at.add((long) ((Integer.parseInt(m.group(1)) * 60 + Double.parseDouble(m.group(2))) * 1000)); end = m.end(); }
            for (long x : at) { Line l = new Line(); l.at = x; l.text = row.substring(end).trim(); if (l.text.isEmpty()) l.text = "\u266A"; out.add(l); }
        }
        Collections.sort(out, (x, y) -> Long.compare(x.at, y.at)); return out.size() < 3 ? null : out;
    }
    private static String enc(String s) throws IOException { return URLEncoder.encode(s, "UTF-8"); }
    private static JSONArray ask(String q, boolean waits) throws Exception { String s = read("search?" + q, waits); return s == null ? new JSONArray() : new JSONArray(s); }
    /** Null when there is no such song. */
    private static String read(String q, boolean waits) throws Exception {
        String u = "https://lrclib.net/api/" + q; byte[] b = waits ? Net.later(u, 3 << 20) : Net.get(u, 3 << 20); return b == null ? null : new String(b, "UTF-8");
    }
}
