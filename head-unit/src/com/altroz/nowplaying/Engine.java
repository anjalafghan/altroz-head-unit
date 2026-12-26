package com.altroz.nowplaying;

import java.util.*;

/** What the engine is doing and what that means: fuel used, gear, battery, how gently it is driven. Fed by the adapter, or by GPS alone when there is none. Plain logic without Android, tested on its own. Times in milliseconds. */
class Engine {
    static final int AUTO = 0, PETROL = 1, DIESEL = 2; static final float NONE = Float.NaN;
    // Latest values; NaN when the car has not given one.
    volatile float rpm = NONE, kmh = NONE, load = NONE, coolant = NONE, intake = NONE, map = NONE, maf = NONE, throttle = NONE, level = NONE, given = NONE, lambda = NONE, outside = NONE, oil = NONE, baro = NONE, volts = NONE, trimShort = NONE, trimLong = NONE;
    volatile int status = -1, sinceClear = -1, warned = -1; volatile boolean lamp; private boolean dieselCar;
    /** The user's car is a manual petrol. */ int fuel = PETROL; /** Corrected from real fill-ups. */ float correction = 1;

    static boolean has(float f) { return f == f; }
    boolean diesel() { return fuel == DIESEL || fuel == AUTO && dieselCar; }
    float redline() { return diesel() ? 4500 : 6000; } float scale() { return diesel() ? 5000 : 7000; }

    synchronized void value(int pid, int[] b) {
        int a = b[0], two = b.length > 1 ? a * 256 + b[1] : a;
        switch (pid) {
            case 0x01: lamp = (a & 0x80) != 0; warned = a & 0x7F; break; case 0x03: status = a; break; case 0x04: load = a / 2.55f; break; case 0x05: coolant = a - 40; break; case 0x06: trimShort = a / 1.28f - 100; break; case 0x07: trimLong = a / 1.28f - 100; break; case 0x0B: map = a; break;
            case 0x0C: rpm = two / 4f; break; case 0x0D: kmh = a; break; case 0x0F: intake = a - 40; break; case 0x10: maf = two / 100f; break; case 0x11: throttle = a / 2.55f; break; case 0x2F: level = a == 0 ? NONE : a / 2.55f; break; /* a gauge that always says zero is not connected */ case 0x31: sinceClear = two; break; case 0x33: baro = a; break;
            case 0x42: if (two > 5000 && two < 18000) volts = two / 1000f; break; case 0x44: lambda = two / 32768f; break; case 0x46: outside = a - 40; break; case 0x51: dieselCar = a == 4; break; case 0x5C: oil = a - 40; break; case 0x5E: given = two / 20f; break;
        }
    }
    /** The adapter went quiet: nothing live may stay on show. */
    synchronized void silent() { rpm = kmh = load = intake = map = maf = throttle = given = lambda = NONE; coolant = oil = volts = NONE; recent = recentFuel = 0; lastAt = 0; advice = 0; coldFor = 0; }

    // ---- fuel
    boolean running() { return has(rpm) && rpm > 350; }
    /** Litres an hour right now, or NaN when the car does not give enough to work it out. */
    float rate() {
        if (!has(rpm)) return NONE; if (!running()) return 0; if (has(given) && given > 0) return given * correction;
        if (diesel()) { if (!has(maf) || maf <= 0) return NONE; float l = has(load) && load > 8 ? Math.max(1.15f, Math.min(5, 115 / load)) : 5; return maf / (14.5f * l) / 832 * 3600 * correction; }
        // Rolling in gear with the foot off: the engine takes no fuel at all.
        if (has(kmh) && kmh > 12 && rpm > 1400 && (status == 4 && (!has(load) || load < 35) || has(load) && load < 12 || !has(load) && has(map) && map < 24)) return 0;
        float air = maf; if (!has(air) || air <= 0) { if (!has(map)) return NONE; float k = (has(intake) ? intake : 35) + 273; air = map * 1.199f * .82f * 28.97f / (8.314f * k) * rpm / 120; }
        float l = has(lambda) && lambda > .6f && lambda < 1.4f ? lambda : 1; return air / (14.7f * l) / 745 * 3600 * correction;
    }

    // ---- this drive
    float metres, litres, top; /** Metres for which the fuel is known too. */ float fuelled; long seconds, idle, revved; int hardGo, hardStop; long begunAt;
    /** Kilometres to the litre for each finished kilometre, the newest last. */ final ArrayDeque<Float> graph = new ArrayDeque<>(); private float kmMetres, kmFuel;
    private float recent, recentFuel; private long lastAt, restMs, idleMs, revMs; private final ArrayDeque<float[]> speeds = new ArrayDeque<>(); private long hardAt; private float fresh, freshFuel, freshKnown;
    synchronized void begin(long wall) { metres = litres = top = fuelled = 0; seconds = idle = revved = 0; hardGo = hardStop = 0; restMs = idleMs = revMs = 0; graph.clear(); kmMetres = kmFuel = 0; begunAt = wall; }
    /** Carries on with a drive after a short stop or a restart of the app. */
    synchronized void resume(long at, long secs, float m, float l, float f, float t, String[] more) { begunAt = at; seconds = secs; restMs = secs * 1000; metres = m; litres = l; fuelled = f; top = t; if (more.length > 10) try { hardGo = Integer.parseInt(more[7]); hardStop = Integer.parseInt(more[8]); idle = Long.parseLong(more[9]); idleMs = idle * 1000; revved = Long.parseLong(more[10]); revMs = revved * 1000; } catch (NumberFormatException e) { } }
    /** Metres, litres, and the metres those litres belong to, since last asked; for the totals kept elsewhere. */
    synchronized float[] take() { float[] f = {fresh, freshFuel, freshKnown}; fresh = freshFuel = freshKnown = 0; return f; }

