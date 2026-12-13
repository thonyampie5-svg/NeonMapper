package com.whiskymaper.app;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Perfil de controles de un juego. Las posiciones son fracciones de la pantalla. */
public class Profile {
    public static final int TAP = 0, STICK = 1, CAMERA = 2, TURBO = 3, MACRO = 4, SWIPE = 5, ZOOM = 6, ORDER = 7, LOOK = 8;
    public static final String[] NAMES = {"Toque", "Joystick", "Vista FPS", "Turbo", "Macro", "Deslizar", "Zoom", "Orden", "Vista libre"};
    public static final int[] COLORS = {0xff35d6ff, 0xff7c5cff, 0xffff3b5c, 0xffffb020, 0xff3dffa0, 0xff4d8dff, 0xffff6ad5, 0xffffe14d, 0xff2ee6c5};

    public static class Control {
        public int type, key;
        public float x = .5f, y = .5f, size = .06f;
        public boolean onScreen;
        public String tag = "";
        public final List<float[]> steps = new ArrayList<>();

        public String label() {
            if (type == STICK) return "WASD/L";
            if (type == CAMERA) return "R/←→";
            return key == 0 ? "?" : keyName(key);
        }
    }

    public float sensX = 1f, sensY = 1f;
    public final List<Control> controls = new ArrayList<>();

    public Control add(int type) {
        Control c = new Control();
        c.type = type;
        c.size = type == STICK ? .14f : type == CAMERA || type == LOOK ? .22f : type == SWIPE || type == ZOOM ? .18f : .06f;
        c.x = type == STICK ? .17f : type == CAMERA ? .68f : .5f;
        c.y = type == STICK ? .7f : type == CAMERA ? .45f : .5f;
        controls.add(c);
        return c;
    }

    public String serialize() {
        StringBuilder s = new StringBuilder(String.format(Locale.US, "S;%f;%f\n", sensX, sensY));
        for (Control c : controls) {
            s.append(String.format(Locale.US, "C;%d;%d;%f;%f;%f;%d;", c.type, c.key, c.x, c.y, c.size, c.onScreen ? 1 : 0));
            for (float[] p : c.steps) s.append(String.format(Locale.US, "%f:%f:%f|", p[0], p[1], p[2]));
            s.append(';').append(c.tag).append('\n');
        }
        return s.toString();
    }

    public static Profile parse(String text) {
        Profile p = new Profile();
        if (text == null) return p;
        for (String line : text.split("\n")) {
            try {
                String[] f = line.split(";", -1);
                if (f[0].equals("S")) {
                    p.sensX = Float.parseFloat(f[1]);
                    p.sensY = Float.parseFloat(f[2]);
                } else if (f[0].equals("C")) {
                    Control c = new Control();
                    c.type = Integer.parseInt(f[1]);
                    c.key = Integer.parseInt(f[2]);
                    c.x = Float.parseFloat(f[3]);
                    c.y = Float.parseFloat(f[4]);
                    c.size = Float.parseFloat(f[5]);
                    c.onScreen = f[6].equals("1");
                    for (String step : f[7].split("\\|")) {
                        String[] v = step.split(":");
                        if (v.length == 3) c.steps.add(new float[]{Float.parseFloat(v[0]), Float.parseFloat(v[1]), Float.parseFloat(v[2])});
                    }
                    if (f.length > 8) c.tag = f[8];
                    p.controls.add(c);
                }
            } catch (RuntimeException ignored) { }
        }
        return p;
    }

    public static SharedPreferences prefs(Context c) { return c.getSharedPreferences("wm", Context.MODE_PRIVATE); }

    public static int slot(Context c, String game) { return prefs(c).getInt("slot:" + game, 1); }

    private static String key(Context c, String game) {
        int slot = slot(c, game);
        return "p:" + game + (slot == 1 ? "" : "#" + slot);
    }

    public static Profile load(Context c, String game) {
        String text = prefs(c).getString(key(c, game), null);
        if (text != null) return parse(text);
        Profile p = new Profile();
        p.add(STICK);
        p.add(CAMERA);
        Control fire = p.add(TAP);
        fire.key = 313; fire.x = .86f; fire.y = .68f;
        Control jump = p.add(TAP);
        jump.key = 304; jump.x = .93f; jump.y = .52f;
        Control space = p.add(TAP);
        space.key = 57; space.x = .93f; space.y = .52f;
        return p;
    }

    public void save(Context c, String game) { prefs(c).edit().putString(key(c, game), serialize()).apply(); }

    public static String keyName(int code) {
        String rows = "1234567890";
        if (code >= 2 && code <= 11) return rows.substring(code - 2, code - 1);
        if (code >= 16 && code <= 25) return "QWERTYUIOP".substring(code - 16, code - 15);
        if (code >= 30 && code <= 38) return "ASDFGHJKL".substring(code - 30, code - 29);
        if (code >= 44 && code <= 50) return "ZXCVBNM".substring(code - 44, code - 43);
        switch (code) {
            case 1: return "Esc";
            case 15: return "Tab";
            case 28: return "Enter";
            case 29: return "Ctrl";
            case 42: return "Shift";
            case 56: return "Alt";
            case 57: return "Espacio";
            case 304: return "A/✕";
            case 305: return "B/○";
            case 307: return "X/△";
            case 308: return "Y/□";
            case 310: return "L1";
            case 311: return "R1";
            case 312: return "L2";
            case 313: return "R2";
            case 314: return "Select";
            case 315: return "Start";
            case 317: return "L3";
            case 318: return "R3";
            case 544: return "D↑";
            case 545: return "D↓";
            case 546: return "D←";
            case 547: return "D→";
            default: return "#" + code;
        }
    }
}
