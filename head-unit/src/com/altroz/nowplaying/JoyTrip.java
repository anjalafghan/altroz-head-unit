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
    // Same one-rounding rule as Joy. The launcher estimates uncovered stretches at 14 km/L.
    long fuelPaise(int pricePaise) {
        if (pricePaise < 5000 || pricePaise > 20000) return -1;
        long units = fuel * 14000L + (metres - covered) * 10000L;
        return (units * pricePaise + 70000000L) / 140000000L;
    }
    String readout() {
        return String.format(Locale.ENGLISH, "Last completed drive. %.1f kilometres. %d active minutes. ",
                metres / 1000.0, Math.round(seconds / 60.0))
                + (covered == 0 ? "No fuel readings." : "Fuel readings covered "
                + (100 * covered / metres) + " percent of the distance.");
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
    static final int DONE = 0, LATER = 1, UNLINKED = 2;
    /** What an answer from Joy means for a drive sent by itself. One it finds wrong is not tried for ever. */
    static int after(int status) {
        return status == 204 || status == 400 || status == 422 ? DONE : status == 401 ? UNLINKED : LATER;
    }
    /** One of the phones that made the link is here. */
    static boolean together(java.util.Set<String> linked, java.util.Set<String> here) {
        for (String s : here) if (linked.contains(s)) return true;
        return false;
    }
    /** A Wi-Fi name as Android tells it, or null when it does not know. */
    static String wifi(String ssid) {
        return ssid == null || ssid.isEmpty() || ssid.equals("\"\"") || ssid.equals("<unknown ssid>") || ssid.equals("0x") ? null : ssid;
    }
    /** The key out of Joy's answer, or null. */
    static String key(String answer) {
        return answer != null && answer.trim().matches("\"[A-Za-z0-9_-]{43}\"") ? answer.trim().substring(1, 44) : null;
    }
    static String greeting(int hour) {
        if (hour < 4) return "Welcome";
        if (hour < 12) return "Good morning";
        return hour < 17 ? "Good afternoon" : "Good evening";
    }
    /** The song timeline rolls whenever the car stands still, by night and in rain too. */
    static boolean calm(boolean moving, boolean quiet) {
        return moving || quiet;
    }
}