    /** Call for every new speed, in km/h. Gaps longer than five seconds are not guessed. */
    synchronized void at(float v, long now) {
        long dt = lastAt == 0 ? 0 : now - lastAt; lastAt = now; if (dt <= 0 || dt > 5000 || !has(v)) { speeds.clear(); return; }
        float d = v / 3.6f * dt / 1000, r = rate(), used = has(r) ? r * dt / 3600000f : 0; boolean on = running(); top = Math.max(top, v); if (v > 2 || on) { restMs += dt; seconds = restMs / 1000; } if (on && v < 1) { idleMs += dt; idle = idleMs / 1000; } if (on && rpm > redline() * .62f) { revMs += dt; revved = revMs / 1000; }
        metres += d; fresh += d; if (has(r)) { litres += used; freshFuel += used; freshKnown += d; fuelled += d; float keep = (float) Math.exp(-dt / 12000.0); recent = recent * keep + d; recentFuel = recentFuel * keep + used; kmMetres += d; kmFuel += used; if (kmMetres >= 1000) { if (kmFuel > 0) graph.add(Math.min(40, kmMetres / 1000 / kmFuel)); if (graph.size() > 40) graph.poll(); kmMetres = kmFuel = 0; } }
        speeds.add(new float[]{v, now % 100000000L}); while (speeds.size() > 1 && now % 100000000L - speeds.peek()[1] > 1100) speeds.poll(); float gap = (now % 100000000L - speeds.peek()[1]) / 1000, by = v - speeds.peek()[0];
        pull = gap > .25f ? by / 3.6f / gap : pull * .8f; if (gap >= .7f && now - hardAt > 3000) { if (by / gap >= 9) { hardGo++; hardAt = now; } else if (by / gap <= -11) { hardStop++; hardAt = now; } }
        if (on) { learn(v); advise(v, now); } sprint(v, now);
    }
    /** Metres a second gained each second. */ volatile float pull;
    /** Mileage over about the last quarter minute; NaN while standing or unknown. 99 means no fuel is being used. */
    synchronized float mileage() { return recent < 25 || !has(rate()) ? NONE : recentFuel <= recent / 1000 / 99 ? 99 : recent / 1000 / recentFuel; }
    /** Mileage of the whole drive, once it means something. */
    float average() { return litres < .02f || fuelled < 500 ? NONE : fuelled / 1000 / litres; }

    /** 0 to 100, or -1 before the second kilometre. */
    int score() { return metres < 2000 ? -1 : Math.round(100 - go() - stop() - rest() - revs()); }
    private float per(int n) { return n * 10000f / Math.max(5000, metres); } private float go() { return Math.min(22, per(hardGo) * 4); } private float stop() { return Math.min(26, per(hardStop) * 5); } private float rest() { return seconds < 60 ? 0 : Math.min(22, Math.max(0, idle / (float) seconds - .12f) * 60); } private float revs() { return seconds < 60 ? 0 : Math.min(20, revved / (float) seconds * 80); }
    /** One thing that would help most, or praise. */
    String tip() { float a = go(), b = stop(), c = rest(), d = revs(), m = Math.max(Math.max(a, b), Math.max(c, d)); return m < 5 ? "Smooth driving, keep it up" : m == a ? "Gentler starts save the most" : m == b ? "Brake earlier and softer" : m == c ? "Switch off for longer stops" : "Shift up a little sooner"; }

