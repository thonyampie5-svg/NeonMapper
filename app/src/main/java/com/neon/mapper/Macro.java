package com.neon.mapper;

import java.util.ArrayList;
import java.util.List;

/** Formato por línea:  TECLA*veces = x,y,espera ; x,y,x2,y2,duración,espera */
final class Macro {
    static final class Step {
        final int x, y, x2, y2, duration, delay;
        Step(int[] v) {
            boolean swipe = v.length == 6;
            x = v[0]; y = v[1];
            x2 = swipe ? v[2] : x; y2 = swipe ? v[3] : y;
            duration = swipe ? v[4] : 40;
            delay = v[v.length - 1];
        }
    }
    final String key;
    int repeat = 1;
    final List<Step> steps = new ArrayList<>();
    private Macro(String key) { this.key = key; }

    static List<Macro> parse(String text) {
        List<Macro> out = new ArrayList<>();
        int n = 0;
        for (String line : text.split("\n")) {
            n++;
            if (line.trim().isEmpty()) continue;
            try {
                String[] p = line.split("=");
                if (p.length != 2 || p[0].trim().isEmpty()) throw new IllegalArgumentException();
                String[] head = p[0].trim().split("\\*");
                if (head.length > 2) throw new IllegalArgumentException();
                Macro m = new Macro(head[0].trim().toUpperCase(java.util.Locale.ROOT));
                if (head.length == 2) m.repeat = Integer.parseInt(head[1].trim());
                if (m.key.isEmpty() || m.repeat < 1 || m.repeat > 100) throw new IllegalArgumentException();
                for (String s : p[1].split(";")) {
                    String[] t = s.split(",");
                    if (t.length != 3 && t.length != 6) throw new IllegalArgumentException();
                    int[] v = new int[t.length];
                    for (int i = 0; i < t.length; i++) {
                        v[i] = Integer.parseInt(t[i].trim());
                        if (v[i] < 0 || v[i] > 60000) throw new IllegalArgumentException();
                    }
                    Step st = new Step(v);
                    if (st.duration < 1 || st.duration > 10000) throw new IllegalArgumentException();
                    m.steps.add(st);
                }
                if (m.steps.isEmpty()) throw new IllegalArgumentException();
                out.add(m);
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("Error en la línea " + n);
            }
        }
        return out;
    }
}
