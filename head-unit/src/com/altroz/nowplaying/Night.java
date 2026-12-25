package com.altroz.nowplaying;

import android.location.Location;
import java.util.*;

/** Whether the sun is down here now, worked out from the date and place, so no internet is needed. */
class Night {
    /** Which scene fits the sun right now: dawn, day, dusk or night. */
    static String scene(Location l, long ms) {
        double[] s = sun(l, ms); double from = s[0], half = s[1]; if (half <= 0) return "night"; if (from < -half - 35 || from > half + 32) return "night"; return from < -half + 75 ? "dawn" : from > half - 75 ? "dusk" : "day";
    }
    /** Minutes from the sun's highest point, and minutes from there to sunset. */
    private static double[] sun(Location l, long ms) {
        double lat = Math.toRadians(l == null ? 20.6 : l.getLatitude()), lon = l == null ? 78.9 : l.getLongitude(); Calendar u = Calendar.getInstance(TimeZone.getTimeZone("UTC")); u.setTimeInMillis(ms); int day = u.get(Calendar.DAY_OF_YEAR);
        double tilt = Math.toRadians(-23.44) * Math.cos(2 * Math.PI / 365 * (day + 10)), b = 2 * Math.PI * (day - 81) / 364, late = 9.87 * Math.sin(2 * b) - 7.53 * Math.cos(b) - 1.5 * Math.sin(b), x = -Math.tan(lat) * Math.tan(tilt);
        double noon = 720 - 4 * lon - late, half = x <= -1 ? 1000 : x >= 1 ? 0 : 4 * Math.toDegrees(Math.acos(x)), time = u.get(Calendar.HOUR_OF_DAY) * 60 + u.get(Calendar.MINUTE); return new double[]{((time - noon) % 1440 + 2160) % 1440 - 720, half};
    }
    static boolean now(Location l, long ms) {
        double lat = Math.toRadians(l == null ? 20.6 : l.getLatitude()), lon = l == null ? 78.9 : l.getLongitude();
        Calendar u = Calendar.getInstance(TimeZone.getTimeZone("UTC")); u.setTimeInMillis(ms); int day = u.get(Calendar.DAY_OF_YEAR);
        double tilt = Math.toRadians(-23.44) * Math.cos(2 * Math.PI / 365 * (day + 10)), b = 2 * Math.PI * (day - 81) / 364, late = 9.87 * Math.sin(2 * b) - 7.53 * Math.cos(b) - 1.5 * Math.sin(b);
        double x = -Math.tan(lat) * Math.tan(tilt); if (x <= -1) return false; if (x >= 1) return true;
        double noon = 720 - 4 * lon - late, half = 4 * Math.toDegrees(Math.acos(x)), time = u.get(Calendar.HOUR_OF_DAY) * 60 + u.get(Calendar.MINUTE);
        double from = ((time - noon) % 1440 + 2160) % 1440 - 720; return Math.abs(from) > half + 10;
    }
}
