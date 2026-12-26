package com.altroz.nowplaying;

import android.content.Context;
import android.graphics.*;
import java.util.*;

/** A made-up music collection for measuring the app on a simulated device. It exists only there: on a real unit it can never be switched on. */
class Demo extends Spotify {
    static final String EXTRA = "demo"; private static final String[] FIRST = {"Amber", "Quiet", "Paper", "Northern", "Velvet", "Second", "Golden", "Slow", "Hidden", "Monsoon"}, LAST = {"Lanterns", "Harbour", "Signals", "Garden", "Letters", "Horizon", "Mornings", "Avenue"}, WHO = {"The Placeholders", "Sample Sisters", "Studio Nine", "Test Pattern", "Made Up Band", "Nobody Real"}, LISTS = {"Long drive", "Early start", "Rainy day", "Sing along", "Old favourites", "Late night", "Sunday", "Road trip"};
    static boolean allowed() { return android.os.Build.PRODUCT != null && android.os.Build.PRODUCT.contains("sdk"); }
    Demo(Context c) { super(c); }
    @Override boolean linked() { return true; }

    static Song song(int i) { Song s = new Song(); s.uri = "demo:song:" + i; s.title = FIRST[i % 10] + " " + LAST[i / 10 % 8] + (i < 80 ? "" : " " + (i / 80 + 1)); s.artist = s.artistName = WHO[i % 6]; s.artistId = "" + i % 6; s.album = LAST[i % 8]; s.albumId = "" + i % 8; s.small = s.medium = s.large = "demo:" + i % 40; s.ms = 150000 + i * 7919 % 120000; return s; }
    private static Item track(int i) { Song s = song(i); Item x = new Item(); x.uri = s.uri; x.id = "" + i; x.title = s.title; x.sub = s.artist; x.small = x.image = x.large = s.small; x.ms = s.ms; x.album = s.album; x.albumId = s.albumId; x.artistId = s.artistId; x.artistName = s.artistName; x.added = "2016-05-01"; return x; }
    private static Item thing(String kind, int i, String title, String sub, int total) { Item x = new Item(); x.kind = kind; x.id = "" + i; x.uri = "demo:" + kind + ":" + i; x.title = title; x.sub = sub; x.small = x.image = x.large = "demo:" + (i * 3 + 1) % 40; x.total = total; x.list = kind.equals("playlist"); x.artistId = "" + i % 6; x.artistName = WHO[i % 6]; x.year = "" + (2010 + i % 15); x.added = x.year + "-03-0" + (i % 9 + 1); return x; }
    private interface Make { Item at(int i); }
    private static List<Item> some(int from, int n, int total, Make m) { List<Item> l = new ArrayList<>(); for (int i = from; i < Math.min(total, from + n); i++) { Item x = m.at(i); x.group = l; l.add(x); } return l; }
    private final android.os.Handler main = new android.os.Handler(android.os.Looper.getMainLooper()); private void soon(Runnable r) { main.postDelayed(r, 60); }

