package com.whiskymaper.app;

import android.content.ComponentName;
import android.content.Context;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.os.IBinder;

import rikka.shizuku.Shizuku;

/** Conexión con el motor que Shizuku arranca. */
final class Link {
    static volatile IEngine engine;
    static Runnable onChange;
    private static boolean binding;
    private static Shizuku.UserServiceArgs args;

    private static final ServiceConnection CONNECTION = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName n, IBinder b) {
            binding = false;
            engine = IEngine.Stub.asInterface(b);
            changed();
        }
        @Override public void onServiceDisconnected(ComponentName n) {
            binding = false;
            engine = null;
            changed();
        }
    };

    private static void changed() { if (onChange != null) onChange.run(); }

    static String state() {
        if (engine != null) return "Shizuku conectado";
        try {
            if (!Shizuku.pingBinder()) return "Shizuku no está activo";
            if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) return "Falta permiso de Shizuku";
            return "Conectando…";
        } catch (RuntimeException e) {
            return "Shizuku no está activo";
        }
    }

    /** @param ask pide el permiso si aún no está concedido */
    static void connect(Context c, boolean ask) {
        try {
            if (engine != null || !Shizuku.pingBinder() || Shizuku.getVersion() < 11) return;
            if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                if (ask) Shizuku.requestPermission(7);
                return;
            }
            if (binding) return;
            if (args == null) {
                args = new Shizuku.UserServiceArgs(new ComponentName(c.getPackageName(), Engine.class.getName()))
                        .daemon(false).processNameSuffix("engine").version(2);
            }
            binding = true;
            Shizuku.bindUserService(args, CONNECTION);
        } catch (RuntimeException e) {
            binding = false;
        }
    }
}
