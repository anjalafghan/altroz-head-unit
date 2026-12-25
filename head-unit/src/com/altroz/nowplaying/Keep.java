package com.altroz.nowplaying;

import android.content.Context;
import android.os.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

/** Remembers what a page last showed, so it opens at once next time and is then brought up to date. Nothing is kept longer than a day. */
class Keep {
    static final long DAY = 86400000L; private static final int FORM = 1, MOST = 60;
    private final File dir; private final ExecutorService worker = Executors.newSingleThreadExecutor(); private final Handler main = new Handler(Looper.getMainLooper());
    interface Found { void on(List<Spotify.Item> list, long age); }
    Keep(Context c) { dir = new File(c.getCacheDir(), "pages"); dir.mkdirs(); }
    void close() { worker.shutdown(); }

    void save(String name, List<Spotify.Item> list) {
        final List<Spotify.Item> l = new ArrayList<>(list.subList(0, Math.min(MOST, list.size()))); if (worker.isShutdown()) return;
        worker.execute(() -> { File t = new File(dir, name + ".new"); try (DataOutputStream o = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(t)))) { o.writeInt(FORM); o.writeInt(l.size()); for (Spotify.Item i : l) { for (String s : new String[]{i.kind, i.id, i.uri, i.title, i.sub, i.image, i.small, i.large, i.album, i.albumId, i.artistId, i.artistName, i.added, i.year}) o.writeUTF(s == null ? "\0" : s.length() > 2000 ? s.substring(0, 2000) : s); o.writeInt(i.total); o.writeLong(i.ms); } } catch (IOException e) { t.delete(); return; } t.renameTo(new File(dir, name)); });
    }
    /** Calls back on the main thread, or never when there is nothing fresh. */
    void load(String name, Found f) {
        if (worker.isShutdown()) return;
        worker.execute(() -> { File x = new File(dir, name); long age = System.currentTimeMillis() - x.lastModified(); if (!x.exists() || age > DAY || age < 0) { x.delete(); return; } final List<Spotify.Item> l = new ArrayList<>();
            try (DataInputStream in = new DataInputStream(new BufferedInputStream(new FileInputStream(x)))) { if (in.readInt() != FORM) return; int n = in.readInt(); for (int k = 0; k < n && k < MOST; k++) { String[] s = new String[14]; for (int j = 0; j < 14; j++) { s[j] = in.readUTF(); if (s[j].equals("\0")) s[j] = null; }
                Spotify.Item i = new Spotify.Item(); i.kind = s[0]; i.id = s[1]; i.uri = s[2]; i.title = s[3] == null ? "" : s[3]; i.sub = s[4] == null ? "" : s[4]; i.image = s[5]; i.small = s[6]; i.large = s[7]; i.album = s[8]; i.albumId = s[9]; i.artistId = s[10]; i.artistName = s[11]; i.added = s[12] == null ? "" : s[12]; i.year = s[13] == null ? "" : s[13]; i.total = in.readInt(); i.ms = in.readLong(); i.list = "playlist".equals(i.kind); i.group = l; l.add(i); } } catch (IOException e) { x.delete(); return; }
            main.post(() -> f.on(l, age)); });
    }
    void clear() { if (!worker.isShutdown()) worker.execute(() -> { File[] fs = dir.listFiles(); if (fs != null) for (File f : fs) f.delete(); }); }
}
