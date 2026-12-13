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
    private TextView status;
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
        top.addView(logo, Ui.lp(this, Ui.dp(this, 40), Ui.dp(this, 40), 0));
        tabs = Ui.row(this);
        tabs.setPadding(Ui.dp(this, 18), 0, 0, 0);
        top.addView(tabs, new LinearLayout.LayoutParams(0, -2, 1));
        status = Ui.text(this, "", 11, Ui.DIM, false);
        status.setPadding(0, 0, Ui.dp(this, 18), 0);
        status.setOnClickListener(v -> connect());
        top.addView(status);
        TextClock clock = new TextClock(this);
        clock.setTextColor(Ui.TEXT);
        clock.setTextSize(15);
        clock.setTypeface(Ui.font(this));
        top.addView(clock);
        page.addView(top);
        content = Ui.column(this);
        page.addView(content, new LinearLayout.LayoutParams(-1, 0, 1));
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
        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.setClipChildren(false);
        LinearLayout shelf = Ui.row(this);
        shelf.setClipChildren(false);
        shelf.setPadding(Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14));
        scroll.addView(shelf);
        content.addView(scroll, new LinearLayout.LayoutParams(-1, Ui.dp(this, 138)));
        TextView title = Ui.text(this, "", 30, Ui.TEXT, true);
        TextView sub = Ui.text(this, "", 12, Ui.DIM, false);
        content.addView(title);
        content.addView(sub);
        List<View> tiles = new ArrayList<>();
        for (int i = 0; i <= list.size(); i++) {
            final String pkg = i < list.size() ? list.get(i) : null;
            FrameLayout tile = new FrameLayout(this);
            tile.setFocusable(true);
            tile.setClickable(true);
            if (pkg == null) {
                TextView plus = Ui.text(this, "+", 34, Ui.CYAN, true);
                plus.setGravity(Gravity.CENTER);
                tile.addView(plus, new FrameLayout.LayoutParams(-1, -1));
            } else {
                ImageView icon = new ImageView(this);
                try { icon.setImageDrawable(getPackageManager().getApplicationIcon(pkg)); } catch (PackageManager.NameNotFoundException ignored) { }
                icon.setPadding(Ui.dp(this, 9), Ui.dp(this, 9), Ui.dp(this, 9), Ui.dp(this, 9));
                tile.addView(icon);
            }
            tile.setTag(pkg);
            tiles.add(tile);
            Runnable focus = () -> {
                selected = pkg;
                for (View v : tiles) {
                    boolean on = v == tile;
                    v.setBackground(Ui.shape(this, on ? 0xff1a2552 : 0x99121830, on ? Ui.TEXT : Ui.LINE, 16));
                    v.animate().scaleX(on ? 1.18f : .94f).scaleY(on ? 1.18f : .94f).setDuration(240)
                            .setInterpolator(new DecelerateInterpolator()).start();
                }
                title.setText(pkg == null ? "Añadir juego" : label(pkg));
                sub.setText(pkg == null ? "Elige cualquier app instalada" : "Perfil propio de controles · toca JUGAR para abrir el menú flotante");
                Ui.enter(title, 0);
            };
            tile.setOnFocusChangeListener((v, f) -> { if (f) focus.run(); });
            tile.setOnClickListener(v -> { focus.run(); if (pkg == null) pick(); });
            shelf.addView(tile, Ui.lp(this, Ui.dp(this, 96), Ui.dp(this, 96), 10));
            Ui.enter(tile, i * 55);
        }
        int start = Math.max(0, list.indexOf(selected));
        tiles.get(start).post(() -> tiles.get(start).performClick());
        if (list.isEmpty()) tiles.get(0).setOnClickListener(v -> pick());
        if (list.isEmpty()) tiles.get(0).post(() -> { title.setText("Añadir juego"); sub.setText("Toca + para elegir tu juego"); });
        LinearLayout actions = Ui.row(this);
        actions.addView(Ui.button(this, "▶  JUGAR", Ui.BLUE, () -> play(selected)), Ui.lp(this, -2, -2, 5));
        actions.addView(Ui.button(this, "ABRIR MENÚ FLOTANTE", Ui.CARD, () -> play(null)), Ui.lp(this, -2, -2, 5));
        actions.addView(Ui.button(this, "CERRAR MENÚ", 0xff5a1426, () -> stopService(new Intent(this, OverlayService.class))), Ui.lp(this, -2, -2, 5));
        content.addView(actions, Ui.lp(this, -1, -2, 8));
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
