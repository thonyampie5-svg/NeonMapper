package com.gameboost.app;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.os.IBinder;
import android.view.Display;
import android.view.View;
import android.widget.*;
import java.util.*;
import rikka.shizuku.Shizuku;

public class MainActivity extends Activity {
    private IShellService shell;
    private TextView status;
    private Spinner games, hz, anim;
    private SeekBar scale, saturation;
    private final List<String> packages = new ArrayList<>();
    private final List<Integer> rates = new ArrayList<>();
    private final String[] animValues = {"", "1.0", "0.75", "0.5", "0.25", "0"};
    private boolean bound = false;

    private Shizuku.UserServiceArgs args;

    private final ServiceConnection connection = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName n, IBinder b) {
            shell = IShellService.Stub.asInterface(b);
            status.setText("Shizuku conectado");
            background(() -> shell.recover());
        }
        @Override public void onServiceDisconnected(ComponentName n) {
            shell = null;
            bound = false;
            status.setText("Servicio desconectado");
        }
    };

    private final Shizuku.OnBinderReceivedListener onBinder = this::connect;
    private final Shizuku.OnRequestPermissionResultListener onPermission = (code, result) -> {
        if (result == PackageManager.PERMISSION_GRANTED) connect();
        else status.setText("Permiso de Shizuku denegado");
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        args = new Shizuku.UserServiceArgs(new ComponentName(getPackageName(), ShellService.class.getName()))
                .daemon(true).processNameSuffix("shell").version(1);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        root.setPadding(pad, pad * 2, pad, pad * 2);

        ImageView cover = new ImageView(this);
        cover.setImageResource(R.drawable.portada);
        cover.setAdjustViewBounds(true);
        cover.setContentDescription("GameBoost");
        root.addView(cover, new LinearLayout.LayoutParams(-1, -2));
        status = label(root, "Abre Shizuku e inicia el servicio");
        button(root, "Conectar Shizuku", v -> connect());

        label(root, "Juego");
        games = spinner(root, loadApps());

        label(root, "Tasa de refresco (solo las que soporta tu pantalla)");
        TreeSet<Integer> found = new TreeSet<>(Collections.reverseOrder());
        Display display = getWindowManager().getDefaultDisplay();
        for (Display.Mode m : display.getSupportedModes()) found.add(Math.round(m.getRefreshRate()));
        List<String> names = new ArrayList<>();
        for (int r : found) { rates.add(r); names.add(r + " Hz"); }
        rates.add(0);
        names.add("No cambiar");
        hz = spinner(root, names);

        scale = slider(root, "Resolucion", 50, 100, 100);
        saturation = slider(root, "Saturacion de color", 0, 200, 100);

        label(root, "Animaciones (menor = mas rapidas)");
        anim = spinner(root, Arrays.asList("No cambiar", "1x", "0.75x", "0.5x", "0.25x", "Desactivadas"));

        button(root, "APLICAR Y JUGAR", v -> play());
        button(root, "Restaurar ahora", v -> {
            if (shell == null) connect();
            else background(() -> shell.restore());
        });

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(0xFF050816);
        scroll.addView(root);
        setContentView(scroll);

        Shizuku.addRequestPermissionResultListener(onPermission);
        Shizuku.addBinderReceivedListenerSticky(onBinder);
    }

    @Override
    protected void onDestroy() {
        Shizuku.removeBinderReceivedListener(onBinder);
        Shizuku.removeRequestPermissionResultListener(onPermission);
        // remove = false: el servicio sigue vigilando el juego.
        if (bound && Shizuku.pingBinder()) Shizuku.unbindUserService(args, connection, false);
        super.onDestroy();
    }

    private void connect() {
        if (!Shizuku.pingBinder()) {
            status.setText("Shizuku no esta activo");
        } else if (Shizuku.isPreV11()) {
            status.setText("Actualiza Shizuku");
        } else if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            Shizuku.requestPermission(1);
        } else if (shell == null) {
            Shizuku.bindUserService(args, connection);
            bound = true;
        }
    }

    private void play() {
        if (shell == null) { connect(); toast("Primero conecta Shizuku"); return; }
        int pos = games.getSelectedItemPosition();
        if (pos < 0 || pos >= packages.size()) return;
        final String pkg = packages.get(pos);
        final int rate = rates.get(hz.getSelectedItemPosition());
        final int sc = scale.getProgress() + 50;
        final int sat = saturation.getProgress();
        final String an = animValues[anim.getSelectedItemPosition()];
        new Thread(() -> {
            try {
                String result = shell.startSession(pkg, rate, sc, sat, an);
                runOnUiThread(() -> {
                    status.setText(result);
                    Intent i = getPackageManager().getLaunchIntentForPackage(pkg);
                    if (result.startsWith("OK") && i != null) startActivity(i);
                });
            } catch (Exception e) {
                runOnUiThread(() -> status.setText("Error: " + e.getMessage()));
            }
        }).start();
    }

    private interface Task { String run() throws Exception; }

    private void background(Task task) {
        new Thread(() -> {
            String text;
            try { text = task.run(); } catch (Exception e) { text = "Error: " + e.getMessage(); }
            final String result = text;
            runOnUiThread(() -> { if (!result.isEmpty()) status.setText(result); });
        }).start();
    }

    private List<String> loadApps() {
        PackageManager pm = getPackageManager();
        Intent query = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> list = pm.queryIntentActivities(query, 0);
        list.sort((x, y) -> x.loadLabel(pm).toString().compareToIgnoreCase(y.loadLabel(pm).toString()));
        List<String> names = new ArrayList<>();
        for (ResolveInfo r : list) {
            String p = r.activityInfo.packageName;
            if (p.equals(getPackageName()) || packages.contains(p)) continue;
            packages.add(p);
            names.add(r.loadLabel(pm).toString());
        }
        return names;
    }

    private TextView label(LinearLayout root, String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setPadding(0, 24, 0, 8);
        root.addView(t);
        return t;
    }

    private void button(LinearLayout root, String text, View.OnClickListener click) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(0xFF050816);
        b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF00E5FF));
        b.setOnClickListener(click);
        root.addView(b);
    }

    private Spinner spinner(LinearLayout root, List<String> items) {
        Spinner s = new Spinner(this);
        ArrayAdapter<String> a = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, items);
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        s.setAdapter(a);
        root.addView(s);
        return s;
    }

    private SeekBar slider(LinearLayout root, String name, int min, int max, int value) {
        TextView t = label(root, name + ": " + value + "%");
        SeekBar s = new SeekBar(this);
        s.setMax(max - min);
        s.setProgress(value - min);
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int p, boolean user) { t.setText(name + ": " + (p + min) + "%"); }
            @Override public void onStartTrackingTouch(SeekBar bar) {}
            @Override public void onStopTrackingTouch(SeekBar bar) {}
        });
        root.addView(s);
        return s;
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
}
