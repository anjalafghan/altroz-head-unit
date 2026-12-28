package com.altroz.nowplaying;

import android.content.Context;
import android.os.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

/** The phone's Spotify queue, through the user's own account. Does nothing until files/spotify.json exists. */
class Spotify {
    static class Song { String uri, title, artist, small, medium, large, album, albumId, artistId, artistName; long ms; }
    static class Now {
        Song current; List<Song> next = new ArrayList<>(); boolean liked, shuffle; String context, repeat = "off"; /** Where the song is, and whether it runs. */ long at; boolean runs;
        /** The same queue once this song has started, or null when it is not in it. */
        Now after(String title, String artist) { String k = Guess.key(title, artist); for (int i = 0; i < next.size(); i++) { Song s = next.get(i); if (Guess.key(s.title, s.artist).equals(k)) { Now n = new Now(); n.current = s; n.next.addAll(next.subList(i + 1, next.size())); n.shuffle = shuffle; n.repeat = repeat; n.context = context; return n; } } return null; } }
    /** Anything that can be shown and tapped: a song, album, artist or playlist. */
    static class Item {
        private static int count = 1000; final int key = count++; String title = "", sub = "", image, uri, kind = "track", id, small, large, album, albumId, artistId, artistName, added = "", year = ""; int total = -1; long ms; boolean list, mine, asked; android.graphics.Bitmap img; List<Item> group;
    }
    static class Http extends IOException { final int code; Http(int c) { super("HTTP " + c); code = c; } }
    interface Items { void on(List<Item> list, String problem); }
    interface Songs { void on(List<Song> songs, int total, String problem); }
    interface Found { void on(Now n); }
    private static final String API = "https://api.spotify.com/v1/me/";
    private final ExecutorService worker = Executors.newSingleThreadExecutor(), quiet = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final File file; /** Shared by every page: each new sign-in replaces the last, so two at once would lock the car out. */ private static volatile String access; private String me; private static volatile long expires, waitUntil;

    Spotify(Context c) { file = new File(c.getFilesDir(), "spotify.json"); }
    boolean linked() { return file.exists(); }
    void close() { worker.shutdownNow(); quiet.shutdownNow(); }

    void load(Found f) {
        run(() -> {
            Now n = null;
            try {
                JSONObject q = call("GET", API + "player/queue", null);
                if (q != null && !q.isNull("currently_playing")) {
                    n = new Now(); n.current = song(q.getJSONObject("currently_playing"));
                    JSONArray a = q.optJSONArray("queue");
                    for (int i = 0; a != null && i < a.length() && n.next.size() < 20; i++) n.next.add(song(a.getJSONObject(i)));
                    JSONObject p = call("GET", API + "player", null);
                    JSONObject x = p == null ? null : p.optJSONObject("context"); n.context = x == null ? null : x.optString("uri", null);
                    if (p != null) { n.at = p.optLong("progress_ms"); n.runs = p.optBoolean("is_playing"); n.shuffle = p.optBoolean("shuffle_state"); n.repeat = p.optString("repeat_state", "off"); }
                    try { n.liked = send("GET", API + "library/contains?uris=" + enc(n.current.uri), null).contains("true"); } catch (IOException e) { log(e); }
                }
            } catch (Exception e) { n = null; log(e); }
            final Now out = n; main.post(() -> f.on(out));
        });
    }

