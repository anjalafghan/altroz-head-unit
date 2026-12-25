package com.altroz.nowplaying;

import android.Manifest;
import android.content.*;
import android.content.pm.PackageManager;
import android.location.*;
import android.os.*;
import android.util.Log;
import java.net.URLEncoder;
import java.util.*;
import org.json.*;

/** The unit's own directions. Finds places, asks once for a route, then follows it with the GPS alone and hands each turn to Live. Main thread only, except the downloads. */
class Guide implements LocationListener {
    static class Place { String name = "", where = ""; double lat, lon; Place() { } Place(String n, String w, double a, double o) { name = n; where = w; lat = a; lon = o; }
        JSONObject json() { try { return new JSONObject().put("n", name).put("w", where).put("a", lat).put("o", lon); } catch (JSONException e) { return new JSONObject(); } }
        static Place of(JSONObject j) { return j == null ? null : new Place(j.optString("n"), j.optString("w"), j.optDouble("a"), j.optDouble("o")); } }
    interface Found { void places(List<Place> l, String trouble); }
    static final int IDLE = 0, ASKING = 1, READY = 2, GOING = 3, ARRIVED = 4, FAILED = 5;
    /** A new route is asked for at most this often; the service is free and shared. */ private static final long PAUSE = 15000, KEEP = 3 * 3600000L;
    private static Guide me; private final Context app; private final Handler h = new Handler(Looper.getMainLooper()); private final LocationManager gps;
    int state = IDLE; Place to; Route route; int seconds; String trouble = ""; Location here; private boolean listening, asking, off; private long asked, since; private Runnable seen;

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
            if (l != null && r.size() > 2) r.subList(1, r.size()).sort((x, y) -> Float.compare(far(l, x), far(l, y))); while (r.size() > 5) r.remove(5);
            if (r.isEmpty()) bad = "Nothing found. Try the area or road name."; } catch (Exception e) { bad = "Couldn't search. Check the internet."; log("search: " + e.getClass().getSimpleName()); } String t = bad; h.post(() -> f.places(r, t)); }, "find").start();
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
        log("a place arrived" + (s.lat == null ? ", without its position" : "")); listen(true); if (s.lat != null) { Place at = new Place(s.name, s.where, s.lat, s.lon); if (!named || far(at) > ODD) { log("it needs a second look"); offered = new ArrayList<>(Collections.singletonList(at)); offer = named ? "That is far away. Is it right?" : "This place has no name. Is it right?"; show(); return; } boolean going = state == GOING; plan(at); if (!going) { sent = to; show(); } else if (done != null) done.run(); return; }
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
    private int tries; void plan(Place p) { boolean going = state == GOING; if (going) { asked = 0; Live.Turn t = new Live.Turn(); t.say = "New place"; t.road = p.name; Live.turn(t); route = null; off = false; } to = p; tries = 0; trouble = ""; listen(true); if (!going) { state = ASKING; route = null; } tell(); ask(true); }
    private void ask(boolean heading) {
        long now = SystemClock.elapsedRealtime(); if (asking || to == null) return; if (here == null) { trouble = "Waiting for the GPS"; tell(); return; } if (asked > 0 && now - asked < (state == GOING ? PAUSE : 1100)) { h.postDelayed(() -> { if (state == ASKING) ask(heading); }, 1200); return; }
        asking = true; asked = now; Place p = to; Location l = here; boolean aim = heading && l.hasBearing() && l.hasSpeed() && l.getSpeed() > 3;
        String u = String.format(Locale.ENGLISH, "https://routing.openstreetmap.de/routed-car/route/v1/driving/%.5f,%.5f;%.5f,%.5f?steps=true&overview=full&geometries=polyline6", l.getLongitude(), l.getLatitude(), p.lon, p.lat) + (aim ? "&bearings=" + Math.round(l.getBearing()) % 360 + ",50;" : "");
        new Thread(() -> { Route r = null; int s = 0; String bad = ""; try { byte[] b = Net.get(u, 3000000); JSONObject j = b == null ? null : new JSONObject(new String(b, "UTF-8")).getJSONArray("routes").getJSONObject(0); if (j == null) bad = "No road there"; else { r = read(j); s = (int) j.getDouble("duration"); } } catch (JSONException e) { bad = "No road there"; } catch (Exception e) { bad = "Couldn't get the route. Check the internet."; log("route: " + e.getClass().getSimpleName()); }
            Route got = r; int secs = s; String t = bad; h.post(() -> { asking = false; if (to != p) { if (to != null) ask(true); return; } if (got == null) { if (aim) { asked = 0; ask(false); return; } if (state == ASKING && !t.startsWith("No road") && ++tries < 3) { h.postDelayed(() -> { if (state == ASKING && to == p) ask(heading); }, 2000); return; } trouble = t; if (state != GOING) state = FAILED; tell(); return; }
                route = got; seconds = secs; trouble = ""; off = false; log("route of " + Math.round(got.length / 100) / 10f + " km, " + got.steps.size() + " turns"); if (state != GOING) state = READY; else follow(); tell(); if (state == READY && to == sent) { startsIn = 9; count(); } if (state == READY && resume) { resume = false; start(); } }); }, "route").start();
    }
    static Route read(JSONObject j) throws JSONException {
        double[][] g = Route.line(j.getString("geometry")); Route r = new Route(g[0], g[1]); JSONArray s = j.getJSONArray("legs").getJSONObject(0).getJSONArray("steps");
        for (int i = 0; i < s.length(); i++) { JSONObject x = s.getJSONObject(i), m = x.getJSONObject("maneuver"); JSONArray at = m.getJSONArray("location"); String n = x.optString("name"); r.add(m.getString("type"), m.optString("modifier"), m.optInt("exit"), n.isEmpty() ? x.optString("ref") : n, at.getDouble(1), at.getDouble(0)); } return r;
    }
    void start() { if (route == null || to == null) return; startsIn = 0; sent = null; state = GOING; off = false; remember(to); box().edit().putString("going", to.json().toString()).putLong("when", System.currentTimeMillis()).apply(); listen(true); if (here != null) follow(); tell(); }
    void stop() { sent = null; startsIn = 0; boolean shown = state == GOING || state == ARRIVED; state = IDLE; to = null; route = null; trouble = ""; resume = false; box().edit().remove("going").apply(); if (shown) Live.turn(null); listen(false); tell(); }
    private boolean resume;
    /** After the unit restarts on the way, carry on to the same place. */
    void restore() { if (state != IDLE || to != null) return; Place p = saved("going"); if (p == null) return; if (Math.abs(System.currentTimeMillis() - box().getLong("when", 0)) > KEEP) { box().edit().remove("going").apply(); return; } resume = true; plan(p); }

    // ---- on the way
    @Override public void onLocationChanged(Location l) {
        boolean first = here == null || !here.hasAccuracy(); here = l; if (state == GOING) follow(); else if (state == ASKING && !asking) ask(true); else if (first) tell();
        if (state == FAILED && resume && SystemClock.elapsedRealtime() - asked > PAUSE) { state = ASKING; ask(true); }
    }
    private void follow() {
        if (route == null || here == null) return; long now = SystemClock.elapsedRealtime(); float v = here.hasSpeed() ? here.getSpeed() : Live.speed; int s = route.at(here.getLatitude(), here.getLongitude(), here.hasAccuracy() ? here.getAccuracy() : 10, v, now);
        if (s == Route.ARRIVED && v < 14) { state = ARRIVED; box().edit().remove("going").apply(); log("arrived"); Live.Turn t = new Live.Turn(); t.way = Live.ARRIVE; t.metres = 0; t.say = "You have arrived"; t.road = to.name; Live.turn(t); h.postDelayed(() -> { if (state == ARRIVED) stop(); }, 12000); tell(); return; }
        if (s == Route.OFF) { if (!off) log("off the route"); off = true; } else if (s == Route.ON) off = false;
        if (off) { Live.Turn t = new Live.Turn(); t.way = Live.UNKNOWN; t.say = asking || trouble.isEmpty() ? "Rerouting" : "No internet"; Live.turn(t); if (now - asked > PAUSE) ask(true); return; }
        Route.Step n = route.next(); if (n == null) return; Live.Turn t = new Live.Turn(); t.way = n.way; t.metres = route.metres(n); t.say = n.way == Live.ARRIVE ? "Arrive" : n.say; t.road = n.way == Live.ARRIVE ? to.name : route.road(n); Live.turn(t);
        if (now - since > 5000) { since = now; tell(); }
    }
    /** Seconds still to go, by the service's free-flow figure. */
    int left() { return route == null ? 0 : Math.round(seconds * route.togo() / Math.max(1, route.length)); }
    @Override public void onStatusChanged(String p, int s, Bundle b) { } @Override public void onProviderEnabled(String p) { } @Override public void onProviderDisabled(String p) { }
}
