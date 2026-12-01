package com.gameboost.app;

import java.io.*;
import java.util.*;
import java.util.regex.*;

/** Corre con permisos de shell (via Shizuku). Sigue vivo aunque se cierre la app. */
public class ShellService extends IShellService.Stub {
    // Guarda, por cada opcion activa, su valor y los comandos para deshacerla.
    private static final File STATE = new File("/data/local/tmp/gameboost_state.properties");
    private volatile int session = 0;
    private boolean fresh = true;

    public ShellService() {}

    @Override
    public void destroy() {
        restore();
        System.exit(0);
    }

    /** Cambia una opcion. El valor por defecto devuelve el ajuste original. */
    @Override
    public synchronized String set(String key, String value) {
        fresh = false;
        if (!key.matches("hz|gamemode|scale|sat|anim|dnd|headsup|awake|bright|perf")) return "Opcion desconocida";
        if (!value.matches(key.equals("gamemode") ? "[A-Za-z0-9._]*" : "[0-9.]*")) return "Valor no valido";

        Properties state = load();
        String undoOld = state.getProperty("undo." + key);
        if (undoOld != null) {
            runAll(undoOld);
            state.remove("undo." + key);
            state.remove("val." + key);
            if (!save(state)) return "No pude guardar el estado";
        }
        if (isDefault(key, value)) return "";

        StringBuilder apply = new StringBuilder();
        StringBuilder undo = new StringBuilder();
        switch (key) {
            case "hz":
                int hz = Math.round(Float.parseFloat(value));
                // Claves distintas segun el fabricante: las propias solo se tocan si ya existen.
                setting(apply, undo, "system", "peak_refresh_rate", hz + ".0", true);
                setting(apply, undo, "system", "min_refresh_rate", hz + ".0", true);
                setting(apply, undo, "system", "user_refresh_rate", String.valueOf(hz), false);
                setting(apply, undo, "secure", "miui_refresh_rate", String.valueOf(hz), false);
                break;
            case "gamemode":
                apply.append("cmd game mode performance ").append(value).append('\n');
                undo.append("cmd game mode standard ").append(value).append('\n');
                break;
            case "scale":
                String error = resolution(apply, undo, Integer.parseInt(value));
                if (error != null) return error;
                break;
            case "sat":
                int sat = Integer.parseInt(value);
                if (sat < 100) {
                    apply.append("cmd color_display set-saturation ").append(sat).append('\n');
                    undo.append("cmd color_display set-saturation 100\n");
                } else {
                    // Funcion interna de Android: algunos fabricantes la bloquean.
                    apply.append("service call SurfaceFlinger 1022 f ").append(sat / 100f).append('\n');
                    undo.append("service call SurfaceFlinger 1022 f 1.0\n");
                }
                break;
            case "anim":
                for (String k : new String[]{"window_animation_scale", "transition_animation_scale", "animator_duration_scale"}) {
                    setting(apply, undo, "global", k, value, true);
                }
                break;
            case "dnd":
                String zen = run("settings get global zen_mode").trim();
                String mode = zen.equals("1") ? "priority" : zen.equals("2") ? "none" : zen.equals("3") ? "alarms" : "off";
                apply.append("cmd notification set_dnd priority\n");
                undo.append("cmd notification set_dnd ").append(mode).append('\n');
                break;
            case "headsup":
                setting(apply, undo, "global", "heads_up_notifications_enabled", "0", true);
                break;
            case "awake":
                setting(apply, undo, "system", "screen_off_timeout", "1800000", true);
                break;
            case "bright":
                setting(apply, undo, "system", "screen_brightness_mode", "0", true);
                break;
            case "perf":
                apply.append("cmd power set-fixed-performance-mode-enabled true\n");
                undo.append("cmd power set-fixed-performance-mode-enabled false\n");
                break;
        }

        // Primero se guarda como deshacer, despues se aplica.
        state.setProperty("undo." + key, undo.toString());
        state.setProperty("val." + key, value);
        if (!save(state)) return "No pude guardar la copia de seguridad, no se cambio nada";
        return runAll(apply.toString());
    }

    @Override
    public synchronized String get(String key) {
        return load().getProperty("val." + key, "");
    }

    @Override
    public String action(String name) {
        if (name.equals("clean")) {
            run("am kill-all");
            return "Apps en segundo plano cerradas";
        }
        if (name.equals("shot")) {
            String file = "/sdcard/Pictures/GameBoost_" + System.currentTimeMillis() + ".png";
            String out = run("mkdir -p /sdcard/Pictures && screencap -p " + file);
            if (!new File(file).exists()) return "No se pudo capturar " + out;
            run("am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file://" + file);
            return "Captura guardada en Pictures";
        }
        if (name.equals("overlay")) {
            return run("appops set com.gameboost.app SYSTEM_ALERT_WINDOW allow");
        }
        if (name.equals("wifiadb")) {
            return run("settings put global adb_wifi_enabled 1");
        }
        return "Accion desconocida";
    }