    /** Starts a song from the queue on the phone, keeping the playlist or album it belongs to. */
    void play(Now n, int index, Items done) {
        final Song s = n.next.get(index);
        run(() -> {
            String bad = null; try {
                boolean ok = false;
                if (n.context != null && (n.context.contains(":playlist:") || n.context.contains(":album:"))) {
                    try { send("PUT", API + "player/play", new JSONObject().put("context_uri", n.context).put("offset", new JSONObject().put("uri", s.uri)).toString()); ok = true; }
                    catch (IOException e) { log(e); }
                }
                if (!ok) { if (index < 2) for (int i = 0; i <= index; i++) { send("POST", API + "player/next", ""); Thread.sleep(250); } else again(n, n.next.subList(index, n.next.size())); }
            } catch (Http e) { log(e); bad = e.code == 404 ? "Open Spotify on your phone first" : "Spotify couldn't play that"; } catch (Exception e) { log(e); bad = "No connection to Spotify"; }
            final String problem = bad; main.postDelayed(() -> done.on(null, problem), bad == null ? 900 : 0);
        });
    }
    /** The songs this app started last without a playlist, so that going on from one of them does not lose the rest. */ private static List<String> started = new ArrayList<>();
    private static List<String> uris(List<Item> l) { List<String> u = new ArrayList<>(); for (Item i : l) if (i.uri != null) u.add(i.uri); return u; }
    /** These songs, and behind them whatever else was to come from the same list. */
    static List<String> onward(List<Song> songs, List<String> from) { List<String> u = new ArrayList<>(); for (Song s : songs) if (s.uri != null && !u.contains(s.uri)) u.add(s.uri); int end = -1; for (String x : u) end = Math.max(end, from.indexOf(x)); if (end >= 0) for (String x : from.subList(end + 1, from.size())) if (!u.contains(x)) u.add(x); return u.size() > 100 ? new ArrayList<>(u.subList(0, 100)) : u; }
    private void again(Now n, List<Song> songs) throws Exception {
        if (n.context != null && !n.context.contains(":artist:")) try { start(new JSONObject().put("context_uri", n.context).put("offset", new JSONObject().put("uri", songs.get(0).uri))); return; } catch (Http e) { log(e); if (e.code == 404) throw e; }
        JSONArray l = new JSONArray(); for (String x : onward(songs, started)) l.put(x); start(new JSONObject().put("uris", l));
    }
    /** Goes on from the first of these songs with one single command, however many lie between. */
    void restart(Now n, List<Song> songs, Items done) { final List<Song> copy = new ArrayList<>(songs); run(() -> { String bad = null; try { again(n, copy); } catch (Exception e) { log(e); bad = "Spotify couldn't go on from there"; } final String problem = bad; main.postDelayed(() -> done.on(null, problem), bad == null ? 900 : 0); }); }
    /** Simple player commands: seek, shuffle, repeat. */
    void command(String what, Runnable done) { run(() -> { try { send("PUT", API + "player/" + what, ""); } catch (Exception e) { log(e); } main.postDelayed(done, 700); }); }

    /** The same, but says what went wrong. */
    void tell(String what, Items done) { run(() -> { String bad = null; try { send("PUT", API + "player/" + what, ""); } catch (Http e) { log(e); bad = e.code == 404 ? "Open Spotify on your phone first" : "Spotify doesn't allow that just now"; } catch (Exception e) { log(e); bad = "No connection to Spotify"; } final String problem = bad; main.postDelayed(() -> done.on(null, problem), bad == null ? 700 : 0); }); }
    /** Lines up a song behind those already lined up, or none, and then skips so many times. */
    void push(String add, int skip, Covers.Found<String> done) {
        run(() -> { String bad = null; try { if (add != null) send("POST", API + "player/queue?uri=" + enc(add), ""); if (add != null && skip > 0) Thread.sleep(250); for (int i = 0; i < skip; i++) { if (i > 0) Thread.sleep(250); send("POST", API + "player/next", ""); } }
            catch (Http e) { log(e); bad = e.code == 404 ? "Open Spotify on your phone first" : "Spotify couldn't do that"; } catch (Exception e) { log(e); bad = "No connection to Spotify"; } final String problem = bad; main.post(() -> done.on(problem)); });
    }

