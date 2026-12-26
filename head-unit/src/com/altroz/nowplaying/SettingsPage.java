package com.altroz.nowplaying;

import android.content.Context;
import android.graphics.*;

/** Large switches, the two colour choices, stored covers, and what is connected right now. */
class SettingsPage extends Browse {
    static final int TAB = 938, SWITCH = 940, INK = 950, RICH = 953, WIPE = 955, WORDS = 956;
    static final String[] KEYS = {Prefs.START, Prefs.RESUME, Prefs.AHEAD, Prefs.RECENT, Prefs.TURNS, Prefs.LYRICS, Prefs.NIGHT, Prefs.LOUD, Prefs.PLACES, Prefs.HELP};
    private static final String[] NAMES = {"Open when the car starts", "Carry on playing", "Load songs ahead", "Recent searches while driving", "Directions from phone", "Lyrics", "Dim at night", "Louder with speed", "Scenery by place", "Helpful car"}, NOTES = {"No tap needed", "If music was on when you parked", "The next ten, then your playlists", "One tap, no typing", "Shows the next turn on every page", "Off hides them for every song", "From sunset to sunrise", "Up to 3 steps, never past 24", "The home screen shows where you are", "A welcome, and a word when a break is due"};
    private static final int LEFT_ROWS = 5; boolean car; String phone = "", internet = "", spotify = "", helper = ""; long stored;
    SettingsPage(Context c, Tap tap, Screen from, Art art) { super(c, tap, from, art); }
    @Override int here() { return SETTINGS; }
    @Override void page(Canvas c) {
        big(c, "Settings", 28, 62, 38, -1, 500); for (int i = 0; i < 2; i++) { boolean me = car == (i == 1); float x = i == 0 ? 28 : 128; t.setTextScaleX(1.08f); text(c, i == 0 ? "Playing" : "Car", x, 108, 21, me ? -1 : 0x7AFFFFFF, bold, 200); t.setTextScaleX(1); if (me) Bar.piece(c, x, 114, i == 0 ? 76 : 36, 3, 1.5f, accent()); zone(TAB + i, x - 14, 78, i == 0 ? 100 : 78, 42); } title(c, "Look", 488, 108); Bar.piece(c, 24, 122, 446, 248, 22, Look.CARD); Bar.piece(c, 484, 122, 446, 248, 22, Look.CARD);
        for (int i = 0; i < KEYS.length; i++) { boolean left = i < LEFT_ROWS || i > 6; if (left && car != i > 6) continue; int row = i > 6 ? i - 7 : left ? i : i - LEFT_ROWS; if (KEYS[i].equals(Prefs.LYRICS)) { choice(c, "Lyrics", 122, new String[]{"Off", "Original", "A to Z"}, !Prefs.on(getContext(), Prefs.LYRICS) ? 0 : Prefs.on(getContext(), Prefs.ABC) ? 2 : 1, WORDS); continue; } float x = left ? 24 : 484, h = left ? 49.6f : 62, y = 122 + row * h; boolean on = Prefs.on(getContext(), KEYS[i]); if (pressed == SWITCH + i) Bar.piece(c, x + 6, y + 2, 434, h - 4, 15, 0x14FFFFFF);
            text(c, NAMES[i], x + 20, y + (left ? 22 : 27), left ? 19 : 20, -1, head, 330); text(c, NOTES[i], x + 20, y + (left ? 41 : 49), left ? 15.5f : 16, 0xA3FFFFFF, body, 330); float m = y + h / 2; Bar.piece(c, x + 364, m - 17, 62, 34, 17, on ? accent() : 0x2BFFFFFF); p.setStyle(Paint.Style.FILL); p.setColor(on ? Bar.INK : 0xFFC8C8CC); c.drawCircle(x + (on ? 409 : 381), m, 12.5f, p); zone(SWITCH + i, x, y, 446, h); if (left && row > 0) Bar.piece(c, 44, y - .5f, 406, 1, 0, 0x17FFFFFF); }
        for (int i = 0; i < 3; i++) Bar.piece(c, 504, 183.5f + i * 62, 406, 1, 0, 0x17FFFFFF);
        choice(c, "Song colour", 246, new String[]{"White", "Soft", "Full"}, Look.ink(getContext()), INK); choice(c, "Page colour", 308, new String[]{"Dark", "Rich"}, Look.rich(getContext()) ? 1 : 0, RICH);

        title(c, "Saved covers and lyrics", 28, 408); Bar.piece(c, 24, 422, 446, 84, 22, Look.CARD); String mb = (stored + 524288 >> 20) + " MB"; t.setTextScaleX(1.2f); float w = wide(mb, 23, heavy); t.setTextScaleX(1); big(c, mb, 44, 456, 23, -1, 200); text(c, "of " + Covers.LIMIT_MB + " MB", 54 + w, 456, 17, 0xA3FFFFFF, body, 140); Bar.piece(c, 44, 474, 280, 10, 5, 0x21FFFFFF); float f = Math.min(1, stored / (float) ((long) Covers.LIMIT_MB << 20)); if (f > 0) Bar.piece(c, 44, 474, Math.max(10, 280 * f), 10, 5, accent());
        Bar.piece(c, 356, 440, 96, 48, 24, pressed == WIPE ? 0x40FFFFFF : 0x21FFFFFF); middle(c, "Clear", 404, 470.5f, 18.5f, -1, bold, 90); zone(WIPE, 346, 426, 118, 76);
        title(c, "Connected", 488, 408); Bar.piece(c, 484, 422, 446, 84, 22, Look.CARD); String[] a = {"Phone", "Internet", from.guest ? "Helper app" : "Spotify"}, b = {phone, internet, from.guest ? helper : spotify}; float[] x = {504, 658, 796};
        for (int i = 0; i < 3; i++) { text(c, a[i], x[i], 454, 16.5f, 0xA3FFFFFF, body, 120); boolean good = b[i].equals("Your phone") || b[i].equals("Through phone") || b[i].equals("Working") || b[i].equals("Bluetooth") || b[i].equals("Wi-Fi") || b[i].equals("Connected"); p.setStyle(Paint.Style.FILL); p.setColor(good ? 0xFF7ED39E : 0xFFE8B36A); c.drawCircle(x[i] + 5, 477, 5, p); text(c, b[i], x[i] + 17, 483, 18, -1, head, i == 2 ? 112 : 116); }
    }
    private void choice(Canvas c, String s, float y, String[] names, int on, int id) {
        text(c, s, 504, y + 38, 20, -1, head, 200); float w = 84, x = 910 - names.length * w; Bar.piece(c, x, y + 11, names.length * w, 40, 20, 0x1AFFFFFF);
        for (int i = 0; i < names.length; i++) { if (i == on) Bar.piece(c, x + i * w, y + 11, w, 40, 20, Bar.FILL); middle(c, names[i], x + i * w + w / 2, y + 37.5f, 17.5f, i == on ? Bar.INK : 0xADFFFFFF, bold, w); zone(id + i, x + i * w, y, w, 62); }
    }
}