    // ---- gears, learned by watching how engine speed and road speed belong together
    static final int BINS = 96; private static final float LOW = 14, STEP = .028f; final int[] seen = new int[BINS]; private float lastRatio; float[] gears = {}; private int learned;
    private static int bin(float ratio) { return (int) (Math.log(ratio / LOW) / STEP); } private static float ratio(int bin) { return (float) (LOW * Math.exp((bin + .5) * STEP)); }
    private void learn(float v) { if (v < 9 || rpm < 1000) { lastRatio = 0; return; } float q = rpm / v; boolean steady = lastRatio > 0 && Math.abs(q / lastRatio - 1) < .03f; lastRatio = q; int b = bin(q); if (!steady || b < 1 || b >= BINS - 1 || has(load) && load < 14 && v < 25) return; if (++seen[b] > 6000) for (int i = 0; i < BINS; i++) seen[i] /= 2; if (++learned % 40 == 0) sort(); }
    /** Finds the clear peaks, first gear first. */
    synchronized void sort() {
        List<Float> l = new ArrayList<>(); int last = -99; for (int i = BINS - 2; i > 0; i--) { int n = sum(i); if (n < 30 || n < sum(i - 1) || n <= sum(i + 1) || last - i < 6 && last > 0) continue; int near = 0; for (int k = Math.max(1, i - 6); k <= Math.min(BINS - 2, i + 6); k++) near = Math.max(near, sum(k)); if (n < near) continue; l.add(ratio(i)); last = i; }
        float[] g = new float[l.size()]; for (int i = 0; i < g.length; i++) g[i] = l.get(i); gears = g;
    }
    private int sum(int i) { return seen[i - 1] + seen[i] + seen[i + 1]; }
    /** 1 to 6, 0 for neutral or clutch down, -1 while still learning. */
    int gear() { float[] g = gears; if (g.length < 5 || g.length > 6 || g[0] < 90) return -1; if (!running() || !has(kmh) || kmh < 5) return 0; float q = rpm / kmh; int best = 0; float off = .09f; for (int i = 0; i < g.length; i++) { float d = Math.abs(q / g[i] - 1); if (d < off) { off = d; best = i + 1; } } return best; }

    static final int UP = 1, DOWN = -1, COLD = 2; private long wantAt; private int want; /** What the driver could do now: shift up, shift down, or go easy while cold. */ volatile int advice; private long coldFor;
    boolean cold() { return has(coolant) && coolant < 60 && running(); }
    private void advise(float v, long now) {
        float q = v > 5 ? rpm / v : 0; float[] g = gears; boolean highest = g.length > 0 && q > 0 && q < g[g.length - 1] * 1.1f, known = g.length >= 3; int w = 0;
        if (cold() && rpm > 2800) w = COLD; else if (known && !highest && v > 15 && rpm > (diesel() ? 2000 : 2500) && (!has(load) || load < 78) && pull > -.4f) w = UP; else if (v > 12 && rpm < 1150 && has(load) && load > 82) w = DOWN;
        if (w != want) { want = w; wantAt = now; } if (now - wantAt > (w == 0 ? 300 : 1100)) advice = w;
    }

    // ---- battery
    static final int UNKNOWN = 0, GOOD = 1, FAIR = 2, WEAK = 3, NOT_CHARGING = 4; private float restVolts = NONE; private long lowSince;
    /** The last voltage with the engine off, which shows the battery's own health. */ float restVolts() { return restVolts; } void restVolts(float v) { restVolts = v; }
    synchronized int battery(long now) {
        if (!has(volts)) return has(restVolts) ? rested(restVolts) : UNKNOWN;
        if (running()) { if (volts < 12.5f) { if (lowSince == 0) lowSince = now; if (now - lowSince > 120000) return NOT_CHARGING; } else lowSince = 0; return has(restVolts) ? rested(restVolts) : GOOD; }
        lowSince = 0; if (has(rpm) && rpm < 50 && volts < 13.2f) restVolts = volts; return has(restVolts) ? rested(restVolts) : UNKNOWN;
    }
    static int rested(float v) { return v >= 12.35f ? GOOD : v >= 12f ? FAIR : WEAK; }
    boolean hot() { return has(coolant) && coolant >= 115; }

    // ---- the sprint timer
    static final int REST = 0, READY = 1, GOING = 2, DONE = 3; volatile int race = REST; float to60 = NONE, to100 = NONE, best60 = NONE, best100 = NONE; long goAt; private long stillAt; private float was, peak; private long wasAt;
    /** Only while its page is open. */ volatile boolean timing;
    private void sprint(float v, long now) {
        if (!timing) { race = REST; stillAt = 0; was = v; wasAt = now; return; }
        if (v < 1) { if (stillAt == 0) stillAt = now; if (race != GOING && race != DONE && now - stillAt > 1200) race = READY; if (race == GOING) race = READY; if (race == DONE && now - stillAt > 4000) { race = READY; } }
        else { stillAt = 0; if (race == READY && was < 1) { race = GOING; goAt = wasAt; to60 = to100 = NONE; peak = 0; }
            if (race == GOING) { peak = Math.max(peak, v); if (!has(to60) && v >= 60) { to60 = cross(60, v, now); if (!has(best60) || to60 < best60) best60 = to60; } if (!has(to100) && v >= 100) { to100 = cross(100, v, now); if (!has(best100) || to100 < best100) best100 = to100; race = DONE; } if (v < peak - 6 || now - goAt > 45000) race = has(to60) ? DONE : REST; } }
        was = v; wasAt = now;
    }
    private float cross(float mark, float v, long now) { float part = v == was ? 1 : (mark - was) / (v - was); return (wasAt + (now - wasAt) * part - goAt) / 1000f; }

    /** The whole difference the first time, half of it later, and never a wild one. */
    static float correct(float pumped, float counted, boolean again) { float f = Math.max(.6f, Math.min(1.7f, pumped / counted)); return again ? (1 + f) / 2 : f; }
}
