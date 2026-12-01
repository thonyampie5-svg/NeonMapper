package com.gameboost.app;

import java.io.*;
import java.util.regex.*;

/** Corre con permisos de shell (via Shizuku). Sigue vivo aunque se cierre la app. */
public class ShellService extends IShellService.Stub {
    private static final File BACKUP = new File("/data/local/tmp/gameboost_restore.sh");
    private volatile int session = 0;

    public ShellService() {}

    @Override
    public void destroy() {
        restore();
        System.exit(0);
    }

    @Override
    public synchronized String startSession(String pkg, int hz, int scale, int saturation, String anim) {
        if (!pkg.matches("[A-Za-z0-9._]+")) return "Paquete no valido";
        if (anim != null && !anim.isEmpty() && !anim.matches("[0-9.]+")) return "Animacion no valida";
        restore();

        StringBuilder apply = new StringBuilder();
        StringBuilder undo = new StringBuilder();

        if (hz > 0) {
            // Claves distintas segun el fabricante: solo se tocan peak/min y las que ya existen.
            setting(apply, undo, "system", "peak_refresh_rate", hz + ".0", true);
            setting(apply, undo, "system", "min_refresh_rate", hz + ".0", true);
            setting(apply, undo, "system", "user_refresh_rate", String.valueOf(hz), false);
            setting(apply, undo, "secure", "miui_refresh_rate", String.valueOf(hz), false);
            apply.append("cmd game mode performance ").append(pkg).append('\n');
            undo.append("cmd game mode standard ").append(pkg).append('\n');
        }

        if (scale > 0 && scale < 100) {
            String size = run("wm size");
            Matcher phys = Pattern.compile("Physical size: (\\d+)x(\\d+)").matcher(size);
            Matcher over = Pattern.compile("Override size: (\\d+x\\d+)").matcher(size);
            String dens = run("wm density");
            Matcher pd = Pattern.compile("Physical density: (\\d+)").matcher(dens);
            Matcher od = Pattern.compile("Override density: (\\d+)").matcher(dens);
            if (!phys.find() || !pd.find()) return "No pude leer la resolucion:\n" + size + dens;
            boolean hasSize = over.find();
            boolean hasDens = od.find();
            int w = Integer.parseInt(phys.group(1)) * scale / 100 / 2 * 2;
            int h = Integer.parseInt(phys.group(2)) * scale / 100 / 2 * 2;
            int baseDensity = Integer.parseInt(hasDens ? od.group(1) : pd.group(1));
            // Si ya habia una resolucion personalizada, la densidad se ajusta respecto a ella.
            int baseWidth = Integer.parseInt(hasSize ? over.group(1).split("x")[0] : phys.group(1));
            int d = Math.max(72, Math.round(baseDensity * (float) w / baseWidth));
            apply.append("wm size ").append(w).append('x').append(h).append('\n');
            apply.append("wm density ").append(d).append('\n');
            undo.append("wm size ").append(hasSize ? over.group(1) : "reset").append('\n');
            undo.append("wm density ").append(hasDens ? od.group(1) : "reset").append('\n');
        }

        if (saturation != 100) {
            if (saturation < 100) {
                apply.append("cmd color_display set-saturation ").append(saturation).append('\n');
                undo.append("cmd color_display set-saturation 100\n");
            } else {
                // Funcion interna de Android: algunos fabricantes la bloquean.
                apply.append("service call SurfaceFlinger 1022 f ").append(saturation / 100f).append('\n');
                undo.append("service call SurfaceFlinger 1022 f 1.0\n");
            }
        }

        if (anim != null && !anim.isEmpty()) {
            for (String key : new String[]{"window_animation_scale", "transition_animation_scale", "animator_duration_scale"}) {
                setting(apply, undo, "global", key, anim, true);
            }
        }

        // Primero se guarda como deshacer, despues se aplica.
        try (FileWriter f = new FileWriter(BACKUP)) {
            f.write(undo.toString());
        } catch (IOException e) {
            return "No pude guardar la copia de seguridad, no se cambio nada: " + e.getMessage();
        }

        StringBuilder log = new StringBuilder();
        for (String line : apply.toString().split("\n")) {
            if (line.isEmpty()) continue;
            String out = run(line).trim();
            log.append("> ").append(line).append('\n');
            if (!out.isEmpty()) log.append(out).append('\n');
        }

        final int id = ++session;
        new Thread(() -> watch(pkg, id)).start();
        return "OK\n" + log;
    }

    /** Espera a que el juego abra y restaura cuando deja de estar en pantalla. */
    private void watch(String pkg, int id) {
        boolean seen = false;
        int away = 0;
        long start = System.currentTimeMillis();
        while (id == session) {
            try {
                Thread.sleep(1500);
            } catch (InterruptedException e) {
                return;
            }
            String top = run("dumpsys activity activities | grep -E 'ResumedActivity'");
            if (top.contains(" " + pkg + "/")) {
                seen = true;
                away = 0;
            } else if (seen) {
                away++;
            }
            if (away >= 4 || (!seen && System.currentTimeMillis() - start > 45000)) {
                synchronized (this) {
                    if (id == session) restore();
                }
                return;
            }
        }
    }

    @Override
    public synchronized String restore() {
        session++;
        if (!BACKUP.exists()) return "No hay cambios pendientes";
        String out = run("sh " + BACKUP.getPath());
        BACKUP.delete();
        return "Restaurado\n" + out;
    }

    /** Si el telefono se reinicio a mitad de una sesion, deshace lo que quedo aplicado. */
    @Override
    public synchronized String recover() {
        return session == 0 ? restore() : "";
    }

    private void setting(StringBuilder apply, StringBuilder undo, String ns, String key, String value, boolean create) {
        String old = run("settings get " + ns + " " + key).trim();
        boolean missing = old.equals("null") || old.isEmpty();
        if (missing && !create) return;
        if (!missing && !old.matches("[A-Za-z0-9._-]+")) return;
        apply.append("settings put ").append(ns).append(' ').append(key).append(' ').append(value).append('\n');
        if (missing) undo.append("settings delete ").append(ns).append(' ').append(key).append('\n');
        else undo.append("settings put ").append(ns).append(' ').append(key).append(' ').append(old).append('\n');
    }

    private static String run(String cmd) {
        StringBuilder out = new StringBuilder();
        try {
            Process p = new ProcessBuilder("sh", "-c", cmd).redirectErrorStream(true).start();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                String line;
                while ((line = r.readLine()) != null) out.append(line).append('\n');
            }
            p.waitFor();
        } catch (Exception e) {
            out.append(e.getMessage());
        }
        return out.toString();
    }
}