    void items(int tab, String query, Items f) {
        run(() -> {
            final List<Item> out = new ArrayList<>(); String bad = null;
            try {
                String u = tab == 0 ? API + "playlists?limit=30" : tab == 1 ? API + "tracks?limit=30" : tab == 2 ? API + "player/recently-played?limit=40" : tab == 3 ? API + "top/tracks?limit=30&time_range=short_term"
                        : "https://api.spotify.com/v1/search?type=track&limit=10&q=" + enc(query);
                if (tab == 0 && me == null) try { JSONObject who = call("GET", "https://api.spotify.com/v1/me", null); me = who == null ? null : who.optString("id", null); } catch (IOException e) { log(e); }
                JSONObject o = call("GET", u, null); if (o != null && tab == 4) o = o.getJSONObject("tracks");
                JSONArray a = o == null ? new JSONArray() : o.getJSONArray("items"); Set<String> seen = new HashSet<>();
                for (int i = 0; i < a.length(); i++) {
                    JSONObject x = a.optJSONObject(i); if (x == null) continue; Item it = new Item();
                    if (tab == 0) { it.list = true; it.uri = x.getString("uri"); it.title = x.optString("name"); JSONObject w = x.optJSONObject("owner"); it.sub = w == null ? "" : w.optString("display_name"); it.mine = x.optBoolean("collaborative") || (w != null && me != null && me.equals(w.optString("id"))); JSONArray im = x.optJSONArray("images"); if (im != null && im.length() > 0) it.image = im.getJSONObject(0).getString("url"); }
                    else { JSONObject tr = tab == 1 || tab == 2 ? x.optJSONObject("track") : x; if (tr == null) tr = x.optJSONObject("item"); if (tr == null) continue; Song s = song(tr); it.uri = s.uri; it.title = s.title; it.sub = s.artist; it.image = s.medium; }
                    if (seen.add(it.uri)) out.add(it);
                }
                if (out.isEmpty()) bad = "Nothing here yet";
            } catch (Http e) { log(e); bad = e.code == 403 ? "Spotify needs one more permission for this" : "Spotify didn't answer. Try again"; }
            catch (Exception e) { log(e); bad = "No connection to Spotify"; }
            final String problem = bad; main.post(() -> f.on(out, problem));
        });
    }

