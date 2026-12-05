package com.darkcat.app;

import android.content.ComponentName;
import android.content.Context;
import android.content.ServiceConnection;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import rikka.shizuku.Shizuku;

/** Conexion con Shizuku compartida por la pantalla principal y el menu flotante. */
final class Shell {
    interface Done { void accept(String out); }
    private interface Job { String run(IWmService s) throws Exception; }

    private static final Shell INSTANCE = new Shell();
    static Shell get() { return INSTANCE; }

    private final ExecutorService io = Executors.newCachedThreadPool();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final List<Runnable> listeners = new CopyOnWriteArrayList<>();
    private IWmService service;
    private boolean binding, started;
    private int users;
    private Shizuku.UserServiceArgs args;
    int[] nativeSize;

    private final ServiceConnection connection = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName n, IBinder b) {
            service = IWmService.Stub.asInterface(b);
            call(s -> s.readSize(), out -> { nativeSize = Projection.parseNative(out); changed(); });
        }
        @Override public void onServiceDisconnected(ComponentName n) { lost(); }
    };

    private final Shizuku.OnBinderReceivedListener received = this::connect;
    private final Shizuku.OnBinderDeadListener dead = this::lost;
    private final Shizuku.OnRequestPermissionResultListener permission = (code, result) -> connect();

    void retain(Context c, Runnable listener) {
        users++;
        listeners.add(listener);
        if (args == null) args = new Shizuku.UserServiceArgs(
                new ComponentName(c.getPackageName(), WmService.class.getName()))
                .daemon(false).processNameSuffix("wm").version(3);
        if (!started) {
            started = true;
            Shizuku.addBinderReceivedListenerSticky(received);
            Shizuku.addBinderDeadListener(dead);
            Shizuku.addRequestPermissionResultListener(permission);
        }
        connect();
    }

    void release(Runnable listener) {
        listeners.remove(listener);
        if (--users > 0) return;
        users = 0;
        started = false;
        Shizuku.removeBinderReceivedListener(received);
        Shizuku.removeBinderDeadListener(dead);
        Shizuku.removeRequestPermissionResultListener(permission);
        // Si queda una prueba sin confirmar, destroy() restaura la pantalla
        if (binding) try { Shizuku.unbindUserService(args, connection, true); } catch (Exception ignored) {}
        binding = false;
        service = null;
    }

    boolean running() {
        try { return Shizuku.pingBinder() && !Shizuku.isPreV11(); } catch (Exception e) { return false; }
    }

    boolean granted() {
        try { return running() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED; }
        catch (Exception e) { return false; }
    }

    boolean ready() { return granted() && service != null; }

    void connect() {
        if (args != null && users > 0 && granted() && service == null && !binding) {
            try { binding = true; Shizuku.bindUserService(args, connection); }
            catch (Exception e) { binding = false; }
        }
        changed();
    }

    private void lost() { service = null; binding = false; changed(); }

    private void changed() { main.post(() -> { for (Runnable r : listeners) r.run(); }); }

    private void call(Job job, Done done) {
        final IWmService s = service;
        if (s == null) { main.post(() -> done.accept("ERROR: Shizuku")); return; }
        io.execute(() -> {
            String result;
            try { result = job.run(s); } catch (Exception e) { result = "ERROR: " + e; }
            final String out = result == null ? "" : result.trim();
            main.post(() -> done.accept(out));
        });
    }

    void exec(String action, String arg, Done done) { call(s -> s.exec(action, arg), done); }
    void apply(int w, int h, int seconds, boolean fit, Done done) { call(s -> s.apply(w, h, seconds, fit), done); }
    void confirm() { call(s -> { s.confirm(); return ""; }, o -> {}); }
    void reset(Done done) { call(s -> s.reset(), done); }

    // ---------- Ajustes reversibles: se guarda el valor original antes del primer cambio ----------
    private static SharedPreferences originals(Context c) { return c.getSharedPreferences("originals", Context.MODE_PRIVATE); }

    /** done recibe "" si el sistema acepto el valor, o un texto que empieza por ERROR. */
    void put(Context c, String ns, String key, String value, Done done) {
        String id = ns + " " + key;
        exec("get", id, old -> {
            if (old.startsWith("ERROR")) { done.accept(old); return; }
            // Si el valor actual no se podria restaurar despues, no se toca
            if (!old.equals("null") && !old.isEmpty() && Tweaks.command("put", id + " " + old) == null) {
                done.accept("ERROR: " + key + " = " + old);
                return;
            }
            SharedPreferences o = originals(c);
            if (!o.contains(id)) o.edit().putString(id, old).apply();
            exec("put", id + " " + value, out -> {
                if (out.startsWith("ERROR")) { done.accept(out); return; }
                exec("get", id, now -> done.accept(same(now, value) ? "" : "ERROR: " + key + " = " + now));
            });
        });
    }

    private static boolean same(String a, String b) {
        try { return Math.abs(Double.parseDouble(a) - Double.parseDouble(b)) < 0.01; }
        catch (NumberFormatException e) { return a.equals(b); }
    }

    boolean hasChanges(Context c) { return !originals(c).getAll().isEmpty(); }

    /** Devuelve cada ajuste a su valor original. Solo olvida los que se restauraron bien. */
    void restoreAll(Context c, Done done) {
        SharedPreferences o = originals(c);
        restoreNext(o, new ArrayList<>(o.getAll().keySet()), 0, 0, done);
    }

    /** Restaura solo los ajustes indicados (por ejemplo los del Game Booster). */
    void restoreOnly(Context c, List<String> only, Done done) {
        SharedPreferences o = originals(c);
        List<String> ids = new ArrayList<>();
        for (String id : o.getAll().keySet()) if (only.contains(id)) ids.add(id);
        restoreNext(o, ids, 0, 0, done);
    }

    private void restoreNext(SharedPreferences o, List<String> ids, int i, int failed, Done done) {
        if (i >= ids.size()) { done.accept(failed == 0 ? "" : "ERROR: " + failed); return; }
        String id = ids.get(i), old = o.getString(id, "null");
        if (id.equals("fixed")) {
            exec("fixed", "false", out -> next(o, ids, i, failed, out, done));
        } else if (id.equals("dnd")) {
            exec("dnd", "off", out -> next(o, ids, i, failed, out, done));
        } else if (old.equals("null") || old.isEmpty()) {
            exec("delete", id, out -> next(o, ids, i, failed, out, done));
        } else {
            exec("put", id + " " + old, out -> next(o, ids, i, failed, out, done));
        }
    }

    private void next(SharedPreferences o, List<String> ids, int i, int failed, String out, Done done) {
        boolean bad = out.startsWith("ERROR");
        if (!bad) o.edit().remove(ids.get(i)).apply();
        restoreNext(o, ids, i + 1, failed + (bad ? 1 : 0), done);
    }

    /** Modo de rendimiento sostenido de Android (no todos los telefonos lo tienen). */
    void fixed(Context c, boolean on, Done done) {
        exec("fixed", String.valueOf(on), out -> {
            // Algunos sistemas responden con codigo 0 aunque no lo admitan
            String result = out.toLowerCase(java.util.Locale.ROOT).contains("fail") ? "ERROR: " + out : out;
            if (!result.startsWith("ERROR")) {
                if (on) originals(c).edit().putString("fixed", "false").apply();
                else originals(c).edit().remove("fixed").apply();
            }
            done.accept(result);
        });
    }

    java.util.Set<String> changed(Context c) { return new java.util.HashSet<>(originals(c).getAll().keySet()); }

    void dnd(Context c, boolean on, Done done) {
        exec("dnd", on ? "priority" : "off", out -> {
            if (!out.startsWith("ERROR")) {
                if (on) originals(c).edit().putString("dnd", "off").apply();
                else originals(c).edit().remove("dnd").apply();
            }
            done.accept(out);
        });
    }
}
