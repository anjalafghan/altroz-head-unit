package com.altroz.nowplaying;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** One piece of a page as its own layer, no larger than what it shows. Only the piece that changed is worked out again; the others are just put back on screen. */
class Part extends View {
    interface Painter { void paint(int id, Canvas c); }
    private final Painter painter; final int id; final Rect at;
    /** With still set, the piece is kept as a finished picture between changes. */
    Part(Context c, Painter p, int id, int l, int t, int r, int b, boolean still) { super(c); painter = p; this.id = id; at = new Rect(l, t, r, b); if (still) setLayerType(LAYER_TYPE_HARDWARE, null); }
    @Override public boolean hasOverlappingRendering() { return false; }
    @Override protected void onDraw(Canvas c) { c.scale(getWidth() / (float) at.width(), getHeight() / (float) at.height()); c.translate(-at.left, -at.top); painter.paint(id, c); }
}
