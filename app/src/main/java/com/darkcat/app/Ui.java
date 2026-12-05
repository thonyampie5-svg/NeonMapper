package com.darkcat.app;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.BatteryManager;
import android.widget.Button;
import android.widget.TextView;

import java.util.Locale;

/** Colores, formas y lecturas reales del telefono. */
final class Ui {
    static final int ACCENT = Color.parseColor("#19C99B");
    static final int NEON = Color.parseColor("#3DFFC5");
    static final int VIOLET = Color.parseColor("#7B5CFF");
    static final int HOT = Color.parseColor("#FF2D55");

    private Ui() {}

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("darkcat", Context.MODE_PRIVATE); }

    static Context localized(Context base) {
        Configuration c = new Configuration(base.getResources().getConfiguration());
        c.setLocale(new Locale(prefs(base).getString("lang", "es")));
        return base.createConfigurationContext(c);
    }

    static boolean dark(Context c) { return prefs(c).getBoolean("dark", true); }
    static int fg(Context c) { return Color.parseColor(dark(c) ? "#EAF2F0" : "#0C1517"); }
    static int dp(Context c, float v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    static GradientDrawable shape(Context c, int fill, int stroke, float radius) { return shape(c, fill, stroke, radius, 1.2f); }

    static GradientDrawable shape(Context c, int fill, int stroke, float radius, float width) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(c, radius));
        if (stroke != 0) g.setStroke(dp(c, width), stroke);
        return g;
    }

    /** Boton principal: relleno de acento y aro blanco al enfocar, como en una consola. */
    static StateListDrawable primary(Context c, float radius) {
        int fill = Color.parseColor("#E00E7A5E");
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_pressed}, shape(c, NEON, Color.WHITE, radius, 2.2f));
        s.addState(new int[]{android.R.attr.state_focused}, shape(c, fill, Color.WHITE, radius, 2.2f));
        s.addState(new int[]{}, shape(c, fill, NEON, radius));
        return s;
    }

    /** Pestana de categoria: sin caja hasta que se selecciona o se enfoca con el mando. */
    static StateListDrawable tab(Context c, float radius) {
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_focused}, shape(c, 0x33FFFFFF, Color.WHITE, radius, 2.2f));
        s.addState(new int[]{android.R.attr.state_selected}, shape(c, 0x2219C99B, ACCENT, radius, 1.6f));
        s.addState(new int[]{}, shape(c, 0, 0, radius));
        return s;
    }

    /** Fondo de panel o boton con borde neon al tocar, enfocar (mando) o seleccionar. */
    static StateListDrawable selectable(Context c, float radius) {
        boolean dark = dark(c);
        int idle = Color.parseColor(dark ? "#B3141C22" : "#CCFFFFFF");
        int line = Color.parseColor(dark ? "#33EAF2F0" : "#330C1517");
        int hot = Color.parseColor(dark ? "#CC123A31" : "#EEC9F5E8");
        StateListDrawable s = new StateListDrawable();
        int ring = dark ? Color.WHITE : NEON;
        s.addState(new int[]{android.R.attr.state_pressed}, shape(c, hot, ring, radius, 2.2f));
        s.addState(new int[]{android.R.attr.state_focused}, shape(c, hot, ring, radius, 2.2f));
        s.addState(new int[]{android.R.attr.state_selected}, shape(c, hot, ACCENT, radius));
        s.addState(new int[]{}, shape(c, idle, line, radius));
        return s;
    }

    static TextView text(Context c, CharSequence s, float sp) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(fg(c));
        return t;
    }

    static Button button(Context c, CharSequence label) {
        Button b = new Button(c);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextColor(fg(c));
        b.setBackground(selectable(c, 10));
        b.setStateListAnimator(null);
        b.setMinHeight(dp(c, 42));
        b.setMinimumHeight(dp(c, 42));
        b.setPadding(dp(c, 14), dp(c, 6), dp(c, 14), dp(c, 6));
        return b;
    }

    private static ActivityManager.MemoryInfo memory(Context c) {
        ActivityManager.MemoryInfo m = new ActivityManager.MemoryInfo();
        ((ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE)).getMemoryInfo(m);
        return m;
    }

    static long freeMb(Context c) { return memory(c).availMem / 1048576; }
    static long totalMb(Context c) { return memory(c).totalMem / 1048576; }

    static float temperature(Context c) {
        Intent i = c.getApplicationContext().registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        return i == null ? 0 : i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f;
    }

    /** Bateria y su temperatura. Android no deja leer CPU/GPU sin root, asi que no se inventan. */
    static String battery(Context c) {
        Intent i = c.getApplicationContext().registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (i == null) return "—";
        int level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, 0);
        int scale = Math.max(1, i.getIntExtra(BatteryManager.EXTRA_SCALE, 100));
        float temp = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f;
        return String.format(Locale.US, "%d%%  %.1f°C", level * 100 / scale, temp);
    }
}
