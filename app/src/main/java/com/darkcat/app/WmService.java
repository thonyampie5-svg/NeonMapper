package com.darkcat.app;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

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

    @Override public synchronized String apply(int width, int height, int revertSeconds) {
        if (width < 320 || height < 320 || width > 10000 || height > 10000) return "ERROR: size";
        cancel();
        // El temporizador se arma antes de cambiar nada, por si la pantalla queda inutilizable
        revert = timer.schedule(() -> { reset(); }, revertSeconds, TimeUnit.SECONDS);
        return run("wm", "size", width + "x" + height);
    }

    @Override public synchronized void confirm() { cancel(); }

    @Override public synchronized String reset() {
        cancel();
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
