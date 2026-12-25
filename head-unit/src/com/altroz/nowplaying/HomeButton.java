package com.altroz.nowplaying;

import android.accessibilityservice.AccessibilityService;
import android.content.*;
import android.view.accessibility.*;

/** Only for the factory home screen: makes its Music button open this app. Waking with the car and coming back after calls are Car's job. */
public class HomeButton extends AccessibilityService {
    @Override protected void onServiceConnected() { Car.begin(this); }
    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        AccessibilityNodeInfo n = e.getSource(); if (n == null) return;
        String id = String.valueOf(n.getViewIdResourceName()); n.recycle();
        // Music button, the round picture and its play mark.
        if (id.endsWith("scenes00a019") || id.endsWith("scenes00a00f") || id.endsWith("scenes00a011")) startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("by_car", false));
    }
    @Override public void onInterrupt() { }
}
