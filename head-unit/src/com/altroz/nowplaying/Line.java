package com.altroz.nowplaying;

import java.io.*;
import java.util.*;

/** The sending side of the Bluetooth line, used in both apps. Urgent things, above all the next turn, go first; big things are cut into small pieces so they never hold up a turn. */
class Line {
    /** About a fiftieth of a second of Bluetooth each. */
    static final int PIECE = 4096; static final char PART = 'P';
    private final OutputStream out; private final ArrayDeque<Object[]> urgent = new ArrayDeque<>(), normal = new ArrayDeque<>(); private boolean closed; private int number;
    Line(OutputStream o) { out = o; Thread t = new Thread(this::run, "line"); t.setDaemon(true); t.setPriority(Thread.NORM_PRIORITY + 1); t.start(); }
    /** A newer message of the same kind replaces one that is still waiting: an old turn is of no use. */
    void urgent(char type, String s) { byte[] b = s.getBytes(java.nio.charset.StandardCharsets.UTF_8); synchronized (this) { if (closed) return; for (Iterator<Object[]> i = urgent.iterator(); i.hasNext(); ) if ((char) i.next()[0] == type) i.remove(); urgent.add(new Object[]{type, b}); notify(); } }
    void normal(char type, byte[] b) { synchronized (this) { if (closed) return; if (type == Frames.COVER) for (Iterator<Object[]> i = normal.iterator(); i.hasNext(); ) if ((char) i.next()[0] == type) i.remove(); normal.add(new Object[]{type, b, 0, ++number}); notify(); } }
    void close() { synchronized (this) { closed = true; urgent.clear(); normal.clear(); notify(); } }
    private void run() {
        try { while (true) { Object[] a; boolean whole; synchronized (this) { while (urgent.isEmpty() && normal.isEmpty()) { if (closed) return; wait(); } whole = !urgent.isEmpty(); a = whole ? urgent.poll() : normal.peek(); }
            byte[] b = (byte[]) a[1]; if (whole) { Frames.send(out, (char) a[0], b); continue; } int at = (int) a[2], n = Math.min(PIECE, b.length - at); byte[] p = new byte[n + 13]; Frames.put(p, 0, (int) a[3]); p[4] = (byte) (char) a[0]; Frames.put(p, 5, b.length); Frames.put(p, 9, at); System.arraycopy(b, at, p, 13, n); Frames.send(out, PART, p); a[2] = at + n; if (at + n >= b.length) synchronized (this) { normal.remove(a); } } }
        catch (IOException | InterruptedException e) { close(); }
    }
    /** Puts the pieces back together. */
    static class Joiner { private final Map<Integer, byte[]> open = new HashMap<>(); private final Map<Integer, Integer> have = new HashMap<>();
        /** The whole message once its last piece is in, else null. */
        Frames add(Frames f) throws IOException { byte[] p = f.data; if (p.length < 13) throw new IOException("bad piece"); int id = Frames.take(p, 0), all = Frames.take(p, 5), at = Frames.take(p, 9), n = p.length - 13; if (all < 0 || all > Frames.MAX || at < 0 || at + n > all) throw new IOException("bad piece"); byte[] b = open.get(id); if (b == null) { if (open.size() > 8) throw new IOException("too many pieces"); open.put(id, b = new byte[all]); have.put(id, 0); } if (b.length != all) throw new IOException("bad piece"); System.arraycopy(p, 13, b, at, n); int h = have.get(id) + n; if (h < all) { have.put(id, h); return null; } open.remove(id); have.remove(id); return new Frames((char) p[4], b); } }
}
