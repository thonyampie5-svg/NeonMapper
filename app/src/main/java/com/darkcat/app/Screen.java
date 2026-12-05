package com.darkcat.app;

import android.content.Context;
import android.content.SharedPreferences;

/** Preferencias de la pantalla estirada, compartidas por la app y el menu flotante. */
final class Screen {
    static final int AXIS_MIN = 85, AXIS_MAX = 115;

    private Screen() {}

    static double factor(Context c) { return (101 + Ui.prefs(c).getInt("progress", 14)) / 100.0; }
    static int axis(Context c, boolean horizontal) { return Ui.prefs(c).getInt(horizontal ? "axis_h" : "axis_v", 100); }

    static void axis(Context c, boolean horizontal, int value) {
        Ui.prefs(c).edit().putInt(horizontal ? "axis_h" : "axis_v", Math.max(AXIS_MIN, Math.min(AXIS_MAX, value))).apply();
    }

    static boolean fit(Context c) { return Ui.prefs(c).getBoolean("fit", true); }

    static int[] projection(Context c, int[] nat) {
        SharedPreferences p = Ui.prefs(c);
        return Projection.compute(nat, factor(c), p.getBoolean("stretch", true), axis(c, true), axis(c, false));
    }
}
