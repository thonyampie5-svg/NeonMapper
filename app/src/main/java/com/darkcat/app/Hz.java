package com.darkcat.app;

import android.content.Context;
import android.hardware.display.DisplayManager;
import android.os.Handler;
import android.os.Looper;
import android.view.Display;

/** Fija la tasa maxima que el panel declara. Un panel de 60 Hz no puede mostrar 120 Hz. */
final class Hz {
    // Ajustes propios de algunos fabricantes; solo se escriben si el telefono ya los tiene
    private static final String[][] VENDOR = {{"secure", "refresh_rate_mode", "2"}, {"secure", "user_refresh_rate", null},
            {"system", "user_refresh_rate", null}, {"secure", "miui_refresh_rate", null}};

    private Hz() {}

    private static Display display(Context c) {
        return ((DisplayManager) c.getSystemService(Context.DISPLAY_SERVICE)).getDisplay(Display.DEFAULT_DISPLAY);
    }

    static int current(Context c) { return Math.round(display(c).getRefreshRate()); }

    static int max(Context c) {
        float best = display(c).getRefreshRate();
        for (Display.Mode m : display(c).getSupportedModes()) best = Math.max(best, m.getRefreshRate());
        return Math.round(best);
    }

    /** done recibe un mensaje para el usuario; empieza por ERROR si el sistema rechazo el cambio. */
    static void unlock(Context c, Shell.Done done) {
        if (!Shell.get().ready()) { done.accept("ERROR: " + c.getString(R.string.need_ready)); return; }
        int max = max(c);
        if (max <= 61) { done.accept(c.getString(R.string.hz_only, max)); return; }
        set(c, max, done);
    }

    static void set(Context c, int hz, Shell.Done done) {
        Shell shell = Shell.get();
        String value = String.valueOf(hz);
        // Primero el minimo a 0, para no dejar minimo > maximo durante el cambio
        shell.put(c, "system", "min_refresh_rate", "0", a -> shell.put(c, "system", "peak_refresh_rate", value, b -> {
            if (b.startsWith("ERROR")) { done.accept(b); return; }
            shell.put(c, "system", "min_refresh_rate", value, m -> vendor(c, 0, value, () ->
                    new Handler(Looper.getMainLooper()).postDelayed(() ->
                            done.accept(c.getString(R.string.hz_result, hz, current(c))), 1500)));
        }));
    }

    private static void vendor(Context c, int i, String hz, Runnable end) {
        if (i >= VENDOR.length) { end.run(); return; }
        String[] v = VENDOR[i];
        // El modo de Samsung solo tiene sentido al pedir mas de 60 Hz
        String value = v[2] == null ? hz : Integer.parseInt(hz) > 61 ? v[2] : "0";
        Shell.get().exec("get", v[0] + " " + v[1], now -> {
            if (now.matches("\\d{1,3}")) Shell.get().put(c, v[0], v[1], value, out -> vendor(c, i + 1, hz, end));
            else vendor(c, i + 1, hz, end);
        });
    }
}