    /** Plays a playlist, or a run of songs starting with the tapped one, on the phone. */
    void play(List<Item> all, int index, Items done) {
        final List<Item> copy = new ArrayList<>(all);
        run(() -> {
            String bad = null;
            try {
                Item it = copy.get(index); JSONObject b = new JSONObject();
                if (it.list) b.put("context_uri", it.uri); else { started = uris(copy.subList(index, copy.size())); JSONArray u = new JSONArray(); for (int i = index; i < copy.size() && u.length() < 100; i++) if (copy.get(i).uri != null) u.put(copy.get(i).uri); b.put("uris", u).put("offset", new JSONObject().put("position", 0)); }
                start(b);
            } catch (Http e) { log(e); bad = e.code == 404 ? "Open Spotify on your phone first" : "Spotify couldn't play that"; }
            catch (Exception e) { log(e); bad = "No connection to Spotify"; }
            final String problem = bad; main.post(() -> done.on(null, problem));
        });
    }
    /** Where to read a long list so that every song has a chance: up to four places of fifty, never overlapping. */
    static int[] places(int total, Random r) { int pages = (Math.max(0, total) + 49) / 50; List<Integer> l = new ArrayList<>(); for (int i = 0; i < pages; i++) l.add(i * 50); Collections.shuffle(l, r); int[] o = new int[Math.min(4, l.size())]; for (int i = 0; i < o.length; i++) o[i] = l.get(i); return o; }
    /** The liked songs in a random order, a hundred at a time, from the whole list and not just the newest. */
    void liked(Items done) {
        run(() -> {
            String bad = null; try { Random r = new Random(); JSONObject one = call("GET", API + "tracks?limit=1", null); List<String> u = new ArrayList<>(); for (int at : places(one == null ? 0 : one.optInt("total"), r)) { JSONObject o = call("GET", API + "tracks?limit=50&offset=" + at, null); JSONArray a = o == null ? new JSONArray() : o.getJSONArray("items"); for (int i = 0; i < a.length(); i++) { JSONObject x = a.optJSONObject(i), t = x == null ? null : x.optJSONObject("track"); String s = t == null || t.optBoolean("is_local") ? "" : t.optString("uri"); if (s.startsWith("spotify:track:") && !u.contains(s)) u.add(s); } }
                if (u.isEmpty()) bad = "You have no liked songs yet"; else { Collections.shuffle(u, r); JSONArray l = new JSONArray(); for (String s : u) if (l.length() < 100) l.put(s); started = new ArrayList<>(u.subList(0, Math.min(100, u.size()))); JSONObject b = new JSONObject().put("uris", l); try { start(b); } catch (Http e) { if (e.code != 404) throw e; main.post(Car::wakeMusic); Thread.sleep(3000); start(b); } try { send("PUT", API + "player/shuffle?state=true", ""); } catch (Http e) { log(e); } }
            } catch (Http e) { log(e); bad = e.code == 404 ? "Open Spotify on your phone once, then ask again" : e.code == 403 ? "Spotify doesn't allow that just now" : "Spotify didn't answer. Try again"; } catch (Exception e) { log(e); bad = "The car has no connection to Spotify"; }
            final String problem = bad; main.post(() -> done.on(null, problem));
        });
    }
    /** The same from anywhere in the app, with a sentence about what happened. */
    static void liked(Context c, java.util.function.Consumer<String> said) { Spotify s = new Spotify(c.getApplicationContext()); if (!s.linked()) { said.accept("Spotify is not linked in the car."); s.close(); return; } s.liked((x, bad) -> { s.close(); said.accept(bad == null ? "Playing your liked songs" : bad + "."); }); }
    /** Starts playback on the phone, waking its Spotify when nothing was playing. */
    private void start(JSONObject b) throws Exception {
        try { send("PUT", API + "player/play", b.toString()); }
        catch (Http e) {
            if (e.code != 404) throw e; JSONObject all = call("GET", API + "player/devices", null); JSONArray d = all == null ? new JSONArray() : all.getJSONArray("devices"); String id = null;
            for (int i = 0; i < d.length(); i++) if ("Smartphone".equals(d.getJSONObject(i).optString("type"))) id = d.getJSONObject(i).optString("id", null);
            if (id == null) throw e; send("PUT", API + "player/play?device_id=" + enc(id), b.toString());
        }
    }
    /** Plays a playlist from the top, shuffled, or from one song. */
    void playFrom(String playlist, String song, boolean mixed, Items done) {
        run(() -> {
            String bad = null;
            try { JSONObject b = new JSONObject().put("context_uri", playlist); if (song != null) b.put("offset", new JSONObject().put("uri", song));
                boolean on = !mixed; if (mixed) try { send("PUT", API + "player/shuffle?state=true", ""); on = true; } catch (Http e) { log(e); }
                start(b); if (!on) try { send("PUT", API + "player/shuffle?state=true", ""); } catch (Http e) { log(e); }
            } catch (Http e) { log(e); bad = e.code == 404 ? "Open Spotify on your phone first" : "Spotify couldn't play that"; } catch (Exception e) { log(e); bad = "No connection to Spotify"; }
            final String problem = bad; main.post(() -> done.on(null, problem));
        });
    }
    /** Fifty songs at a time. Spotify lists songs only for playlists the user owns or shares in. */
    void songs(String playlist, int from, Songs f) {
        run(() -> {
            final List<Song> out = new ArrayList<>(); int total = 0; String bad = null;
            try {
                String u = "https://api.spotify.com/v1/playlists/" + enc(playlist.replaceAll(".*:", "")) + "/items?limit=50&offset=" + from; JSONObject o = call("GET", u, null);
                JSONArray a = o == null ? new JSONArray() : o.getJSONArray("items"); total = o == null ? 0 : o.optInt("total", a.length());
                for (int i = 0; i < a.length(); i++) { JSONObject x = a.optJSONObject(i), t = x == null ? null : x.optJSONObject("item"); if (t == null && x != null) t = x.optJSONObject("track"); out.add(t == null || t.isNull("uri") ? gone() : song(t)); }
                if (total == 0) bad = "This playlist is empty";
            } catch (Http e) { log(e); bad = e.code == 403 || e.code == 404 ? "Spotify won't list these songs, but Play still works" : "Spotify didn't answer. Go back and try again"; }
            catch (Exception e) { log(e); bad = "No connection to Spotify"; }
            final int n = total; final String problem = bad; main.post(() -> f.on(out, n, problem));
        });
    }
    /** Keeps the numbering right for a song that is no longer on Spotify. */
    private static Song gone() { Song s = new Song(); s.title = "Unavailable song"; s.artist = ""; return s; }
    void like(String uri, boolean on, Runnable failed) {
        run(() -> { try { send(on ? "PUT" : "DELETE", API + "library?uris=" + enc(uri), on ? "" : null); } catch (Exception e) { log(e); main.post(failed); } });
    }

