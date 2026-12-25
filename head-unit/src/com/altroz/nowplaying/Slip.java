package com.altroz.nowplaying;

import android.graphics.Bitmap;

/** Everything one row shows, gathered on the main thread, so the painter never looks at the page itself. */
final class Slip {
    static final int SONG = 0, TRACK = 1, TILES = 2;
    final int kind; final Spotify.Item[] items; final String[] under; final Bitmap[] art; int number, accent; float x, x1; /** This is the song that plays; is it running. */ boolean on, playing; /** Has the three dots. */ boolean more; /** Its covers were not asked for, because the list was rushing past. */ boolean waits;
    Slip(int kind, int n) { this.kind = kind; items = new Spotify.Item[n]; under = new String[n]; art = new Bitmap[n]; }
    boolean has(int id) { id &= ~Browse.MORE; for (Spotify.Item i : items) if (i.key == id) return true; return false; }
    /** True when a picture painted from o still shows this. A cover that was let go to save memory is still in that picture. */
    boolean same(Slip o) {
        if (kind != o.kind || items.length != o.items.length || number != o.number || more != o.more || on != o.on || x != o.x || x1 != o.x1 || on && (playing != o.playing || accent != o.accent)) return false;
        for (int i = 0; i < items.length; i++) if (items[i] != o.items[i] || !String.valueOf(under[i]).equals(String.valueOf(o.under[i])) || art[i] != null && art[i] != o.art[i]) return false; return true;
    }
}
