package com.altroz.nowplaying;

import android.content.Context;
import android.graphics.*;
import java.util.*;

/** The music home: today's mix, what is playing, three quick lists and the user's playlists. */
class HomePage extends Browse {
    static final int MIX = CARD + 1, LIKED = CARD + 2, TOP = CARD + 3, PAST = CARD + 4, NOW = 4;
    String name = "", message = "Loading"; List<Spotify.Item> mix = new ArrayList<>(), top = new ArrayList<>(), lists = new ArrayList<>(); int year = Calendar.getInstance().get(Calendar.YEAR) - 10; private final Calendar now = Calendar.getInstance(); private int day = -1; private String date = ""; private int tone = Look.GREY; private RadialGradient glow, shade;
    HomePage(Context c, Tap tap, Screen from, Art art) { super(c, tap, from, art); keep(0, 0, 936, 98); keep(20, 98, 474, 260); keep(480, 98, 934, 260); keep(20, 266, 934, 346); keep(0, 348, 936, 514); }
    @Override int here() { return HOME; }
    static String greeting(int hour) { return hour < 4 ? "Good night" : hour < 12 ? "Good morning" : hour < 17 ? "Good afternoon" : "Good evening"; }
    /** Everything is in the kept pieces. */
    @Override void page(Canvas c) { }
    @Override void piece(Canvas c, int id) { if (id == 0) hello(c); else if (id == 1) mix(c); else if (id == 2) playing(c); else if (id == 3) quick(c); else lists(c); }
    private void hello(Canvas c) {
        now.setTimeInMillis(System.currentTimeMillis()); if (now.get(Calendar.DAY_OF_YEAR) != day) { day = now.get(Calendar.DAY_OF_YEAR); date = String.format(Locale.ENGLISH, "%tA, %<te %<tB", now); } text(c, date, 28, 40, 18, 0xA0FFFFFF, body, 500); String hi = greeting(now.get(Calendar.HOUR_OF_DAY)); fit(c, name.isEmpty() ? hi : hi + ", " + name, 28, 80, 36, 26, 880);
    }
    private void mix(Canvas c) {
        Bar.piece(c, 24, 100, 446, 156, 22, pressed == MIX ? Bar.lit(Look.CARD) : Look.CARD); text(c, "New every morning", 46, 134, 16, 0xA0FFFFFF, body, 220); big(c, "Your mix", 46, 165, 27, -1, 230); zone(MIX, 24, 100, 446, 156);
        List<Spotify.Item> fan = new ArrayList<>(); Set<String> had = new HashSet<>(); for (Spotify.Item i : mix) if (i.image != null && fan.size() < 3 && had.add(i.image)) fan.add(i); float[][] at = {{314, 180, -11}, {358, 168, 4}, {396, 174, -3}};
        for (int i = 0; i < fan.size(); i++) { c.save(); c.translate(at[i][0], at[i][1]); c.rotate(at[i][2]); for (int k = 3; k > 0; k--) Bar.piece(c, -52 - k * 2, -50 - k * 2, 104 + k * 4, 104 + k * 4, 6 + k * 2, 0x1A000000); picture(c, fan.get(i), -52, -52, 104); c.restore(); }
        if (mix.isEmpty()) text(c, message, 46, 218, 17, 0xA0FFFFFF, body, 400); else pill(c, START, "Play", Bar.PLAY, true, 46, 186, 50);
    }
    private void playing(Canvas c) {
        if (from.tone != tone || glow == null) { tone = from.tone; int far = tone & 0xFFFFFF; glow = new RadialGradient(940, 92, 330, new int[]{Look.mix(tone, 0xFFFFFFFF, .12f), 0xD9000000 | far, far}, new float[]{0, .45f, 1}, Shader.TileMode.CLAMP); shade = new RadialGradient(850, 280, 120, new int[]{0xF20E0A0C, 0xCC0E0A0C, 0x000E0A0C}, new float[]{0, .65f, 1}, Shader.TileMode.CLAMP); }
        Bar.piece(c, 484, 100, 446, 156, 22, Look.CARD); p.setStyle(Paint.Style.FILL); p.setColor(-1); r.set(484, 100, 930, 256); p.setShader(glow); c.drawRoundRect(r, 22, 22, p); p.setShader(shade); c.drawRoundRect(r, 22, 22, p); p.setShader(null); boolean has = !from.title.isEmpty(); zone(LYRICS, 484, 100, 446, 156);
        waves(c, 517, 128, accent()); text(c, from.playing ? "Playing now" : has ? "Paused" : "Nothing playing", 537, 134, 16, accent(), head, 220); fit(c, has ? from.title : "Play a song on your phone", 506, 165, 27, 19, 400); if (has) { float x = pill(c, Screen.PLAY, from.playing ? "Pause" : "Play", from.playing ? Bar.PAUSE : Bar.PLAY, true, 506, 186, 50); round(c, Screen.NEXT, Bar.NEXT, x, 186, 50, -1); }
    }
    private void quick(Canvas c) {
        card(c, 0, LIKED, null, Bar.LOVE, "Liked songs", "All of them"); card(c, 1, TOP, top.isEmpty() ? null : top.get(0), Bar.CHART, "Most played", "This month"); card(c, 2, PAST, null, Bar.CLOCK, "Back to " + year, "Songs you liked then");
    }
    private void lists(Canvas c) {
        text(c, "Your playlists", 28, 370, 21, -1, head, 400); if (lists.isEmpty()) note(c, message, 28, 410, 800); for (int i = 0; i < Math.min(6, lists.size()); i++) { Spotify.Item a = lists.get(i); float x = 28 + i * 151; if (pressed == a.key) Bar.piece(c, x - 6, 376, 149, 136, 18, 0x1FFFFFFF); picture(c, a, x, 382, 137, 98, 14); text(c, a.title, x, 503, 17, -1, head, 137); zone(a, x - 6, 376, 150, 136); }
    }
    private void picture(Canvas c, Spotify.Item i, float x, float y, float size) { picture(c, i, x, y, size, size, 6); }
    private void picture(Canvas c, Spotify.Item i, float x, float y, float w, float h, float round) { Bar.piece(c, x, y, w, h, round, 0xFF2A2A2D); pic(c, i, x, y, w, h, round); }
    private void card(Canvas c, int n, int id, Spotify.Item i, int mark, String a, String b) {
        float x = 24 + n * 304; Bar.piece(c, x, 270, 298, 70, 18, pressed == id ? Bar.lit(Look.CARD) : Look.CARD); if (i != null) pic(c, i, x + 8, 278, 54, 54, 11); else { int ink = Look.ink(from.accent, 2); Bar.piece(c, x + 8, 278, 54, 54, 11, ink); Bar.icon(c, mark, x + 35, 305, 1.6f, Bar.INK); }
        text(c, a, x + 76, 301, 19, -1, head, 162); text(c, b, x + 76, 324, 15.5f, 0xA0FFFFFF, body, 164); Bar.piece(c, x + 246, 285, 40, 40, 20, pressed == id + NOW ? 0x59FFFFFF : 0x1FFFFFFF); Bar.icon(c, Bar.PLAY, x + 266, 305, .85f, -1); zone(id, x, 266, 298, 78); zone(id + NOW, x + 232, 266, 66, 78);
    }
}