    static int playing, current; static boolean mix; static String again = "off"; /** Lined up by the app: these come before the playlist goes on. */ static final ArrayDeque<Integer> lined = new ArrayDeque<>();
    Now now() { Now n = new Now(); n.current = song(current); for (int i : lined) n.next.add(song(i)); if (mix) for (int i : bag) { if (n.next.size() < 20) n.next.add(song(i)); } else for (int i = 1; n.next.size() < 20; i++) n.next.add(song(playing + i)); n.context = "demo:playlist:0"; n.shuffle = mix; n.repeat = again; n.runs = true; return n; }
    /** The rest of the pretend playlist in its shuffled order. */ static final List<Integer> bag = new ArrayList<>();
    private static void stir(boolean on) { mix = on; bag.clear(); playing = current; if (!on) return; for (int i = 0; i < 120; i++) if (i != current) bag.add(i); Collections.shuffle(bag); }
    private static final ArrayDeque<Integer> played = new ArrayDeque<>();
    private static void turn(int to) { if (to != current) played.push(current); current = to; }
    /** The song before this one, or -1. This one comes next again when it belongs to the playlist. */
    static int back() { if (played.isEmpty()) return -1; int to = played.pop(); if (current == playing) { if (mix) bag.add(0, current); playing = to; } current = to; return to; }
    private static int follow() { if (!lined.isEmpty()) return lined.poll(); if (mix && !bag.isEmpty()) return playing = bag.remove(0); return ++playing; }
    private static int number(String uri) { return Integer.parseInt(uri.replaceAll(".*:", "")); }
    @Override void push(String add, int skip, Covers.Found<String> done) { soon(() -> { if (add != null) lined.add(number(add)); for (int i = 0; i < skip; i++) turn(follow()); done.on(null); }); }
    @Override void tell(String what, Items done) { soon(() -> { if (what.startsWith("shuffle") && mix != what.endsWith("true")) stir(!mix); if (what.startsWith("repeat")) again = what.replaceAll(".*=", ""); done.on(null, null); }); }
    static void plays(String title) { for (int i = 0; i < 400; i++) if (song(i).title.equals(title)) { if (i == current) return; if (lined.contains(i)) { while (lined.poll() != i) { } turn(i); } else { int k = bag.indexOf(i); if (mix && k >= 0) bag.subList(0, k + 1).clear(); turn(i); playing = i; } return; } }
    @Override void load(Found f) { soon(() -> f.on(now())); } @Override void command(String what, Runnable done) { soon(done); } @Override void like(String uri, boolean on, Runnable failed) { }
    @Override void play(Now n, int i, Items done) { soon(() -> done.on(null, null)); } @Override void play(List<Item> l, int i, Items done) { soon(() -> done.on(null, null)); } @Override void playFrom(String list, String song, boolean mixed, Items done) { soon(() -> { if (mixed) stir(true); done.on(null, null); }); }
    @Override void items(int tab, String q, Items f) { soon(() -> f.on(tab == 0 ? some(0, 8, 8, Demo::list) : some(0, 30, 30, Demo::track), null)); }
    private static Item list(int i) { return thing("playlist", i, LISTS[i % 8], "Demo", i == 0 ? 120 : 40); }
    @Override void page(String what, int from, Page f) {
        String k = what.split("\\|")[0]; int total = k.equals("playlists") ? 8 : k.equals("albums") ? 60 : k.equals("playlist") ? what.endsWith("|0") ? 120 : 40 : k.equals("album") ? 23 : k.equals("by") ? 34 : 120, step = k.equals("by") ? 10 : 50;
        soon(() -> f.on(some(from, step, total, k.equals("playlists") ? Demo::list : k.equals("albums") || k.equals("by") ? i -> thing("album", i, LAST[i % 8] + " " + (i + 1), WHO[i % 6], 12) : Demo::track), total, null));
    }
    @Override void later(String what, int from, Page f) { page(what, from, f); }
    @Override void find(String words, Groups f) { soon(() -> { Map<String, List<Item>> m = new LinkedHashMap<>(); m.put("tracks", some(0, 10, 10, Demo::track)); m.put("albums", some(0, 10, 10, i -> thing("album", i, LAST[i % 8], WHO[i % 6], 12))); m.put("artists", some(0, 10, 10, i -> thing("artist", i, WHO[i % 6], "Artist", -1))); m.put("playlists", some(0, 8, 8, Demo::list)); f.on(m, null); }); }
    @Override void one(String kind, String id, String name, One f) { soon(() -> f.on(kind.equals("album") ? thing("album", 1, LAST[1], WHO[1], 23) : thing("artist", 0, WHO[0], "Artist", -1), null)); }
    @Override void mix(long day, Page f) { soon(() -> f.on(some(0, 50, 50, Demo::track), 50, null)); } @Override void past(int y, Page f) { soon(() -> f.on(some(0, 50, 50, Demo::track), y, null)); } @Override void mostBy(String id, String name, Page f) { soon(() -> f.on(some(0, 10, 10, Demo::track), 10, null)); }
    @Override void has(String uri, Covers.Found<Boolean> f) { soon(() -> f.on(false)); } @Override void keep(String uri, boolean on, Items done) { soon(() -> done.on(null, null)); } @Override void name(Covers.Found<String> f) { soon(() -> f.on("Demo")); }

    /** Every seventh pretend song is an instrumental, and every seventh has words without their moments. */
    static List<Lyrics.Line> words(String title) { int n = -1; for (int i = 0; i < 400 && n < 0; i++) if (song(i).title.equals(title)) n = i % 7; if (n == 6) { String[] u = {"یہ ایک نمونہ سطر ہے", "یہ دوسری سطر ہے جو پہلی سطر سے کافی لمبی ہے اور اگلی قطار میں جاتی ہے", "مختصر سطر", "One line in English"}; List<Lyrics.Line> l = words(); for (int i = 0; i < l.size(); i++) l.get(i).text = u[i % 4]; return l; } if (n == 3) return new Lyrics.Text(Lyrics.MUTE); if (n != 5) return words(); StringBuilder b = new StringBuilder(); int i = 0; for (Lyrics.Line l : words()) if (i < 44) b.append(l.text).append(++i % 4 == 0 ? "\n\n" : "\n"); return Lyrics.bare(b.toString()); }
    /** Placeholder words, a new line every three seconds, with a long break after the twelfth. */
    static List<Lyrics.Line> words() { String[] t = {"The first placeholder line", "A second one, a little longer than the first", "Short one", "This line is long enough to wrap on to a second row", "यह एक नमूना पंक्ति है", "Nothing here was ever sung"}; List<Lyrics.Line> l = new ArrayList<>(); for (int i = 0; i < 100; i++) { Lyrics.Line x = new Lyrics.Line(); x.at = 1000 + i * 3000 + (i < 12 ? 0 : 12000); x.text = t[i % 6]; l.add(x); } return l; }
    /** A cover drawn on the spot, different for each number. */
    static Bitmap cover(String url) {
        int n = Integer.parseInt(url.substring(5)); Bitmap b = Bitmap.createBitmap(600, 600, Bitmap.Config.ARGB_8888); Canvas c = new Canvas(b); Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); Random r = new Random(n * 77L); float h = n * 47 % 360; int a = Color.HSVToColor(new float[]{h, .75f, .55f}), z = Color.HSVToColor(new float[]{(h + 50) % 360, .6f, .95f}); p.setShader(new LinearGradient(0, 0, 600, 600, a, z, Shader.TileMode.CLAMP)); c.drawRect(0, 0, 600, 600, p); p.setShader(null);
        for (int i = 0; i < 9; i++) { p.setColor((90 + r.nextInt(90)) << 24 | (r.nextBoolean() ? 0xFFFFFF : a & 0xFFFFFF)); c.drawCircle(r.nextInt(600), r.nextInt(600), 40 + r.nextInt(150), p); } return b;
    }
}
