package com.altroz.nowplaying;

import android.graphics.Bitmap;
import android.os.*;
import java.util.concurrent.*;

/** One thread that paints finished pictures (rows, lyric lines, digits), so the screen only has to put them in place. */
final class Easel {
    private Easel() { }
    private static final class Painter extends Thread { Painter(Runnable r) { super(r, "painter"); setDaemon(true); } }
    private static final ExecutorService one = Executors.newSingleThreadExecutor(Painter::new); private static final Handler main = new Handler(Looper.getMainLooper());
    /** True on the painter's own thread. */
    static boolean here() { return Thread.currentThread() instanceof Painter; }
    /** The answer comes back on the main thread; null when it could not be made. */
    static <T> void run(Callable<T> job, Covers.Found<T> f) {
        one.execute(() -> { T r = null; try { r = job.call(); } catch (Exception | OutOfMemoryError e) { android.util.Log.w("NowPlaying", "painter: " + e); } final T out = r; main.post(() -> f.on(out)); });
    }
}
