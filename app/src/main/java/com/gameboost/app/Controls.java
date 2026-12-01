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

        chips(c, root, L.t("Tasa de refresco", "Refresh rate", "Taxa de atualizacao"), "hz", hz, values, change);
        chips(c, root, L.t("Resolucion", "Resolution", "Resolucao"), "scale", options("100%=100", "90%=90", "80%=80", "70%=70", "60%=60", "50%=50"), values, change);
        chips(c, root, L.t("Saturacion de color", "Color saturation", "Saturacao de cor"), "sat", options("0%=0", "60%=60", "Normal=100", "120%=120", "140%=140", "170%=170"), values, change);
        chips(c, root, L.t("Velocidad de animaciones", "Animation speed", "Velocidade das animacoes"), "anim", options("Normal=", "0.75x=0.75", "0.5x=0.5", "0.25x=0.25", "0x=0"), values, change);

        label(c, root, "Game Turbo");
        toggle(c, root, L.t("No molestar", "Do not disturb", "Nao perturbe"), "dnd", values, change);
        toggle(c, root, L.t("Ocultar avisos emergentes", "Hide pop-up notifications", "Ocultar notificacoes pop-up"), "headsup", values, change);
        toggle(c, root, L.t("Mantener pantalla encendida (30 min)", "Keep screen on (30 min)", "Manter tela ligada (30 min)"), "awake", values, change);
        toggle(c, root, L.t("Bloquear brillo automatico", "Lock auto brightness", "Bloquear brilho automatico"), "bright", values, change);
        toggle(c, root, L.t("Rendimiento sostenido (experimental)", "Sustained performance (experimental)", "Desempenho sustentado (experimental)"), "perf", values, change);
    }

    /** Fila de botones para elegir una opcion. */
    static void pick(Context c, LinearLayout root, String title, String[] names, int current,
                     java.util.function.IntConsumer chosen) {
        List<String[]> items = new ArrayList<>();
        for (int i = 0; i < names.length; i++) items.add(new String[]{names[i], String.valueOf(i)});
        Map<String, String> one = new HashMap<>();
        one.put("pick", String.valueOf(current));
        chips(c, root, title, "pick", items, one, (k, v) -> chosen.accept(Integer.parseInt(v)));
    }

    /** Opciones de mira y estadisticas, guardadas al instante. */
    static void overlayOptions(Context c, LinearLayout root, Runnable changed) {
        android.content.SharedPreferences p = L.prefs(c);
        pick(c, root, L.t("Mira", "Crosshair", "Mira"),
                new String[]{L.t("No", "Off", "Nao"), "+", "\u2022", "\u25CB", "\u25C9", "T"}, p.getInt("aim.style", 0),
                i -> { p.edit().putInt("aim.style", i).apply(); changed.run(); });
        pick(c, root, L.t("Color de la mira", "Crosshair color", "Cor da mira"),
                new String[]{L.t("Verde", "Green", "Verde"), L.t("Rojo", "Red", "Vermelho"), L.t("Cian", "Cyan", "Ciano"),
                        L.t("Amarillo", "Yellow", "Amarelo"), L.t("Rosa", "Pink", "Rosa"), L.t("Blanco", "White", "Branco")},
                p.getInt("aim.color", 0), i -> { p.edit().putInt("aim.color", i).apply(); changed.run(); });
        final int[] sizes = {8, 12, 16, 22, 30};
        int size = 2;
        for (int i = 0; i < sizes.length; i++) if (sizes[i] == p.getInt("aim.size", 16)) size = i;
        pick(c, root, L.t("Tamano", "Size", "Tamanho"), new String[]{"XS", "S", "M", "L", "XL"}, size,
                i -> { p.edit().putInt("aim.size", sizes[i]).apply(); changed.run(); });
        label(c, root, L.t("Posicion de la mira", "Crosshair position", "Posicao da mira"));
        LinearLayout row = new LinearLayout(c);
        String[] arrows = {"\u2190", "\u2192", "\u2191", "\u2193", L.t("Centrar", "Center", "Centro")};
        final int[][] moves = {{-2, 0}, {2, 0}, {0, -2}, {0, 2}, {0, 0}};
        for (int i = 0; i < arrows.length; i++) {
            final int[] m = moves[i];
            Button b = button(c, arrows[i], false);
            b.setOnClickListener(v -> {
                boolean center = m[0] == 0 && m[1] == 0;
                p.edit().putInt("aim.x", center ? 0 : p.getInt("aim.x", 0) + m[0])
                        .putInt("aim.y", center ? 0 : p.getInt("aim.y", 0) + m[1]).apply();
                changed.run();
            });
            row.addView(b, new LinearLayout.LayoutParams(0, -2, 1));
        }
        root.addView(row);
        Switch hud = new Switch(c);
        hud.setText(L.t("Estadisticas en pantalla", "On-screen stats", "Estatisticas na tela"));
        hud.setTextColor(0xFFFFFFFF);
        hud.setPadding(0, dp(c, 10), 0, dp(c, 10));
        hud.setChecked(p.getBoolean("hud", false));
        hud.setOnCheckedChangeListener((v, on) -> { p.edit().putBoolean("hud", on).apply(); changed.run(); });
        root.addView(hud);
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
