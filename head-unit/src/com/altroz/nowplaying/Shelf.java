package com.altroz.nowplaying;

import android.content.*;
import android.os.*;
import android.util.Log;
import java.util.*;

/**
 * Quietly gets songs from the user's first playlists ready: their lists, covers and lyrics, up to a hundred songs.
 * The music itself still comes from the phone. It fetches one thing at a time, only while nothing else is going on, and slows down when the connection does.
 */
class Shelf {
    interface Calm { boolean ok(); }
    static final int SONGS = 100, LISTS = 6, EACH = 20; private static final long FIRST = 45000, GAP = 3000, SLOWEST = 60000, SLOW = 5000, FRESH = 1800000, DAY = 20 * 3600000L;
    private final Spotify spotify; private final Covers covers; private final Lyrics lyrics; private final Calm calm; private final Handler handler = new Handler(); private final Runnable step = this::step;
    private final List<Spotify.Item> lists = new ArrayList<>(); private final Map<String, PlaylistPage.Data> ready = new HashMap<>(); private final Map<String, Long> age = new HashMap<>(); private final Map<String, Spotify.Item> known = new HashMap<>(); private final Set<String> stored = new HashSet<>(), pictures = new HashSet<>();
    private List<Spotify.Item> plan; private long born = SystemClock.elapsedRealtime(); private int at, fails, slow; private final Context c; private boolean started, stopped; Covers.Found<List<Spotify.Item>> found = l -> { };

    Shelf(Context x, Spotify s, Covers c, Lyrics l, Calm calm) { this.c = x; spotify = s; covers = c; lyrics = l; this.calm = calm; }
    /** Starts over, because what was stored has been cleared or is a day old. */
    void forget() { lists.clear(); ready.clear(); age.clear(); known.clear(); stored.clear(); pictures.clear(); plan = null; at = fails = 0; born = SystemClock.elapsedRealtime(); }
    /** Counts how often a playlist is opened, so the ones really used come first. */
    void used(String id) { if (id != null) Prefs.num(c, USED + id, Prefs.num(c, USED + id, 0) + 1, true); }
    private static final String USED = "used:";
    void start() { if (stopped || started) return; fails = slow = 0; if (SystemClock.elapsedRealtime() - born > DAY) forget(); started = true; handler.postDelayed(step, FIRST); }
    void pause() { started = false; handler.removeCallbacks(step); }
    /** For good: the unit is short of memory, or the app is closing. */
    void stop() { stopped = true; pause(); }
    int count() { return stored.size(); }
    boolean has(String uri) { return stored.contains(uri); }
    private static String key(String title, String artist) { return (title + "|" + Covers.mainArtist(artist)).toLowerCase(Locale.ROOT).trim(); }
    /** A song from these playlists, so its cover and lyrics can show at once when it starts. */
    Spotify.Song song(String title, String artist) { Spotify.Item i = known.get(key(title, artist)); if (i == null) return null; Spotify.Song s = new Spotify.Song(); s.uri = i.uri; s.title = i.title; s.artist = i.sub; s.small = i.small; s.medium = i.image; s.large = i.large; s.ms = i.ms; return s; }
    /** The start of a playlist that was fetched not long ago. */
    PlaylistPage.Data list(String id) { Long t = age.get(id); return t == null || SystemClock.elapsedRealtime() - t > FRESH ? null : ready.get(id); }

    private void again(long wait) { if (started) handler.postDelayed(step, wait); }
    /** Rests four times as long as the last request took, so it never fills the link the music shares. */
    private void after(long began, boolean good) { long took = SystemClock.elapsedRealtime() - began; fails = good ? 0 : fails + 1; slow = took > SLOW ? slow + 1 : 0; if (fails >= 3 || slow >= 3) { Log.i("NowPlaying", "shelf: giving up for now"); pause(); return; } again(good ? Math.max(GAP, Math.min(SLOWEST, took * 4)) : SLOWEST); }
    private void step() {
        if (!started) return; if (!calm.ok()) { again(5000); return; } final long began = SystemClock.elapsedRealtime();
        if (lists.isEmpty()) { spotify.later("playlists", 0, (l, n, bad) -> { if (bad == null) { found.on(l); List<Spotify.Item> best = new ArrayList<>(l); Collections.sort(best, (a, b) -> Prefs.num(c, USED + b.id, 0) - Prefs.num(c, USED + a.id, 0)); lists.addAll(best.subList(0, Math.min(LISTS, best.size()))); } after(began, bad == null); }); return; }
        for (Spotify.Item p : lists) if (!ready.containsKey(p.id)) {
            spotify.later("playlist|" + p.id, 0, (l, n, bad) -> { boolean hidden = bad != null && bad.contains("won't list"); PlaylistPage.Data d = new PlaylistPage.Data(); if (bad == null || hidden) { for (Spotify.Item i : l) { i.group = d.songs; if (i.uri != null) known.put(key(i.title, i.sub), i); } d.songs.addAll(l); d.total = n; ready.put(p.id, d); if (!hidden) age.put(p.id, SystemClock.elapsedRealtime()); } after(began, bad == null || hidden); }); return; }
        if (plan == null) { Map<String, Spotify.Item> all = new LinkedHashMap<>(); for (int row = 0; row < EACH; row++) for (Spotify.Item p : lists) { List<Spotify.Item> l = ready.get(p.id).songs; if (row < l.size() && l.get(row).uri != null && all.size() < SONGS) all.put(l.get(row).uri, l.get(row)); } plan = new ArrayList<>(all.values()); }
        if (at >= plan.size()) { Log.i("NowPlaying", "shelf: " + stored.size() + " songs ready"); pause(); return; }
        final Spotify.Item i = plan.get(at); lyrics.later(i.title, i.sub, i.ms, words -> {
            if (!started) return; if (lyrics.lost) { after(began, false); return; } if (i.image == null || pictures.contains(i.image)) { stored.add(i.uri); at++; after(began, true); return; }
            covers.prefetch(i.image, ok -> { if (ok != null) { pictures.add(i.image); stored.add(i.uri); at++; } after(began, ok != null); });
        });
    }
}
