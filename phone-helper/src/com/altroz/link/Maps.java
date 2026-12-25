package com.altroz.link;

import android.app.Notification;
import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.Bundle;
import android.util.Base64;
import android.view.*;
import android.widget.*;
import java.io.ByteArrayOutputStream;
import java.util.*;
import org.json.*;

/** Takes the next turn out of a map app's notification. Google Maps draws its own little layout there, so the text fields alone are often empty: this opens the layout, off screen, and reads what it shows. */
class Maps {
    static final Set<String> APPS = new HashSet<>(Arrays.asList("com.google.android.apps.maps", "com.google.android.apps.mapslite", "com.waze", "com.mmi.maps", "app.organicmaps"));

    /** Must run on the main thread. */
    static String read(Context c, Notification n) {
        LinkedHashSet<String> lines = new LinkedHashSet<>(); Drawable[] best = {null}; Bundle x = n.extras; for (String k : new String[]{Notification.EXTRA_TITLE, Notification.EXTRA_TEXT, Notification.EXTRA_BIG_TEXT, Notification.EXTRA_SUB_TEXT}) add(lines, x.getCharSequence(k));
        for (RemoteViews v : new RemoteViews[]{n.bigContentView, n.contentView, n.headsUpContentView}) if (v != null) try { walk(v.apply(c, new FrameLayout(c)), lines, best); } catch (RuntimeException e) { }
        Bitmap b = null; if (n.getLargeIcon() != null) try { b = draw(n.getLargeIcon().loadDrawable(c)); } catch (RuntimeException e) { } if (b == null) b = draw(best[0]);
        try { JSONObject o = new JSONObject().put("lines", new JSONArray(lines)); if (b != null) { int w = b.getWidth(), h = b.getHeight(); int[] px = new int[w * h]; b.getPixels(px, 0, w, 0, 0, w, h); int[] m = Shape.mask(px, w, h); o.put("side", Shape.side(m, w, h)); for (int i = 0; i < px.length; i++) px[i] = m[i] << 24 | 0xFFFFFF; b.setPixels(px, 0, w, 0, 0, w, h); ByteArrayOutputStream s = new ByteArrayOutputStream(); b.compress(Bitmap.CompressFormat.PNG, 100, s); o.put("icon", Base64.encodeToString(s.toByteArray(), Base64.NO_WRAP)); } return o.toString(); } catch (JSONException e) { return "{\"lines\":[]}"; }
    }
    private static void add(Set<String> l, CharSequence s) { if (s == null) return; String t = s.toString().trim(); if (!t.isEmpty() && t.length() < 160) l.add(t); }
    private static void walk(View v, Set<String> l, Drawable[] best) {
        if (v.getVisibility() != View.VISIBLE) return; if (v instanceof Button) return; if (v instanceof TextView) add(l, ((TextView) v).getText());
        else if (v instanceof ImageView) { Drawable d = ((ImageView) v).getDrawable(); if (d != null && d.getIntrinsicWidth() > 0 && (best[0] == null || d.getIntrinsicWidth() > best[0].getIntrinsicWidth())) best[0] = d; }
        else if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) walk(((ViewGroup) v).getChildAt(i), l, best);
    }
    private static Bitmap draw(Drawable d) { if (d == null) return null; Bitmap b = Bitmap.createBitmap(72, 72, Bitmap.Config.ARGB_8888); d = d.mutate(); d.setBounds(0, 0, 72, 72); d.draw(new Canvas(b)); return b; }
}