    /** FPS de la app en pantalla segun SurfaceFlinger, o -1 si no se puede medir. */
    @Override
    public int fps() {
        Matcher top = Pattern.compile(" u\\d+ ([A-Za-z0-9._]+)/")
                .matcher(run("dumpsys activity activities | grep -E 'ResumedActivity'"));
        if (!top.find()) return -1;
        String pkg = top.group(1);
        int best = -1;
        int tried = 0;
        for (String line : run("dumpsys SurfaceFlinger --list").split("\n")) {
            if (!line.contains(pkg)) continue;
            String layer = line.trim();
            // Android 14+ envuelve el nombre en RequestedLayerState{...}
            if (layer.startsWith("RequestedLayerState{")) {
                layer = layer.substring(layer.indexOf('{') + 1);
                int end = layer.indexOf(" parentId");
                if (end > 0) layer = layer.substring(0, end);
                else if (layer.endsWith("}")) layer = layer.substring(0, layer.length() - 1);
            }
            best = Math.max(best, layerFps(layer));
            if (++tried >= 12) break;
        }
        return best;
    }

    private int layerFps(String layer) {
        StringBuilder out = new StringBuilder();
        try {
            Process p = new ProcessBuilder("dumpsys", "SurfaceFlinger", "--latency", layer).start();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                String line;
                while ((line = r.readLine()) != null) out.append(line).append('\n');
            }
            p.waitFor();
        } catch (Exception e) {
            return -1;
        }
        long now = System.nanoTime();
        long first = Long.MAX_VALUE, last = 0;
        int frames = 0;
        boolean data = false;
        for (String line : out.toString().split("\n")) {
            String[] parts = line.trim().split("\\s+");
            if (parts.length != 3) continue;
            long t;
            try {
                t = Long.parseLong(parts[1]);
            } catch (NumberFormatException e) {
                continue;
            }
            if (t <= 0 || t == Long.MAX_VALUE) continue;
            data = true;
            if (t > now - 1_000_000_000L && t <= now) {
                frames++;
                first = Math.min(first, t);
                last = Math.max(last, t);
            }
        }
        if (!data) return -1;
        if (frames < 2 || last == first) return frames;
        return (int) Math.round((frames - 1) * 1e9 / (last - first));
    }

    @Override
    public synchronized String startSession(String pkg) {
        if (!pkg.matches("[A-Za-z0-9._]+")) return "Paquete no valido";
        fresh = false;
        final int id = ++session;
        new Thread(() -> watch(pkg, id)).start();
        return "OK";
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
        Properties state = load();
        StringBuilder undo = new StringBuilder();
        for (String name : state.stringPropertyNames()) {
            if (name.startsWith("undo.")) undo.append(state.getProperty(name));
        }
        if (undo.length() == 0) return "No hay cambios pendientes";
        String out = runAll(undo.toString());
        STATE.delete();
        return "Todo restaurado" + (out.isEmpty() ? "" : "\n" + out);
    }

    /** Tras un reinicio, deshace lo que quedo aplicado. Solo actua en un servicio recien creado. */
    @Override
    public synchronized String recover() {
        if (!fresh) return "";
        fresh = false;
        return STATE.exists() ? restore() : "";
    }

    private static boolean isDefault(String key, String value) {
        if (value.isEmpty()) return true;
        if (key.equals("scale") || key.equals("sat")) return value.equals("100");
        if (key.equals("anim") || key.equals("gamemode")) return false;
        return value.equals("0");
    }

    private String resolution(StringBuilder apply, StringBuilder undo, int scale) {
        if (scale < 50 || scale > 100) return "Resolucion no valida";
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
        return null;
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

    private static Properties load() {
        Properties p = new Properties();
        if (STATE.exists()) {
            try (FileInputStream in = new FileInputStream(STATE)) {
                p.load(in);
            } catch (IOException ignored) {
            }
        }
        return p;
    }

    private static boolean save(Properties p) {
        File tmp = new File(STATE.getPath() + ".tmp");
        try (FileOutputStream out = new FileOutputStream(tmp)) {
            p.store(out, null);
        } catch (IOException e) {
            return false;
        }
        return tmp.renameTo(STATE);
    }

    /** Ejecuta linea por linea y devuelve solo los fallos. */
    private static String runAll(String script) {
        StringBuilder errors = new StringBuilder();
        for (String line : script.split("\n")) {
            if (line.isEmpty()) continue;
            StringBuilder out = new StringBuilder();
            if (exec(line, out) != 0) errors.append("No disponible: ").append(line).append('\n');
        }
        return errors.toString().trim();
    }

    private static String run(String cmd) {
        StringBuilder out = new StringBuilder();
        exec(cmd, out);
        return out.toString();
    }

    private static int exec(String cmd, StringBuilder out) {
        try {
            Process p = new ProcessBuilder("sh", "-c", cmd).redirectErrorStream(true).start();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                String line;
                while ((line = r.readLine()) != null) out.append(line).append('\n');
            }
            return p.waitFor();
        } catch (Exception e) {
            out.append(e.getMessage());
            return -1;
        }
    }
}
