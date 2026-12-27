package com.altroz.nowplaying;

import java.math.BigDecimal;
import java.util.Locale;

/** A completed trip. Never copy arbitrary file text into the network payload. */
final class JoyTrip {
    final long started, seconds, metres, fuel, covered;
    private JoyTrip(String[] f) {
        started = Long.parseLong(f[0]);
        seconds = Long.parseLong(f[1]);
        metres = new BigDecimal(f[2]).movePointRight(3).longValueExact();
        fuel = new BigDecimal(f[3]).movePointRight(4).longValueExact();
        covered = Long.parseLong(f[4]);
    }
    static JoyTrip parse(String line) {
        if (line == null || line.length() > 128) return null;
        String[] f = line.split(",", -1);
        if (f.length != 7 || !f[0].matches("[0-9]{13}") || !f[1].matches("[0-9]{1,6}")
                || !f[2].matches("[0-9]{1,5}[.][0-9]{3}") || !f[3].matches("[0-9]{1,4}[.][0-9]{4}")
                || !f[4].matches("[0-9]{1,8}")) return null;
        JoyTrip t = new JoyTrip(f);
        if (t.metres < 500 || t.metres > 10000000 || t.covered > t.metres || t.seconds > 604800
                || t.started < 1577836800000L || t.fuel > 10000000 || (t.covered == 0 && t.fuel > 0)) return null;
        return t;
    }
    String localCopy() {
        return String.format(Locale.ROOT, "%d,%d,%.3f,%.4f,%d,0,-1%n", started, seconds,
                BigDecimal.valueOf(metres, 3), BigDecimal.valueOf(fuel, 4), covered);
    }
    String payload() {
        return "{\"started_ms\":" + started + ",\"distance_m\":" + metres + ",\"active_s\":" + seconds
                + ",\"covered_m\":" + covered + ",\"fuel_tenth_ml\":" + fuel + "}";
    }
    /** A stationary fix is only a UI interlock. It cannot determine that the car is parked. */
    static final class Stop {
        private long first, last;
        boolean accept(long now, long at, float speed, float accuracy) {
            if (!(speed >= 0 && speed < .5f && accuracy >= 0 && accuracy <= 30)
                    || at <= last || at > now || now - at >= 3000 || (last > 0 && at - last >= 3000)) {
                first = last = 0;
                return false;
            }
            if (first == 0) first = at;
            last = at;
            return true;
        }
        boolean ready(long now) {
            return last - first >= 5000 && now >= last && now - last < 3000;
        }
    }
    static String greeting(int hour) {
        if (hour < 4) return "Welcome";
        if (hour < 12) return "Good morning";
        return hour < 17 ? "Good afternoon" : "Good evening";
    }
    static boolean calm(boolean moving, boolean night, float rain, boolean quiet) {
        return moving || night || rain >= .2f || quiet;
    }
}
