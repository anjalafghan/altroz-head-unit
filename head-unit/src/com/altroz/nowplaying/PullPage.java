package com.altroz.nowplaying;

import android.content.Context;
import android.view.*;

/** A page that slides over the main one and closes when pulled down. Sends first (close), first+5 (peek), first+6 (settle). */
abstract class PullPage extends Base {
    private final int first; private float startX, startY; private boolean pulling, may;
    PullPage(Context c, Tap tap, int first) { super(c, tap); this.first = first; setClickable(true); }
    /** A second layer that belongs to this page and moves with it. */ View rider;
    private void moved() { if (rider != null) rider.setTranslationY(getTranslationY()); }
    @Override public void setTranslationY(float y) { super.setTranslationY(y); if (rider != null) rider.setTranslationY(y); }
    @Override public void setVisibility(int v) { super.setVisibility(v); if (rider != null) rider.setVisibility(v); }
    /** Kept as finished pictures while it moves. */
    private void still(boolean on) { int t = on ? LAYER_TYPE_HARDWARE : LAYER_TYPE_NONE; setLayerType(t, null); if (rider != null) rider.setLayerType(t, null); }
    boolean canPull(float x, float y) { return true; }
    @Override public boolean onTouchEvent(MotionEvent e) {
        float dy = e.getRawY() - startY; int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN) { animate().cancel(); setTranslationY(0); startX = e.getRawX(); startY = e.getRawY(); pulling = false; may = canPull(e.getX() * 1024 / getWidth(), e.getY() * 600 / getHeight()); }
        else if (may && a == MotionEvent.ACTION_MOVE && !pulling && dy > getHeight() * .04f && dy > 1.5f * Math.abs(e.getRawX() - startX)) {
            pulling = true; MotionEvent x = MotionEvent.obtain(e); x.setAction(MotionEvent.ACTION_CANCEL); super.onTouchEvent(x); x.recycle(); still(true); tap.on(first + 5); }
        if (!pulling) return super.onTouchEvent(e);
        if (a == MotionEvent.ACTION_MOVE) setTranslationY(Math.max(0, dy));
        else { pulling = false; boolean close = a == MotionEvent.ACTION_UP && dy > getHeight() * .2f;
            animate().setUpdateListener(a0 -> moved()).translationY(close ? getHeight() : 0).setDuration(170).withEndAction(() -> { tap.on(close ? first : first + 6); setTranslationY(0); still(false); }); }
        return true;
    }
    void slideUp() { animate().cancel(); still(true); setTranslationY(getHeight()); animate().setUpdateListener(a -> moved()).translationY(0).setDuration(200).withEndAction(() -> { moved(); still(false); }); }
}
