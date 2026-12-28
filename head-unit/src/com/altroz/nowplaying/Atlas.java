package com.altroz.nowplaying;

import java.io.*;
import java.util.*;
import java.util.zip.*;

/** Finds places by name without internet, in the file made by tools/roads/Cut.java from OpenStreetMap. Reads it through once per search. Plain Java; never on the main thread. */
class Atlas {
    static class Hit { String name, where; double lat, lon; float rank; }
    /** Every word must begin a word of the name or of the town it is in; the name counts more, then how near and how big the place is. */
    static List<Hit> find(File f, String typed, double la, double lo, int most) throws IOException {
        String[] w = plain(typed).trim().split(" +"); List<String> q = new ArrayList<>(); for (String s : w) if (!s.isEmpty() && !s.equals("the") && !s.equals("of")) q.add(s); if (q.isEmpty()) return new ArrayList<>(); PriorityQueue<Hit> best = new PriorityQueue<>((a, b) -> Float.compare(b.rank, a.rank)); boolean here = !Double.isNaN(la);
        try (DataInputStream d = new DataInputStream(new BufferedInputStream(new FileInputStream(f), 65536))) {
            if (d.readInt() != 0x504C4331) throw new IOException("not a places file"); int all = d.readInt(); for (int seen = 0; seen < all; ) { byte[] b = new byte[d.readInt()]; d.readFully(b); int size = (b[0] & 255) << 24 | (b[1] & 255) << 16 | (b[2] & 255) << 8 | b[3] & 255; DataInputStream i = new DataInputStream(new BufferedInputStream(new InflaterInputStream(new ByteArrayInputStream(b, 4, b.length - 4), new Inflater(true)), 32768)); int n = i.readInt(); if (n <= 0 || size <= 0) throw new IOException("bad block"); seen += n;
                for (int k = 0; k < n; k++) { int kind = i.readByte(), y = i.readInt(), x = i.readInt(); String name = i.readUTF(), where = i.readUTF(); String a = " " + plain(name), c = null; int inName = 0, miss = 0; for (String s : q) { if (a.contains(" " + s)) inName++; else { if (c == null) c = " " + plain(where); if (!c.contains(" " + s)) { miss++; break; } } } if (miss > 0 || inName == 0) continue;
                    double km = here ? Math.hypot((y / 1e6 - la) * 110.6, (x / 1e6 - lo) * 111.3 * Math.cos(Math.toRadians(la))) : 0; int words = a.trim().split(" +").length; float r = (float) (Math.log(1 + km / 4) * 1.6 + (kind < 3 ? kind * .7 - 3 : kind < 9 ? .8 : kind == 10 ? -1 : 1) + (words - inName) * .9 + (q.size() - inName) * .4); Hit h = new Hit(); h.name = name; h.where = where; h.lat = y / 1e6; h.lon = x / 1e6; h.rank = r; best.add(h); if (best.size() > most) best.poll(); }
            }
        } List<Hit> l = new ArrayList<>(best); l.sort((a, b) -> Float.compare(a.rank, b.rank)); return l;
    }
    static String plain(String s) { StringBuilder b = new StringBuilder(s.length()); for (int i = 0; i < s.length(); i++) { char c = Character.toLowerCase(s.charAt(i)); if (Character.isLetterOrDigit(c)) b.append(c); else if (c != '\'' && c != '.') b.append(' '); } return b.toString(); }
}