    private static Song song(JSONObject o) throws JSONException {
        Song s = new Song(); s.uri = o.getString("uri"); s.title = o.getString("name"); s.ms = o.optLong("duration_ms");
        JSONArray who = o.optJSONArray("artists"); StringBuilder b = new StringBuilder();
        for (int i = 0; who != null && i < who.length(); i++) b.append(i == 0 ? "" : ", ").append(who.getJSONObject(i).getString("name"));
        s.artist = b.toString();
        if (who != null && who.length() > 0) { s.artistId = who.getJSONObject(0).optString("id", null); s.artistName = who.getJSONObject(0).optString("name"); }
        JSONObject al = o.optJSONObject("album"); if (al != null) { s.album = al.optString("name"); s.albumId = al.optString("id", null); } JSONArray im = al == null ? null : al.optJSONArray("images");
        if (im != null && im.length() > 0) { s.large = im.getJSONObject(0).getString("url"); s.medium = im.getJSONObject(im.length() > 1 ? 1 : 0).getString("url"); s.small = im.getJSONObject(im.length() - 1).getString("url"); }
        return s;
    }

    // ---- for the browsing pages
    interface Page { void on(List<Item> list, int total, String problem); }
    interface One { void on(Item i, String problem); }
    interface Groups { void on(Map<String, List<Item>> found, String problem); }
    private static final String WEB = "https://api.spotify.com/v1/";
    private static String why(Exception e, String blocked) { log(e); return !(e instanceof Http) ? "No connection to Spotify" : ((Http) e).code == 403 || ((Http) e).code == 404 ? blocked : "Spotify didn't answer. Try again"; }

