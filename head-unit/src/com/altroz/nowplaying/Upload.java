package com.altroz.nowplaying;

import android.graphics.Bitmap;
import android.os.*;
import java.util.*;

/** Hands finished pictures to the graphics chip between frames, a little at a time, so that none has to be copied while something moves. Main thread only. */
final class Upload {
    private Upload() { }
    /** As much as one frame may carry; a larger picture goes alone. */
    private static final int ROOM = 320 << 10, FRAME = 17; private static final Handler main = new Handler(Looper.getMainLooper());
    private static final class Load { Bitmap b; Runnable then; Load(Bitmap b, Runnable then) { this.b = b; this.then = then; } }
    private static final ArrayDeque<Load> line = new ArrayDeque<>(); private static List<Runnable> sent = new ArrayList<>(); private static boolean running; private static final Runnable step = Upload::step;
    /** Then runs one frame later, when the picture can be shown at no cost. */
    static void soon(Bitmap b, Runnable then) { if (b == null) { if (then != null) then.run(); return; } line.add(new Load(b, then)); go(); }
    /** The same, ahead of everything that waits. */
    static void first(Bitmap b, Runnable then) { if (b == null) { if (then != null) then.run(); return; } line.addFirst(new Load(b, then)); go(); }
    private static void go() { if (!running) { running = true; main.post(step); } }
    private static void step() {
        List<Runnable> done = sent; sent = new ArrayList<>(); int size = 0;
        while (!line.isEmpty()) { int n = line.peek().b.getByteCount(); if (size > 0 && size + n > ROOM) break; Load l = line.poll(); size += n; l.b.prepareToDraw(); if (l.then != null) sent.add(l.then); }
        for (Runnable r : done) r.run(); if (size > 0 || !line.isEmpty()) main.postDelayed(step, FRAME); else running = false;
    }
}
