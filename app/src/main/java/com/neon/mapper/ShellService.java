package com.neon.mapper;

import java.io.BufferedReader;
import java.io.InputStreamReader;

/** Proceso con permisos de shell que Shizuku arranca para esta app. */
public class ShellService extends IShell.Stub {
    private volatile int generation;

    public ShellService() { }

    @Override public void destroy() { System.exit(0); }

    @Override public String run(String command) {
        try {
            Process p = new ProcessBuilder("sh", "-c", command).redirectErrorStream(true).start();
            StringBuilder out = new StringBuilder();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                String line;
                while ((line = r.readLine()) != null) out.append(line).append('\n');
            }
            int code = p.waitFor();
            return (code == 0 ? "OK" : "Error " + code) + "\n" + out;
        } catch (Exception e) {
            return "Error: " + e.getMessage();
        }
    }

    /** Aplica la resolución y la restaura sola a los 15 s si no se confirma. */
    @Override public synchronized String tryDisplay(int width, int height, int density) {
        final int mine = ++generation;
        new Thread(() -> {
            try { Thread.sleep(15000); } catch (InterruptedException ignored) { }
            synchronized (ShellService.this) {
                if (mine == generation) run("wm size reset; wm density reset");
            }
        }).start();
        return run("wm size " + width + "x" + height + " && wm density " + density);
    }

    @Override public synchronized void keepDisplay() { generation++; }
}
