package com.whiskymaper.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextClock;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import rikka.shizuku.Shizuku;

public class MainActivity extends Activity {
    private FrameLayout root;
    private LinearLayout content, tabs;
    private TextView status, footer;
    private int tab;
    private String selected;

    private final Shizuku.OnBinderReceivedListener received = () -> Link.connect(this, false);
    private final Shizuku.OnRequestPermissionResultListener permission = (code, grant) -> Link.connect(this, false);

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        if (Build.VERSION.SDK_INT >= 28) getWindow().getAttributes().layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        root = new FrameLayout(this);
        setContentView(root);
        build();
        Ui.Splash splash = new Ui.Splash(this, () -> {
            View s = root.findViewWithTag("splash");
            if (s == null) return;
            s.setTag(null);
            s.animate().alpha(0).scaleX(1.12f).scaleY(1.12f).setDuration(350).withEndAction(() -> root.removeView(s)).start();
            show(0);
        });
        splash.setTag("splash");
        root.addView(splash);
        Shizuku.addBinderReceivedListenerSticky(received);
        Shizuku.addRequestPermissionResultListener(permission);
        Link.onChange = () -> runOnUiThread(() -> {
            status.setText("●  " + Link.state());
            status.setTextColor(Link.engine != null ? 0xff3dffa0 : Ui.RED);
            if (Link.engine != null && !ColorLab.neutral(this)) ColorLab.apply(this);
        });
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
    }

    @Override protected void onResume() {
        super.onResume();
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_FULLSCREEN);
        Link.connect(this, false);
        if (Link.onChange != null) Link.onChange.run();
        // refresca el estado de los permisos al volver de Ajustes
        if (root.findViewWithTag("splash") == null && tab == 2) show(2);
    }

    @Override protected void onDestroy() {
        Shizuku.removeBinderReceivedListener(received);
        Shizuku.removeRequestPermissionResultListener(permission);
        Link.onChange = null;
        super.onDestroy();
    }

    private void build() {
        root.addView(new Ui.Backdrop(this));
        LinearLayout page = Ui.column(this);
        page.setPadding(Ui.dp(this, 30), Ui.dp(this, 12), Ui.dp(this, 30), Ui.dp(this, 8));
        root.addView(page);
        LinearLayout top = Ui.row(this);
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.logo);
        top.addView(logo, Ui.lp(this, Ui.dp(this, 36), Ui.dp(this, 36), 0));
        top.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        top.addView(shoulder("L1", -1));
        tabs = Ui.row(this);
        top.addView(tabs);
        top.addView(shoulder("R1", 1));
        top.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        status = Ui.text(this, "", 10, Ui.DIM, false);
        status.setPadding(0, 0, Ui.dp(this, 14), 0);
        status.setOnClickListener(v -> connect());
        top.addView(status);
        LinearLayout when = Ui.column(this);
        when.setGravity(Gravity.RIGHT);
        TextClock clock = new TextClock(this);
        clock.setTextColor(Ui.TEXT);
        clock.setTextSize(14);
        TextClock date = new TextClock(this);
        date.setFormat12Hour("d MMM yyyy");
        date.setFormat24Hour("d MMM yyyy");
        date.setTextColor(Ui.CYAN);
        date.setTextSize(9);
        when.addView(clock);
        when.addView(date);
        top.addView(when);
        page.addView(top);
        content = Ui.column(this);
        page.addView(content, new LinearLayout.LayoutParams(-1, 0, 1));
        View line = new View(this);
        line.setBackgroundColor(Ui.LINE);
        page.addView(line, new LinearLayout.LayoutParams(-1, 1));
        footer = Ui.text(this, "", 10, Ui.DIM, false);
        footer.setPadding(0, Ui.dp(this, 5), 0, 0);
        page.addView(footer);
    }

    private TextView shoulder(String name, int step) {
        TextView t = Ui.button(this, name, 0x662f6bff, () -> show((tab + step + 3) % 3));
        t.setTextSize(9);
        return t;
    }

    @Override public boolean onKeyDown(int code, android.view.KeyEvent e) {
        if (code == android.view.KeyEvent.KEYCODE_BUTTON_L1) { show((tab + 2) % 3); return true; }
        if (code == android.view.KeyEvent.KEYCODE_BUTTON_R1) { show((tab + 1) % 3); return true; }
        return super.onKeyDown(code, e);
    }

    /** Mando conectado y batería, con datos reales del sistema. */
    private void updateFooter() {
        String pad = "Sin mando conectado";
        for (int id : android.view.InputDevice.getDeviceIds()) {
            android.view.InputDevice d = android.view.InputDevice.getDevice(id);
            if (d == null || d.isVirtual() || (d.getSources() & android.view.InputDevice.SOURCE_GAMEPAD) != android.view.InputDevice.SOURCE_GAMEPAD) continue;
            pad = "🎮 " + d.getName();
            if (Build.VERSION.SDK_INT >= 31 && d.getBatteryState().isPresent() && d.getBatteryState().getCapacity() >= 0)
                pad += "  " + Math.round(d.getBatteryState().getCapacity() * 100) + "%";
            break;
        }
        android.content.Intent b = registerReceiver(null, new android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        int level = b == null ? 0 : b.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, 0);
        footer.setText(pad + "      Teléfono " + level + "%      L1 / R1 cambian de sección");
    }

    private void connect() {
        if (!Shizuku.pingBinder()) {
            Intent i = getPackageManager().getLaunchIntentForPackage("moe.shizuku.privileged.api");
            if (i == null) i = new Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/download/"));
            try { startActivity(i); } catch (RuntimeException e) { toast("Instala Shizuku"); }
        } else Link.connect(this, true);
        Link.onChange.run();
    }

    private void show(int which) {
        tab = which;
        tabs.removeAllViews();
        String[] names = {"Juegos", "Pantalla", "Ajustes"};
        for (int i = 0; i < names.length; i++) {
            final int n = i;
            TextView t = Ui.text(this, names[i], n == tab ? 19 : 15, n == tab ? Ui.TEXT : Ui.DIM, true);
            t.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
            t.setFocusable(true);
            t.setOnClickListener(v -> show(n));
            t.setOnFocusChangeListener((v, f) -> v.setBackground(f ? Ui.shape(this, 0x332f6bff, Ui.CYAN, 20) : null));
            tabs.addView(t);
        }
        content.removeAllViews();
        updateFooter();
        if (tab == 0) games();
        else if (tab == 1) {
            ScrollView s = new ScrollView(this);
            LinearLayout box = Ui.column(this);
            box.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 8));
            box.setBackground(Ui.shape(this, 0xcc0b0f1e, Ui.LINE, 18));
            Panels.picture(box);
            s.addView(box);
            content.addView(s, Ui.lp(this, Ui.dp(this, 520), -1, 6));
        } else settings();
        Ui.enter(content, 0);
    }

    private List<String> games() {
        PackageManager pm = getPackageManager();
        Set<String> added = Profile.prefs(this).getStringSet("games", new HashSet<>());
        List<String> list = new ArrayList<>();
        for (ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) {
            ApplicationInfo a = r.activityInfo.applicationInfo;
            boolean game = a.category == ApplicationInfo.CATEGORY_GAME || (a.flags & ApplicationInfo.FLAG_IS_GAME) != 0;
            if ((game || added.contains(a.packageName)) && !list.contains(a.packageName)) list.add(a.packageName);
        }
        render(list);
        return list;
    }

    private String label(String pkg) {
        try {
            return getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(pkg, 0)).toString();
        } catch (PackageManager.NameNotFoundException e) {
            return pkg;
        }
    }

    private void render(List<String> list) {
        LinearLayout body = Ui.row(this);
        body.setClipChildren(false);
        content.setClipChildren(false);
        content.addView(body, new LinearLayout.LayoutParams(-1, -1));

        LinearLayout hero = Ui.column(this);
        hero.setGravity(Gravity.CENTER);
        FrameLayout cover = new FrameLayout(this);
        ImageView art = new ImageView(this);
        art.setPadding(Ui.dp(this, 24), Ui.dp(this, 24), Ui.dp(this, 24), Ui.dp(this, 24));
        cover.addView(art);
        hero.addView(cover, new LinearLayout.LayoutParams(Ui.dp(this, 160), Ui.dp(this, 190)));
        hero.addView(Ui.button(this, "▶  JUGAR", Ui.BLUE, () -> play(selected)), Ui.lp(this, Ui.dp(this, 160), -2, 8));
        body.addView(hero, new LinearLayout.LayoutParams(Ui.dp(this, 190), -1));

        LinearLayout side = Ui.column(this);
        side.setGravity(Gravity.CENTER_VERTICAL);
        side.setPadding(Ui.dp(this, 14), 0, 0, 0);
        side.addView(Ui.text(this, "BIBLIOTECA DE JUEGOS", 10, Ui.CYAN, true));
        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout shelf = Ui.row(this);
        shelf.setPadding(Ui.dp(this, 4), Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 8));
        scroll.addView(shelf);
        side.addView(scroll, new LinearLayout.LayoutParams(-1, Ui.dp(this, 120)));
        TextView deck = Ui.text(this, "SELECCIONADO", 10, Ui.CYAN, true);
        TextView title = Ui.text(this, "", 24, Ui.TEXT, false);
        title.setMaxLines(1);
        TextView stats = Ui.text(this, "", 11, Ui.DIM, false);
        side.addView(deck);
        side.addView(title);
        side.addView(stats);
        LinearLayout actions = Ui.row(this);
        actions.addView(Ui.button(this, "MENÚ FLOTANTE", Ui.CARD, () -> play(null)), Ui.lp(this, -2, -2, 4));
        actions.addView(Ui.button(this, "CERRAR MENÚ", 0xff5a1426, () -> stopService(new Intent(this, OverlayService.class))), Ui.lp(this, -2, -2, 4));
        side.addView(actions, Ui.lp(this, -1, -2, 6));
        body.addView(side, new LinearLayout.LayoutParams(0, -1, 1));

        List<View> tiles = new ArrayList<>();
        List<Runnable> focusers = new ArrayList<>();
        for (int i = 0; i <= list.size(); i++) {
            final String pkg = i < list.size() ? list.get(i) : null;
            FrameLayout tile = new FrameLayout(this);
            tile.setFocusable(true);
            tile.setClickable(true);
            if (pkg == null) {
                TextView plus = Ui.text(this, "+", 30, Ui.CYAN, true);
                plus.setGravity(Gravity.CENTER);
                tile.addView(plus, new FrameLayout.LayoutParams(-1, -1));
            } else {
                ImageView icon = new ImageView(this);
                icon.setImageDrawable(icon(pkg));
                icon.setPadding(Ui.dp(this, 9), Ui.dp(this, 9), Ui.dp(this, 9), Ui.dp(this, 9));
                tile.addView(icon);
            }
            tiles.add(tile);
            Runnable focus = () -> {
                selected = pkg;
                for (View v : tiles) {
                    boolean on = v == tile;
                    v.setBackground(Ui.shape(this, on ? 0xff1a2552 : 0x99121830, on ? Ui.TEXT : Ui.LINE, 10));
                    v.animate().scaleX(on ? 1.08f : .96f).scaleY(on ? 1.08f : .96f).setDuration(220)
                            .setInterpolator(new DecelerateInterpolator()).start();
                }
                art.setImageDrawable(pkg == null ? getDrawable(R.drawable.logo) : icon(pkg));
                cover.setBackground(Ui.shape(this, 0xaa1b1246, pkg == null ? Ui.LINE : 0xffc04dff, 16));
                title.setText(pkg == null ? "Añadir juego" : label(pkg));
                if (pkg == null) stats.setText("Elige cualquier app instalada");
                else {
                    long minutes = Profile.prefs(this).getLong("time:" + pkg, 0) / 60000;
                    stats.setText("Tiempo jugado " + minutes / 60 + "h " + minutes % 60 + "m   ·   "
                            + Profile.load(this, pkg).controls.size() + " controles   ·   Mapa " + Profile.slot(this, pkg));
                }
                Ui.enter(title, 0);
                cover.setScaleX(.94f);
                cover.setScaleY(.94f);
                cover.animate().scaleX(1).scaleY(1).setDuration(260).start();
            };
            focusers.add(focus);
            tile.setOnFocusChangeListener((v, f) -> { if (f) focus.run(); });
            tile.setOnClickListener(v -> { focus.run(); if (pkg == null) pick(); });
            shelf.addView(tile, Ui.lp(this, Ui.dp(this, 82), Ui.dp(this, 100), 6));
            Ui.enter(tile, i * 55);
        }
        int start = Math.max(0, list.indexOf(selected));
        // selecciona sin simular un toque, para no abrir solo el selector de apps
        tiles.get(start).post(focusers.get(start));
    }

    private android.graphics.drawable.Drawable icon(String pkg) {
        try {
            return getPackageManager().getApplicationIcon(pkg);
        } catch (PackageManager.NameNotFoundException e) {
            return getDrawable(R.drawable.logo);
        }
    }

    private void pick() {
        PackageManager pm = getPackageManager();
        List<ResolveInfo> apps = pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0);
        apps.sort((a, b) -> a.loadLabel(pm).toString().compareToIgnoreCase(b.loadLabel(pm).toString()));
        CharSequence[] names = new CharSequence[apps.size()];
        for (int i = 0; i < names.length; i++) names[i] = apps.get(i).loadLabel(pm);
        new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert).setTitle("Añadir juego")
                .setItems(names, (d, i) -> {
                    Set<String> set = new HashSet<>(Profile.prefs(this).getStringSet("games", new HashSet<>()));
                    selected = apps.get(i).activityInfo.packageName;
                    set.add(selected);
                    Profile.prefs(this).edit().putStringSet("games", set).apply();
                    show(0);
                }).show();
    }

    private boolean overlayAllowed() {
        if (Settings.canDrawOverlays(this)) return true;
        toast("Activa «Mostrar sobre otras apps» para Whisky Maper");
        startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
        return false;
    }

    private void play(String pkg) {
        if (!overlayAllowed()) return;
        if (Link.engine == null) connect();
        startForegroundService(new Intent(this, OverlayService.class).putExtra("game", pkg == null ? "general" : pkg));
        if (pkg != null) {
            Intent i = getPackageManager().getLaunchIntentForPackage(pkg);
            if (i != null) startActivity(i);
        }
    }

    private void settings() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout box = Ui.column(this);
        scroll.addView(box);
        content.addView(scroll, new LinearLayout.LayoutParams(-1, -1));
        card(box, "1 · Mostrar sobre otras apps", Settings.canDrawOverlays(this) ? "Concedido" : "Necesario para el menú dentro del juego",
                "ABRIR PERMISO", this::overlayAllowed);
        card(box, "2 · Shizuku", "Instala Shizuku, inícialo con depuración inalámbrica y autoriza Whisky Maper. " + Link.state(), "CONECTAR", this::connect);
        card(box, "3 · Mando o teclado", "Conéctalo por Bluetooth u OTG. Luego abre tu juego desde Juegos, toca el botón flotante y elige Editar controles.",
                "AJUSTES BLUETOOTH", () -> startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)));
    }

    private void card(LinearLayout box, String title, String body, String action, Runnable run) {
        LinearLayout card = Ui.row(this);
        card.setPadding(Ui.dp(this, 18), Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12));
        card.setBackground(Ui.shape(this, 0xcc121830, Ui.LINE, 16));
        LinearLayout words = Ui.column(this);
        words.addView(Ui.text(this, title, 14, Ui.TEXT, true));
        words.addView(Ui.text(this, body, 11, Ui.DIM, false));
        card.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        card.addView(Ui.button(this, action, Ui.BLUE, run));
        box.addView(card, Ui.lp(this, -1, -2, 6));
        Ui.enter(card, box.getChildCount() * 70);
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
}
