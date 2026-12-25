package com.altroz.nowplaying;

import android.content.Context;
import android.graphics.*;
import android.os.*;
import java.io.*;
import java.net.URLEncoder;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

/** Finds covers with Apple's public search (sends song and artist only) and keeps them on disk. */
class Covers {
    interface Found<T> { void on(T result); }

    private static final long MAX_CACHE = 30L << 20;
    /** Three lanes, so the song that is playing never waits behind rows on a page, or behind covers stored for later. */
    private final ExecutorService first = lane("cover now", Thread.NORM_PRIORITY), worker = lane("covers", Thread.MIN_PRIORITY), quiet = lane("covers later", Thread.MIN_PRIORITY);
    private static ExecutorService lane(String name, int p) { return Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r, name); t.setPriority(p); return t; }); }
    private final Handler main = new Handler(Looper.getMainLooper());
    private final File dir;

    Covers(Context c) { dir = new File(c.getCacheDir(), "covers"); dir.mkdirs(); worker.execute(this::expire); }
    /** Spotify's pictures are kept for a day at most, as it asks. The catalogue's own, for songs that were really played, stay for the last 300 songs; every use counts as new. */
    private static final long DAY = 86400000L, LONG = 90 * DAY; private static final int KEPT = 600; private static final String STAYS = "k";
    private static boolean stays(String url) { String h = url.startsWith("https://") ? url.substring(8, Math.max(8, url.indexOf('/', 8))) : ""; return h.equals("itunes.apple.com") || h.endsWith(".mzstatic.com"); }
    private static long life(File f) { return f.getName().startsWith(STAYS) ? LONG : DAY; }
    private void expire() { File[] fs = dir.listFiles(); if (fs != null) for (File f : fs) if (System.currentTimeMillis() - f.lastModified() > life(f)) f.delete(); }

    static String mainArtist(String a) { return a.split(",|&| feat| ft\\.| x ")[0].trim(); }
    private static String plain(String s) { return s.toLowerCase(Locale.ROOT).replaceAll("\\(.*?\\)|\\[.*?\\]", "").replaceAll("[^\\p{L}\\p{M}\\p{N}]", ""); }

    /** Cover address for a song, or null when nothing matches both the artist and the title. */
    void song(String title, String artist, Found<String> f) {
        run(first, () -> look(title, artist, NOW), f);
    }
    private String look(String title, String artist, int how) throws Exception {
            JSONArray r = search(title.replaceAll("\\(.*?\\)|\\[.*?\\]", "") + " " + mainArtist(artist), "song", 10, how);
            String a = plain(mainArtist(artist)), t = plain(title);
            for (int i = 0; i < r.length(); i++) {
                JSONObject o = r.getJSONObject(i);
                String ra = plain(o.optString("artistName")), rt = plain(o.optString("trackName"));
                if (!a.isEmpty() && ra.contains(a) && !t.isEmpty() && (rt.contains(t) || (!rt.isEmpty() && t.contains(rt)))) return o.optString("artworkUrl100");
            }
            return null;
    }

    /** The same search for a song further on, behind the rows on the page. */
    void find(String title, String artist, Found<String> f) { run(quiet, () -> look(title, artist, WAITS), f); }
    /** The address of a cover that is already stored, without asking anyone; null when there is none. */
    void kept(String title, String artist, Found<String> f) { run(first, () -> { String u = look(title, artist, ONLY_STORED); if (u != null) fetch(sized(u, 600), ONLY_STORED); return u; }, f); }
    /** Stores a played song's cover, so it shows next time even without a signal. */
    void remember(String title, String artist) { run(quiet, () -> { String u = look(title, artist, WAITS); if (u != null) fetch(sized(u, 600), WAITS); return true; }, x -> { }); }
    /** Loads a cover no larger than needed. Shape: 0 rounded, 1 circle, 2 square, 3 slightly rounded. */
    void image(String url, int px, int shape, Found<Bitmap> f) { image(worker, url, px, shape, f); }
    /** A picture for a page at exactly this size, already cut and rounded, and already on the graphics chip. */
    void ready(String url, int w, int h, float round, Found<Bitmap> f) { plain(url, w, h, round, b -> Upload.soon(b, () -> f.on(b))); }
    /** The same for something that is painted into another picture. */
    void plain(String url, int w, int h, float round, Found<Bitmap> f) { run(() -> fit(load(url, Math.max(w, h)), w, h, round), f); }
    /** A cover for Up next. */
    void card(String url, int px, float round, Found<Bitmap> f) { run(() -> card(load(url, px), px, round), b -> Upload.soon(b, () -> f.on(b))); }
    /** A cover together with its liveliest colour, for cards. */
    static class Toned { Bitmap picture; int tone; }
    void toned(String url, int w, int h, float round, Found<Toned> f) { run(() -> { Bitmap b = load(url, Math.max(w, h)); Toned o = new Toned(); o.tone = Look.rich(b); o.picture = fit(b, w, h, round); return o; }, o -> { if (o == null) f.on(null); else Upload.soon(o.picture, () -> f.on(o)); }); }
    /** Everything the playing song needs, ahead of everything else. */
    void now(String url, float k, boolean rich, Found<Skin> f) { run(first, () -> Skin.make(load(url, Math.round(560 * k)), k, rich), s -> raised(s, f)); }
    void now(Bitmap b, float k, boolean rich, Found<Skin> f) { run(first, () -> Skin.make(b, k, rich), s -> raised(s, f)); }
    void again(Skin s, float k, boolean rich, Found<Skin> f) { run(first, () -> s.again(k, rich), x -> raised(x, f)); }
    private static void raised(Skin s, Found<Skin> f) { if (s == null) f.on(null); else s.raise(() -> f.on(s)); }
    /** The same for one of the next songs, behind everything else. */
    void later(String url, float k, boolean rich, Found<Skin> f) { run(quiet, () -> Skin.make(load(url, Math.round(560 * k), WAITS), k, rich), f); }
    /** Decoded no larger than needed. */
    private Bitmap load(String url, int px) throws Exception { return load(url, px, NOW); }
    /** A small one is taken from the large one when that is already here. */
    private byte[] picture(String url, int px, int how) throws Exception { String big = sized(url, 600); if (px <= 150 && file(big).exists()) return fetch(big, how); return fetch(px <= 150 ? sized(url, 200) : big, how); }
    private Bitmap load(String url, int px, int how) throws Exception {
        if (url != null && url.startsWith("demo:") && Demo.allowed()) return Demo.cover(url); if (url == null || !url.startsWith("https://")) throw new IOException("no picture"); byte[] d = picture(url, px, how);
        BitmapFactory.Options o = new BitmapFactory.Options(); o.inJustDecodeBounds = true; BitmapFactory.decodeByteArray(d, 0, d.length, o); o.inJustDecodeBounds = false; o.inSampleSize = 1; while (Math.min(o.outWidth, o.outHeight) / (o.inSampleSize * 2) >= px) o.inSampleSize *= 2; Bitmap b = BitmapFactory.decodeByteArray(d, 0, d.length, o); if (b == null) throw new IOException("not a picture"); return b;
    }
    /** The middle of a picture at this size, with round corners. */
    static Bitmap fit(Bitmap src, int w, int h, float round) {
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG); BitmapShader s = new BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP); float k = Math.max(w / (float) src.getWidth(), h / (float) src.getHeight()); Matrix m = new Matrix(); m.setScale(k, k); m.postTranslate((w - src.getWidth() * k) / 2, (h - src.getHeight() * k) / 2); s.setLocalMatrix(m); p.setShader(s); new Canvas(out).drawRoundRect(new RectF(0, 0, w, h), round, round, p); return out;
    }
    /** The middle of a picture as a square card. A thin clear edge keeps it smooth while it is drawn tilted. */
    static Bitmap card(Bitmap src, int px, float round) {
        Bitmap out = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888); Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG); BitmapShader s = new BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP); float k = px / (float) Math.min(src.getWidth(), src.getHeight()); Matrix m = new Matrix(); m.setScale(k, k); m.postTranslate((px - src.getWidth() * k) / 2, (px - src.getHeight() * k) / 2); s.setLocalMatrix(m); p.setShader(s); new Canvas(out).drawRoundRect(new RectF(1.5f, 1.5f, px - 1.5f, px - 1.5f), round, round, p); return out;
    }
    private void image(ExecutorService lane, String url, int px, int shape, Found<Bitmap> f) {
        run(lane, () -> {
            if (url != null && url.startsWith("demo:") && Demo.allowed()) return shape(Demo.cover(url), px, shape); if (url == null || !url.startsWith("https://")) return null;
            byte[] data = picture(url, px, NOW);
            BitmapFactory.Options o = new BitmapFactory.Options(); o.inJustDecodeBounds = true; BitmapFactory.decodeByteArray(data, 0, data.length, o);
            o.inJustDecodeBounds = false; o.inSampleSize = 1; while (o.outWidth / (o.inSampleSize * 2) >= px) o.inSampleSize *= 2;
            Bitmap b = BitmapFactory.decodeByteArray(data, 0, data.length, o);
            return b == null ? null : shape(b, px, shape);
        }, b -> Upload.soon(b, () -> f.on(b)));
    }

    /** Fetches a picture to storage only, for a song that has not started yet. */
    void prefetch(String url, Found<Boolean> f) { run(quiet, () -> { if (url != null && url.startsWith("https://")) fetch(url, WAITS); return true; }, f); }

    private static Bitmap shape(Bitmap src, int px, int shape) {
        Bitmap out = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out); Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        RectF all = new RectF(0, 0, px, px);
        // A thin clear edge keeps the picture smooth when it is drawn tilted.
        float m = shape == 3 ? 2 : 0; RectF in = new RectF(m, m, px - m, px - m); BitmapShader s = new BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        Matrix x = new Matrix(); x.setRectToRect(new RectF(0, 0, src.getWidth(), src.getHeight()), in, Matrix.ScaleToFit.FILL); s.setLocalMatrix(x); p.setShader(s);
        float r = shape == 1 ? px / 2f : shape == 2 ? 0 : shape == 3 ? px * .05f : px * .11f; c.drawRoundRect(in, r, r, p);
        return out;
    }

    private JSONArray search(String term, String entity, int limit, int how) throws Exception {
        String u = "https://itunes.apple.com/search?country=IN&media=music&entity=" + entity + "&limit=" + limit + "&term=" + URLEncoder.encode(term, "UTF-8");
        return new JSONObject(new String(fetch(u, how), "UTF-8")).getJSONArray("results");
    }

    private File file(String url) throws Exception { byte[] h = java.security.MessageDigest.getInstance("SHA-1").digest(url.getBytes("UTF-8")); return new File(dir, (stays(url) ? STAYS : "d") + new java.math.BigInteger(1, h).toString(16)); }
    private static final int NOW = 0, WAITS = 1, ONLY_STORED = 2;
    private byte[] fetch(String url, int how) throws Exception {
        File f = file(url); long now = System.currentTimeMillis(); if (f.exists() && now - f.lastModified() < life(f)) { if (stays(url) && now - f.lastModified() > 3600000L) f.setLastModified(now); return read(new FileInputStream(f)); } if (how == ONLY_STORED) throw new IOException("not stored");
        byte[] d = how == WAITS ? Net.later(url, 4 << 20) : Net.get(url, 4 << 20); if (d == null) throw new IOException("HTTP 404"); File t = File.createTempFile("new", "", dir); try (FileOutputStream o = new FileOutputStream(t)) { o.write(d); } t.renameTo(f); trim(); return d;
    }
    private static String sized(String url, int px) { return url.replace("100x100bb", px + "x" + px + "bb"); }

    private static byte[] read(InputStream in) throws IOException {
        try (InputStream i = in) {
            ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[16384]; int n;
            while ((n = i.read(b)) > 0) { o.write(b, 0, n); if (o.size() > 4 << 20) throw new IOException("too large"); }
            return o.toByteArray();
        }
    }

    private synchronized void trim() {
        File[] fs = dir.listFiles(); if (fs == null) return;
        long total = 0; int many = 0; for (File f : fs) { total += f.length(); if (f.getName().startsWith(STAYS)) many++; }
        if (total < MAX_CACHE && many <= KEPT) return;
        Arrays.sort(fs, (a, b) -> Long.compare(a.lastModified(), b.lastModified()));
        for (File f : fs) { boolean mine = f.getName().startsWith(STAYS); if (total >= MAX_CACHE * 3 / 4 && total >= MAX_CACHE - (4 << 20) || mine && many > KEPT) { total -= f.length(); if (mine) many--; f.delete(); } }
    }

    /** How many bytes of covers are stored. */
    void size(Found<Long> f) { run(() -> { long n = 0; File[] fs = dir.listFiles(); if (fs != null) for (File x : fs) n += x.length(); return n; }, f); }
    void clear(Found<Boolean> f) { run(() -> { File[] fs = dir.listFiles(); if (fs != null) for (File x : fs) x.delete(); return true; }, f); }
    static final int LIMIT_MB = (int) (MAX_CACHE >> 20);
    void close() { first.shutdownNow(); worker.shutdownNow(); quiet.shutdownNow(); }

    private <T> void run(Callable<T> job, Found<T> f) { run(worker, job, f); }
    private <T> void run(ExecutorService lane, Callable<T> job, Found<T> f) {
        if (lane.isShutdown()) return;
        lane.execute(() -> { T r = null; try { r = job.call(); } catch (Exception | OutOfMemoryError e) { android.util.Log.w("NowPlaying", "cover: " + e); }
            final T out = r; main.post(() -> f.on(out)); });
    }
}
