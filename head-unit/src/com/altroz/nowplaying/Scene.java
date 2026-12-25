package com.altroz.nowplaying;

import android.content.Context;
import android.graphics.*;
import android.os.*;
import android.util.*;
import android.view.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

/** The cliff, the sky, the weather and the car. The heavy work was done beforehand: this moves ready-made pictures and draws rain and wind in a few batched strokes. Nothing is created while drawing. */
class Scene extends View {
    static final int N = 48, X = 248, Y = 236, BARE = 340, /** From this row down the rock covers everything behind it. */ ROCK = 382; private static final long LIVELY = 90000;
    private final Paint p = new Paint(Paint.FILTER_BITMAP_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG), dot = new Paint(Paint.ANTI_ALIAS_FLAG), comet = new Paint(Paint.ANTI_ALIAS_FLAG), bead = new Paint(Paint.ANTI_ALIAS_FLAG); private final RectF r = new RectF(); private final Path sky = new Path(); private final Matrix m = new Matrix();
    private final ExecutorService worker = Executors.newSingleThreadExecutor(x -> { Thread t = new Thread(x, "scene"); t.setPriority(Thread.NORM_PRIORITY - 1); return t; });
    private final SparseArray<Bitmap> cars = new SparseArray<>(); private final Handler main = new Handler(Looper.getMainLooper());
    private Bitmap far, bare, fog, car, clouds, blade; private final Bitmap[] tuft = new Bitmap[TUFT.length / 3]; private String set = "", next = ""; private int want = -1, shown = -1; private boolean moving, running, loading;
    private float angle, spin, downX, downAngle, lastX, goal, far0; private boolean held, home; private int taps; private long tapAt; private long awake; private final long began = SystemClock.uptimeMillis();
    private float wind = 5, rain; private boolean storm; private float flashAt = -9, flashNext = 4; private Runnable changed;
    // Everything that moves, laid out once.
    private final float[] star = new float[200 * 2], twinkle = new float[40 * 4], leaf = new float[16 * 4], gust = new float[8 * 3], drop = new float[260 * 3], splash = new float[44 * 3], lens = new float[10 * 4], lines = new float[1200], mesh = new float[2 * 8 * 2];
    private int detail = 3, slow; private long lastFrame;
    // Life by day: balloons, birds, kites, a plane, sun rays, dust, fireflies, butterflies and cloud shadows.
    private final Bitmap[] balloon = new Bitmap[6]; private final Bitmap beam = beam(); private final Paint ray = new Paint(Paint.FILTER_BITMAP_FLAG), glow = light(0xFFCE78, 2.2f), fire = light(0xE2FF78, 2.4f), trail = new Paint(Paint.ANTI_ALIAS_FLAG), trailWarm = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float[] mote = new float[34 * 4], bug = new float[9 * 4]; private int round;

