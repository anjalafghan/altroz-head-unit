package com.altroz.nowplaying;

import android.content.*;
import java.util.*;
import org.json.*;

/** Each phone keeps its own switches and colours. They change over by themselves when another phone connects; a new phone starts with whatever is set now. Stays on the unit. */
class Profiles {
    private static final List<String> MINE = Arrays.asList(Prefs.RESUME, Prefs.AHEAD, Prefs.RECENT, Prefs.TURNS, Prefs.LYRICS, Prefs.ABC, Prefs.NIGHT, Prefs.LOUD, Prefs.PLACES, Prefs.HELP, Talk.KEY, Prefs.WHO, Look.INK, Look.RICH, Way.LAST); private static String now;
    /** Call as often as you like with the connected phone's address; true when the settings changed over. */
    static boolean phone(Context c, String address) {
        if (address == null || address.equals(now)) return false; now = address; String k = "p" + Integer.toHexString(address.hashCode()); SharedPreferences b = c.getSharedPreferences("profiles", 0), p = Prefs.of(c); String was = b.getString("now", ""); if (was.equals(k)) return false; SharedPreferences.Editor e = b.edit().putString("now", k); if (!was.isEmpty()) e.putString(was, pack(p).toString()); e.apply(); String s = b.getString(k, null); if (s == null || was.isEmpty()) return false;
        try { JSONObject j = new JSONObject(s); SharedPreferences.Editor q = p.edit(); for (String m : MINE) { Object v = j.opt(m); if (v instanceof Boolean) q.putBoolean(m, (Boolean) v); else if (v instanceof Number) q.putInt(m, ((Number) v).intValue()); else q.remove(m); } q.apply(); return true; } catch (JSONException x) { return false; }
    }
    private static JSONObject pack(SharedPreferences p) { JSONObject j = new JSONObject(); Map<String, ?> all = p.getAll(); for (String m : MINE) { Object v = all.get(m); if (v instanceof Boolean || v instanceof Integer) try { j.put(m, v); } catch (JSONException e) { } } return j; }
}
