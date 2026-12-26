package com.altroz.nowplaying;

/**
 * Music after Siri or a call. The phone starts its music again a moment before it lets go of the call link, and the unit's own Bluetooth software, still busy with that link, answers by
 * telling the phone to pause. So: music that starts around the end of the link and stops again within seconds was stopped by the unit, and is started once more. Music that never came back
 * by itself, as after "pause the music", is left alone.
 */
final class Regain {
    static final long WAIT = 700; private static final long NEAR = 1500, SHORT = 3500, LATE = 9000; private boolean open, on; private long closed = -1000000, began = -1000000, cut = -1; private int given;
    /** The call link opened or closed. */
    void link(boolean o, long now) { if (o == open) return; open = o; if (o) { cut = -1; given = 0; } else closed = now; }
    void playing(boolean p, long now) { if (p == on) return; on = p; if (p) { began = open || now - closed < NEAR ? now : -1000000; cut = -1; } else if (now - began < SHORT && given < 2) cut = now; }
    /** Someone pressed a button, so it was meant. */
    void hand() { cut = -1; began = -1000000; }
    /** How long until play should be pressed, or -1. */
    long due(long now) { return cut < 0 || open && now - cut > LATE ? -1 : open ? WAIT : Math.max(0, Math.max(closed, cut) + WAIT - now); }
    /** Now is the time: true once for each time the music was cut off. */
    boolean take(long now) { if (cut < 0 || open || on || now - cut > LATE || due(now) > 0) return false; cut = -1; began = now; given++; return true; }
}
