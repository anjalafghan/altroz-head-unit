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
    static class Line { long at; String text; }
    interface Found { void on(List<Line> lines); }
    private static final Pattern STAMP = Pattern.compile("\\[(\\d+):(\\d+(?:\\.\\d+)?)\\]");
    private final ExecutorService worker = Executors.newSingleThreadExecutor(), quiet = Executors.newSingleThreadExecutor(); private final Handler main = new Handler(Looper.getMainLooper());
    private final Map<String, List<Line>> seen = Collections.synchronizedMap(new LinkedHashMap<String, List<Line>>(16, .75f, true) { @Override protected boolean removeEldestEntry(Map.Entry<String, List<Line>> e) { return size() > 160; } }); private final Map<String, Long> spans = Collections.synchronizedMap(new HashMap<>());
    private final File dir; private static final int KEPT = 300; private static final long NONE = 7 * 86400000L;
    Lyrics(android.content.Context c) { dir = new File(c.getCacheDir(), "words"); dir.mkdirs(); }
    void clear() { seen.clear(); quiet.execute(() -> { File[] fs = dir.listFiles(); if (fs != null) for (File f : fs) f.delete(); }); }
    /** Only what is already here; null when that is nothing. */
    void kept(String title, String artist, long ms, Found f) { if (worker.isShutdown()) return; worker.execute(() -> { String key = plain(title) + "|" + plain(Covers.mainArtist(artist)); final List<Line> l = recall(key, ms, false); main.post(() -> { lost = false; f.on(l); }); }); }
    /** True, during a reply, when the lyrics could not be fetched, as opposed to there being none. */
    boolean lost;
    void close() { worker.shutdownNow(); quiet.shutdownNow(); }

    void find(String title, String artist, long ms, Found f) { find(worker, title, artist, ms, f); }
    /** The same for a later song, without holding up the one that is playing. */
    void later(String title, String artist, long ms, Found f) { find(quiet, title, artist, ms, f); }
    private void find(ExecutorService lane, String title, String artist, long ms, Found f) {
        if (lane.isShutdown()) return;
        lane.execute(() -> {
            boolean missed = false; String key = plain(title) + "|" + plain(Covers.mainArtist(artist)); List<Line> l = recall(key, ms, false); final boolean waits = lane == quiet;
            if (l == null) try {
                String clean = title.replaceAll("(?i)\\s*[(\\[].*?[)\\]]|\\s+-\\s+(from|remaster|original|male|female|radio).*$", "").trim(); if (clean.isEmpty()) clean = title;
                // The exact song is a few KB; the search it replaces makes the unit unpack up to half a megabyte.
                if (ms > 0) l = exact(clean, Covers.mainArtist(artist), ms, waits);
                if (l == null) l = pick(ask("track_name=" + enc(clean) + "&artist_name=" + enc(Covers.mainArtist(artist)), waits), clean, artist, ms);
                if (l == null) l = pick(ask("track_name=" + enc(clean), waits), clean, artist, ms);
                if (l == null) l = new ArrayList<>(); keep(key, l, ms);
            } catch (Exception e) { android.util.Log.w("NowPlaying", "lyrics: " + e); l = recall(key, ms, true); if (l == null) { l = new ArrayList<>(); missed = true; } }
            final List<Line> out = l; final boolean bad = missed; main.post(() -> { lost = bad; f.on(out); });
        });
    }
    // One small file a song: the length it was found for, then a line each. A song without lyrics is remembered for a week.
    private File file(String key) throws Exception { return new File(dir, new java.math.BigInteger(1, java.security.MessageDigest.getInstance("SHA-1").digest(key.getBytes("UTF-8"))).toString(16)); }
    /** Words found for another length are for another version, so they do not count. When nothing better can be had, a missing length is forgiven. */
    private static boolean fits(long had, long ms, boolean easy) { return ms <= 0 || had > 0 && Math.abs(had - ms) <= 4000 || had <= 0 && easy; }
    private List<Line> recall(String key, long ms, boolean easy) {
        List<Line> l = seen.get(key); Long had = spans.get(key); if (l != null && fits(had == null ? 0 : had, ms, easy)) return l;
        try { File f = file(key); if (!f.exists()) return null; long now = System.currentTimeMillis(), age = now - f.lastModified(); BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(f), "UTF-8")); l = new ArrayList<>(); long span; try { span = Long.parseLong(r.readLine()); for (String s; (s = r.readLine()) != null; ) { int t = s.indexOf('\t'); Line x = new Line(); x.at = Long.parseLong(s.substring(0, t)); x.text = s.substring(t + 1); l.add(x); } } finally { r.close(); }
            if (l.isEmpty() && age > NONE) { f.delete(); return null; } if (!fits(span, ms, easy)) return null; if (!l.isEmpty() && age > 3600000L) f.setLastModified(now); seen.put(key, l); spans.put(key, span); return l;
        } catch (Exception e) { return null; }
    }
    private void keep(String key, List<Line> l, long ms) {
        seen.put(key, l); spans.put(key, ms); try { File t = File.createTempFile("new", "", dir); try (Writer w = new OutputStreamWriter(new FileOutputStream(t), "UTF-8")) { w.write(ms + "\n"); for (Line x : l) w.write(x.at + "\t" + x.text.replace('\n', ' ') + "\n"); } t.renameTo(file(key)); File[] fs = dir.listFiles(); if (fs == null || fs.length <= KEPT) return; Arrays.sort(fs, (a, b) -> Long.compare(a.lastModified(), b.lastModified())); for (int i = 0; i < fs.length - KEPT; i++) fs[i].delete(); } catch (Exception e) { android.util.Log.w("NowPlaying", "lyrics: " + e); }
    }
    private static String plain(String s) { return s.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{M}\\p{N}]", ""); }

    /** Needs the title, one of the artists and the length to agree, so a different version is not shown. */
    private static List<Line> pick(JSONArray a, String title, String artist, long ms) throws JSONException {
        JSONObject best = null; double gap = 1e9; String t = plain(title);
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.getJSONObject(i); if (o.isNull("syncedLyrics") || !plain(o.optString("trackName")).contains(t)) continue;
            boolean who = false; String oa = plain(o.optString("artistName")); for (String n : artist.split(",|&")) { String p = plain(n); if (!p.isEmpty() && (oa.contains(p) || p.contains(oa) && !oa.isEmpty())) who = true; }
            double g = ms > 0 ? Math.abs(o.optDouble("duration", 0) - ms / 1000.0) : 0; if (who && g <= 4 && g < gap) { best = o; gap = g; }
        }
        return best == null ? null : lines(best.getString("syncedLyrics"));
    }
    private static List<Line> exact(String title, String artist, long ms, boolean waits) throws Exception {
        String s = read("get?track_name=" + enc(title) + "&artist_name=" + enc(artist) + "&duration=" + Math.round(ms / 1000.0), waits); if (s == null) return null;
        JSONObject o = new JSONObject(s); return o.isNull("syncedLyrics") ? null : lines(o.optString("syncedLyrics"));
    }
    private static List<Line> lines(String synced) {
        List<Line> out = new ArrayList<>();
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
