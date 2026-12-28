package com.altroz.nowplaying;

import android.Manifest;
import android.content.*;
import android.content.pm.PackageManager;
import android.location.*;
import android.os.*;
import android.util.Log;
import java.io.*;
import java.net.URLEncoder;
import java.util.*;
import org.json.*;

/** The unit's own directions. Finds places, asks once for a route, then follows it with the GPS alone and hands each turn to Live. Main thread only, except the downloads. */
class Guide implements LocationListener {
    static class Place { String name = "", where = ""; double lat, lon; /** Stops still to pass, in order. */ final List<double[]> via = new ArrayList<>(); Place() { } Place(String n, String w, double a, double o) { name = n; where = w; lat = a; lon = o; }
        JSONObject json() { try { return new JSONObject().put("n", name).put("w", where).put("a", lat).put("o", lon).put("v", stops()); } catch (JSONException e) { return new JSONObject(); } }
        private JSONArray stops() throws JSONException { JSONArray a = new JSONArray(); for (double[] p : via) a.put(new JSONArray().put(p[0]).put(p[1])); return a; }
        static Place of(JSONObject j) { if (j == null) return null; Place p = new Place(j.optString("n"), j.optString("w"), j.optDouble("a"), j.optDouble("o")); JSONArray a = j.optJSONArray("v"); for (int i = 0; a != null && i < a.length(); i++) { JSONArray q = a.optJSONArray(i); if (q != null) p.via.add(new double[]{q.optDouble(0), q.optDouble(1)}); } return p; } }
    /** Forgets the stops behind the car: passed, close by, or no longer on the way because the car is already nearer to what follows. */
    static void passed(List<double[]> via, double la, double lo, double tla, double tlo) { int keep = 0; for (int i = 0; i < via.size(); i++) { double[] v = via.get(i), n = i + 1 < via.size() ? via.get(i + 1) : new double[]{tla, tlo}; if (gap(la, lo, v[0], v[1]) < 300 || gap(la, lo, n[0], n[1]) < gap(v[0], v[1], n[0], n[1])) keep = i + 1; } if (keep > 0) via.subList(0, keep).clear(); }
    static double gap(double a, double b, double c, double d) { return Math.hypot((c - a) * 110574, (d - b) * 111320 * Math.cos(Math.toRadians(a))); }
    interface Found { void places(List<Place> l, String trouble); }
    static final int IDLE = 0, ASKING = 1, READY = 2, GOING = 3, ARRIVED = 4, FAILED = 5;
    /** A new route is asked for at most this often; the service is free and shared. */ private static final long PAUSE = 15000, SOON = 6000, KEEP = 3 * 3600000L;
    private static Guide me; private final Context app; private final Handler h = new Handler(Looper.getMainLooper()); private final LocationManager gps;
    int state = IDLE; Place to; Route route; int seconds; String trouble = ""; Location here; private boolean listening, asking, off; private long asked, since; private Runnable seen;

    /** A place older than this may be where the car was last parked, not where it is; a route from there starts with wrong turns. */ private static final long STALE = 10000; private long since0;
    private static long age(Location l) { return (SystemClock.elapsedRealtimeNanos() - l.getElapsedRealtimeNanos()) / 1000000; }
    /** The GPS works out a place a moment after the car was there, beyond the age it admits to. */ private static final float LATE = .7f;
    static Guide of(Context c) { if (me == null) me = new Guide(c.getApplicationContext()); return me; }
    private Guide(Context c) { app = c; gps = c.getSystemService(LocationManager.class); }
    void seen(Runnable r) { seen = r; } private void tell() { if (seen != null) seen.run(); }
    private static void log(String s) { Log.i("NowPlaying", "directions: " + s); }

