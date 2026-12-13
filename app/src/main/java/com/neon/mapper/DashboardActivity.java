package com.neon.mapper;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.View;
import android.widget.*;

public class DashboardActivity extends Activity {
    private static final int CYAN = Color.rgb(0, 229, 255);
    private static final int PINK = Color.rgb(255, 46, 196);
    private SharedPreferences prefs;
    private LinearLayout root, values;
    private final String[] names = {"General", "Punto rojo", "Mira 2x", "Mira 4x", "Francotirador", "Vista libre", "Tamaño botón de disparo"};
    private final int[] defaults = {95, 90, 85, 80, 50, 75, 48};
    private SeekBar[] bars = new SeekBar[names.length];
    private TextView[] labels = new TextView[names.length];

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("neon", MODE_PRIVATE);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(18), dp(18), dp(24));
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{Color.rgb(5, 8, 24), Color.rgb(26, 7, 42)}));
        root.setFitsSystemWindows(true);

        TextView brand = text("NEON MAPPER", 26, CYAN);
        brand.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        brand.setShadowLayer(16, 0, 0, CYAN);
        root.addView(brand);
        TextView subtitle = text("GAMING CONTROL // ANDROID", 12, PINK);
        subtitle.setPadding(0, dp(4), 0, dp(16));
        root.addView(subtitle);

        ScrollView scroll = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        card(body, "PERFIL DE FREE FIRE", "Ajustes de referencia. Guarda perfiles y escribe estos valores manualmente en los ajustes del juego.");
        Spinner preset = new Spinner(this);
        String[] presets = {"Personalizado", "Precisión", "Equilibrado", "Rápido"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, presets);
        preset.setAdapter(adapter);
        body.addView(preset);
        preset.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            boolean first = true;
            @Override public void onItemSelected(android.widget.AdapterView<?> p, View v, int pos, long id) {
                if (first) { first = false; return; }
                if (pos == 1) applyPreset(new int[]{88, 82, 78, 72, 42, 68, 45});
                if (pos == 2) applyPreset(new int[]{95, 90, 85, 80, 50, 75, 48});
                if (pos == 3) applyPreset(new int[]{100, 98, 92, 88, 62, 85, 52});
            }
            @Override public void onNothingSelected(android.widget.AdapterView<?> p) { }
        });

        values = new LinearLayout(this);
        values.setOrientation(LinearLayout.VERTICAL);
        body.addView(values);
        for (int i = 0; i < names.length; i++) addControl(i);

        button(body, "GUARDAR PERFIL", CYAN, v -> save());
        button(body, "COPIAR CONFIGURACIÓN", PINK, v -> copy());
        card(body, "CONTROLES Y DISPOSITIVOS", "Mapeo de teclas, macros, resolución, DPI de pantalla, velocidad del puntero y rendimiento.");
        button(body, "ABRIR HERRAMIENTAS AVANZADAS", CYAN, v ->
                startActivity(new Intent(this, MainActivity.class)));
        card(body, "NOTA DE COMPATIBILIDAD", "Los valores de sensibilidad son perfiles de referencia y no se inyectan en Free Fire. La velocidad del puntero de Android no cambia el DPI físico del mouse. Resolución y densidad del sistema requieren Shizuku y pueden variar según el fabricante.");
        setContentView(root);
        load();
    }

    private void addControl(int i) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(0, dp(8), 0, dp(4));
        LinearLayout head = new LinearLayout(this);
        head.setGravity(android.view.Gravity.CENTER_VERTICAL);
        TextView name = text(names[i], 14, Color.WHITE);
        head.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
        labels[i] = text("0", 14, CYAN);
        head.addView(labels[i]);
        row.addView(head);
        bars[i] = new SeekBar(this);
        bars[i].setMax(200);
        bars[i].setProgress(defaults[i]);
        final int index = i;
        bars[i].setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar b, int p, boolean user) { labels[index].setText(String.valueOf(p)); }
            public void onStartTrackingTouch(SeekBar b) { }
            public void onStopTrackingTouch(SeekBar b) { }
        });
        row.addView(bars[i]);
        values.addView(row);
    }

    private void applyPreset(int[] v) {
        for (int i = 0; i < bars.length; i++) bars[i].setProgress(v[i]);
    }
    private void load() {
        for (int i = 0; i < bars.length; i++) bars[i].setProgress(prefs.getInt("sens_" + i, defaults[i]));
    }
    private void save() {
        SharedPreferences.Editor e = prefs.edit();
        for (int i = 0; i < bars.length; i++) e.putInt("sens_" + i, bars[i].getProgress());
        e.apply();
        Toast.makeText(this, "Perfil guardado en este teléfono", Toast.LENGTH_SHORT).show();
    }
    private String config() {
        StringBuilder s = new StringBuilder("NEON MAPPER // FREE FIRE\n");
        for (int i = 0; i < bars.length; i++) s.append(names[i]).append(": ").append(bars[i].getProgress()).append(i == 6 ? "" : "\n");
        return s.toString();
    }
    private void copy() {
        ClipboardManager cm = (ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText("Perfil Free Fire", config()));
        Toast.makeText(this, "Configuración copiada", Toast.LENGTH_SHORT).show();
    }
    private void card(LinearLayout parent, String title, String desc) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(14), dp(12), dp(14), dp(12));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.argb(42, 255, 255, 255)); bg.setCornerRadius(dp(16)); bg.setStroke(dp(1), Color.argb(120, 0, 229, 255));
        c.setBackground(bg);
        TextView h = text(title, 15, CYAN); h.setTypeface(Typeface.DEFAULT, Typeface.BOLD); c.addView(h);
        TextView d = text(desc, 12, Color.rgb(190, 200, 225)); d.setPadding(0, dp(5), 0, 0); c.addView(d);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); p.topMargin = dp(12); p.bottomMargin = dp(8);
        parent.addView(c, p);
    }
    private void button(LinearLayout parent, String title, int color, View.OnClickListener action) {
        Button b = new Button(this); b.setText(title); b.setTextColor(Color.WHITE); b.setTextSize(12); b.setAllCaps(false);
        GradientDrawable bg = new GradientDrawable(); bg.setColor(Color.argb(45, 255, 255, 255)); bg.setCornerRadius(dp(14)); bg.setStroke(dp(1), color);
        b.setBackground(bg); b.setOnClickListener(action);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(52)); p.topMargin = dp(10); parent.addView(b, p);
    }
    private TextView text(String s, int size, int color) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color); return t;
    }
    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }
}
