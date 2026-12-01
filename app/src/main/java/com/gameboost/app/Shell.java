package com.gameboost.app;

import android.content.ComponentName;
import android.content.Context;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import rikka.shizuku.Shizuku;

/** Conexion unica con Shizuku, compartida por la pantalla y el menu flotante. */
final class Shell {
    interface Task { String run(IShellService s) throws Exception; }
    interface Result { void show(String text); }

    static IShellService service;
    static Result status;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final ExecutorService WORK = Executors.newSingleThreadExecutor();

    private static final ServiceConnection CONNECTION = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName n, IBinder b) {
            service = IShellService.Stub.asInterface(b);
            report(L.t("Shizuku conectado", "Shizuku connected", "Shizuku conectado"));
            call(s -> s.recover(), Shell::report);
        }
        @Override public void onServiceDisconnected(ComponentName n) {
            service = null;
            report(L.t("Servicio desconectado", "Service disconnected", "Servico desconectado"));
        }
    };

    static void connect(Context c) {
        if (!Shizuku.pingBinder()) {
            report(L.t("Shizuku no esta activo", "Shizuku is not running", "Shizuku nao esta ativo"));
        } else if (Shizuku.isPreV11()) {
            report(L.t("Actualiza Shizuku", "Update Shizuku", "Atualize o Shizuku"));
        } else if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            Shizuku.requestPermission(1);
        } else if (service == null) {
            Shizuku.UserServiceArgs args = new Shizuku.UserServiceArgs(
                    new ComponentName(c.getPackageName(), ShellService.class.getName()))
                    .daemon(true).processNameSuffix("shell").version(4);
            Shizuku.bindUserService(args, CONNECTION);
        }
    }

    static void report(String text) {
        if (status != null && !text.isEmpty()) status.show(L.msg(text));
    }

    /** Ejecuta en segundo plano y en orden; el resultado llega al hilo principal. */
    static void call(Task task, Result result) {
        WORK.execute(() -> {
            String text;
            try {
                IShellService s = service;
                text = s == null ? L.t("Shizuku no esta conectado", "Shizuku not connected", "Shizuku nao conectado") : task.run(s);
            } catch (Exception e) {
                text = "Error: " + e.getMessage();
            }
            final String out = text;
            MAIN.post(() -> result.show(L.msg(out)));
        });
    }
}
