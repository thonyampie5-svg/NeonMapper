package com.gameboost.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import java.util.*;
import rikka.shizuku.Shizuku;

public class MainActivity extends Activity {
    private static final class App {
        String pkg, name;
        ResolveInfo info;
    }

    private SharedPreferences prefs;
    private TextView status, selectedName;
    private GridLayout grid;
    private LinearLayout options;
    private final List<App> apps = new ArrayList<>();
    private final Map<String, String> values = new HashMap<>();
    private Set<String> games;
    private String selected = "";

    private final Shizuku.OnBinderReceivedListener onBinder = () -> Shell.connect(this);
    private final Shizuku.OnRequestPermissionResultListener onPermission = (code, result) -> {
        if (result == PackageManager.PERMISSION_GRANTED) Shell.connect(this);
        else Shell.report("Permiso de Shizuku denegado");
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("gameboost", MODE_PRIVATE);
        loadApps();
        loadGames();

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = Controls.dp(this, 18);
        root.setPadding(pad, pad * 2, pad, pad * 2);

        ImageView cover = new ImageView(this);
        cover.setImageResource(R.drawable.portada);
        cover.setAdjustViewBounds(true);
        cover.setContentDescription("GameBoost");
        root.addView(cover, new LinearLayout.LayoutParams(-1, -2));

        status = Controls.label(this, root, "Abre Shizuku e inicia el servicio");
        Shell.status = text -> status.setText(text);
        action(root, "Conectar Shizuku", false, v -> Shell.connect(this));

        Controls.label(this, root, "Mis juegos (manten pulsado para quitar)");
        grid = new GridLayout(this);
        grid.setColumnCount(4);
        root.addView(grid);

        selectedName = Controls.label(this, root, "");
        options = new LinearLayout(this);
        options.setOrientation(LinearLayout.VERTICAL);
        root.addView(options);

        Switch floating = new Switch(this);
        floating.setText("Abrir menu flotante al jugar");
        floating.setChecked(prefs.getBoolean("floating", true));
        floating.setOnCheckedChangeListener((v, on) -> prefs.edit().putBoolean("floating", on).apply());
        root.addView(floating);

        action(root, "APLICAR Y JUGAR", true, v -> play());
        action(root, "Abrir menu flotante", false, v -> startMenu(null));
        action(root, "Cerrar menu flotante", false, v -> stopService(new Intent(this, OverlayService.class)));
        action(root, "Restaurar ahora", false, v -> {
            if (Shell.service == null) Shell.connect(this);
            else Shell.call(s -> s.restore(), Shell::report);
        });

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Controls.DARK);
        scroll.addView(root);
        setContentView(scroll);

