package com.altroz.nowplaying;

import android.content.*;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.util.Log;
import java.util.*;

/** Which app shows the way: Mappls with live traffic, Organic Maps from maps kept on the unit, Google Maps when the driver asks for it, or our own directions in the pill. */
class Way {
    static final int OWN = 0, MAPPLS = 1, ORGANIC = 2, GOOGLE = 3; static final String[] NAMES = {"Altroz", "Mappls", "Organic", "Google"}; static final String[] SAYS = {"Turns in the pill at the top", "Map, voice and live traffic", "Map and voice, works without internet. Tap Route to, then Start", "Map, voice and live traffic, but slow on this unit"};
    private static final String[][] APPS = {{}, {"com.mmi.maps"}, {"app.organicmaps", "app.organicmaps.web"}, {"com.google.android.apps.maps"}};

    static String app(Context c, int which) { for (String p : APPS[which]) try { c.getPackageManager().getPackageInfo(p, 0); if (c.getPackageManager().getLaunchIntentForPackage(p) != null) return p; } catch (PackageManager.NameNotFoundException e) { } return null; }
    static List<Integer> there(Context c) { List<Integer> l = new ArrayList<>(); for (int i : new int[]{MAPPLS, ORGANIC, GOOGLE}) if (app(c, i) != null) l.add(i); l.add(OWN); return l; }
    /** Ours, until the driver has started a trip in Mappls or Google Maps: then that one, as long as it is there and has internet. Never Organic Maps by itself: on the simulated unit it froze the whole screen after being left and opened again. */
    static int pick(int last, boolean there, boolean online) { return (last == MAPPLS || last == GOOGLE) && there && online ? last : OWN; }
    static int pick(Context c) { int last = Prefs.num(c, LAST, OWN); return pick(last, last > OWN && last < APPS.length && app(c, last) != null, Net.can()); }
    static final String LAST = "wayApp";
    /** The address that makes the app guide from where the car is. Organic Maps opens on the place and waits for Route to and Start: its route link insists on a fixed starting point, and its newer links do not work in the version of December 2026. */
    static String link(int which, String name, double lat, double lon) {
        String n = clean(name); switch (which) { case MAPPLS: return String.format(Locale.ENGLISH, "mappls://navigation?places=%.6f,%.6f,%s&isNav=true&mode=driving", lat, lon, n);
            case ORGANIC: return String.format(Locale.ENGLISH, "geo:0,0?q=%.6f,%.6f(%s)", lat, lon, n);
            case GOOGLE: return String.format(Locale.ENGLISH, "google.navigation:q=%.6f,%.6f&mode=d", lat, lon); default: return null; }
    }
    /** Commas and semicolons separate places in these links. */
    private static String clean(String s) { String n = s == null ? "" : s.replaceAll("[,;&=?#%+()]+", " ").replaceAll("\\s+", " ").trim(); if (n.isEmpty()) n = "Destination"; try { return java.net.URLEncoder.encode(n, "UTF-8").replace("+", "%20"); } catch (java.io.UnsupportedEncodingException e) { return "Destination"; } }
    static boolean go(Context c, int which, Guide.Place p) {
        String a = app(c, which), u = link(which, p.name, p.lat, p.lon); if (a == null || u == null) return false;
        return start(c, new Intent(Intent.ACTION_VIEW, Uri.parse(u)).setPackage(a), which);
    }
    /** Just opens the app, to look around on its map. */
    static boolean open(Context c, int which) { String a = app(c, which); return a != null && start(c, c.getPackageManager().getLaunchIntentForPackage(a), which); }
    private static boolean start(Context c, Intent i, int which) { try { c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); Log.i("NowPlaying", "directions: handed to " + NAMES[which]); return true; } catch (RuntimeException e) { Log.i("NowPlaying", "directions: " + NAMES[which] + " would not open, " + e.getClass().getSimpleName()); return false; } }
}