    private Item item(JSONObject x) throws JSONException {
        Item i = new Item(); i.kind = x.optString("type", "track"); i.uri = x.optString("uri", null); i.id = x.optString("id", null); i.title = x.optString("name"); JSONArray im = x.optJSONArray("images");
        if (i.kind.equals("track")) { Song s = song(x); i.sub = s.artist; i.ms = s.ms; i.small = s.small; i.image = s.medium; i.large = s.large; i.album = s.album; i.albumId = s.albumId; i.artistId = s.artistId; i.artistName = s.artistName; return i; }
        if (im != null && im.length() > 0) { i.large = im.getJSONObject(0).getString("url"); i.image = im.getJSONObject(im.length() > 1 ? 1 : 0).getString("url"); i.small = im.getJSONObject(im.length() - 1).getString("url"); }
        if (i.kind.equals("album")) { JSONArray w = x.optJSONArray("artists"); StringBuilder b = new StringBuilder(); for (int k = 0; w != null && k < w.length(); k++) b.append(k == 0 ? "" : ", ").append(w.getJSONObject(k).optString("name")); i.sub = b.toString(); if (w != null && w.length() > 0) { i.artistId = w.getJSONObject(0).optString("id", null); i.artistName = w.getJSONObject(0).optString("name"); } i.added = x.optString("release_date"); i.year = i.added.length() >= 4 ? i.added.substring(0, 4) : ""; i.total = x.optInt("total_tracks", -1); }
        if (i.kind.equals("artist")) { i.sub = "Artist"; i.artistId = i.id; i.artistName = i.title; }
        if (i.kind.equals("playlist")) { i.list = true; JSONObject w = x.optJSONObject("owner"), n = x.optJSONObject("items"); if (n == null) n = x.optJSONObject("tracks"); i.sub = w == null ? "" : w.optString("display_name"); i.total = n == null ? -1 : n.optInt("total", -1); }
        return i;
    }
    private static final String ONE = "(type,uri,id,name,duration_ms,artists(id,name),album(id,name,images))", FIELDS = "total,items(added_at,item" + ONE + ",track" + ONE + ")";
    /** Reads one page of a list into out and returns how many there are in all. */
    private int read(String what, int from, List<Item> out) throws Exception {
        String[] k = what.split("\\|"); String at = "&offset=" + from, u = k[0].equals("playlists") ? API + "playlists?limit=50" + at : k[0].equals("albums") ? API + "albums?limit=50" + at : k[0].equals("liked") ? API + "tracks?limit=50" + at : k[0].equals("recent") ? API + "player/recently-played?limit=50"
                : k[0].equals("top") ? API + "top/tracks?limit=50&time_range=" + k[1] + at : k[0].equals("playlist") ? WEB + "playlists/" + enc(k[1]) + "/items?limit=50&fields=" + enc(FIELDS) + at : k[0].equals("album") ? WEB + "albums/" + enc(k[1]) + "/tracks?limit=50" + at : WEB + "artists/" + enc(k[1]) + "/albums?include_groups=" + k[2] + "&limit=10" + at;
        JSONObject o = call("GET", u, null); JSONArray a = o == null ? new JSONArray() : o.getJSONArray("items"); Set<String> seen = new HashSet<>();
        for (int i = 0; i < a.length(); i++) {
            JSONObject x = a.optJSONObject(i), t = x == null ? null : x.optString("type").isEmpty() ? x.optJSONObject("track") : x; if (t == null && x != null) t = x.optJSONObject("item"); if (t == null && x != null) t = x.optJSONObject("album");
            Item n; if (t == null || t.isNull("uri")) { if (!k[0].equals("playlist")) continue; n = new Item(); n.title = "Unavailable song"; } else n = item(t);
            if (x != null && x.has("added_at")) n.added = x.optString("added_at"); if (k[0].equals("recent") && !seen.add(n.uri)) continue; n.group = out; out.add(n);
        }
        return o == null ? 0 : o.optInt("total", from + a.length());
    }
    void page(String what, int from, Page f) { page(false, what, from, f); }
    /** The same, without holding up what the user is waiting for. */
    void later(String what, int from, Page f) { page(true, what, from, f); }
    private void page(boolean calm, String what, int from, Page f) {
        Runnable job = () -> { final List<Item> out = new ArrayList<>(); int total = 0; String bad = null;
            try { total = read(what, from, out); if (out.isEmpty() && from == 0) bad = "Nothing here yet"; } catch (Exception e) { bad = why(e, what.startsWith("playlist|") ? "Spotify won't list these songs, but Play still works" : "Spotify needs one more permission for this"); }
            final int n = total; final String problem = bad; main.post(() -> f.on(out, n, problem)); }; if (calm) slow(job); else run(job);
    }
    void find(String words, Groups f) {
        run(() -> { final Map<String, List<Item>> out = new LinkedHashMap<>(); String bad = null;
            try { JSONObject o = call("GET", WEB + "search?type=track,album,artist,playlist&limit=10&q=" + enc(words), null);
                for (String k : new String[]{"tracks", "albums", "artists", "playlists"}) { List<Item> l = new ArrayList<>(); JSONObject g = o == null ? null : o.optJSONObject(k); JSONArray a = g == null ? new JSONArray() : g.getJSONArray("items"); for (int i = 0; i < a.length(); i++) if (!a.isNull(i)) { Item n = item(a.getJSONObject(i)); n.group = l; l.add(n); } if (!l.isEmpty()) out.put(k, l); }
                if (out.isEmpty()) bad = "Nothing found. Try fewer words"; } catch (Exception e) { bad = why(e, "Spotify couldn't search just now"); }
            final String problem = bad; main.post(() -> f.on(out, problem)); });
    }
    /** An artist or album by its id, or the closest artist by name when the id is unknown. */
    void one(String kind, String id, String name, One f) {
        run(() -> { Item i = null; String bad = null;
            try { JSONObject o = id != null ? call("GET", WEB + kind + "s/" + enc(id), null) : call("GET", WEB + "search?type=" + kind + "&limit=1&q=" + enc(name), null).getJSONObject(kind + "s").getJSONArray("items").getJSONObject(0); i = item(o); }
            catch (JSONException e) { log(e); bad = "Spotify has no page for this"; } catch (Exception e) { bad = why(e, "Spotify has no page for this"); }
            final Item out = i; final String problem = bad; main.post(() -> f.on(out, problem)); });
    }
    /** Today's mix from the user's own top, recent and liked songs. The same all day, new the next. */
    void mix(long day, Page f) {
        run(() -> { Map<String, Item> all = new LinkedHashMap<>(); String bad = null;
            for (String w : new String[]{"top|short_term", "recent", "liked", "top|medium_term"}) try { List<Item> l = new ArrayList<>(); read(w, 0, l); for (Item i : l) if (i.uri != null && !all.containsKey(i.uri)) all.put(i.uri, i); } catch (Exception e) { bad = why(e, "Spotify needs one more permission for this"); }
            final List<Item> out = new ArrayList<>(all.values()); Collections.shuffle(out, new Random(day)); while (out.size() > 50) out.remove(50); for (Item i : out) i.group = out; final String problem = out.isEmpty() ? bad == null ? "Nothing here yet" : bad : null; main.post(() -> f.on(out, out.size(), problem)); });
    }
    private static int year(Item i) { try { return Integer.parseInt(i.added.substring(0, 4)); } catch (RuntimeException e) { return 0; } }
    /** Songs liked ten years ago, or in the first year there is. Halves its way through the list, so a long one stays quick. The total is the year. */
    void past(int want, Page f) {
        run(() -> { final List<Item> out = new ArrayList<>(); int y = want; String bad = null;
            try { List<Item> one = new ArrayList<>(); int n = read("liked", 0, one); if (n > 0) {
                one.clear(); read("liked", n - 1, one); if (!one.isEmpty()) y = Math.max(y, year(one.get(0))); int lo = 0, hi = n - 1;
                while (lo < hi) { int mid = (lo + hi) / 2; one.clear(); JSONObject o = call("GET", API + "tracks?limit=1&offset=" + mid, null); int at = Integer.parseInt(o.getJSONArray("items").getJSONObject(0).getString("added_at").substring(0, 4)); if (at <= y) hi = mid; else lo = mid + 1; }
                for (int p = 0; p < 2; p++) { one.clear(); read("liked", lo + p * 50, one); if (p == 0 && !one.isEmpty()) y = Math.min(y, year(one.get(0))); for (Item i : one) if (year(i) == y) { i.group = out; out.add(i); } } }
                if (out.isEmpty()) bad = "No liked songs yet"; } catch (Exception e) { bad = why(e, "Spotify needs one more permission for this"); }
            final int was = y; final String problem = bad; main.post(() -> f.on(out, was, problem)); });
    }
    /** What the user plays most by one artist. When there is nothing, songs found by the artist's name, with a total of -1. */
    void mostBy(String id, String name, Page f) {
        run(() -> { final Map<String, Item> all = new LinkedHashMap<>(); int total = 0; String bad = null;
            try { for (String t : new String[]{"short_term", "medium_term", "long_term"}) { if (all.size() >= 4) break; List<Item> l = new ArrayList<>(); read("top|" + t, 0, l); for (Item i : l) if (id != null && id.equals(i.artistId) || i.sub.toLowerCase(Locale.ROOT).contains(name.toLowerCase(Locale.ROOT))) if (!all.containsKey(i.uri)) all.put(i.uri, i); } } catch (Exception e) { log(e); }
            if (all.isEmpty()) try { total = -1; JSONArray a = call("GET", WEB + "search?type=track&limit=10&q=" + enc("artist:\"" + name + "\""), null).getJSONObject("tracks").getJSONArray("items"); for (int i = 0; i < a.length(); i++) { Item n = item(a.getJSONObject(i)); all.put(n.uri, n); } } catch (Exception e) { bad = why(e, "Spotify has no songs to show"); }
            final List<Item> out = new ArrayList<>(all.values()); for (Item i : out) i.group = out; final int n = total; final String problem = bad; main.post(() -> f.on(out, n, problem)); });
    }
    /** Whether something is liked, saved or followed. */
    void has(String uri, Covers.Found<Boolean> f) { run(() -> { boolean y = false; try { y = send("GET", API + "library/contains?uris=" + enc(uri), null).contains("true"); } catch (Exception e) { log(e); } final boolean out = y; main.post(() -> f.on(out)); }); }
    void keep(String uri, boolean on, Items done) { run(() -> { String bad = null; try { send(on ? "PUT" : "DELETE", API + "library?uris=" + enc(uri), on ? "" : null); } catch (Exception e) { bad = why(e, "Spotify needs one more permission for this"); } final String problem = bad; main.post(() -> done.on(null, problem)); }); }
    void name(Covers.Found<String> f) { run(() -> { String n = ""; try { JSONObject o = call("GET", WEB + "me", null); if (o != null) n = o.optString("display_name", ""); } catch (Exception e) { log(e); } final String out = n; main.post(() -> f.on(out)); }); }