        if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 2);

        select(games.contains(prefs.getString("last", "")) ? prefs.getString("last", "")
                : games.isEmpty() ? "" : games.iterator().next());

        Shizuku.addRequestPermissionResultListener(onPermission);
        Shizuku.addBinderReceivedListenerSticky(onBinder);
    }

    @Override
    protected void onDestroy() {
        Shizuku.removeBinderReceivedListener(onBinder);
        Shizuku.removeRequestPermissionResultListener(onPermission);
        Shell.status = null;
        super.onDestroy();
    }

    private void loadApps() {
        PackageManager pm = getPackageManager();
        Intent query = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        Set<String> seen = new HashSet<>();
        for (ResolveInfo r : pm.queryIntentActivities(query, 0)) {
            App a = new App();
            a.pkg = r.activityInfo.packageName;
            if (a.pkg.equals(getPackageName()) || !seen.add(a.pkg)) continue;
            a.name = r.loadLabel(pm).toString();
            a.info = r;
            apps.add(a);
        }
        apps.sort((x, y) -> x.name.compareToIgnoreCase(y.name));
    }

    /** La primera vez agrega las apps que Android marca como juegos. */
    @SuppressWarnings("deprecation")
    private void loadGames() {
        Set<String> saved = prefs.getStringSet("games", null);
        games = new LinkedHashSet<>();
        if (saved != null) {
            games.addAll(saved);
            return;
        }
        for (App a : apps) {
            ApplicationInfo i = a.info.activityInfo.applicationInfo;
            boolean game = (i.flags & ApplicationInfo.FLAG_IS_GAME) != 0
                    || (Build.VERSION.SDK_INT >= 26 && i.category == ApplicationInfo.CATEGORY_GAME);
            if (game) games.add(a.pkg);
        }
        saveGames();
    }

    private void saveGames() {
        prefs.edit().putStringSet("games", new HashSet<>(games)).apply();
    }

    private void drawGrid() {
        grid.removeAllViews();
        int width = (getResources().getDisplayMetrics().widthPixels - Controls.dp(this, 36)) / 4;
        for (App a : apps) {
            if (!games.contains(a.pkg)) continue;
            View tile = tile(a.name, a.pkg.equals(selected));
            ((ImageView) ((LinearLayout) tile).getChildAt(0)).setImageDrawable(a.info.loadIcon(getPackageManager()));
            tile.setOnClickListener(v -> select(a.pkg));
            tile.setOnLongClickListener(v -> {
                games.remove(a.pkg);
                saveGames();
                select(a.pkg.equals(selected) ? "" : selected);
                return true;
            });
            grid.addView(tile, new ViewGroup.LayoutParams(width, -2));
        }
        View add = tile("Anadir", false);
        ((ImageView) ((LinearLayout) add).getChildAt(0)).setImageResource(android.R.drawable.ic_input_add);
        add.setOnClickListener(v -> pickApp());
        grid.addView(add, new ViewGroup.LayoutParams(width, -2));
    }

    private View tile(String name, boolean active) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        int p = Controls.dp(this, 6);
        box.setPadding(p, p, p, p);
        if (active) box.setBackgroundColor(Controls.CARD);
        int size = Controls.dp(this, 52);
        box.addView(new ImageView(this), new LinearLayout.LayoutParams(size, size));
        TextView t = new TextView(this);
        t.setText(name);
        t.setTextSize(12);
        t.setTextColor(active ? Controls.CYAN : 0xFFFFFFFF);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setGravity(Gravity.CENTER);
        box.addView(t, new LinearLayout.LayoutParams(-1, -2));
        return box;
    }

    private void pickApp() {
        ArrayAdapter<App> adapter = new ArrayAdapter<App>(this, 0, apps) {
            @Override public View getView(int pos, View old, ViewGroup parent) {
                TextView t = old instanceof TextView ? (TextView) old : new TextView(getContext());
                App a = getItem(pos);
                int size = Controls.dp(getContext(), 40);
                android.graphics.drawable.Drawable icon = a.info.loadIcon(getPackageManager());
                icon.setBounds(0, 0, size, size);
                t.setCompoundDrawables(icon, null, null, null);
                t.setCompoundDrawablePadding(size / 3);
                t.setGravity(Gravity.CENTER_VERTICAL);
                t.setPadding(size / 2, size / 4, size / 2, size / 4);
                t.setTextSize(16);
                t.setText(a.name);
                return t;
            }
        };
        new AlertDialog.Builder(this).setTitle("Anadir juego o app")
                .setAdapter(adapter, (d, which) -> {
                    games.add(apps.get(which).pkg);
                    saveGames();
                    select(apps.get(which).pkg);
                }).show();
    }

    /** Cada juego guarda su propio perfil. */
    private void select(String pkg) {
        selected = pkg;
        String name = "";
        for (App a : apps) if (a.pkg.equals(pkg)) name = a.name;
        if (name.isEmpty()) selected = "";
        selectedName.setText(selected.isEmpty() ? "Anade y elige un juego" : "Perfil de " + name);
        values.clear();
        for (String key : Controls.KEYS) {
            values.put(key, prefs.getString(selected + "/" + key, Controls.defaultOf(key)));
        }
        options.removeAllViews();
        if (!selected.isEmpty()) {
            prefs.edit().putString("last", selected).apply();
            Controls.build(this, options, values,
                    (key, value) -> prefs.edit().putString(selected + "/" + key, value).apply());
        }
        drawGrid();
    }

    private void play() {
        if (Shell.service == null) { Shell.connect(this); toast("Primero conecta Shizuku"); return; }
        if (selected.isEmpty()) { toast("Elige un juego"); return; }
        final String pkg = selected;
        final Map<String, String> profile = new HashMap<>(values);
        final Intent game = getPackageManager().getLaunchIntentForPackage(pkg);
        if (game == null) { toast("No se puede abrir ese juego"); return; }
        Runnable launch = () -> {
            final StringBuilder errors = new StringBuilder();
            Shell.call(s -> {
                s.restore();
                for (String key : Controls.KEYS) {
                    String out = s.set(key, profile.get(key));
                    if (!out.isEmpty()) errors.append(out).append('\n');
                }
                if (!"0".equals(profile.get("hz"))) s.set("gamemode", pkg);
                return s.startSession(pkg);
            }, result -> {
                if (result.equals("OK")) {
                    Shell.report(errors.length() == 0 ? "Perfil aplicado" : errors.toString());
                    startActivity(game);
                } else {
                    Shell.report(result);
                }
            });
        };
        if (prefs.getBoolean("floating", true)) startMenu(launch);
        else launch.run();
    }

    /** Pide el permiso de ventana flotante (con Shizuku o desde Ajustes) y abre el menu. */
    private void startMenu(Runnable then) {
        if (Settings.canDrawOverlays(this)) {
            Intent menu = new Intent(this, OverlayService.class);
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(menu);
            else startService(menu);
            if (then != null) then.run();
            return;
        }
        if (Shell.service == null) { askOverlay(); return; }
        Shell.call(s -> s.action("overlay"), out -> status.postDelayed(() -> {
            if (Settings.canDrawOverlays(this)) startMenu(then);
            else askOverlay();
        }, 600));
    }

    private void askOverlay() {
        toast("Activa 'Mostrar sobre otras apps' y vuelve");
        startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + getPackageName())));
    }

    private void action(LinearLayout root, String text, boolean main, View.OnClickListener click) {
        Button b = Controls.button(this, text, main);
        b.setOnClickListener(click);
        root.addView(b);
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
}
