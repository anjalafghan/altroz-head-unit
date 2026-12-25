package com.altroz.nowplaying;

import android.graphics.Typeface;
import android.text.*;
import java.util.*;

/** Remembers how wide words are and where they were cut, so a page being scrolled does not measure the same text for every frame. The main thread and the painter each have their own memory. */
final class Fit {
    private Fit() { }
    private static final class Key {
        String s; Typeface f; float size, wide, max;
        Key set(String s, TextPaint t, float max) { this.s = s; f = t.getTypeface(); size = t.getTextSize(); wide = t.getTextScaleX(); this.max = max; return this; }
        @Override public int hashCode() { return ((s.hashCode() * 31 + System.identityHashCode(f)) * 31 + Float.floatToIntBits(size)) * 31 + Float.floatToIntBits(max) + Float.floatToIntBits(wide); }
        @Override public boolean equals(Object o) { Key k = (Key) o; return size == k.size && max == k.max && wide == k.wide && f == k.f && s.equals(k.s); }
    }
    private static final class Store<V> extends LinkedHashMap<Key, V> { Store() { super(256, .75f, true); } @Override protected boolean removeEldestEntry(Map.Entry<Key, V> e) { return size() > 600; } }
    private static final class Memory { final Store<String> cuts = new Store<>(); final Store<Float> widths = new Store<>(); final Key ask = new Key(); } private static final Memory main = new Memory(), painter = new Memory(); private static Memory mine() { return Easel.here() ? painter : main; }
    /** The text, shortened with dots when it is wider than max. The paint must already have its font, size and stretch. */
    static String cut(TextPaint t, String s, float max) { Memory m = mine(); String o = m.cuts.get(m.ask.set(s, t, max)); if (o == null) m.cuts.put(new Key().set(s, t, max), o = TextUtils.ellipsize(s, t, max, TextUtils.TruncateAt.END).toString()); return o; }
    static float width(TextPaint t, String s) { Memory m = mine(); Float w = m.widths.get(m.ask.set(s, t, 0)); if (w == null) m.widths.put(new Key().set(s, t, 0), w = t.measureText(s)); return w; }
}
