package com.altroz.nowplaying;

import android.content.Context;
import android.graphics.*;

/** Which colours a song uses: the light one for the sung line and the bar, the lifted one for small marks, and the rich one for cards. */
final class Look {
    private Look() { }
    static final int BG = 0xFF0E0D0F, CARD = 0xFF19191B, CHIP = 0xFF1A1A1C, FILL = 0xFF444446, GREY = 0xFF28282B;
    static final String INK = "ink", RICH = "rich";
    private static double part(int v) { double x = v / 255.0; return x <= .03928 ? x / 12.92 : Math.pow((x + .055) / 1.055, 2.4); }
    static double light(int c) { return .2126 * part(Color.red(c)) + .7152 * part(Color.green(c)) + .0722 * part(Color.blue(c)); }
    static int mix(int a, int b, float k) { return Color.rgb(Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * k), Math.round(Color.green(a) + (Color.green(b) - Color.green(a)) * k), Math.round(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * k)); }
    /** Lightens the cover's second colour until it reads clearly on a dark page. */
    static int lift(int accent) { return lift(accent, .33); }
    private static int lift(int accent, double to) { for (int i = 0; i < 30 && light(accent) < to; i++) accent = mix(accent, 0xFFFFFFFF, .08f); return accent; }
    /** The song's name and artist, in the same colour as the bar but light enough for what lies behind them: the page's dark shade, or the blurred cover. */
    static int name(int accent, int how, boolean blurred) { return how < 2 || accent == Base.PAPER ? ink(accent, how) : lift(accent, blurred ? .5 : .42); }
    /** The words stay close to white whatever the bar does, so they are the easiest thing on the page to read. */
    static int words(int accent, int how) { return ink(accent, Math.min(1, how)); }
    /** The song's light colour. 0 white, 1 white with a hint of the cover, 2 the cover's own colour. Grey covers always use white. */
    static int ink(int accent, int how) { return how == 0 || accent == Base.PAPER ? Bar.FILL : how == 1 ? mix(lift(accent), 0xFFFFFFFF, .66f) : lift(accent); }
    static int ink(Context c) { return Prefs.num(c, INK, 2); }
    static boolean rich(Context c) { return Prefs.num(c, RICH, 0) == 1; }
    /** The cover's liveliest colour, for cards. Skin tones count for little, so a face does not turn everything brown. */
    static int rich(Bitmap b) {
        if (b == null) return GREY; Bitmap one = Bitmap.createScaledBitmap(b, 24, 24, true); float[] h = new float[3], weight = new float[18], hue = new float[18], sat = new float[18]; float plain = 0;
        for (int i = 0; i < 576; i++) { Color.colorToHSV(one.getPixel(i % 24, i / 24), h); plain += h[1] * h[1] * h[2]; float w = h[1] * h[1] * h[1] * h[1] * h[2]; if (h[0] > 8 && h[0] < 46 && h[1] > .2f && h[2] < .72f) w *= .12f; int k = (int) (h[0] / 20) % 18; weight[k] += w; hue[k] += w * h[0]; sat[k] += w * h[1]; }
        int k = 0; for (int i = 1; i < 18; i++) if (weight[i] > weight[k]) k = i; if (plain < 9 || weight[k] <= 0) return GREY;
        float a = hue[k] / weight[k], s = Math.min(.78f, sat[k] / weight[k]); boolean blue = a > 185 && a < 265; return Color.HSVToColor(new float[]{a, blue ? s * .48f : s, blue ? .27f : a > 40 && a < 185 ? .3f : .44f});
    }
}
