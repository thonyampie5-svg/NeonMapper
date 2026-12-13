package com.whiskymaper.app;

import java.util.function.Consumer;

/** Ejecuta una orden en el motor sin bloquear la interfaz. */
final class Shell {
    static void run(String command, Consumer<String> done) {
        new Thread(() -> {
            IEngine e = Link.engine;
            if (e == null) return;
            try {
                String out = e.exec(command);
                if (done != null) done.accept(out);
            } catch (Exception ignored) { }
        }).start();
    }
}
