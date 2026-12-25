package com.altroz.nowplaying;

import android.content.*;
import android.location.Location;
import android.os.*;
import java.util.*;
import org.json.*;

/** Live weather, rain on the way and air quality from open-meteo.com, through whatever internet the phone shares. Only a rough place (about 11 km) is sent. */
class Weather {
    static String degrees = "", words = "", detail = ""; static float wind = 5, rain; static boolean storm; /** Minutes until rain, 0 when none is due within the hour. */ static int soon; /** The air in a word or two, or empty. */ static String air = ""; static int airColor;
    private static long at = -3600000, airAt = -3600000, due; private static boolean busy, loaded; private static double lat, lon;
    /** Asks at most every 15 minutes, for the air every 40; retries after 2 when there was no internet. The last answer is kept for two hours, so it shows straight after starting. */
    static void ask(Context c, Location l, Runnable done) {
        SharedPreferences p = Prefs.of(c); if (!loaded) { loaded = true; if (System.currentTimeMillis() - p.getLong("wxAt", 0) < 7200000L) try { read(new JSONObject(p.getString("wx", ""))); breathe(p.getFloat("pm", -1)); done.run(); } catch (JSONException e) { } }
        if (due > 0) { int was = soon; soon = left(); if (soon != was) done.run(); }
        long now = SystemClock.elapsedRealtime(); if (l != null && !busy && lat != 0 && Math.abs(l.getLatitude() - lat) + Math.abs(l.getLongitude() - lon) > .4) { at = airAt = -3600000; lat = 0; } if (l == null || busy || now - at < 900000 || !Net.can()) return; busy = true; at = now - 780000; lat = l.getLatitude(); lon = l.getLongitude(); boolean alsoAir = now - airAt > 2400000;
        String where = String.format(Locale.US, "?latitude=%.1f&longitude=%.1f&timeformat=unixtime&", l.getLatitude(), l.getLongitude());
        new Thread(() -> { JSONObject got = null; float pm = -1;
            try { byte[] b = Net.get("https://api.open-meteo.com/v1/forecast" + where + "current=temperature_2m,weather_code,precipitation,wind_speed_10m,wind_direction_10m,wind_gusts_10m&minutely_15=precipitation&forecast_minutely_15=6", 65536); if (b != null) got = new JSONObject(new String(b, "UTF-8")); } catch (Exception e) { }
            if (got != null && alsoAir) try { byte[] b = Net.get("https://air-quality-api.open-meteo.com/v1/air-quality" + where + "current=pm2_5", 65536); if (b != null) pm = (float) new JSONObject(new String(b, "UTF-8")).getJSONObject("current").optDouble("pm2_5", -1); } catch (Exception e) { }
            JSONObject o = got; float dust = pm; new Handler(Looper.getMainLooper()).post(() -> { busy = false; if (o == null) return; try { read(o); at = SystemClock.elapsedRealtime(); SharedPreferences.Editor e = p.edit().putString("wx", o.toString()).putLong("wxAt", System.currentTimeMillis()); if (dust >= 0) { airAt = at; breathe(dust); e.putFloat("pm", dust); } e.apply(); done.run(); } catch (JSONException e) { } }); }, "weather").start();
    }
    private static void read(JSONObject all) throws JSONException {
        JSONObject o = all.getJSONObject("current"); int k = o.getInt("weather_code"); float mm = (float) o.optDouble("precipitation", 0), v = (float) o.optDouble("wind_speed_10m", 5), g = (float) o.optDouble("wind_gusts_10m", v); String[] n = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
        degrees = Math.round(o.getDouble("temperature_2m")) + "°"; storm = k >= 95; wind = Math.max(v, g * .7f); rain = level(k, mm); words = name(k); if (rain == 0 && v > 28 && k <= 3) words = "Windy";
        detail = "Wind " + Math.round(v) + " km/h " + n[(int) Math.round(o.optDouble("wind_direction_10m", 0) / 45) & 7] + (mm > 0 ? String.format(Locale.US, "  ·  %.1f mm rain", mm) : "");
        due = 0; JSONObject q = all.optJSONObject("minutely_15"); JSONArray t = q == null ? null : q.optJSONArray("time"), r = q == null ? null : q.optJSONArray("precipitation"); if (rain == 0 && t != null && r != null) for (int i = 0; i < t.length() && i < r.length(); i++) if (r.optDouble(i, 0) >= .1) { due = t.optLong(i) * 1000; break; } soon = left();
    }
    /** Minutes to the rain, in fives; 0 when it is more than an hour off or the time has long passed. */
    private static int left() { if (due <= 0) return 0; long m = (due - System.currentTimeMillis()) / 60000; return m > 60 || m < -15 ? 0 : Math.max(5, Math.round(m / 5f) * 5); }
    /** India's own bands for fine dust. */
    private static void breathe(float pm) { if (pm < 0) return; String[] n = {"good", "fair", "moderate", "poor", "very poor", "severe"}; int[] top = {30, 60, 90, 120, 250}, col = {0xFF7ED67E, 0xFFB9DC6A, 0xFFFFD45E, 0xFFFF9F45, 0xFFFF6B5E, 0xFFFF5A5A}; int i = 0; while (i < 5 && pm > top[i]) i++; air = "Air " + n[i]; airColor = col[i]; }
    /** How hard it rains on screen, 0 to 1. */
    static float level(int k, float mm) { float a = k >= 95 ? 1 : k == 82 || k == 65 || k == 67 ? .95f : k == 81 || k == 63 ? .7f : k == 80 || k == 61 || k == 66 ? .5f : k >= 51 && k <= 57 ? .25f : 0; return a == 0 && mm < .1f ? 0 : Math.max(a, Math.min(1, .2f + mm * .13f)); }
    static String name(int c) { return c == 0 ? "Clear" : c <= 2 ? "Partly cloudy" : c == 3 ? "Cloudy" : c <= 48 ? "Fog" : c <= 57 ? "Drizzle" : c <= 67 ? "Rain" : c <= 77 ? "Snow" : c <= 82 ? "Showers" : "Thunderstorm"; }
}
