package com.altroz.nowplaying;

import java.net.*;
import java.util.*;
import java.util.regex.*;

/** Reads what a maps link says. Plain Java, tested on its own. A starting point is never taken for the destination. */
class Share {
    /** Name, the rest of the address, latitude and longitude; the last two are null when the link has none. */ String name = "", where = ""; Double lat, lon;
    private static final Pattern PAIR = Pattern.compile("^\\s*(-?\\d{1,2}\\.\\d+)\\s*,\\s*(-?\\d{1,3}\\.\\d+)\\s*$"), PIN = Pattern.compile("!3d(-?\\d+\\.\\d+)!4d(-?\\d+\\.\\d+)"), VIEW = Pattern.compile("@(-?\\d+\\.\\d+),(-?\\d+\\.\\d+)");
    /** Only maps links are ever opened. */
    static boolean known(String u) { try { URI i = new URI(u); String h = i.getHost(), p = String.valueOf(i.getPath()); return "https".equals(i.getScheme()) && i.getUserInfo() == null && i.getPort() == -1 && h != null && (h.equals("maps.app.goo.gl") || h.equals("maps.google.com") || h.equals("goo.gl") && p.startsWith("/maps") || (h.equals("www.google.com") || h.equals("google.com") || h.equals("www.google.co.in")) && p.startsWith("/maps") || h.equals("maps.apple.com")); } catch (URISyntaxException e) { return false; } }
    /** The first web address in some shared words. */
    static String link(String s) { Matcher m = Pattern.compile("https://[^\\s\"<>]+").matcher(s == null ? "" : s); return m.find() ? m.group() : ""; }
    /** Null when the link names no destination. */
    static Share read(String u) {
        Map<String, String> q = new HashMap<>(); int i = u.indexOf('?'), f = u.indexOf('#', Math.max(0, i)); if (i >= 0) for (String s : u.substring(i + 1, f < 0 ? u.length() : f).split("&")) { int e = s.indexOf('='); if (e > 0) q.put(s.substring(0, e), plain(s.substring(e + 1))); } String path = i < 0 ? u : u.substring(0, i); Share r = new Share();
        String to = ""; for (String k : new String[]{"daddr", "destination", "q", "query", "address"}) if (to.isEmpty() && q.get(k) != null) to = q.get(k).trim(); int pl = path.indexOf("/place/"); if (to.isEmpty() && pl > 0) to = plain(path.substring(pl + 7).split("/")[0]); if (to.isEmpty() && path.contains("/dir/")) { String[] d = path.substring(path.indexOf("/dir/") + 5).split("/"); String last = ""; int n = 0; for (String s : d) { if (s.startsWith("@") || s.startsWith("data=")) break; last = s; n++; } if (n > 1) to = plain(last); }
        Matcher m = PAIR.matcher(to); if (m.matches()) { r.place(m); to = q.get("q") != null && !PAIR.matcher(q.get("q")).matches() ? q.get("q") : ""; } boolean trip = path.contains("/dir/") || q.containsKey("saddr"); if (r.lat == null && !trip) { m = PIN.matcher(u); if (m.find()) r.place(m); } if (r.lat == null && !trip) for (String k : new String[]{"ll", "coordinate"}) if (q.get(k) != null && (m = PAIR.matcher(q.get(k))).matches()) r.place(m); if (r.lat == null && !trip && pl > 0) { m = VIEW.matcher(path); if (m.find()) r.place(m); }
        int c = to.indexOf(','); r.name = (c < 0 ? to : to.substring(0, c)).trim(); r.where = c < 0 ? "" : to.substring(c + 1).trim(); return r.name.isEmpty() && r.lat == null ? null : r;
    }
    private void place(Matcher m) { double a = Double.parseDouble(m.group(1)), o = Double.parseDouble(m.group(2)); if (Math.abs(a) <= 90 && Math.abs(o) <= 180) { lat = a; lon = o; } }
    /** The same place with the position the phone looked up, unless the link has its own or the phone's makes no sense. */
    Share with(Double la, Double lo) { Share r = new Share(); r.name = name; r.where = where; r.lat = lat; r.lon = lon; if (lat == null && la != null && lo != null && Math.abs(la) <= 90 && Math.abs(lo) <= 180 && Math.abs(la) + Math.abs(lo) > .01 && Math.abs(la - lo) > 1e-6) { r.lat = la; r.lon = lo; } return r; }
    static String plain(String s) { try { return URLDecoder.decode(s, "UTF-8"); } catch (java.io.UnsupportedEncodingException | IllegalArgumentException e) { return s; } }
    /** What to look for when there is only an address: the name with its area, then the name, then the areas. */
    List<String> tries() { List<String> l = new ArrayList<>(); String[] p = where.split(","); String city = ""; for (String s : p) if (s.trim().length() > 2 && !s.matches(".*\\d{4,}.*") && !s.matches("(?i).*sector.*")) { if (!city.isEmpty()) break; city = s.trim(); } l.add(city.isEmpty() ? name : name + ", " + city); if (!l.contains(name)) l.add(name); return l; }
    /** Whether a search result really is the place asked for: its telling words must be there. */
    boolean same(String found) { String f = found.toLowerCase(Locale.ENGLISH); int all = 0, hit = 0; for (String w : name.toLowerCase(Locale.ENGLISH).split("[^\\p{L}\\p{N}]+")) { if (w.length() < 3 || "the and station railway metro road street east west north south entrance gate exit mall temple hotel restaurant hospital school".contains(w)) continue; all++; if (f.contains(w)) hit++; } return all > 0 && hit * 3 >= all * 2; }
}