    /** Listens to the GPS while a page needs it or a route is running. */
    void listen(boolean on) {
        if (on && !listening && app.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED && gps.getAllProviders().contains(LocationManager.GPS_PROVIDER)) { listening = true; gps.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 0, this, Looper.getMainLooper()); if (here == null) here = gps.getLastKnownLocation(LocationManager.GPS_PROVIDER); }
        else if (!on && listening && state != GOING && to == null) { listening = false; gps.removeUpdates(this); }
    }

    // ---- places
    void find(String q, Found f) {
        Location l = here; new Thread(() -> { List<Place> r = new ArrayList<>(); String bad = ""; try {
            String u = "https://photon.komoot.io/api/?limit=12&lang=en&q=" + URLEncoder.encode(q, "UTF-8") + (l == null ? "" : String.format(Locale.ENGLISH, "&lat=%.2f&lon=%.2f", l.getLatitude(), l.getLongitude())); byte[] b = Net.get(u, 200000); JSONArray a = b == null ? new JSONArray() : new JSONObject(new String(b, "UTF-8")).getJSONArray("features");
            for (int i = 0; i < a.length() && r.size() < 9; i++) { JSONObject p = a.getJSONObject(i).getJSONObject("properties"); JSONArray g = a.getJSONObject(i).getJSONObject("geometry").getJSONArray("coordinates"); String n = p.optString("name", (p.optString("housenumber") + " " + p.optString("street")).trim()); if (n.isEmpty()) continue; StringBuilder w = new StringBuilder(); for (String k : new String[]{"street", "locality", "district", "city", "state"}) { String v = p.optString(k); if (!v.isEmpty() && !v.equals(n) && w.indexOf(v) < 0 && w.length() < 60) w.append(w.length() > 0 ? ", " : "").append(v); }
                Place o = new Place(n, w.toString(), g.getDouble(1), g.getDouble(0)); boolean twin = false; for (Place x : r) twin |= x.name.equals(o.name) && apart(x, o) < 150; if (!twin) r.add(o); }
            // The best match stays first; the others go by distance.
            if (l != null && r.size() > 2) r.subList(1, r.size()).sort((x, y) -> Float.compare(far(l, x), far(l, y)));
            // A result that carries the first word typed beats one that does not.
            r.sort((x, y) -> Boolean.compare(!Share.starts(q, x.name + " " + x.where), !Share.starts(q, y.name + " " + y.where))); while (r.size() > 5) r.remove(5);
            } catch (Exception e) { bad = "Couldn't search. Check the internet."; log("search: " + e.getClass().getSimpleName()); }
            // The unit's own list helps when the internet is away, or when nothing it found carries the first word.
            boolean good = false; for (Place x : r) good |= Share.starts(q, x.name + " " + x.where); if (!good) { List<Place> own = offline(q, l); if (!own.isEmpty()) { for (Place x : r) if (own.size() < 5) own.add(x); r.clear(); r.addAll(own); bad = ""; log("found on the unit"); } } if (r.isEmpty() && bad.isEmpty()) bad = "Nothing found. Try the area or road name."; String t = bad; h.post(() -> f.places(r, t)); }, "find").start();
    }
    static float apart(Place a, Place b) { float[] d = new float[1]; Location.distanceBetween(a.lat, a.lon, b.lat, b.lon, d); return d[0]; }
    float far(Place p) { return here == null ? -1 : far(here, p); } private static float far(Location l, Place p) { float[] d = new float[1]; Location.distanceBetween(l.getLatitude(), l.getLongitude(), p.lat, p.lon, d); return d[0]; }
    private SharedPreferences box() { return app.getSharedPreferences("places", 0); }
    Place saved(String k) { try { String s = box().getString(k, null); return s == null ? null : Place.of(new JSONObject(s)); } catch (JSONException e) { return null; } }
    void save(String k, Place p) { box().edit().putString(k, p.json().toString()).apply(); tell(); }
    List<Place> recent() { List<Place> l = new ArrayList<>(); try { JSONArray a = new JSONArray(box().getString("recent", "[]")); for (int i = 0; i < a.length(); i++) l.add(Place.of(a.getJSONObject(i))); } catch (JSONException e) { } return l; }
    private void remember(Place p) { JSONArray a = new JSONArray().put(p.json()); for (Place o : recent()) if (apart(o, p) > 60 && a.length() < 4) a.put(o.json()); box().edit().putString("recent", a.toString()).apply(); }

    // ---- sent from the phone
    /** Results to choose from, or a word about what went wrong; the page takes them when it opens. */ List<Place> offered; String offer = ""; /** Counts down to starting by itself, or 0. */ int startsIn;
    /** A place further away than this, or without a name, is only offered: it may be a mistake. */ private static final float ODD = 300000;
    void receive(Share s, boolean named) {
        log("a place arrived" + (s.lat == null ? ", without its position" : "")); listen(true); if (s.lat != null) { Place at = new Place(s.name, s.where, s.lat, s.lon); at.via.addAll(s.through); if (!named || far(at) > ODD) { log("it needs a second look"); offered = new ArrayList<>(Collections.singletonList(at)); offer = named ? "That is far away. Is it right?" : "This place has no name. Is it right?"; show(); return; } boolean going = state == GOING; plan(at); if (!going) { sent = to; show(); if (with != Way.OWN) { startsIn = 9; count(); } } else if (done != null) done.run(); return; }
        look(s, s.tries(), 0, new ArrayList<>());
    }
    private Place sent;
    private void look(Share s, List<String> t, int i, List<Place> near) {
        if (i >= t.size()) { offered = near; offer = near.isEmpty() ? "Couldn't find " + s.name + ". Search for its area instead." : "Is it one of these?"; show(); return; }
        find(t.get(i), (l, bad) -> { for (Place p : l) if (s.same(p.name)) near.add(p); if (!near.isEmpty()) look(s, t, t.size(), near); else h.postDelayed(() -> look(s, t, i + 1, near), 1100); });
    }
    private void show() { try { app.startActivity(new Intent(app, HomeActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("way", true)); if (offered != null) return; /* the page takes it as it opens; told now, an open page would take it and then be cleared */ } catch (RuntimeException e) { log("could not show it"); } tell(); }
    private void count() { if (state != READY || to != sent || startsIn <= 0) { startsIn = 0; return; } if (--startsIn == 0) { sent = null; start(); if (done != null) done.run(); return; } tell(); h.postDelayed(this::count, 1000); }
    /** Closes the page once it has started by itself. */ Runnable done;

    // ---- the route
    /** Asks for the way there; shows it first, unless the car is already following one. */
    private int tries; void plan(Place p) { boolean going = state == GOING; if (going) { asked = 0; Live.Turn t = new Live.Turn(); t.say = "New place"; t.road = p.name; Live.turn(t); route = null; off = false; } to = p; tries = 0; trouble = ""; since0 = SystemClock.elapsedRealtime(); listen(true); if (!going) { with = Way.pick(app); state = with == Way.OWN ? ASKING : READY; route = null; } tell(); if (going || with == Way.OWN) ask(true); }
    /** The app that will show the way, for this trip. */ int with = Way.OWN;
    /** The driver chose another one: no starting by itself any more. */
    void use(int w) { if (to == null || state == GOING || w == with) return; with = w; startsIn = 0; sent = null; trouble = ""; if (w != Way.OWN) state = READY; else if (route == null) { state = ASKING; tries = 0; since0 = SystemClock.elapsedRealtime(); ask(true); } else state = READY; tell(); }
    private void ask(boolean heading) {
        long now = SystemClock.elapsedRealtime(); if (asking || to == null) return; if (here == null || age(here) > STALE && now - since0 < 25000) { trouble = "Waiting for the GPS"; tell(); if (here != null) h.postDelayed(() -> { if (state == ASKING && !asking) ask(heading); }, 2000); return; } if (asked > 0 && now - asked < (state == GOING ? again() : 1100)) { h.postDelayed(() -> { if (state == ASKING) ask(heading); }, 1200); return; }
        asking = true; asked = now; Place p = to; Location l = here; boolean aim = heading && l.hasBearing() && l.hasSpeed() && l.getSpeed() > 3;
        if (state == GOING) passed(p.via, l.getLatitude(), l.getLongitude(), p.lat, p.lon); int stops = p.via.size(); StringBuilder mid = new StringBuilder(), free = new StringBuilder(); for (double[] v : p.via) { mid.append(String.format(Locale.ENGLISH, "%.5f,%.5f;", v[1], v[0])); free.append(';'); }
        String u = String.format(Locale.ENGLISH, "https://routing.openstreetmap.de/routed-car/route/v1/driving/%.5f,%.5f;%s%.5f,%.5f?steps=true&overview=full&geometries=polyline6", l.getLongitude(), l.getLatitude(), mid, p.lon, p.lat) + (stops > 0 ? "&waypoints=0;" + (stops + 1) : "") + (aim ? "&bearings=" + Math.round(l.getBearing()) % 360 + ",50;" + free : "");
        final int mine = ++turn; if (state == GOING && file().exists()) h.postDelayed(() -> { if (turn == mine && asking) roads(p, l, mine); }, Net.can() ? 3500 : 0);
        new Thread(() -> { Route r = null; int s = 0; String bad = ""; try { byte[] b = Net.get(u, 3000000); JSONObject j = b == null ? null : new JSONObject(new String(b, "UTF-8")).getJSONArray("routes").getJSONObject(0); if (j == null) bad = "No road there"; else { r = read(j); } } catch (JSONException e) { bad = "No road there"; } catch (Exception e) { bad = "Couldn't get the route. Check the internet."; log("route: " + e.getClass().getSimpleName()); }
            Route got = r; int secs = s; String t = bad; h.post(() -> { if (turn != mine) { log("the online route came too late"); return; } if (got == null && !t.startsWith("No road") && roads(p, l, mine)) return; asking = false; if (to != p) { if (to != null) ask(true); return; } if (got == null) { if (aim) { asked = 0; ask(false); return; } if (state == ASKING && !t.startsWith("No road") && ++tries < 3) { h.postDelayed(() -> { if (state == ASKING && to == p) ask(heading); }, 2000); return; } trouble = t; if (state != GOING && with == Way.OWN) state = FAILED; tell(); return; }
                route = got; part = 0; partAt = 0; seconds = real(got, 0); trouble = ""; off = false; log("route of " + Math.round(got.length / 100) / 10f + " km, " + got.steps.size() + " turns"); if (state != GOING) { if (with == Way.OWN) state = READY; } else follow(); tell(); if (state == READY && to == sent) { startsIn = 9; count(); } if (state == READY && resume) { resume = false; start(); } }); }, "route").start();
    }
    /** Counts the questions asked, so that only one answer to each is used. */ private int turn, given;
    private File file() { return new File(app.getExternalFilesDir(null), "roads2.bin"); }
    private static Roads kept;
    /** Without internet: back to the route left, or a whole way, from the roads kept on the unit. False when there are none. */
    private boolean roads(Place p, Location from, int mine) {
        if (given == mine) return true; File f = file(); if (!f.exists()) return false; given = mine; Location l = here == null ? from : here; Route old = state == GOING ? route : null; int had = seconds; float aim = l.hasBearing() && l.hasSpeed() && l.getSpeed() > 3 ? l.getBearing() : Float.NaN;
        new Thread(() -> { Route r = null; int s = 0; long t0 = SystemClock.elapsedRealtime(); try { synchronized (Guide.class) { if (kept == null) kept = new Roads(f); if (old != null) { r = kept.back(l.getLatitude(), l.getLongitude(), aim, old, had); if (r != null) s = Math.round(had * r.length / Math.max(1, old.length)); } if (r == null) { r = kept.way(l.getLatitude(), l.getLongitude(), aim, p.lat, p.lon, 400000); s = Math.round(kept.took); } } } catch (IOException | RuntimeException | OutOfMemoryError e) { log("roads: " + e); r = null; }
            Route got = r; int secs = s; h.post(() -> { if (turn != mine) return; if (to != p) { asking = false; if (to != null) ask(true); return; } turn++; asking = false; if (got == null) { trouble = "No way found offline"; if (state != GOING && with == Way.OWN) state = FAILED; tell(); return; }
                route = got; part = 0; partAt = 0; seconds = secs; off = false; trouble = ""; log("offline route of " + Math.round(got.length / 100) / 10f + " km, " + got.steps.size() + " turns, " + (SystemClock.elapsedRealtime() - t0) + " ms"); if (state != GOING) { if (with == Way.OWN) state = READY; } else follow(); tell(); if (state == READY && to == sent) { startsIn = 9; count(); } if (state == READY && resume) { resume = false; start(); } }); }, "roads").start(); return true;
    }
    // ---- how long it takes, from this driver's own drives
    private Learn learn; private int part; private long partAt; private float partFrom;
    private Learn learn() { if (learn == null) { learn = new Learn(); learn.read(box().getString("paces", "")); } return learn; }
    /** Seconds from one mark on the route to its end. */
    private int real(Route r, float from) { double t = 0; float a = 0; int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY); for (int i = 0; i < r.parts.size(); i++) { float[] p = r.parts.get(i); float m = p[0] - a, left = Math.min(1, Math.max(0, (p[0] - from) / Math.max(1, m))); if (left > 0) t += left * learn().real(m, p[1], r.on.get(i), hour); a = p[0]; } return (int) t; }
    /** Notes how long each stretch took once it has been driven from end to end. */
    private void pace(long now) { if (route.parts.isEmpty()) return; int i = 0; while (i < route.parts.size() - 1 && route.parts.get(i)[0] < route.pos) i++; if (i == part && partAt > 0) return; if (partAt > 0 && i == part + 1 && part < route.parts.size()) { float from = part == 0 ? 0 : route.parts.get(part - 1)[0]; if (Math.abs(partFrom - from) < 80) { learn().drove(route.parts.get(part)[0] - from, route.parts.get(part)[1], (now - partAt) / 1000.0, route.on.get(part), Calendar.getInstance().get(Calendar.HOUR_OF_DAY)); box().edit().putString("paces", learn().text()).apply(); } } part = i; partAt = now; partFrom = route.pos; }
    static Route read(JSONObject j) throws JSONException {
        double[][] g = Route.line(j.getString("geometry")); Route r = new Route(g[0], g[1]); JSONArray s = j.getJSONArray("legs").getJSONObject(0).getJSONArray("steps");
        float far = 0; for (int i = 0; i < s.length(); i++) { JSONObject x = s.getJSONObject(i), m = x.getJSONObject("maneuver"); far += (float) x.getDouble("distance"); r.parts.add(new float[]{far, (float) x.getDouble("duration")}); r.on.add(x.optString("name")); JSONArray at = m.getJSONArray("location"); String n = x.optString("name"); r.add(m.getString("type"), m.optString("modifier"), m.optInt("exit"), n.isEmpty() ? x.optString("ref") : n, at.getDouble(1), at.getDouble(0)); } return r;
    }
    /** Straight there: the route is asked for and followed as soon as it is here. */
    void go(Place p) { plan(p); if (state == READY) start(); else resume = true; }
    void start() { if (to == null) return;
        if (with != Way.OWN) { Place p = to; if (Way.go(app, with, p)) { Prefs.num(app, Way.LAST, with, with != Way.ORGANIC); remember(p); stop(); return; } with = Way.OWN; startsIn = 0; sent = null; if (route == null) { state = ASKING; since0 = SystemClock.elapsedRealtime(); ask(true); trouble = "That app didn't open. Using our own."; tell(); return; } }
        if (route == null) return; Prefs.num(app, Way.LAST, Way.OWN, true); startsIn = 0; sent = null; state = GOING; off = false; speech.fresh(); warm(); h.removeCallbacks(tick); h.postDelayed(tick, 1000); remember(to); box().edit().putString("going", to.json().toString()).putLong("when", System.currentTimeMillis()).apply(); listen(true); if (here != null) follow(); tell(); }
    void stop() { sent = null; startsIn = 0; boolean shown = state == GOING || state == ARRIVED; state = IDLE; to = null; route = null; trouble = ""; resume = false; with = Way.OWN; box().edit().remove("going").apply(); if (shown) Live.turn(null); listen(false); tell(); }
    private boolean resume;
    /** After the unit restarts on the way, carry on to the same place. */
    void restore() { if (state != IDLE || to != null) return; Place p = saved("going"); if (p == null) return; if (Math.abs(System.currentTimeMillis() - box().getLong("when", 0)) > KEEP) { box().edit().remove("going").apply(); return; } resume = true; plan(p); if (with != Way.OWN) use(Way.OWN); }

    /** After a route that came, the next may be asked for sooner than after a failure. */ private long again() { return trouble.isEmpty() ? SOON : PAUSE; }
    // ---- on the way
    @Override public void onLocationChanged(Location l) {
        boolean first = here == null || !here.hasAccuracy(); here = l; if (state == GOING) follow(); else if (state == ASKING && !asking) ask(true); else if (first) tell();
        if (state == FAILED && resume && SystemClock.elapsedRealtime() - asked > PAUSE) { state = ASKING; ask(true); }
    }
    private final Speech speech = new Speech(); private long fixAt; private float fixSpeed; private int poor; private boolean steady;
    /** The next turn from an estimated place on the route. Unsure: the GPS is weak or silent, and the pill says so. */
    private void show(float at, float v, boolean unsure) {
        Route.Step n = route.next(at); if (n == null) return; boolean end = n.way == Live.ARRIVE; Live.Turn t = new Live.Turn(); t.way = n.way; t.metres = Math.max(0, Math.round(n.at - at)); t.mark = n.at; if (!end && t.metres < 450 && kept != null && drawn != n.at) draw(n); t.say = end ? "Arrive" : n.say; t.road = unsure ? "Weak GPS, check your phone" : end ? to.name : route.road(n); Live.turn(t); if (!unsure) Talk.say(app, speech.next(n.at, t.metres, v, n.say, end ? "" : route.road(n), end));
    }
    /** In a tunnel the GPS falls silent: carry on at the last speed for up to a minute, on the route only. */
    private final Runnable tick = this::tick; private void tick() {
        if (state != GOING) return; h.postDelayed(tick, 1000); long gone = SystemClock.elapsedRealtime() - fixAt; if (route == null || off || asking || !steady || fixAt == 0 || gone < 3500) return; float v = Obd.fresh() ? Obd.engine.kmh / 3.6f : fixSpeed; if (v < 3) { if (gone < 60000) show(route.pos, 0, true); return; } if (gone > 60000) { if (gone < 62000) { Live.Turn t = new Live.Turn(); t.way = Live.UNKNOWN; t.say = "No GPS"; t.road = "Follow your phone"; Live.turn(t); } return; } show(Math.min(route.length - 1, route.pos + v * gone / 1000f), 0, true);
    }
    private float drawn = -1;
    /** Draws the junction from the stored roads, once per turn and off the main thread. */
    private void draw(Route.Step n) { drawn = n.at; Route r = route; new Thread(() -> { try { double[] a = r.place(n.at - 45), b = r.place(n.at - 6), m = r.place(n.at); float up = (float) Math.toDegrees(Math.atan2((b[1] - a[1]) * Math.cos(Math.toRadians(a[0])), b[0] - a[0])); Live.Sketch k = new Live.Sketch(); k.at = n.at; synchronized (Guide.class) { k.roads = kept.sketch(m[0], m[1], up, 105); } double c = Math.cos(Math.toRadians(up)), s = Math.sin(Math.toRadians(up)), kx = 111320 * Math.cos(Math.toRadians(m[0])); int q = 27; k.way = new float[q * 2]; for (int i = 0; i < q; i++) { double[] p = r.place(n.at - 78 + i * 5); double x = (p[1] - m[1]) * kx, y = (p[0] - m[0]) * 110574; k.way[i * 2] = (float) (x * c - y * s); k.way[i * 2 + 1] = (float) -(x * s + y * c); } h.post(() -> { if (route == r) { Live.sketch = k; Live.tell(); } }); } catch (IOException | RuntimeException e) { log("sketch: " + e); } }, "sketch").start(); }
    interface Limit { void is(int kmh); } private long limitAt; private boolean limiting;
    /** Looks up the mapped speed limit every few seconds while driving. */
    void limit(Location l, Limit f) { long now = SystemClock.elapsedRealtime(); if (limiting || now - limitAt < 4000 || !file().exists()) return; limitAt = now; if (Live.speed < 3) { f.is(0); return; } if (kept == null) { warm(); return; } if (!l.hasBearing() || l.hasAccuracy() && l.getAccuracy() > 25) { f.is(0); return; } limiting = true; new Thread(() -> { int n = 0; try { synchronized (Guide.class) { n = kept.limit(l.getLatitude(), l.getLongitude(), l.getBearing()); } } catch (IOException | RuntimeException e) { } int got = n; h.post(() -> { limiting = false; f.is(got); }); }, "limit").start(); }
    private File names() { return new File(app.getExternalFilesDir(null), "places.bin"); }
    /** The same search without internet; also the first word alone when the whole finds nothing. */
    private List<Place> offline(String q, Location l) { List<Place> r = new ArrayList<>(); if (!names().exists()) return r; double a = l == null ? Double.NaN : l.getLatitude(), o = l == null ? Double.NaN : l.getLongitude(); try { List<Atlas.Hit> f = Atlas.find(names(), q, a, o, 14); if (f.isEmpty()) for (String w : q.trim().split("[ ,]+")) if (w.length() > 3) { f = Atlas.find(names(), w, a, o, 10); break; } for (Atlas.Hit x : f) { Place p = new Place(x.name, x.where, x.lat, x.lon); boolean twin = false; for (Place e : r) twin |= e.name.equalsIgnoreCase(p.name) && apart(e, p) < 2500; if (!twin && r.size() < 5) r.add(p); } } catch (IOException e) { log("places: " + e); } return r; }
    /** Opens the roads ahead of need. */
    private void warm() { if (kept == null && file().exists()) new Thread(() -> { try { synchronized (Guide.class) { if (kept == null) kept = new Roads(file()); } } catch (IOException e) { log("roads: " + e); } }, "roads").start(); }
    private void follow() {
        if (route == null || here == null) return; long now = SystemClock.elapsedRealtime(); float v = here.hasSpeed() ? here.getSpeed() : Live.speed; int s = route.at(here.getLatitude(), here.getLongitude(), here.hasAccuracy() ? here.getAccuracy() : 10, v, here.hasBearing() ? here.getBearing() : Float.NaN, now);
        if (s == Route.ARRIVED && v < 14) { state = ARRIVED; box().edit().remove("going").apply(); log("arrived"); Live.Turn t = new Live.Turn(); t.way = Live.ARRIVE; t.metres = 0; t.say = "You have arrived"; t.road = to.name; Live.turn(t); h.postDelayed(() -> { if (state == ARRIVED) stop(); }, 12000); tell(); return; }
        if (s == Route.OFF) { if (!off) log("off the route"); off = true; } else if (s == Route.ON) off = false;
        fixAt = now; fixSpeed = v; if (here.hasAccuracy() && here.getAccuracy() > 28) poor = Math.min(8, poor + 1); else poor = Math.max(0, poor - 2); if (s == Route.ON) pace(now); steady = s == Route.ON;
        if (off) { speech.fresh(); Live.Turn t = new Live.Turn(); t.way = Live.UNKNOWN; t.say = asking || trouble.isEmpty() ? "Rerouting" : "No internet"; Live.turn(t); if (now - asked > again()) ask(true); return; }
        show(route.pos + v * (LATE + Math.min(3, Math.max(0, age(here)) / 1000f)), v, poor > 3);
        if (now - since > 5000) { since = now; tell(); }
    }
    /** Seconds still to go, by the service's free-flow figure. */
    int left() { return route == null ? 0 : !route.parts.isEmpty() ? real(route, route.pos) : Math.round(seconds * route.togo() / Math.max(1, route.length)); }
    @Override public void onStatusChanged(String p, int s, Bundle b) { } @Override public void onProviderEnabled(String p) { } @Override public void onProviderDisabled(String p) { }
}
