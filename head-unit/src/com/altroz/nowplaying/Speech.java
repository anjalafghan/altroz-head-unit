package com.altroz.nowplaying;

/** Decides what to say about a turn, and when: once well before it, and once at it. Plain Java, tested on its own. */
class Speech {
    private float at = -1; private boolean far, near;
    void fresh() { at = -1; far = near = false; }
    /** The words for this moment, or null. Mark: where on the route the turn is; metres to it; metres a second. */
    String next(float mark, int metres, float speed, String say, String road, boolean arrive) {
        if (Math.abs(mark - at) > 15) { at = mark; far = near = false; } if (metres < 0 || speed < 1) return null; float s = metres / speed; String what = arrive ? "you will arrive" : low(say);
        if (!near && (metres <= 35 || s <= 5)) { near = far = true; return arrive ? null : up(what); }
        if (!far && s <= 26 && metres > 90) { far = true; return "In " + round(metres) + " metres, " + what + (arrive || road.isEmpty() || road.length() > 34 ? "" : road.startsWith("then ") ? ", " + road : " onto " + road.replace(", then", ". Then")); }
        return null;
    }
    static int round(int m) { return m < 100 ? Math.max(10, Math.round(m / 10f) * 10) : m < 1000 ? Math.round(m / 50f) * 50 : Math.round(m / 100f) * 100; }
    private static String low(String s) { return s.isEmpty() ? s : Character.toLowerCase(s.charAt(0)) + s.substring(1).replace("U-turn", "U turn"); } private static String up(String s) { return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1); }
}
