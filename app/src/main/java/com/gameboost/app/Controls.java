package com.gameboost.app;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.Display;
import android.view.WindowManager;
import android.widget.*;
import java.util.*;

/** Opciones comunes a la pantalla principal y al menu flotante. */
final class Controls {
    interface Change { void on(String key, String value); }

    static final String[] KEYS = {"hz", "scale", "sat", "anim", "dnd", "headsup", "awake", "bright", "perf"};
    static final int CYAN = 0xFF00E5FF, DARK = 0xFF050816, CARD = 0xFF17123A;

    static String defaultOf(String key) {
        if (key.equals("scale") || key.equals("sat")) return "100";
        return key.equals("anim") ? "" : "0";
    }

    static int dp(Context c, int v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    static void build(Context c, LinearLayout root, Map<String, String> values, Change change) {
        TreeSet<Integer> rates = new TreeSet<>();
        Display display = ((WindowManager) c.getSystemService(Context.WINDOW_SERVICE)).getDefaultDisplay();
        for (Display.Mode m : display.getSupportedModes()) rates.add(Math.round(m.getRefreshRate()));
        List<String[]> hz = new ArrayList<>();
        hz.add(new String[]{"Normal", "0"});
        for (int r : rates) hz.add(new String[]{r + " Hz", String.valueOf(r)});

        chips(c, root, "Tasa de refresco", "hz", hz, values, change);
        chips(c, root, "Resolucion", "scale", options("100%=100", "90%=90", "80%=80", "70%=70", "60%=60", "50%=50"), values, change);
        chips(c, root, "Saturacion de color", "sat", options("0%=0", "60%=60", "Normal=100", "120%=120", "140%=140", "170%=170"), values, change);
        chips(c, root, "Velocidad de animaciones", "anim", options("Normal=", "0.75x=0.75", "0.5x=0.5", "0.25x=0.25", "Sin=0"), values, change);

        label(c, root, "Game Turbo");
        toggle(c, root, "No molestar", "dnd", values, change);
        toggle(c, root, "Ocultar avisos emergentes", "headsup", values, change);
        toggle(c, root, "Mantener pantalla encendida (30 min)", "awake", values, change);
        toggle(c, root, "Bloquear brillo automatico", "bright", values, change);
        toggle(c, root, "Rendimiento sostenido (experimental)", "perf", values, change);
    }

    private static List<String[]> options(String... pairs) {
        List<String[]> list = new ArrayList<>();
        for (String p : pairs) list.add(p.split("=", 2));
        return list;
    }

    static TextView label(Context c, LinearLayout root, String text) {
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextColor(CYAN);
        t.setPadding(0, dp(c, 14), 0, dp(c, 4));
        root.addView(t);
        return t;
    }

    static Button button(Context c, String text, boolean active) {
        Button b = new Button(c);
        b.setText(text);
        b.setAllCaps(false);
        paint(b, active);
        return b;
    }

    private static void paint(Button b, boolean active) {
        b.setTextColor(active ? DARK : 0xFFFFFFFF);
        b.setBackgroundTintList(ColorStateList.valueOf(active ? CYAN : CARD));
    }

    private static void chips(Context c, LinearLayout root, String title, String key, List<String[]> items,
                              Map<String, String> values, Change change) {
        label(c, root, title);
        HorizontalScrollView scroll = new HorizontalScrollView(c);
        LinearLayout row = new LinearLayout(c);
        List<Button> buttons = new ArrayList<>();
        String current = values.containsKey(key) ? values.get(key) : defaultOf(key);
        for (String[] item : items) {
            Button b = button(c, item[0], item[1].equals(current));
            b.setOnClickListener(v -> {
                for (Button other : buttons) paint(other, other == b);
                values.put(key, item[1]);
                change.on(key, item[1]);
            });
            buttons.add(b);
            row.addView(b, new LinearLayout.LayoutParams(dp(c, 82), -2));
        }
        scroll.addView(row);
        root.addView(scroll);
    }

    private static void toggle(Context c, LinearLayout root, String title, String key,
                               Map<String, String> values, Change change) {
        Switch s = new Switch(c);
        s.setText(title);
        s.setTextColor(0xFFFFFFFF);
        s.setPadding(0, dp(c, 8), 0, dp(c, 8));
        s.setChecked("1".equals(values.get(key)));
        s.setOnCheckedChangeListener((v, on) -> {
            values.put(key, on ? "1" : "0");
            change.on(key, on ? "1" : "0");
        });
        root.addView(s);
    }
}