    Scene(Context c, Runnable changed) {
        super(c); this.changed = changed; Random q = new Random(9);
        for (int i = 0; i < 200; i++) star(star, i * 2, q); for (int i = 0; i < 40; i++) { star(twinkle, i * 4, q); twinkle[i * 4 + 2] = q.nextFloat() * 6.28f; twinkle[i * 4 + 3] = .8f + q.nextFloat() * .9f; }
        for (int i = 0; i < 16; i++) { leaf[i * 4] = q.nextFloat() * 1200; leaf[i * 4 + 1] = 150 + q.nextFloat() * 330; leaf[i * 4 + 2] = q.nextFloat() * 6.28f; leaf[i * 4 + 3] = .6f + q.nextFloat() * .8f; }
        for (int i = 0; i < 8; i++) { gust[i * 3] = q.nextFloat() * 1500; gust[i * 3 + 1] = 90 + q.nextFloat() * 360; gust[i * 3 + 2] = 120 + q.nextFloat() * 200; }
        for (int i = 0; i < 260; i++) { drop[i * 3] = q.nextFloat() * 1100; drop[i * 3 + 1] = q.nextFloat() * 640; drop[i * 3 + 2] = q.nextFloat(); }
        for (int i = 0; i < 44; i++) { splash[i * 3] = q.nextFloat() * 1024; splash[i * 3 + 1] = 385 + (float) Math.pow(q.nextFloat(), .7) * 125; splash[i * 3 + 2] = q.nextFloat(); }
        for (int i = 0; i < 10; i++) { lens[i * 4] = 350 + q.nextFloat() * 640; lens[i * 4 + 1] = 30 + q.nextFloat() * 420; lens[i * 4 + 2] = 2.5f + q.nextFloat() * 4.5f; lens[i * 4 + 3] = q.nextFloat(); }
        sky.moveTo(0, 0); for (int i = 0; i < 128; i++) sky.lineTo(i * 8, EDGE[i] - 1); sky.lineTo(1024, EDGE[127]); sky.lineTo(1024, 0); sky.close();
        comet.setStrokeWidth(2); comet.setStrokeCap(Paint.Cap.ROUND); comet.setShader(new LinearGradient(0, 0, 120, -38, new int[]{-1, 0xB3B4C8FF, 0x00A0B9FF}, new float[]{0, .2f, 1}, Shader.TileMode.CLAMP));
        for (int i = 0; i < 34; i++) { mote[i * 4] = q.nextFloat() * 670; mote[i * 4 + 1] = 250 + q.nextFloat() * 270; mote[i * 4 + 2] = q.nextFloat() * 6.28f; mote[i * 4 + 3] = .5f + q.nextFloat() * .9f; }
        for (int i = 0; i < 9; i++) { bug[i * 4] = 425 + q.nextFloat() * 550; bug[i * 4 + 1] = 430 + q.nextFloat() * 78; bug[i * 4 + 2] = q.nextFloat() * 6.28f; bug[i * 4 + 3] = .6f + q.nextFloat() * .7f; }
        ray.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SCREEN));
        trail.setShader(new LinearGradient(0, 0, 230, 0, new int[]{0x00FFFFFF, 0xF2FFFFFF, 0x00FFFFFF}, new float[]{0, .05f, 1}, Shader.TileMode.CLAMP)); trailWarm.setShader(new LinearGradient(0, 0, 230, 0, new int[]{0x00FFCEA0, 0xF2FFCEA0, 0x00FFCEA0}, new float[]{0, .05f, 1}, Shader.TileMode.CLAMP)); trail.setStrokeWidth(1.7f); trailWarm.setStrokeWidth(1.7f);
        bead.setShader(new RadialGradient(-.3f, -.4f, 1.35f, new int[]{0x73FFFFFF, 0x24BECDD7, 0x61141C22}, new float[]{0, .5f, 1}, Shader.TileMode.CLAMP)); line.setStrokeCap(Paint.Cap.ROUND); dot.setStrokeCap(Paint.Cap.ROUND);
    }
    private static void star(float[] a, int k, Random q) { a[k] = q.nextFloat() * 1024; a[k + 1] = 3 + (float) Math.pow(q.nextFloat(), 1.2) * (EDGE[Math.min(127, (int) a[k] >> 3)] - 12); }

    /** Pictures live in graphics memory only, which halves their cost; ordinary memory is the fallback. */
    private Bitmap open(String name, boolean gpu) {
        for (int go = gpu ? 0 : 1; go < 2; go++) { BitmapFactory.Options o = new BitmapFactory.Options(); o.inScaled = false; if (go == 0) o.inPreferredConfig = Bitmap.Config.HARDWARE;
            try (InputStream in = getContext().getAssets().open("home/" + name)) { Bitmap b = BitmapFactory.decodeStream(in, null, o); if (b != null) return b; } catch (IOException | RuntimeException | OutOfMemoryError e) { } }
        return null;
    }

    /** Swaps to another time of day or weather. The old scene stays up until the new one is ready. */
    void show(String s) {
        if (s.equals(next)) return; next = s; int k = frame(); loading = true;
        worker.execute(() -> {
            Art.prepare(); // First what makes the picture: sky and hills, the ledge, your car. The moving extras follow a moment later.
            Bitmap a = open(s + "_far.jpg", true), b = open(s + "_bare.webp", true), c = open(name(s, k), true);
            main.post(() -> { if (!s.equals(next)) return; if (a == null) { loading = false; Log.w("NowPlaying", "scene missing: " + s); if (s.length() > 5 || s.endsWith("wet") || s.endsWith("rain")) show(s.replace("wet", "").replace("rain", "")); return; } far = a; bare = b; clouds = null; Arrays.fill(tuft, null); Arrays.fill(balloon, null); set = s; cars.clear(); car = c; if (c != null) cars.put(k, c); shown = c == null ? -1 : k; want = -1; loading = false; wake(); changed.run(); });
            Bitmap f = fog != null ? fog : open("fog.webp", true), d = s.equals("day") ? open("clouds.webp", true) : null, g = open(s + "_grass.webp", false); Bitmap[] t = new Bitmap[tuft.length], v = new Bitmap[6]; if (s.equals("dawn")) for (int i = 0; i < 6; i++) v[i] = open("balloon" + i / 2 + (i % 2 == 1 ? "_lit" : "") + ".webp", true);
            if (g != null) for (int i = 0; i < t.length; i++) { int w = Math.round(TUFT[i * 3 + 2] * 330), h = Math.round(TUFT[i * 3 + 2] * 230) + 18, x = Math.max(0, Math.round(TUFT[i * 3]) - w / 2), y = Math.round(TUFT[i * 3 + 1]) - h + 8 - BARE; w = Math.min(w, g.getWidth() - x); h = Math.min(h, g.getHeight() - y); if (w > 4 && h > 4 && y >= 0) t[i] = Bitmap.createBitmap(g, x, y, w, h); }
            main.post(() -> { if (!s.equals(set) || !s.equals(next)) return; fog = f; clouds = d; System.arraycopy(t, 0, tuft, 0, t.length); System.arraycopy(v, 0, balloon, 0, 6); invalidate(); }); });
    }
    String now() { return set; }
    void weather(float wind, float rain, boolean storm) { this.wind = wind; this.rain = rain; this.storm = storm; invalidate(); }
    void free() { cars.clear(); car = far = bare = fog = clouds = null; Arrays.fill(tuft, null); Arrays.fill(balloon, null); set = next = ""; shown = want = -1; }
    private static String name(String s, int k) { return s + "_" + (k < 10 ? "0" : "") + k + ".webp"; }
    private int frame() { return ((Math.round(angle) % N) + N) % N; }
    /** Shows the picture for the current angle; while one is loading the last stays up, so the finger is never held back. */
    private void turn() {
        int k = frame(); if (k == shown || loading) return; Bitmap b = cars.get(k); if (b != null) { car = b; shown = k; return; }
        if (want >= 0) return; want = k; String s = set; worker.execute(() -> { Bitmap c = open(name(s, k), true); main.post(() -> { want = -1; if (!s.equals(set) || c == null) return; keep(k, c); car = c; shown = k; invalidate(); ahead(k); }); });
    }
    private int came = -1; private void ahead(int k) { int d = came < 0 ? 0 : (k - came + N + N / 2) % N - N / 2; came = k; if (d == 0 || !held && spin == 0 || want >= 0) return; int go = ((k + Integer.signum(d) * 2) % N + N) % N; if (cars.get(go) != null) return; String s = set; worker.execute(() -> { if (!s.equals(set)) return; Bitmap c = open(name(s, go), true); main.post(() -> { if (c != null && s.equals(set)) keep(go, c); }); }); }
    /** Each picture is about 1 MB once opened, so only as many stay as the unit can spare; the ones furthest from this angle go first. */
    private void keep(int k, Bitmap b) {
        int room = (int) Math.max(8, Math.min(24, (Runtime.getRuntime().maxMemory() >> 20) - 56)); while (cars.size() >= room) { int far = 0, gap = -1; for (int i = 0; i < cars.size(); i++) { int d = Math.abs(cars.keyAt(i) - k); d = Math.min(d, N - d); if (d > gap) { gap = d; far = i; } } cars.removeAt(far); }
        cars.put(k, b);
    }

    void run(boolean on) { running = on; if (on) wake(); }
    void moving(boolean m) { if (m == moving) return; moving = m; if (m) { held = home = false; spin = 0; for (int i = cars.size() - 1; i >= 0; i--) if (cars.keyAt(i) != shown) cars.removeAt(i); angle = 0; doing = NONE; invalidate(); } else wake(); }
    void wake() { awake = SystemClock.uptimeMillis(); invalidate(); }

    /** What the hands on the screen ask for. */
    interface Hands { /** The level now, or -1. */ int volume(); void volume(int v, boolean done); void song(int way); void toggle(); } Hands hands;
    private static final int NONE = 0, TURN = 1, LOUD = 2, SONG = 3; private final Slide slide = new Slide(); private int doing; private boolean may, onCar; private float downY; private final Runnable pause = () -> { taps = 0; if (hands != null) hands.toggle(); };

    /** Up or down on the right side: volume. Sideways: the next or previous song, except on the parked car, which it turns. Two taps: pause or play; three on a turned car bring it back. */
    @Override public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX() * 1024 / getWidth(), y = e.getY() * 600 / getHeight(); int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN) {
            wake(); if (y > 512) return false; doing = NONE; far0 = 0; downX = lastX = x; downY = y; onCar = !moving && x >= 350 && x <= 905 && y >= 215; int v = hands == null ? -1 : hands.volume(); may = x >= 340 && v >= 0; if (may) slide.begin(x, y, v, true); if (onCar) { home = false; spin = 0; downAngle = angle; } requestUnbufferedDispatch(e); return true;
        }
        if (a == MotionEvent.ACTION_MOVE) {
            far0 = Math.max(far0, Math.max(Math.abs(x - downX), Math.abs(y - downY))); boolean was = slide.on(); int v = slide.level();
            if (may && (doing == NONE || doing == LOUD)) { for (int i = 0; i < e.getHistorySize(); i++) slide.move(e.getHistoricalX(0, i) * 1024 / getWidth(), e.getHistoricalY(0, i) * 600 / getHeight()); slide.move(x, y); if (slide.on()) { doing = LOUD; if (!was || slide.level() != v) hands.volume(slide.level(), false); return true; } }
            if (doing == NONE && Math.abs(x - downX) > 18 && Math.abs(x - downX) > 1.2f * Math.abs(y - downY)) { doing = onCar ? TURN : SONG; held = onCar; }
            if (doing == TURN && !moving) { angle = downAngle + (x - downX) * N * .9f / 1024; spin = spin * .4f + (x - lastX) * N * .9f / 1024 * .6f; lastX = x; wake(); } return true;
        }
        boolean up = a == MotionEvent.ACTION_UP; int did = doing; doing = NONE; held = false; long t = e.getEventTime();
        if (did == LOUD) { slide.end(); hands.volume(slide.level(), true); taps = 0; } else if (did == TURN) { spin = Math.max(-.9f, Math.min(.9f, spin)); taps = 0; } else if (did == SONG) { if (up && Math.abs(x - downX) > 64 && hands != null) hands.song(x < downX ? 1 : -1); taps = 0; }
        else if (up && far0 < 14 && t - e.getDownTime() < 300) {
            taps = t - tapAt < 400 && Math.hypot(x - tapX, y - tapY) < 90 ? taps + 1 : 1; tapAt = t; tapX = x; tapY = y; main.removeCallbacks(pause); boolean turned = frame() != 0 && onCar;
            // Only a car that has been turned needs the moment's wait, to see whether a third tap follows.
            if (taps == 2) { if (turned) main.postDelayed(pause, 330); else pause.run(); } else if (taps >= 3) { taps = 0; home = true; goal = Math.round(angle / N) * (float) N; }
        } else taps = 0; wake(); return true;
    }
    private float tapX, tapY;

    @Override protected void onDraw(Canvas c) {
        if (far == null) { c.drawColor(0xFF101418); return; }
        long ms = SystemClock.uptimeMillis(); float t = (ms - began) / 1000f, w = Math.min(1.5f, wind / 40); boolean live = running && !moving, turning = held || spin != 0 || home; pace(ms, live && !turning);
        if (home) { angle += (goal - angle) * .14f; if (Math.abs(goal - angle) < .3f) { angle = 0; home = false; } } else if (!held && spin != 0) { angle += spin; spin *= .94f; if (Math.abs(spin) < .03f) { spin = 0; angle = Math.round(angle); } } turn();
        c.save(); c.scale(getWidth() / 1024f, getHeight() / 600f); c.save(); c.clipRect(0, 0, 1024, ROCK); r.set(0, 0, 1024, 600); p.setAlpha(255); c.drawBitmap(far, null, r, p); boolean night = set.equals("night");
        if (night && rain < .2f) stars(c, t);
        if (clouds != null) { c.save(); c.clipPath(sky); strip(c, clouds, 1500, 96, -6, t * 9 * (1 + w * 5), 242); if (detail > 1) strip(c, clouds, 1050, 58, 62, t * 5.5f * (1 + w * 5), 178); c.restore(); }
        boolean alive = live && !night && rain < .2f; if (alive) lifeBehind(c, t, w);
        if (live && set.equals("duskwet")) { c.save(); c.clipPath(sky); rays(c, t, 705, 215, -2.8f, -.4f, 6, 430, 0xFFC482, .34f); c.restore(); }
        int thick = night ? 107 : set.equals("day") ? 76 : set.equals("dusk") ? 140 : set.endsWith("rain") ? 255 : set.endsWith("wet") ? 204 : 217; float bob = (float) Math.sin(t * .17f) * 5; if (fog != null) strip(c, fog, 1500, 190, 196 + bob, t * 9 * (1 + w * 3), thick); if (fog != null && detail > 1) strip(c, fog, 2100, 230, 226 - bob, t * 15 * (1 + w * 3), thick * 7 / 10);
        if (alive && set.equals("dawn")) rays(c, t, 1130, -70, 2.36f, 3.02f, 4, 1050, 0xFFD6B0, .50f);
        c.restore(); p.setAlpha(255); r.set(0, BARE, 1024, 600); c.drawBitmap(bare, null, r, p); if (car != null) c.drawBitmap(car, X, Y, p);
        if (live && rain > .45f) splashes(c, t); grass(c, live ? t : 0, live ? w : 0);
        if (live) { if (wind > 9 && rain < .6f) leaves(c, t, w); if (wind > 22) gusts(c, t); if (rain > .45f) rain(c, t); else if (rain > .05f) drizzle(c, t); if (storm) lightning(c, t); }
        if (alive) lifeInFront(c, t, w);
        c.restore(); if (turning) postInvalidateOnAnimation(); else if (live) postInvalidateDelayed(ms - awake > 600000 ? 200 : ms - awake > LIVELY ? 80 : rain > .05f || wind > 9 || alive ? 33 : 45);
    }
    /** Lowers the detail when the unit cannot keep up, and never raises it again until the page is reopened. */
    private void pace(long ms, boolean on) { long gap = ms - lastFrame; lastFrame = ms; if (!on || gap > 400 || ms - awake > LIVELY) { slow = 0; return; } slow = gap > 60 ? slow + 1 : Math.max(0, slow - 1); if (slow > 20 && detail > 1) { detail--; slow = 0; Log.i("NowPlaying", "scene: detail " + detail); } }
    private void strip(Canvas c, Bitmap b, float w, float h, float y, float go, int alpha) { p.setAlpha(alpha); for (float x = -(w - go % w) % w; x < 1024; x += w) { r.set(x, y, x + w + 1, y + h); c.drawBitmap(b, null, r, p); } }

    private void stars(Canvas c, float t) {
        dot.setColor(0x8CFFFFFF); dot.setStrokeWidth(1.1f); c.drawPoints(star, 0, 200 * 2, dot);
        for (int i = 0; i < 160; i += 4) { float a = (float) Math.sin(t * 1.4f + twinkle[i + 2]); if (a <= 0) continue; dot.setColor(-1); dot.setAlpha((int) (a * 255)); dot.setStrokeWidth(twinkle[i + 3] * 2); c.drawPoint(twinkle[i], twinkle[i + 1], dot); }
        for (int i = 0; i < 2; i++) { float u = t + i * 4.3f, q = u % 8 / 1.5f; if (q >= 1) continue; int k = (int) (u / 8) * 2 + i; float x = 380 + k * 331 % 600 - q * 300, y = 8 + k * 47 % 46 + q * 96; c.save(); c.clipPath(sky); c.translate(x, y); comet.setAlpha((int) (Math.sin(q * Math.PI) * 255)); c.drawLine(0, 0, 120, -38, comet); c.restore(); }
    }
    private static Paint light(int rgb, float fall) { int[] c = new int[9]; float[] f = new float[9]; for (int i = 0; i < 9; i++) { f[i] = i / 8f; c[i] = (int) (Math.pow(1 - f[i], fall) * 255) << 24 | rgb; } Paint a = new Paint(); a.setShader(new RadialGradient(0, 0, 1, c, f, Shader.TileMode.CLAMP)); a.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.ADD)); return a; }
    /** One soft sunbeam, narrow at the sun and wide at the far end, worked out once. */
    private static Bitmap beam() { int[] a = new int[256 * 96]; for (int y = 0; y < 96; y++) for (int x = 0; x < 256; x++) { double u = (x + .5) / 256, v = (y + .5) / 48 - 1, k = v / (u * .62 + .02); a[y * 256 + x] = (int) (255 * Math.exp(-k * k * 2.6) * Math.pow(1 - u, 1.25) * Math.min(1, u * 7) * Math.min(1, (1 - Math.abs(v)) * 5)) << 24 | 0xFFFFFF; } return Bitmap.createBitmap(a, 256, 96, Bitmap.Config.ARGB_8888); }
    private static float sin(float a) { return (float) Math.sin(a); }
    private static void spot(Canvas c, float x, float y, float rx, float ry, Paint a) { c.save(); c.translate(x, y); c.scale(rx, ry); c.drawCircle(0, 0, 1, a); c.restore(); }
    /** How far through a visit something is, 0 to 1, or -1 while it is away. It comes every gap seconds and stays for len. */
    private float every(float t, float gap, float len, float off) { float u = t + off, q = u % gap / len; round = (int) (u / gap); return q < 1 ? q : -1; }

    private int rayColour; private void rays(Canvas c, float t, float ox, float oy, float a0, float a1, int n, float len, int rgb, float al) {
        if (detail < 2) return; if (rgb != rayColour) { rayColour = rgb; ray.setColorFilter(new PorterDuffColorFilter(0xFF000000 | rgb, PorterDuff.Mode.SRC_IN)); }
        for (int i = 0; i < n; i++) { float a = a0 + (a1 - a0) * (i + .5f) / n + sin(t * .07f + i * 1.7f) * .035f, h = len * (a1 - a0) / n * (1.25f + .5f * sin(t * .19f + i * 2.3f)); ray.setAlpha((int) (255 * al * (.35f + .65f * Math.pow(sin(t * .23f + i * 1.9f) * .5f + .5f, 1.3)))); c.save(); c.translate(ox, oy); c.rotate(a * 57.296f); r.set(0, -h / 2, len, h / 2); c.drawBitmap(beam, null, r, ray); c.restore(); }
    }
    private void flock(Canvas c, float t, float q, float s, float y0, float rise, int d) {
        float x = d > 0 ? -60 + q * 1230 : 1130 - q * 1230, y = y0 + round * 37 % 40 - q * rise + sin(q * 9) * 7; p.setAlpha(240);
        for (int i = 0; i < FLOCK.length / 2; i++) { float f = t * (8.6f + i % 3 * .7f) + i * 1.9f, g = sin(f), k = sin(f * .137f) > .55f ? .25f + .1f * g : g; Art.bird(c, x + d * FLOCK[i * 2] * s / 8 + sin(t * .7f + i * 2) * 3, y + FLOCK[i * 2 + 1] * s / 11 + sin(t * .9f + i) * 2.5f, s * (.86f + .05f * (i % 4)), k, p); }
    }
    /** A black kite turning on warm air. */
    private void kite(Canvas c, float t, float cx, float cy, float rx, float s, float v, float p0) { float a = t * v + p0, k = s * (1 + .16f * sin(a)); c.save(); c.translate(cx + (float) Math.cos(a) * rx + sin(t * .05f + p0) * 60, cy + sin(a) * rx * .26f + sin(t * .11f + p0) * 9); c.skew(-.1f, 0); c.scale(1, .4f + .1f * sin(a)); c.rotate((a + (v > 0 ? 1.571f : -1.571f)) * 57.296f); c.scale(k, k); p.setAlpha(230); Art.kite(c, p); c.restore(); }
    private void plane(Canvas c, float q, boolean warm) { Paint a = warm ? trailWarm : trail; float x = 1000 - q * 820, y = 66 - round % 2 * 18 - q * 34, l = Math.min(230, q * 820), o = Math.min(1, Math.min(q * 8, (1 - q) * 6)); c.save(); c.clipPath(sky); c.translate(x, y); c.rotate(2.4f); a.setAlpha((int) (o * 255)); c.drawLine(5, -1.3f, l, -2.5f, a); c.drawLine(5, 1.3f, l, 2.5f, a); p.setAlpha((int) (o * 255)); Art.jet(c, p); c.restore(); }

    /** Between the sky and the fog. */
    private void lifeBehind(Canvas c, float t, float w) {
        float q; if (set.equals("dawn")) {
            if (w < .55f) for (int i = 0; i < 3; i++) { int b = (int) BALLOON[i * 5 + 4]; Bitmap a = balloon[b * 2], lit = balloon[b * 2 + 1]; if (a == null) continue; float x = (BALLOON[i * 5] - 250 + t * BALLOON[i * 5 + 3] * (1 + w * 4)) % 900 + 190, y = BALLOON[i * 5 + 1] + sin(t * .13f + i * 2.1f) * 9, h = BALLOON[i * 5 + 2], o = Math.max(0, Math.min(1, Math.min((x - 190) / 70, (1090 - x) / 70))) * (.96f - i * .12f);
                c.save(); c.translate(x, y); c.rotate(sin(t * .31f + i) * 1.26f); r.set(-h * .353f, -h / 2, h * .353f, h / 2); p.setAlpha((int) (o * 255)); c.drawBitmap(a, null, r, p); q = every(t, 9 + i * 2.3f, 2.1f, i * 3.7f); if (q >= 0 && lit != null) { p.setAlpha((int) (255 * o * Math.min(1, Math.min(q * 9, (1 - q) * 5)) * (.82f + .18f * sin(t * 31)))); c.drawBitmap(lit, null, r, p); } c.restore(); }
            q = every(t, 21, 13, 19.5f); if (q >= 0) flock(c, t, q, 9.5f, 84, 46, -1);
        } else if (set.equals("day")) { q = every(t, 26, 13, 24.5f); if (q >= 0) plane(c, q, false); kite(c, t, 610, 92, 92, .5f, .36f, 0); if (w < .8f) kite(c, t, 760, 64, 56, .33f, -.44f, 2);
        } else if (set.equals("dusk")) {
            for (int i = 0; i < 160; i += 4) { if (twinkle[i + 1] > 70) continue; dot.setColor(0xFFF3E0); dot.setAlpha((int) (255 * (.3f + .55f * Math.max(0, sin(t * 1.2f + twinkle[i + 2]))) * (1 - twinkle[i + 1] / 80))); dot.setStrokeWidth(twinkle[i + 3] * 1.5f); c.drawPoint(twinkle[i], twinkle[i + 1], dot); }
            c.save(); c.clipPath(sky); rays(c, t, 705, 215, -2.8f, -.4f, 6, 460, 0xFFBE70, .62f); c.restore(); q = every(t, 19, 14, 17.5f); if (q >= 0) flock(c, t, q, 11.5f, 92, 44, 1); q = every(t, 33, 14, 22); if (q >= 0) plane(c, q, true); }
    }
    /** In front of the car. */
    private void lifeInFront(Canvas c, float t, float w) {
        if (set.equals("day")) {
            for (int i = 0; i < 2; i++) { float x = (i * 760 + t * (17 + i * 6) * (1 + w * 4)) % 1900 - 820, k = i == 0 ? 820 : 620; p.setAlpha(i == 0 ? 107 : 87); Art.shade(c, x + k / 2, i == 0 ? 380 : 425, k / 2, i == 0 ? 165 : 125, p); }
            if (w < .5f) for (int i = 0; i < 3; i++) { float a = t * (.33f + i * .05f) + i * 2.2f, x = (i == 0 ? 455 : i == 1 ? 925 : 585) + sin(a) * 58 + sin(a * 2.7f) * 17, y = (i == 0 ? 478 : i == 1 ? 462 : 496) + sin(a * 1.9f) * 15 + sin(t * 5 + i) * 3, k = Math.abs(sin(t * (11 + i) + i)), s = i == 0 ? 5.4f : i == 1 ? 5 : 4.4f; c.save(); c.translate(x, y); c.rotate(sin(a * 1.3f) * 28.6f); dot.setColor(i == 0 ? 0xFFFFE9A0 : i == 1 ? 0xFFFFAB3D : -1);
                for (int e = -1; e < 2; e += 2) { c.save(); c.rotate(e * 28.6f, e * s * .55f * k, -s * .25f); float g = s * .62f * k + .3f; r.set(e * s * .55f * k - g, -s * .97f, e * s * .55f * k + g, s * .47f); c.drawOval(r, dot); c.restore(); g = s * .42f * k + .3f; r.set(e * s * .42f * k - g, s * .04f, e * s * .42f * k + g, s * .96f); c.drawOval(r, dot); } dot.setColor(0xE6281E14); c.drawRect(-.5f, -s * .6f, .5f, s * .7f, dot); c.restore(); }
            return; }
        boolean dusk = set.equals("dusk"); int n = (dusk ? 34 : 22) * detail / 3;
        for (int i = 0; i < n * 4; i += 4) { float q = mote[i + 2], s = mote[i + 3], x = 370 + (mote[i] + t * (5 + w * 160) * s + sin(t * .4f + q) * 18 + 40) % 670, y = mote[i + 1] + sin(t * .31f * s + q) * 22 - t * 2.2f * s % 30, k = sin(t * .8f * s + q) * .5f + .5f, a = 2.6f * s + 1.2f; glow.setAlpha((int) (255 * (.18f + .42f * k * k) * (dusk ? 1 : .75f))); spot(c, x, y, a, a, glow); }
        if (dusk && w < .55f) for (int i = 0; i < 36; i += 4) { float q = bug[i + 2], s = bug[i + 3], k = (float) Math.pow(Math.max(0, sin(t * 1.15f * s + q)), 2.2); if (k < .02f) continue; float x = bug[i] + sin(t * .37f * s + q) * 40 + sin(t * .9f + q * 2) * 9, y = bug[i + 1] + sin(t * .53f * s + q * 1.7f) * 17; fire.setAlpha((int) (k * 140)); spot(c, x, y, 10, 10, fire); fire.setAlpha((int) (k * 255)); spot(c, x, y, 3.2f, 3.2f, fire); }
    }
    /** Three depths of rain, each drawn in one go. */
    private void rain(Canvas c, float t) {
        float lean = (wind - 4) * .0065f + .03f;
        for (int d = 3 - detail; d < 3; d++) { int n = Math.round((d == 0 ? 110 : d == 1 ? 90 : 60) * Math.min(1, .25f + rain)), k = 0; float len = (d == 0 ? 9 : d == 1 ? 17 : 30) * (.45f + rain * .7f), v = (d == 0 ? 430 : d == 1 ? 680 : 980) * (.7f + .3f * rain);
            for (int i = 0; i < n; i++) { int q = (i + d * 70) * 3; float y = (drop[q + 1] + t * v * (.9f + drop[q + 2] * .2f)) % 640 - 40, x = (drop[q] + y * lean + d * 137) % 1100; if (x < 0) x += 1100; x -= 40; lines[k++] = x; lines[k++] = y; lines[k++] = x + len * lean; lines[k++] = y + len; }
            line.setColor(0xD6E2EE); line.setAlpha((int) ((d == 0 ? 56 : d == 1 ? 77 : 92) * (.55f + .45f * rain))); line.setStrokeWidth(d == 0 ? .8f : d == 1 ? 1.1f : 1.6f); c.drawLines(lines, 0, k, line); }
        if (rain > .5f && detail > 2) for (int i = 0; i < 40; i += 4) { float q = (t * .05f * (.5f + lens[i + 3]) + lens[i + 3]) % 1, y = lens[i + 1] + Math.max(0, q - .6f) * 260, s = lens[i + 2] * Math.min(1, q * 5) * (1 - Math.max(0, q - .9f) * 10); if (s < .5f) continue; c.save(); c.translate(lens[i], y); c.scale(s * .9f, s * 1.12f); c.drawCircle(0, 0, 1, bead); c.restore(); }
    }
    /** Light rain: few drops, each a long hair-thin line, a little warm near sunrise and sunset. */
    private void drizzle(Canvas c, float t) {
        float lean = (wind - 4) * .0065f + .03f; line.setColor(set.startsWith("dusk") ? 0xFFFFE2C8 : set.startsWith("dawn") ? 0xFFFAEEE6 : 0xFFE2ECF4); boolean night = set.equals("night");
        for (int d = 3 - detail; d < 3; d++) { int n = d == 0 ? 44 : d == 1 ? 34 : 20, k = 0; float len = d == 0 ? 20 : d == 1 ? 34 : 52, v = d == 0 ? 470 : d == 1 ? 680 : 900; for (int i = 0; i < n; i++) { int q = (i + d * 70) * 3; float y = (drop[q + 1] + t * v * (.9f + drop[q + 2] * .2f)) % 700 - 60, x = (drop[q] + y * lean + d * 137) % 1100; if (x < 0) x += 1100; x -= 40; lines[k++] = x; lines[k++] = y; lines[k++] = x + len * lean; lines[k++] = y + len; }
            line.setAlpha((int) (255 * (d == 0 ? .26f : d == 1 ? .34f : .40f) * (night ? .75f : 1))); line.setStrokeWidth(d == 0 ? .5f : d == 1 ? .65f : .85f); c.drawLines(lines, 0, k, line); }
    }
    /** Drops bouncing on the rock and, while the car rests at its front angle, along its roof and bonnet. */
    private void splashes(Canvas c, float t) {
        int n = Math.round(44 * Math.min(1, rain * 1.5f)) * detail / 3, k = 0;
        for (int i = 0; i < n; i++) { float f = t * 2.1f + splash[i * 3 + 2] * 9; int u = (int) f; float q = f - u; if (q > .55f) continue; float x = (splash[i * 3] + u * 173) % 1024, y = splash[i * 3 + 1], s = 1 + q * 5 * (.6f + (y - 385) / 200), h = s * .34f;
            if (k > lines.length - 28) break; lines[k++] = x - s; lines[k++] = y; lines[k++] = x - s * .5f; lines[k++] = y - h; lines[k++] = x + s * .5f; lines[k++] = y - h; lines[k++] = x + s; lines[k++] = y; lines[k++] = x + s; lines[k++] = y; lines[k++] = x + s * .5f; lines[k++] = y + h; lines[k++] = x - s * .5f; lines[k++] = y + h; lines[k++] = x - s; lines[k++] = y;
            if (q < .3f) { lines[k++] = x - 1; lines[k++] = y; lines[k++] = x - 3 - q * 6; lines[k++] = y - 4 - q * 9; lines[k++] = x + 1; lines[k++] = y; lines[k++] = x + 3 + q * 6; lines[k++] = y - 4 - q * 9; } }
        line.setColor(0x8CE1ECF5); line.setStrokeWidth(1); c.drawLines(lines, 0, k, line); if (shown != 0) return; k = 0;
        for (int i = 0; i < 34 * rain; i++) { float f = t * 2.6f + i * .37f; int u = (int) f; float q = f - u, z = (i * .618f + u * .271f) % 1 * (ROOF.length / 2 - 1); int j = (int) z; float e = z - j; lines[k++] = ROOF[j * 2] + (ROOF[j * 2 + 2] - ROOF[j * 2]) * e + (i % 3 - 1) * q * 7; lines[k++] = ROOF[j * 2 + 1] + (ROOF[j * 2 + 3] - ROOF[j * 2 + 1]) * e + 3 - (float) Math.sin(q * 3.14f) * 7; }
        dot.setColor(0xA6EBF2FA); dot.setStrokeWidth(1.5f); c.drawPoints(lines, 0, k, dot);
    }
    /** Real grass, bent more towards its tips. */
    private void grass(Canvas c, float t, float w) {
        p.setAlpha(255); for (int i = 0; i < tuft.length; i++) { Bitmap b = tuft[i]; if (b == null) continue; int W = b.getWidth(), H = b.getHeight(); float x = Math.max(0, Math.round(TUFT[i * 3]) - W / 2f), y = Math.round(TUFT[i * 3 + 1]) - H + 8, a = (.4f + w * 2.2f) * ((float) Math.sin(t * (1.3f + w * 2.6f) + x * .01f) * .6f + (float) Math.sin(t * (3.1f + w * 4) + i) * .4f) + w * 5;
            for (int j = 0; j < 8; j++) { float u = 1 - j / 7f, s = a * u * u * 2.4f; mesh[j * 4] = x + s; mesh[j * 4 + 1] = mesh[j * 4 + 3] = y + H * j / 7f; mesh[j * 4 + 2] = x + W + s; } c.drawBitmapMesh(b, 1, 7, mesh, 0, null, 0, p); }
    }
    private void leaves(Canvas c, float t, float w) {
        int n = Math.min(16, Math.round((wind - 6) / 2.2f)) * detail / 3; dot.setColor(set.startsWith("day") ? 0xEB968C2E : 0xE0B05C2C);
        for (int i = 0; i < n * 4; i += 4) { float s = leaf[i + 3], q = leaf[i + 2], x = (leaf[i] + t * (40 + wind * 7) * s) % 1220 - 90, y = leaf[i + 1] + (float) (Math.sin(t * 1.6f * s + q) * 26 + Math.sin(t * 4.1f + q) * 5); c.save(); c.translate(x, y); c.rotate((t * (1.5f + w * 3) * s + q) * 57.3f); c.scale(1, .35f + .65f * (float) Math.abs(Math.sin(t * 3 * s + q))); r.set(-5.5f * s, -2.6f * s, 5.5f * s, 2.6f * s); c.drawOval(r, dot); c.restore(); }
    }
    private void gusts(Canvas c, float t) {
        line.setColor(-1); line.setStrokeWidth(1.3f); for (int i = 0; i < 8 * detail; i += 3) { float x = (gust[i] + t * (260 + wind * 9)) % 1700 - 300, o = (float) Math.sin((x + 300) / 1700 * Math.PI), y = gust[i + 1]; int k = 0; for (int q = 0; q < 6; q++) for (int e = 0; e < 2; e++) { float a = x + (q + e) / 6f * gust[i + 2]; lines[k++] = a; lines[k++] = y + (float) Math.sin(a * .012f + i) * 7; } line.setAlpha((int) (Math.max(0, o) * 43)); c.drawLines(lines, 0, k, line); }
    }
    private void lightning(Canvas c, float t) { if (t > flashNext) { flashAt = t; flashNext = t + 5 + (t * 7.13f) % 7; } float q = t - flashAt; if (q > .5f) return; float a = q < .08f ? .42f : q < .14f ? .06f : q < .2f ? .3f : .3f * (1 - (q - .2f) / .3f); c.drawColor((int) (Math.max(0, a) * 255) << 24 | 0xDEE8FF); }

    private static final float[] FLOCK = {0, 0, -19, 9, -17, -10, -37, 19, -35, -18, -55, 27, -74, 37, -54, -27, -93, 44};
    /** Balloons: starting place (across, down), height, speed, which picture. */
    private static final float[] BALLOON = {600, 74, 74, 3.1f, 0, 812, 128, 46, 2.2f, 2, 470, 118, 34, 1.7f, 1};
    /** The car's outline from tail to bonnet at its resting angle, for drops to bounce on. */
    private static final float[] ROOF = {398, 262, 430, 249, 520, 246, 600, 248, 655, 262, 700, 286, 745, 306, 800, 334, 860, 362};
    /** Grass: where each tuft stands (across, down) and its size. */
    private static final float[] TUFT = {446.00f, 512.00f, 0.11f, 530.00f, 516.00f, 0.13f, 612.00f, 517.00f, 0.09f, 905.00f, 508.00f, 0.15f, 948.00f, 488.00f, 0.11f, 992.00f, 508.00f, 0.17f, 1012.00f, 462.00f, 0.10f, 880.00f, 398.00f, 0.09f};
    /** Where the hills begin, every 8 dots across, so sky things stay behind them. */
    private static final int[] EDGE = {50, 51, 54, 59, 63, 64, 69, 73, 74, 76, 78, 80, 85, 84, 86, 87, 89, 93, 95, 95, 96, 98, 97, 100, 99, 97, 97, 98, 97, 101, 97, 97, 98, 96, 97, 96, 96, 96, 92, 91, 89, 90, 92, 94, 94, 94, 94, 95, 95, 97, 100, 101, 101, 100, 100, 100, 101, 102, 102, 104, 105, 106, 106, 109, 110, 110, 111, 111, 113, 116, 118, 118, 119, 119, 119, 119, 119, 119, 119, 119, 119, 119, 119, 119, 119, 119, 119, 119, 119, 119, 119, 119, 119, 119, 119, 119, 119, 119, 119, 119, 119, 119, 119, 119, 119, 119, 119, 119, 119, 119, 119, 119, 119, 119, 119, 119, 119, 119, 119, 119, 119, 119, 119, 119, 119, 119, 119, 119};
}
