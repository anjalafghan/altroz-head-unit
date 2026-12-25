package com.altroz.nowplaying;

import java.util.*;

/** Keeps track of a song that is shown before the phone has said it is playing. Plain Java, so it can be tested on its own. */
class Guess {
    static final int NEWS = 0, RIGHT = 1, OLD = 2; static final long WAIT = 5000;
    private String now; private long at; private final Set<String> passed = new HashSet<>();
    static String key(String title, String artist) { return title.toLowerCase(Locale.ROOT).trim() + "|" + Covers.mainArtist(artist).toLowerCase(Locale.ROOT); }
    boolean open() { return now != null; }
    /** Shows "to" while the phone still reports "from". Several quick skips add up. */
    void make(String from, String to, long time) { passed.add(now == null ? from : now); passed.remove(to); now = to; at = time; }
    /** What to do with a report from the phone: RIGHT, it plays what was guessed; OLD, it has not caught up yet; NEWS, it plays something else. */
    int heard(String song, long time) { if (now == null) return NEWS; if (song.equals(now)) { drop(); return RIGHT; } if (time - at < WAIT && passed.contains(song)) return OLD; drop(); return NEWS; }
    void drop() { now = null; passed.clear(); }
}
