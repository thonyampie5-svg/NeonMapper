package com.darkcat.app;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class Projection {
    /** Devuelve {ancho, alto} fisicos a partir de la salida de "wm size", o null. */
    static int[] parseNative(String out) {
        Matcher m = Pattern.compile("Physical size:\\s*(\\d+)x(\\d+)").matcher(out == null ? "" : out);
        return m.find() ? new int[]{Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2))} : null;
    }

    /** stretch: alarga el lado largo. Si no, reduce el lado corto (misma proporcion, menos pixeles). */
    static int[] compute(int[] nat, double factor, boolean stretch) {
        boolean portrait = nat[1] >= nat[0];
        int shortSide = Math.min(nat[0], nat[1]);
        int longSide = Math.max(nat[0], nat[1]);
        if (stretch) longSide = even(longSide * factor);
        else shortSide = even(shortSide / factor);
        return portrait ? new int[]{shortSide, longSide} : new int[]{longSide, shortSide};
    }

    /** Igual que compute, con un ajuste independiente (en %) del eje horizontal y vertical en apaisado. */
    static int[] compute(int[] nat, double factor, boolean stretch, int horizontal, int vertical) {
        int[] p = compute(nat, factor, stretch);
        boolean portrait = nat[1] >= nat[0];
        int longAt = portrait ? 1 : 0, shortAt = 1 - longAt;
        p[longAt] = even(p[longAt] * horizontal / 100.0);
        p[shortAt] = even(p[shortAt] * vertical / 100.0);
        return p;
    }

    private static int even(double v) { return (int) Math.round(v / 2.0) * 2; }
}
