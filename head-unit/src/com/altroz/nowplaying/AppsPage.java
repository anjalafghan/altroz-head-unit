package com.altroz.nowplaying;

import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import java.util.*;

/** Every app on the unit, in alphabetical order. */
class AppsPage extends Base {
    static final int CLOSE = 990, APP = 2000; private static class One { String name; ComponentName at; Drawable icon; } private final List<One> apps = new ArrayList<>();
    AppsPage(Context c, Tap tap) { super(c, tap); area.set(0, 84, 1024, 600); setBackgroundColor(0xF20C0F13); }
    /** Reading icons takes a moment, so it happens away from the screen. */
    void load() { new Thread(() -> { List<One> l = new ArrayList<>(); PackageManager m = getContext().getPackageManager(); for (ResolveInfo i : m.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) { One o = new One(); o.name = i.loadLabel(m).toString(); o.at = new ComponentName(i.activityInfo.packageName, i.activityInfo.name); o.icon = i.loadIcon(m); l.add(o); }
        Collections.sort(l, (a, b) -> a.name.compareToIgnoreCase(b.name)); post(() -> { apps.clear(); apps.addAll(l); scrollMax = Math.max(0, (apps.size() + 5) / 6 * 132 + 110 - 600); scrollTo(0); }); }, "apps").start(); }
    ComponentName at(int id) { int i = id - APP; return i >= 0 && i < apps.size() ? apps.get(i).at : null; }
    @Override int find(float x, float y) { if (y < 84) return x > 920 ? CLOSE : 0; int i = (int) ((y - 96 + scroll) / 132) * 6 + (int) ((x - 32) / 160); return x > 32 && x < 992 && i >= 0 && i < apps.size() ? APP + i : 0; }
    @Override protected void onDraw(Canvas c) {
        c.scale(getWidth() / 1024f, getHeight() / 600f); c.save(); c.clipRect(0, 84, 1024, 600);
        for (int i = 0; i < apps.size(); i++) { float x = 32 + i % 6 * 160, y = 96 + i / 6 * 132 - scroll; if (y < -50 || y > 600) continue; if (pressed == APP + i) box(c, x + 6, y, 148, 124, 18, 0x22FFFFFF); One o = apps.get(i); o.icon.setBounds((int) x + 50, (int) y + 14, (int) x + 110, (int) y + 74); o.icon.draw(c); t.setTypeface(body); t.setTextSize(16); String s = android.text.TextUtils.ellipsize(o.name, t, 140, android.text.TextUtils.TruncateAt.END).toString(); t.setColor(-1); c.drawText(s, x + 80 - t.measureText(s) / 2, y + 104, t); }
        c.restore(); text(c, "Apps", 44, 58, 32, -1, head, 400); cross(c, 960, 48);
    }
}
