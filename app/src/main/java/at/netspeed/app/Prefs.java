package at.netspeed.app;

import android.content.Context;
import android.content.SharedPreferences;

/** Merkt sich, ob die Anzeige eingeschaltet sein soll (für den Autostart). */
final class Prefs {
    private Prefs() {}

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("netspeed", Context.MODE_PRIVATE);
    }

    static boolean isEnabled(Context c) {
        return sp(c).getBoolean("enabled", false);
    }

    static void setEnabled(Context c, boolean enabled) {
        sp(c).edit().putBoolean("enabled", enabled).apply();
    }
}
