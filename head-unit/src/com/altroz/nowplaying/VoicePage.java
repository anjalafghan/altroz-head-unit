package com.altroz.nowplaying;

import android.content.Context;
import android.graphics.*;

/** Covers the screen while the phone's assistant listens. A tap anywhere stops it. */
class VoicePage extends Base {
    static final int STOP = 28; int state, accent = PAPER; boolean siri = true;
    VoicePage(Context c, Tap tap) { super(c, tap); setClickable(true); }
    @Override int find(float x, float y) { return STOP; }
    private void middle(Canvas c, String s, float y, float size, int color, Typeface f) { t.setTypeface(f); t.setTextSize(size); text(c, s, 512 - t.measureText(s) / 2, y, size, color, f, 900); }
    @Override protected void onDraw(Canvas c) {
        c.scale(getWidth() / 1024f, getHeight() / 600f); c.drawColor(0xF00C0B0D); boolean on = state == Voice.LISTENING; String who = siri ? "Siri" : "Your phone";
        p.setShader(null); p.setStyle(Paint.Style.FILL); p.setColor(on ? accent : 0xFF2A2A2D); c.drawCircle(512, 212, 66, p); Bar.icon(c, Bar.MIC, 512, 211, 3.4f, on ? Bar.INK : 0xB3FFFFFF);
        middle(c, on ? who + " is listening" : siri ? "Starting Siri" : "Asking your phone", 344, 36, -1, head); if (on) middle(c, siri ? "Say \u201CPlay\u201D, the song, then \u201Con Spotify\u201D" : "Say \u201CPlay\u201D and the song", 388, 23, 0xD9FFFFFF, body); middle(c, "Tap anywhere to stop", 520, 19, 0xA6FFFFFF, body);
    }
}
