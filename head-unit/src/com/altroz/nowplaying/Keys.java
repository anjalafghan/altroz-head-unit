package com.altroz.nowplaying;

import android.graphics.Canvas;

/** Large keys in the app's own style, drawn along the bottom of a page. */
class Keys {
    static final int CHAR = 300, ERASE = 430, LAYER = 431, ENTER = 432, OTHER = 433; private static final float K = 90.6f, X = 24, Y = 336;
    private static final String[][] SETS = {{"QWERTYUIOP", "ASDFGHJKL", "ZXCVBNM"}, {"1234567890", "-/:;()&@\"", ".,?!'+#"}}; private int set; String text = "";
    /** True when the key changed the words. */
    boolean press(int id) {
        if (id == LAYER) { set = 1 - set; return true; } if (id == ERASE) { if (!text.isEmpty()) text = text.substring(0, text.length() - 1); return true; }
        if (id < CHAR || id >= CHAR + 128) return false; char k = (char) (id - CHAR); if (text.length() < 40) text += text.isEmpty() || text.endsWith(" ") ? k : Character.toLowerCase(k); return true;
    }
    void draw(Canvas c, Browse b, String done) {
        for (int i = 0; i < 3; i++) for (int j = 0; j < SETS[set][i].length(); j++) { char k = SETS[set][i].charAt(j); key(c, b, CHAR + k, String.valueOf(k), X + (i == 1 ? K / 2 : i == 2 ? K * 1.5f : 0) + j * K, Y + i * 62, K); }
        key(c, b, OTHER, "\u0905", X, Y + 124, K * 1.5f); key(c, b, ERASE, "", X + K * 8.5f, Y + 124, K * 1.5f); key(c, b, LAYER, set == 0 ? "123" : "ABC", X, Y + 186, K * 1.5f); key(c, b, CHAR + 32, "Space", X + K * 1.5f, Y + 186, K * 6); key(c, b, ENTER, done, X + K * 7.5f, Y + 186, K * 2.5f);
    }
    private void key(Canvas c, Browse b, int id, String s, float x, float y, float w) {
        boolean light = id == ENTER, plain = id >= CHAR && id < CHAR + 128 && id != CHAR + 32, down = b.pressed == id; Bar.piece(c, x + 3, y, w - 6, 56, 16, light ? down ? 0xFFC9C9CD : 0xFFEFEFF1 : down ? 0x59FFFFFF : plain ? 0x1AFFFFFF : 0x2BFFFFFF);
        if (id == ERASE) Bar.icon(c, Bar.ERASE, x + w / 2, y + 28, 1.3f, -1); else b.middle(c, s, x + w / 2, y + (s.length() > 1 ? 35 : 37), s.length() > 1 ? 20 : 25, light ? Bar.INK : -1, s.length() > 1 ? b.bold : b.head, w); b.zone(id, x, y - 3, w, 62);
    }
}
