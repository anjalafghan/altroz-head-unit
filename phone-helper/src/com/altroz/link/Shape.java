package com.altroz.link;

/** Works out from an arrow's picture which side it turns to. Plain Java, so it can be tested on its own. */
class Shape {
    /** How solid each dot is, 0 to 255, from a picture's colours. Handles a clear background and a plain coloured one. */
    static int[] mask(int[] px, int w, int h) {
        int clear = 0; for (int p : px) if (p >>> 24 < 40) clear++; int[] m = new int[px.length]; if (clear > px.length / 12) { for (int i = 0; i < px.length; i++) m[i] = px[i] >>> 24; return m; }
        // No clear dots: whatever differs from the edge is the arrow.
        long r = 0, g = 0, b = 0; int n = 0; for (int x = 0; x < w; x++) for (int y : new int[]{0, h - 1}) { int p = px[y * w + x]; r += p >> 16 & 255; g += p >> 8 & 255; b += p & 255; n++; } int R = (int) (r / n), G = (int) (g / n), B = (int) (b / n);
        for (int i = 0; i < px.length; i++) { int p = px[i], d = Math.max(Math.abs((p >> 16 & 255) - R), Math.max(Math.abs((p >> 8 & 255) - G), Math.abs((p & 255) - B))); m[i] = Math.max(0, Math.min(255, (d - 24) * 3)); } return m;
    }
    /** -1 left, 1 right, 0 straight or unsure. A turning arrow has its stem on one side at the bottom and its head on the other. */
    static int side(int[] m, int w, int h) {
        int x0 = w, x1 = -1, y0 = h, y1 = -1; for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) if (m[y * w + x] > 110) { x0 = Math.min(x0, x); x1 = Math.max(x1, x); y0 = Math.min(y0, y); y1 = Math.max(y1, y); } int W = x1 - x0 + 1, H = y1 - y0 + 1; if (x1 < 0 || W < w / 6 || H < h / 4) return 0;
        double sum = 0, all = 0; for (int y = y1 - H / 6; y <= y1; y++) for (int x = x0; x <= x1; x++) { sum += (double) m[y * w + x] * (x - x0 + .5); all += m[y * w + x]; } if (all == 0) return 0; double foot = sum / all / W; return foot < .38 ? 1 : foot > .62 ? -1 : 0;
    }
}
