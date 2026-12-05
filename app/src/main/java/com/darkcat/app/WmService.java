package com.darkcat.app;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.InputStreamReader;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Se ejecuta con permisos de shell a traves de Shizuku. Usa "wm size" y las acciones de Tweaks. */
public class WmService extends IWmService.Stub {
    private final ScheduledExecutorService timer = Executors.newSingleThreadScheduledExecutor();
    private ScheduledFuture<?> revert;

    public WmService() {}

    @Override public void destroy() {
        synchronized (this) {
            if (revert != null && !revert.isDone()) reset();
        }
        System.exit(0);
    }

    @Override public String readSize() { return run("wm", "size"); }

    @Override public synchronized String apply(int width, int height, int revertSeconds, boolean fit) {
        if (width < 320 || height < 320 || width > 10000 || height > 10000) return "ERROR: size";
        cancel();
        // El temporizador se arma antes de cambiar nada, por si la pantalla queda inutilizable
        revert = timer.schedule(() -> { reset(); }, revertSeconds, TimeUnit.SECONDS);
        // "auto" hace que Android muestre la imagen entera, sin recortarla (si el telefono no lo admite, se ignora)
        run("wm", "scaling", "auto");
        String out = run("wm", "size", width + "x" + height);
        if (!out.startsWith("ERROR")) { if (fit) fitDensity(width, height); else restoreDensity(); }
        return out;
    }

    private static final File DENSITY = new File("/data/local/tmp/darkcat_density");

    private static int number(String text, String regex) {
        Matcher m = Pattern.compile(regex).matcher(text);
        return m.find() ? Integer.parseInt(m.group(1)) : 0;
    }

    /** Si la resolucion nueva deja menos espacio, reduce la densidad para que la interfaz quepa completa. */
    private static void fitDensity(int w, int h) {
        int[] nat = Projection.parseNative(run("wm", "size"));
        if (nat == null) return;
        double k = Math.min((double) Math.min(w, h) / Math.min(nat[0], nat[1]), (double) Math.max(w, h) / Math.max(nat[0], nat[1]));
        if (k >= .999) { restoreDensity(); return; }
        String saved = read();
        if (saved == null) {
            String now = run("wm", "density");
            int override = number(now, "Override density:\\s*(\\d+)"), physical = number(now, "Physical density:\\s*(\\d+)");
            if (physical == 0) return;
            saved = (override > 0 ? "o" + override : "p" + physical);
            // Sin copia del valor original no se toca la densidad
            try (FileWriter out = new FileWriter(DENSITY)) { out.write(saved); } catch (Exception e) { return; }
        }
        int base = number(saved, "(\\d+)");
        run("wm", "density", String.valueOf(Math.max(120, (int) Math.round(base * k))));
    }

    private static String read() {
        try (BufferedReader r = new BufferedReader(new FileReader(DENSITY))) {
            String s = r.readLine();
            return s != null && s.matches("[op]\\d{2,4}") ? s : null;
        } catch (Exception e) { return null; }
    }

    private static void restoreDensity() {
        String saved = read();
        if (saved == null) return;
        String out = saved.startsWith("o") ? run("wm", "density", saved.substring(1)) : run("wm", "density", "reset");
        if (!out.startsWith("ERROR")) DENSITY.delete();
    }

    @Override public synchronized void confirm() { cancel(); }

    @Override public synchronized String reset() {
        cancel();
        restoreDensity();
        return run("wm", "size", "reset");
    }

    @Override public String exec(String action, String arg) {
        if ("top".equals(action)) return top();
        String[] cmd = Tweaks.command(action, arg);
        return cmd == null ? "ERROR: action" : run(cmd);
    }

    /** Paquete de la app en primer plano. El comando es fijo: no usa datos externos. */
    private static String top() {
        String out = run("sh", "-c", "dumpsys activity activities | grep -m4 -E 'topResumedActivity|mResumedActivity'");
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("u\\d+ ([A-Za-z0-9_.]+)/").matcher(out);
        return m.find() ? m.group(1) : "";
    }

    private void cancel() {
        if (revert != null) revert.cancel(false);
        revert = null;
    }

    private static String run(String... cmd) {
        try {
            Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
            StringBuilder out = new StringBuilder();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                String line;
                while ((line = r.readLine()) != null) out.append(line).append('\n');
            }
            int code = p.waitFor();
            return code == 0 ? out.toString() : "ERROR: " + out;
        } catch (Exception e) {
            return "ERROR: " + e;
        }
    }
}
