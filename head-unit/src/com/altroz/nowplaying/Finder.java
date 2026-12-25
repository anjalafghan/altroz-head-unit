package com.altroz.nowplaying;

import android.graphics.*;
import android.os.*;
import android.util.Log;
import java.net.URLEncoder;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

/** Gives a YouTube video its real song name, artist and album cover, from Apple's public catalogue. Videos that are not songs keep their own title and picture. */
class Finder {
    private static final ExecutorService worker = Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r, "finder"); t.setDaemon(true); t.setPriority(Thread.NORM_PRIORITY - 1); return t; }); private static final Handler main = new Handler(Looper.getMainLooper());
    private static final Tidy.Song NONE = new Tidy.Song(); private static final Map<String, Tidy.Song> seen = new LinkedHashMap<String, Tidy.Song>(32, .75f, true) { @Override protected boolean removeEldestEntry(Map.Entry<String, Tidy.Song> e) { return size() > 120; } };

    /** Whether a title looks like a video's rather than a song's. YouTube Music already sends clean names. */
    static boolean video(Live.Song s) { return s.app.equals("com.google.android.youtube") || s.app.startsWith("com.google.android.youtube.") && !s.app.endsWith("music") || s.title.indexOf('|') >= 0; }
    /** Main thread. Shows a tidied title at once, then the real song if one is found. */
    static void find(Live.Song s) {
        if (!video(s)) return; Tidy.Guess g = Tidy.read(s.title, s.artist); s.name = g.title; s.by = g.artist.isEmpty() ? g.other.isEmpty() ? s.artist : g.other : g.artist; String key = s.title + "|" + s.artist;
        worker.execute(() -> {
            Tidy.Song m = seen.get(key); if (m == null) try { for (String q : Tidy.searches(g)) { m = Tidy.pick(g, ask(q), s.length); if (m != null) break; } if (m == null) m = NONE; seen.put(key, m); } catch (Exception e) { Log.i("NowPlaying", "finder: " + e.getMessage()); return; }
            if (m == NONE) return; Tidy.Song f = m; main.post(() -> { if (Live.song != null && Live.song.title.equals(s.title)) { Live.Song l = Live.song; l.name = f.title.replaceAll("\\s*[\\[(](?:From|Original|Bonus).*$", ""); l.by = f.artist; l.album = f.album; l.real = true; Live.tell(); } });
            try { byte[] b = f.cover.isEmpty() ? null : Net.get(f.cover.replace("100x100bb", "600x600bb"), 1 << 20); Bitmap pic = b == null ? null : BitmapFactory.decodeByteArray(b, 0, b.length); if (pic != null) main.post(() -> { if (Live.song != null && Live.song.title.equals(s.title)) { Live.song.cover = pic; Live.song.ownCover = true; Live.tell(); } }); } catch (Exception | OutOfMemoryError e) { }
        });
    }
    private static List<Tidy.Song> ask(String q) throws Exception {
        List<Tidy.Song> l = new ArrayList<>(); byte[] b = Net.get("https://itunes.apple.com/search?country=IN&media=music&entity=song&limit=15&term=" + URLEncoder.encode(q, "UTF-8"), 1 << 20); if (b == null) return l; JSONArray a = new JSONObject(new String(b, "UTF-8")).getJSONArray("results");
        for (int i = 0; i < a.length(); i++) { JSONObject o = a.getJSONObject(i); Tidy.Song s = new Tidy.Song(); s.title = o.optString("trackName"); s.artist = o.optString("artistName"); s.album = o.optString("collectionName"); s.cover = o.optString("artworkUrl100"); s.length = o.optLong("trackTimeMillis"); if (!s.title.isEmpty()) l.add(s); } return l;
    }
}
