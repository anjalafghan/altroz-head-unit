package com.altroz.nowplaying;

import java.util.*;
import java.util.regex.*;

/** Reads a map app's words. English and Hindi, in any order, since each phone words it differently. Plain Java, so it can be tested on its own. */
class Turns {
    private static final Pattern FAR = Pattern.compile("(?<![\\d:.,])(\\d{1,4}(?:[.,]\\d{1,3})?)\\s?(km|kilomet(?:er|re)s?|m|met(?:er|re)s?|mi|miles?|ft|feet|yd|yards?|कि\\.?\\s?मी\\.?|किलोमीटर|मी\\.?|मीटर)(?![\\p{L}\\p{M}])", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern TRIP = Pattern.compile("(?i)\\bETA\\b|\\barriv(?:e|al)\\s+(?:at\\s+)?\\d|\\b\\d+\\s?(?:min|mins|hr|hrs|h)\\b|मिनट|घंट"), ONTO = Pattern.compile("(?i)\\b(?:onto|on to|towards?|into)\\s+(.{2,60})$"), ON = Pattern.compile("(?i)\\bon\\s+(?!the (?:left|right))(.{2,60})$");
    /** Metres in the text, or -1. The total trip line (minutes and arrival time) never counts. */
    static int metres(String s) {
        if (s == null || TRIP.matcher(s).find()) return -1; Matcher m = FAR.matcher(s); if (!m.find()) return -1; double v; try { v = Double.parseDouble(m.group(1).replace(',', '.')); } catch (NumberFormatException e) { return -1; } String u = m.group(2).toLowerCase(Locale.ROOT);
        double k = u.startsWith("km") || u.startsWith("kilo") || u.startsWith("कि") ? 1000 : u.equals("mi") || u.startsWith("mile") ? 1609 : u.equals("ft") || u.equals("feet") ? .3048 : u.startsWith("y") ? .9144 : 1; return (int) Math.round(v * k);
    }
    static int way(String s) {
        if (s == null) return Live.UNKNOWN; String t = s.toLowerCase(Locale.ROOT); boolean l = has(t, "left") || t.contains("बाएं") || t.contains("बाएँ") || t.contains("बायें") || t.contains("बाईं"), r = has(t, "right") || t.contains("दाएं") || t.contains("दाएँ") || t.contains("दायें") || t.contains("दाईं");
        if (t.contains("roundabout") || t.contains("rotary") || t.contains("traffic circle") || t.contains("गोल चक्कर") || t.matches(".*\\b\\d(?:st|nd|rd|th) exit\\b.*")) return Live.ROUND; if (t.contains("u-turn") || t.contains("u turn") || t.contains("यू-टर्न") || t.contains("यू टर्न")) return Live.UTURN;
        if (t.contains("arriv") || t.contains("destination") || t.contains("मंज़िल") || t.contains("गंतव्य")) return Live.ARRIVE; boolean soft = t.contains("slight") || t.contains("keep") || t.contains("bear") || t.contains("fork") || t.contains("merge") || t.contains("exit") || t.contains("ramp") || t.contains("हल्का"), hard = t.contains("sharp") || t.contains("तीखा");
        if (l != r) return l ? hard ? Live.SHARP_LEFT : soft ? Live.SLIGHT_LEFT : Live.LEFT : hard ? Live.SHARP_RIGHT : soft ? Live.SLIGHT_RIGHT : Live.RIGHT;
        return t.contains("straight") || t.contains("continue") || has(t, "head") || t.contains("सीधे") ? Live.STRAIGHT : Live.UNKNOWN;
    }
    private static boolean has(String t, String w) { return Pattern.compile("(?<!\\p{L})" + w + "(?!\\p{L})").matcher(t).find(); }
    static String words(int way) { return new String[]{"Next turn", "Straight on", "Turn left", "Turn right", "Keep left", "Keep right", "Sharp left", "Sharp right", "Make a U-turn", "Roundabout", "Arriving"}[way]; }

    /** Puts a turn together from every line of a notification; null when nothing in it is a direction. */
    static Live.Turn read(String... lines) {
        Live.Turn t = new Live.Turn(); List<String> all = new ArrayList<>(); for (String s : lines) if (s != null) for (String p : TRIP.matcher(s).find() && way(s) == Live.UNKNOWN ? new String[0] : s.replaceAll("[\\u00A0\\u202F\\u2007\\u2009]", " ").split("[\\n\\u00B7\\u2022|]|\\s[-–—]\\s")) { p = p.replaceAll("[\\u200E\\u200F\\u202A-\\u202E\\u2066-\\u2069]", "").trim(); if (!p.isEmpty() && !all.contains(p)) all.add(p); }
        for (String p : all) {
            if (TRIP.matcher(p).find()) continue; int m = metres(p), w = way(p); if (m >= 0 && t.metres < 0) t.metres = m; if (w != Live.UNKNOWN && t.way == Live.UNKNOWN) t.way = w;
            String rest = FAR.matcher(p).replaceAll("").replaceAll("(?i)^\\s*(?:in|then|after)\\b[ ,]*", "").replaceAll("(?i)[ ,]*\\bin\\s*$", "").replaceAll("^[\\s,.:-]+|[\\s,.:-]+$", ""); if (rest.isEmpty() || rest.matches("\\d{1,2}[:.]\\d{2}(\\s?[AaPp][Mm])?")) continue;
            if (w != Live.UNKNOWN) { Matcher o = ONTO.matcher(rest), on = ON.matcher(rest); if (t.road.isEmpty()) t.road = o.find() ? o.group(1).trim() : on.find() ? on.group(1).trim() : ""; Matcher x = Pattern.compile("(?i)(\\d(?:st|nd|rd|th)) exit").matcher(rest); t.say = w == Live.ROUND && x.find() ? "Take the " + x.group(1).toLowerCase(Locale.ROOT) + " exit" : words(w); }
            else if (t.road.isEmpty() && !rest.matches("(?i)(google )?maps|navigat.*|re-?rout.*|exit navigation|.*नेविगेशन.*")) t.road = rest.replaceAll("(?i)^towards?\\s+", "");
        }
        if (t.say.isEmpty()) t.say = words(t.way); return t.metres < 0 && t.way == Live.UNKNOWN ? null : t;
    }
}