    private JSONObject call(String m, String u, String body) throws Exception { String s = send(m, u, body); return s.isEmpty() ? null : new JSONObject(s); }

    private String send(String method, String url, String body) throws Exception {
        if (SystemClock.elapsedRealtime() < waitUntil) throw new IOException("waiting: rate limited");
        for (int attempt = 0; ; attempt++) {
            String pass = pass();
            HttpURLConnection c = open(method, url); c.setRequestProperty("Authorization", "Bearer " + pass);
            try {
                if (body != null) { c.setDoOutput(true); c.setRequestProperty("Content-Type", "application/json"); byte[] b = body.getBytes("UTF-8"); c.setFixedLengthStreamingMode(b.length); try (OutputStream o = c.getOutputStream()) { o.write(b); } }
                int code = c.getResponseCode();
                if (code == 401 && attempt == 0) { if (pass.equals(access)) access = null; continue; }
                if (code == 429) { waitUntil = SystemClock.elapsedRealtime() + 1000L * Math.max(5, c.getHeaderFieldInt("Retry-After", 30)); }
                if (code >= 300) throw new Http(code);
                return code == 204 ? "" : text(c.getInputStream());
            } finally { c.disconnect(); }
        }
    }

    /** One sign-in at a time: each one replaces the last. */
    private String pass() throws Exception { synchronized (Spotify.class) { if (access == null || SystemClock.elapsedRealtime() > expires) refresh(); return access; } }
    private void refresh() throws Exception {
        JSONObject saved = new JSONObject(text(new FileInputStream(file)));
        HttpURLConnection c = open("POST", "https://accounts.spotify.com/api/token"); c.setDoOutput(true);
        try {
            try (OutputStream o = c.getOutputStream()) { o.write(("grant_type=refresh_token&client_id=" + enc(saved.getString("client")) + "&refresh_token=" + enc(saved.getString("refresh"))).getBytes("UTF-8")); }
            if (c.getResponseCode() != 200) throw new IOException("sign-in HTTP " + c.getResponseCode());
            JSONObject r = new JSONObject(text(c.getInputStream()));
            access = r.getString("access_token"); expires = SystemClock.elapsedRealtime() + 1000L * (r.optInt("expires_in", 3600) - 60);
            if (r.has("refresh_token")) {
                File t = new File(file.getPath() + ".new"); saved.put("refresh", r.getString("refresh_token"));
                try (FileOutputStream o = new FileOutputStream(t)) { o.write(saved.toString().getBytes("UTF-8")); o.getFD().sync(); } t.renameTo(file);
            }
        } finally { c.disconnect(); }
    }

    private static HttpURLConnection open(String m, String u) throws IOException { HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection(); c.setRequestMethod(m); c.setConnectTimeout(8000); c.setReadTimeout(10000); return c; }
    private static String enc(String s) throws IOException { return URLEncoder.encode(s, "UTF-8"); }
    private static String text(InputStream in) throws IOException { try (InputStream i = in) { ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[8192]; int n; while ((n = i.read(b)) > 0) o.write(b, 0, n); return o.toString("UTF-8"); } }
    private static void log(Exception e) { android.util.Log.w("NowPlaying", "spotify: " + e); }
    private void run(Runnable r) { if (!worker.isShutdown()) worker.execute(r); }
    private void slow(Runnable r) { if (!quiet.isShutdown()) quiet.execute(r); }
}
