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
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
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
    private TextView status, live;
    private LinearLayout content, grid;
    private int section = 0;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable liveTick = new Runnable() {
        @Override public void run() {
            if (live == null) return;
            Shell.call(s -> String.valueOf(s.fps()), text -> {
                if (live != null) live.setText(Stats.read(MainActivity.this, Stats.parse(text), "\n"));
            });
            handler.postDelayed(this, 1500);
        }
    };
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
        L.load(this);
        prefs = L.prefs(this);
        loadApps();
        loadGames();
        if (b != null) section = b.getInt("section");
        selected = prefs.getString("last", "");
        if (!games.contains(selected)) selected = games.isEmpty() ? "" : games.iterator().next();

        LinearLayout root = new LinearLayout(this);
        root.setBackgroundColor(Controls.DARK);

        LinearLayout nav = column();
        int pad = Controls.dp(this, 10);
        nav.setPadding(pad, pad, pad, pad);
        ImageView cover = new ImageView(this);
        cover.setImageResource(R.drawable.portada);
        cover.setAdjustViewBounds(true);
        cover.setContentDescription("GameBoost");
        nav.addView(cover, new LinearLayout.LayoutParams(-1, -2));
        String[] names = {L.t("Juegos", "Games", "Jogos"), L.t("Rendimiento", "Performance", "Desempenho"),
                L.t("Miras", "Crosshairs", "Miras"), L.t("Estadisticas", "Stats", "Estatisticas"),
                L.t("Ajustes", "Settings", "Ajustes")};
        List<Button> tabs = new ArrayList<>();
        for (int i = 0; i < names.length; i++) {
            final int index = i;
            Button tab = Controls.button(this, names[i], i == section);
            tab.setOnClickListener(v -> {
                section = index;
                for (int k = 0; k < tabs.size(); k++) {
                    tabs.get(k).setTextColor(k == index ? Controls.DARK : 0xFFFFFFFF);
                    tabs.get(k).setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                            k == index ? Controls.CYAN : Controls.CARD));
                }
                render();
            });
            tabs.add(tab);
            nav.addView(tab);
        }
        ScrollView side = new ScrollView(this);
        side.addView(nav);
        root.addView(side, new LinearLayout.LayoutParams(Controls.dp(this, 170), -1));

        LinearLayout main = column();
        main.setPadding(pad, pad / 2, pad * 2, 0);
        status = Controls.label(this, main, L.t("Abre Shizuku e inicia el servicio",
                "Open Shizuku and start the service", "Abra o Shizuku e inicie o servico"));
        status.setMaxLines(3);
        Shell.status = text -> status.setText(text);
        content = column();
        ScrollView scroll = new ScrollView(this);
        scroll.addView(content);
        main.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        root.addView(main, new LinearLayout.LayoutParams(0, -1, 1));
        setContentView(root);
        render();

        Shizuku.addRequestPermissionResultListener(onPermission);
        Shizuku.addBinderReceivedListenerSticky(onBinder);
    }

    @Override
    protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putInt("section", section);
    }

    @Override
    public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        // Pantalla completa, como una consola.
        if (focus) getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (content != null) render();
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(liveTick);
        super.onPause();
    }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private void render() {
        handler.removeCallbacks(liveTick);
        live = null;
        grid = null;
        content.removeAllViews();
        if (section == 0) gamesPage();
        else if (section == 1) profilePage();
        else if (section == 2) aimPage();
        else if (section == 3) statsPage();
        else settingsPage();
    }

    private void gamesPage() {
        Controls.label(this, content, L.t("Mis juegos (manten pulsado para quitar)",
                "My games (long press to remove)", "Meus jogos (segure para remover)"));
        HorizontalScrollView row = new HorizontalScrollView(this);
        grid = new LinearLayout(this);
        row.addView(grid);
        content.addView(row);
        drawGrid();
        action(content, "\u25B6  " + L.t("APLICAR Y JUGAR", "APPLY AND PLAY", "APLICAR E JOGAR"), true, v -> play());
        action(content, L.t("Restaurar ahora", "Restore now", "Restaurar agora"), false, v -> {
            if (Shell.service == null) Shell.connect(this);
            else Shell.call(s -> s.restore(), Shell::report);
        });
        Switch floating = new Switch(this);
        floating.setText(L.t("Abrir menu flotante al jugar", "Open floating menu when playing", "Abrir menu flutuante ao jogar"));
        floating.setChecked(prefs.getBoolean("floating", true));
        floating.setOnCheckedChangeListener((v, on) -> prefs.edit().putBoolean("floating", on).apply());
        content.addView(floating);
    }

    /** Cada juego guarda su propio perfil. */
    private void profilePage() {
        loadProfile();
        if (selected.isEmpty()) {
            Controls.label(this, content, L.t("Primero anade un juego", "Add a game first", "Adicione um jogo primeiro"));
            return;
        }
        Controls.label(this, content, L.t("Perfil de ", "Profile: ", "Perfil de ") + nameOf(selected));
        final String pkg = selected;
        Controls.build(this, content, values,
                (key, value) -> prefs.edit().putString(pkg + "/" + key, value).apply());
    }

    private void aimPage() {
        FrameLayout box = new FrameLayout(this);
        box.setBackgroundColor(Controls.CARD);
        final CrosshairView preview = new CrosshairView(this);
        box.addView(preview, new FrameLayout.LayoutParams(-1, -1));
        content.addView(box, new LinearLayout.LayoutParams(-1, Controls.dp(this, 90)));
        Controls.overlayOptions(this, content, () -> {
            preview.invalidate();
            if (OverlayService.running != null) OverlayService.running.refresh();
        });
        menuButtons();
    }

    private void statsPage() {
        live = Controls.label(this, content, Stats.read(this, -1, "\n"));
        live.setTextSize(20);
        live.setTypeface(android.graphics.Typeface.MONOSPACE);
        Controls.label(this, content, L.t("Los FPS son los de la app en pantalla. -- significa que tu equipo no permite medirlos.",
                "FPS belong to the app on screen. -- means your device does not allow measuring them.",
                "O FPS e do app na tela. -- significa que o aparelho nao permite medir."));
        Switch hud = new Switch(this);
        hud.setText(L.t("Estadisticas en pantalla", "On-screen stats", "Estatisticas na tela"));
        hud.setChecked(prefs.getBoolean("hud", false));
        hud.setOnCheckedChangeListener((v, on) -> {
            prefs.edit().putBoolean("hud", on).apply();
            if (OverlayService.running != null) OverlayService.running.refresh();
            else if (on) startMenu(null);
        });
        content.addView(hud);
        menuButtons();
        handler.post(liveTick);
    }

    private void menuButtons() {
        action(content, L.t("Abrir menu flotante", "Open floating menu", "Abrir menu flutuante"), true, v -> startMenu(null));
        action(content, L.t("Cerrar menu flotante", "Close floating menu", "Fechar menu flutuante"), false,
                v -> stopService(new Intent(this, OverlayService.class)));
    }

    private void settingsPage() {
        Controls.pick(this, content, L.t("Idioma", "Language", "Idioma"),
                new String[]{"Espanol", "English", "Portugues"}, L.lang, i -> {
                    prefs.edit().putInt("lang", i).apply();
                    if (OverlayService.running != null) stopService(new Intent(this, OverlayService.class));
                    recreate();
                });

        Controls.label(this, content, L.t("Permisos", "Permissions", "Permissoes"));
        boolean shizuku = Shizuku.pingBinder() && !Shizuku.isPreV11()
                && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED;
        permission("Shizuku", shizuku, v -> Shell.connect(this));
        permission(L.t("Mostrar sobre otras apps", "Display over other apps", "Sobrepor outros apps"),
                Settings.canDrawOverlays(this), v -> askOverlay());
        boolean notifications = Build.VERSION.SDK_INT < 24
                || getSystemService(android.app.NotificationManager.class).areNotificationsEnabled();
        permission(L.t("Notificaciones", "Notifications", "Notificacoes"), notifications, v -> {
            if (Build.VERSION.SDK_INT >= 26) {
                open(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
            } else {
                open(appDetails());
            }
        });
        boolean battery = getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName());
        permission(L.t("Sin restriccion de bateria", "No battery restriction", "Sem restricao de bateria"), battery,
                v -> open(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)));
        action(content, L.t("Ficha de la app en Ajustes", "App info in Settings", "Informacoes do app"), false,
                v -> open(appDetails()));

        Controls.label(this, content, L.t(
                "Depuracion inalambrica (Android 11+)\n1. Activala en Opciones de desarrollador.\n2. En Shizuku elige Emparejar y escribe el codigo.\n3. Pulsa Iniciar en Shizuku y vuelve aqui.",
                "Wireless debugging (Android 11+)\n1. Turn it on in Developer options.\n2. In Shizuku choose Pairing and enter the code.\n3. Tap Start in Shizuku and come back.",
                "Depuracao sem fio (Android 11+)\n1. Ative nas Opcoes do desenvolvedor.\n2. No Shizuku escolha Parear e digite o codigo.\n3. Toque em Iniciar no Shizuku e volte."));
        action(content, L.t("Abrir depuracion inalambrica", "Open wireless debugging", "Abrir depuracao sem fio"), false,
                v -> open(new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
                        .putExtra(":settings:fragment_args_key", "toggle_adb_wireless")));
        action(content, L.t("Abrir Shizuku", "Open Shizuku", "Abrir Shizuku"), false, v -> {
            Intent i = getPackageManager().getLaunchIntentForPackage("moe.shizuku.privileged.api");
            if (i != null) open(i);
            else toast(L.t("Shizuku no esta instalado", "Shizuku is not installed", "Shizuku nao esta instalado"));
        });
        action(content, L.t("Reactivar depuracion inalambrica", "Re-enable wireless debugging", "Reativar depuracao sem fio"), false,
                v -> Shell.call(s -> s.action("wifiadb"), text -> toast(text.isEmpty() ? "OK" : text)));
        action(content, L.t("Conectar", "Connect", "Conectar"), true, v -> Shell.connect(this));
    }

    private void permission(String name, boolean granted, View.OnClickListener click) {
        action(content, (granted ? "\u2714  " : "\u2716  ") + name, false, click);
    }

    private Intent appDetails() {
        return new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()));
    }

    private void open(Intent i) {
        try {
            startActivity(i);
        } catch (android.content.ActivityNotFoundException e) {
            toast(L.t("Tu equipo no tiene esa pantalla", "Your device lacks that screen", "Seu aparelho nao tem essa tela"));
        }
    }

    @Override
    protected void onDestroy() {
        Shizuku.removeBinderReceivedListener(onBinder);
        Shizuku.removeRequestPermissionResultListener(onPermission);
        Shell.status = null;
        handler.removeCallbacksAndMessages(null);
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
        if (grid == null) return;
        grid.removeAllViews();
        int width = Controls.dp(this, 120);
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
            grid.addView(tile, new LinearLayout.LayoutParams(width, -2));
        }
        View add = tile(L.t("Anadir", "Add", "Adicionar"), false);
        ((ImageView) ((LinearLayout) add).getChildAt(0)).setImageResource(android.R.drawable.ic_input_add);
        add.setOnClickListener(v -> pickApp());
        grid.addView(add, new LinearLayout.LayoutParams(width, -2));
    }

    private View tile(String name, boolean active) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        int p = Controls.dp(this, 6);
        box.setPadding(p, p * 2, p, p * 2);
        box.setFocusable(true);
        if (active) box.setBackgroundColor(Controls.CARD);
        int size = Controls.dp(this, 72);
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
        new AlertDialog.Builder(this).setTitle(L.t("Anadir juego o app", "Add game or app", "Adicionar jogo ou app"))
                .setAdapter(adapter, (d, which) -> {
                    games.add(apps.get(which).pkg);
                    saveGames();
                    select(apps.get(which).pkg);
                }).show();
    }

    private void select(String pkg) {
        selected = games.contains(pkg) ? pkg : games.isEmpty() ? "" : games.iterator().next();
        prefs.edit().putString("last", selected).apply();
        drawGrid();
    }

    private void loadProfile() {
        values.clear();
        for (String key : Controls.KEYS) {
            values.put(key, prefs.getString(selected + "/" + key, Controls.defaultOf(key)));
        }
    }

    private String nameOf(String pkg) {
        for (App a : apps) if (a.pkg.equals(pkg)) return a.name;
        return pkg;
    }

    private void play() {
        if (Shell.service == null) { Shell.connect(this); toast(L.t("Primero conecta Shizuku", "Connect Shizuku first", "Conecte o Shizuku primeiro")); return; }
        if (selected.isEmpty()) { toast(L.t("Elige un juego", "Pick a game", "Escolha um jogo")); return; }
        loadProfile();
        final String pkg = selected;
        final Map<String, String> profile = new HashMap<>(values);
        final Intent game = getPackageManager().getLaunchIntentForPackage(pkg);
        if (game == null) { toast(L.t("No se puede abrir ese juego", "Cannot open that game", "Nao da para abrir esse jogo")); return; }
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
                    Shell.report(errors.length() == 0 ? L.t("Perfil aplicado", "Profile applied", "Perfil aplicado") : errors.toString());
                    startActivity(game);
                } else {
                    Shell.report(result);
                }
            });
        };
        if (prefs.getBoolean("floating", true) || prefs.getBoolean("hud", false)
                || prefs.getInt("aim.style", 0) != 0) startMenu(launch);
        else launch.run();
    }

    /** Pide el permiso de ventana flotante (con Shizuku o desde Ajustes) y abre el menu. */
    private void startMenu(Runnable then) {
        if (Settings.canDrawOverlays(this)) {
            if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                    != PackageManager.PERMISSION_GRANTED && !prefs.getBoolean("asked", false)) {
                prefs.edit().putBoolean("asked", true).apply();
                requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 2);
            }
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
        toast(L.t("Activa Mostrar sobre otras apps y vuelve", "Allow Display over other apps and come back", "Permita Sobrepor outros apps e volte"));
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
