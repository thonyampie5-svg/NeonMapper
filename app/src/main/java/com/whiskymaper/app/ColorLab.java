package com.whiskymaper.app;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Locale;

/** Ajustes de imagen tipo TV, aplicados a toda la pantalla con la matriz de SurfaceFlinger. */
final class ColorLab {
    static final String[] NAMES = {"Saturación", "Contraste", "Brillo", "Tinte", "Temperatura", "Nivel de negro", "Rojo", "Verde", "Azul"};
    static final String[] KEYS = {"sat", "con", "bri", "tin", "tem", "blk", "r", "g", "b"};
    static final String[] MODES = {"Estándar", "Vívido", "Cine", "Juego FPS", "Deportes"};
    // cada valor va de 0 a 100; 50 es neutro
    static final int[][] PRESETS = {
            {50, 50, 50, 50, 50, 50, 50, 50, 50},
            {72, 62, 52, 50, 48, 46, 50, 50, 50},
            {46, 54, 46, 50, 66, 50, 50, 50, 50},
            {66, 60, 58, 50, 44, 62, 50, 50, 50},
            {68, 58, 55, 50, 46, 50, 50, 54, 50}};

    static int get(Context c, int i) { return Profile.prefs(c).getInt("tv:" + KEYS[i], 50); }

    static void set(Context c, int i, int v) { Profile.prefs(c).edit().putInt("tv:" + KEYS[i], v).apply(); }

    static void preset(Context c, int mode) {
        SharedPreferences.Editor e = Profile.prefs(c).edit();
        for (int i = 0; i < KEYS.length; i++) e.putInt("tv:" + KEYS[i], PRESETS[mode][i]);
        e.apply();
    }

    /** Matriz 4x5 por filas (formato de android.graphics.ColorMatrix, desplazamiento en 0..1). */
    static float[] matrix(Context c) {
        float[] v = new float[KEYS.length];
        for (int i = 0; i < v.length; i++) v[i] = (get(c, i) - 50) / 50f;
        float sat = 1 + v[0] * .8f, con = 1 + v[1] * .35f, bri = v[2] * .15f;
        float angle = (float) Math.toRadians(v[3] * 25), temp = v[4] * .18f, black = v[5] * .10f;
        float[] lum = {.2126f, .7152f, .0722f};
        float cos = (float) Math.cos(angle), sin = (float) Math.sin(angle);
        float[][] hue = {
                {lum[0] + cos * (1 - lum[0]) - sin * lum[0], lum[1] - cos * lum[1] - sin * lum[1], lum[2] - cos * lum[2] + sin * (1 - lum[2])},
                {lum[0] - cos * lum[0] + sin * .143f, lum[1] + cos * (1 - lum[1]) + sin * .140f, lum[2] - cos * lum[2] - sin * .283f},
                {lum[0] - cos * lum[0] - sin * (1 - lum[0]), lum[1] - cos * lum[1] + sin * lum[1], lum[2] + cos * (1 - lum[2]) + sin * lum[2]}};
        float[] gain = {(1 + temp) * (1 + v[6] * .25f), 1 + v[7] * .25f, (1 - temp) * (1 + v[8] * .25f)};
        float offset = (1 - con) / 2 + bri + black;
        float[] m = new float[20];
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                float x = 0;
                for (int k = 0; k < 3; k++) x += ((row == k ? sat : 0) + (1 - sat) * lum[k]) * hue[k][col];
                m[row * 5 + col] = x * con * gain[row];
            }
            m[row * 5 + 4] = offset * gain[row];
        }
        m[18] = 1;
        return m;
    }

    static boolean neutral(Context c) {
        for (int i = 0; i < KEYS.length; i++) if (get(c, i) != 50) return false;
        return true;
    }

    /** Orden por columnas, como lo espera SurfaceFlinger (código 1015). */
    static String command(Context c) {
        if (neutral(c)) return "service call SurfaceFlinger 1015 i32 0";
        float[] m = matrix(c);
        StringBuilder s = new StringBuilder("service call SurfaceFlinger 1015 i32 1");
        for (int col = 0; col < 4; col++) {
            for (int row = 0; row < 4; row++) {
                float x = row < 3 ? m[row * 5 + (col < 3 ? col : 4)] : (col == 3 ? 1 : 0);
                s.append(String.format(Locale.US, " f %.5f", x));
            }
        }
        return s.toString();
    }

    private static volatile String pending;
    private static boolean busy;

    /** Envía solo el último valor, sin bloquear la interfaz. */
    static void apply(Context c) { send(command(c)); }

    static void send(String command) {
        synchronized (ColorLab.class) {
            pending = command;
            if (busy) return;
            busy = true;
        }
        new Thread(() -> {
            while (true) {
                String next;
                synchronized (ColorLab.class) {
                    next = pending;
                    pending = null;
                    if (next == null) { busy = false; return; }
                }
                IEngine e = Link.engine;
                if (e == null) continue;
                try { e.exec(next); } catch (Exception ignored) { }
            }
        }).start();
    }
}
