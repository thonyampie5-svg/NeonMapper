package com.darkcat.app;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Display;
import android.graphics.drawable.Drawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import rikka.shizuku.Shizuku;

/** Interfaz horizontal estilo consola: categorias arriba, opciones a la izquierda, panel a la derecha. */
public class MainActivity extends Activity {
    private static final int REQ = 7, REVERT_SECONDS = 15;
    private static final int[] CATEGORY = {R.string.cat_home, R.string.cat_boost, R.string.cat_screen, R.string.cat_touch,
            R.string.cat_float, R.string.cat_apps, R.string.cat_settings};
    private static final int[] ICON = {IconView.HOME, IconView.BOOST, IconView.SCREEN, IconView.TOUCH,
            IconView.FLOAT, IconView.APPS, IconView.SETTINGS};
    private static final int[][] ITEMS = {
            {},
            {R.string.it_booster, R.string.it_ram, R.string.it_anim, R.string.it_refresh, R.string.it_dnd, R.string.it_cache},
            {R.string.it_stretch, R.string.it_mode, R.string.it_axis},
            {R.string.it_presets, R.string.it_response, R.string.it_samsung, R.string.it_test},
            {R.string.it_menu},
            {R.string.it_applist},
            {R.string.it_shizuku, R.string.it_look, R.string.it_restore, R.string.capture}};
    private static final int APPS = 5;
    private static final int[] BO_LABEL = {R.string.bo_ram, R.string.bo_dnd, R.string.bo_perf, R.string.bo_anim,
            R.string.bo_hz, R.string.bo_scan, R.string.bo_saver, R.string.bo_fixed};

    private static final class AppEntry {
        final String pkg, label; final Drawable icon;
        AppEntry(String pkg, String label, Drawable icon) { this.pkg = pkg; this.label = label; this.icon = icon; }
    }

    private static boolean introShown, capturing;
    private static final StringBuilder log = new StringBuilder();

    private final Shell shell = Shell.get();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable changed = this::refresh;
    private int category, item;
    private WaveView wave;
    private LinearLayout categories, items, panel, split, home;
    private ScrollView homeScroll;
    private BoostRing ring;
    private boolean boosting;
    private int homeIndex, appsToken;
    private TextView status, factorView, sizeView, stateView, message;
    private Button activate;
    private AlertDialog confirmDialog;
    private CountDownTimer countdown;
    private boolean wantOverlay;

    private final Runnable clock = new Runnable() {
        @Override public void run() { refresh(); main.postDelayed(this, 2000); }
    };

    @Override protected void attachBaseContext(Context base) { super.attachBaseContext(Ui.localized(base)); }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (state != null) { category = state.getInt("category"); item = state.getInt("item"); }
        build();
        if (!introShown && Ui.prefs(this).getBoolean("intro", true)) addContentView(new IntroView(this), new FrameLayout.LayoutParams(-1, -1));
        introShown = true;
        shell.retain(this, changed);
    }

    @Override protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putInt("category", category);
        b.putInt("item", item);
    }

    @Override protected void onResume() {
        super.onResume();
        immersive();
        wave.setRunning(true);
        shell.connect();
        main.post(clock);
        if (wantOverlay && Settings.canDrawOverlays(this)) startOverlay();
        wantOverlay = false;
        if (category == 0) buildHome();
        else if (CATEGORY[category] == R.string.cat_float) showPanel();
    }

    @Override public boolean onKeyDown(int code, KeyEvent e) {
        if (code == KeyEvent.KEYCODE_BUTTON_L1 || code == KeyEvent.KEYCODE_BUTTON_R1) {
            int d = code == KeyEvent.KEYCODE_BUTTON_R1 ? 1 : -1;
            category = (category + d + CATEGORY.length) % CATEGORY.length;
            item = 0;
            showCategory();
            return true;
        }
        return super.onKeyDown(code, e);
    }

    @Override protected void onPause() {
        wave.setRunning(false);
        main.removeCallbacks(clock);
        super.onPause();
    }

    @Override public void onWindowFocusChanged(boolean focus) { super.onWindowFocusChanged(focus); if (focus) immersive(); }

    @Override protected void onDestroy() {
        if (countdown != null) countdown.cancel();
        if (confirmDialog != null) confirmDialog.dismiss();
        shell.release(changed);
        super.onDestroy();
    }

    @SuppressWarnings("deprecation")
    private void immersive() {
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    }

    // ---------- Estructura ----------
    private void build() {
        FrameLayout root = new FrameLayout(this);
        wave = new WaveView(this);
        root.addView(wave);

        LinearLayout page = column();
        page.setPadding(dp(36), dp(10), dp(36), dp(10));

        LinearLayout top = new LinearLayout(this);
        TextView brand = Ui.text(this, "DARK CAT", 15);
        brand.setLetterSpacing(.35f);
        brand.setShadowLayer(14, 0, 0, Ui.NEON);
        top.addView(brand, new LinearLayout.LayoutParams(0, -2, 1));
        status = Ui.text(this, "", 12);
        top.addView(status);
        page.addView(top);

        categories = new LinearLayout(this);
        categories.setGravity(Gravity.CENTER);
        for (int i = 0; i < CATEGORY.length; i++) {
            final int index = i;
            LinearLayout tab = column();
            tab.setGravity(Gravity.CENTER);
            tab.setFocusable(true);
            tab.setClickable(true);
            tab.setBackground(Ui.tab(this, 14));
            tab.addView(new IconView(this, ICON[i]), new LinearLayout.LayoutParams(dp(30), dp(30)));
            TextView name = Ui.text(this, getString(CATEGORY[i]), 11);
            name.setGravity(Gravity.CENTER);
            name.setSingleLine();
            tab.addView(name);
            tab.setOnClickListener(v -> { category = index; item = 0; showCategory(); });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(58), 1);
            p.setMargins(dp(4), dp(6), dp(4), dp(6));
            categories.addView(tab, p);
        }
        page.addView(categories);

        split = new LinearLayout(this);
        items = column();
        ScrollView left = new ScrollView(this);
        left.addView(items);
        split.addView(left, new LinearLayout.LayoutParams(0, -1, 3));
        panel = column();
        panel.setPadding(dp(18), dp(12), dp(18), dp(16));
        ScrollView right = new ScrollView(this);
        right.setBackground(Ui.shape(this, Ui.dark(this) ? 0xB30C1418 : 0xD9FFFFFF, 0x6619C99B, 16));
        right.addView(panel);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, 7);
        p.leftMargin = dp(14);
        split.addView(right, p);
        home = column();
        homeScroll = new ScrollView(this);
        homeScroll.setFillViewport(true);
        homeScroll.setClipChildren(false);
        homeScroll.addView(home);
        FrameLayout stage = new FrameLayout(this);
        stage.addView(split, new FrameLayout.LayoutParams(-1, -1));
        stage.addView(homeScroll, new FrameLayout.LayoutParams(-1, -1));
        page.addView(stage, new LinearLayout.LayoutParams(-1, 0, 1));

        root.addView(page);
        setContentView(root);
        showCategory();
    }

    private void showCategory() {
        for (int i = 0; i < categories.getChildCount(); i++) {
            LinearLayout tab = (LinearLayout) categories.getChildAt(i);
            boolean on = i == category;
            tab.setSelected(on);
            ((IconView) tab.getChildAt(0)).setColor(on ? Ui.ACCENT : Ui.fg(this));
            tab.animate().scaleX(on ? 1.08f : 1f).scaleY(on ? 1.08f : 1f).setDuration(160);
        }
        boolean start = category == 0;
        homeScroll.setVisibility(start ? View.VISIBLE : View.GONE);
        split.setVisibility(start ? View.GONE : View.VISIBLE);
        if (start) { buildHome(); return; }
        items.removeAllViews();
        for (int i = 0; i < ITEMS[category].length; i++) {
            final int index = i;
            Button b = Ui.button(this, getString(ITEMS[category][i]));
            b.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
            b.setSelected(i == item);
            b.setOnClickListener(v -> {
                item = index;
                for (int k = 0; k < items.getChildCount(); k++) items.getChildAt(k).setSelected(k == index);
                showPanel();
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
            p.bottomMargin = dp(6);
            items.addView(b, p);
        }
        showPanel();
        items.setTranslationX(-dp(24));
        items.setAlpha(0);
        items.animate().translationX(0).alpha(1).setDuration(200);
    }

    private void showPanel() {
        factorView = sizeView = stateView = null;
        activate = null;
        ring = null;
        if (category == 0) return;
        panel.removeAllViews();
        int id = ITEMS[category][item];
        TextView title = Ui.text(this, getString(id), 19);
        title.setShadowLayer(10, 0, 0, Ui.ACCENT);
        panel.addView(title);
        message = Ui.text(this, "", 13);
        message.setTextColor(Ui.ACCENT);

        if (id == R.string.it_booster) boosterPanel();
        else if (id == R.string.it_applist) appsPanel();
        else if (id == R.string.it_stretch) stretchPanel();
        else if (id == R.string.it_mode) {
            info(R.string.mode_info);
            action(Ui.prefs(this).getBoolean("stretch", true) ? R.string.mode_stretch : R.string.mode_perf, v -> {
                Ui.prefs(this).edit().putBoolean("stretch", !Ui.prefs(this).getBoolean("stretch", true)).apply();
                showPanel();
            });
        } else if (id == R.string.it_axis) {
            info(R.string.axis_info);
            axisSlider(true);
            axisSlider(false);
            axisButtonsToggle();
        } else if (id == R.string.it_ram) {
            info(R.string.ram_info);
            action(R.string.boost, v -> boost(null));
        } else if (id == R.string.it_anim) {
            info(R.string.anim_info);
            LinearLayout r = row();
            choice(r, getString(R.string.off), v -> animations("0"));
            choice(r, "0.5x", v -> animations("0.5"));
            choice(r, "1x", v -> animations("1"));
        } else if (id == R.string.it_refresh) refreshPanel();
        else if (id == R.string.it_dnd) {
            info(R.string.dnd_info);
            LinearLayout r = row();
            choice(r, getString(R.string.dnd_on), v -> shell.dnd(this, true, this::report));
            choice(r, getString(R.string.dnd_off), v -> shell.dnd(this, false, this::report));
        } else if (id == R.string.it_cache) {
            info(R.string.cache_info);
            action(R.string.it_cache, v -> confirm(R.string.cache_info, () -> run("trim", "")));
        } else if (id == R.string.it_presets) {
            info(R.string.preset_info);
            LinearLayout r = row();
            choice(r, getString(R.string.preset_fast), v -> preset("300", "250"));
            choice(r, getString(R.string.preset_ultra), v -> preset("200", "200"));
            choice(r, getString(R.string.preset_normal), v -> preset("400", "300"));
        } else if (id == R.string.it_response) {
            info(R.string.response_info);
            slider(R.string.long_press, "secure", "long_press_timeout", 200, 800, 50, 400);
            slider(R.string.double_tap, "secure", "multi_press_timeout", 200, 500, 25, 300);
            slider(R.string.pointer, "system", "pointer_speed", -7, 7, 1, 0);
        } else if (id == R.string.it_samsung) samsungPanel();
        else if (id == R.string.it_test) {
            info(R.string.test_info);
            panel.addView(new TouchTestView(this), new LinearLayout.LayoutParams(-1, dp(150)));
            toggle(R.string.show_touches, "show_touches");
            toggle(R.string.pointer_location, "pointer_location");
        } else if (id == R.string.it_menu) {
            info(R.string.menu_info);
            action(OverlayService.active ? R.string.menu_stop : R.string.menu_start, v -> {
                if (OverlayService.active) { stopService(new Intent(this, OverlayService.class)); main.postDelayed(this::showPanel, 300); }
                else startOverlay();
            });
            axisButtonsToggle();
        } else if (id == R.string.it_shizuku) {
            info(R.string.shizuku_info);
            stateView = Ui.text(this, "", 15);
            panel.addView(stateView);
            action(R.string.authorize, v -> authorize());
        } else if (id == R.string.it_look) lookPanel();
        else if (id == R.string.it_restore) {
            info(R.string.restore_info);
            action(R.string.it_restore, v -> restoreEverything());
        } else {
            info(R.string.capture_info);
            action(capturing ? R.string.capture_stop : R.string.capture_start, v -> toggleCapture());
        }
        panel.addView(message);
        refresh();
    }

    // ---------- Paneles ----------
    private void stretchPanel() {
        factorView = Ui.text(this, "", 38);
        factorView.setTextColor(Ui.ACCENT);
        panel.addView(factorView);
        SeekBar bar = bar(29, Ui.prefs(this).getInt("progress", 14));
        bar.setOnSeekBarChangeListener(new Seek() {
            @Override public void onProgressChanged(SeekBar s, int v, boolean user) {
                Ui.prefs(MainActivity.this).edit().putInt("progress", v).apply();
                refresh();
            }
        });
        panel.addView(bar);
        sizeView = Ui.text(this, "", 14);
        panel.addView(sizeView);
        LinearLayout r = row();
        activate = choice(r, getString(R.string.activate), v -> apply());
        choice(r, getString(R.string.restore), v -> shell.reset(this::report));
        info(R.string.fit_info);
        action(Screen.fit(this) ? R.string.fit_on : R.string.fit_off, v -> {
            Ui.prefs(this).edit().putBoolean("fit", !Screen.fit(this)).apply();
            showPanel();
        });
        stateView = Ui.text(this, "", 12);
        panel.addView(stateView);
    }

    private void axisSlider(boolean horizontal) {
        int label = horizontal ? R.string.axis_h : R.string.axis_v;
        TextView t = Ui.text(this, getString(label) + ": " + Screen.axis(this, horizontal) + "%", 14);
        panel.addView(t);
        SeekBar bar = bar(Screen.AXIS_MAX - Screen.AXIS_MIN, Screen.axis(this, horizontal) - Screen.AXIS_MIN);
        bar.setOnSeekBarChangeListener(new Seek() {
            @Override public void onProgressChanged(SeekBar s, int v, boolean user) {
                Screen.axis(MainActivity.this, horizontal, Screen.AXIS_MIN + v);
                t.setText(getString(label) + ": " + (Screen.AXIS_MIN + v) + "%");
            }
        });
        panel.addView(bar);
    }

    private void axisButtonsToggle() {
        boolean on = Ui.prefs(this).getBoolean("axis_buttons", false);
        action(on ? R.string.axis_buttons_off : R.string.axis_buttons_on, v -> {
            Ui.prefs(this).edit().putBoolean("axis_buttons", !on).apply();
            if (!on || OverlayService.active) startOverlay();
            showPanel();
        });
    }

    private void refreshPanel() {
        info(R.string.refresh_info);
        TreeSet<Integer> rates = new TreeSet<>();
        Display d = getWindowManager().getDefaultDisplay();
        for (Display.Mode m : d.getSupportedModes()) rates.add(Math.round(m.getRefreshRate()));
        panel.addView(Ui.text(this, getString(R.string.current_rate, Math.round(d.getRefreshRate())), 14));
        Button max = action(0, v -> Hz.unlock(this, this::hzDone));
        max.setText(getString(R.string.hz_unlock, Hz.max(this)));
        max.setBackground(Ui.primary(this, 12));
        max.setTextColor(0xFFFFFFFF);
        LinearLayout r = row();
        for (int hz : rates) choice(r, hz + " Hz", v -> {
            if (!shell.ready()) say(getString(R.string.need_ready));
            else Hz.set(this, hz, this::hzDone);
        });
    }

    private void hzDone(String out) {
        note(out);
        if (!isDestroyed()) say(out);
    }

    private void samsungPanel() {
        info(R.string.samsung_info);
        LinearLayout r = row();
        choice(r, getString(R.string.on), v -> samsungTouch("1"));
        choice(r, getString(R.string.off), v -> samsungTouch("0"));
        action(R.string.open_display, v -> open(new Intent(Settings.ACTION_DISPLAY_SETTINGS)));
    }

    private void samsungTouch(String value) {
        // Solo se escribe si el telefono ya tiene este ajuste
        shell.exec("get", "system auto_adjust_touch", now -> {
            if (now.equals("0") || now.equals("1")) shell.put(this, "system", "auto_adjust_touch", value, this::report);
            else if (now.startsWith("ERROR")) report(now);
            else say(getString(R.string.unsupported));
        });
    }

    private Set<String> games() { return new HashSet<>(Ui.prefs(this).getStringSet("games", Collections.emptySet())); }

    private void gameMenu(String pkg, CharSequence label) {
        String[] options = {getString(R.string.game_perf), getString(R.string.game_std), getString(R.string.compile), getString(R.string.remove)};
        new AlertDialog.Builder(this).setTitle(label).setItems(options, (d, which) -> {
            if (which == 0) run("game_perf", pkg);
            else if (which == 1) run("game_std", pkg);
            else if (which == 2) { say(getString(R.string.compiling)); shell.exec("compile", pkg, this::output); }
            else { setGame(pkg, false); buildHome(); }
        }).show();
    }

    private void setGame(String pkg, boolean on) {
        Set<String> g = games();
        if (on) g.add(pkg); else g.remove(pkg);
        Ui.prefs(this).edit().putStringSet("games", g).apply();
    }

    private void launch(String pkg) {
        Intent i = getPackageManager().getLaunchIntentForPackage(pkg);
        if (i != null) startActivity(i);
    }

    // ---------- Inicio estilo consola ----------
    private void buildHome() {
        home.removeAllViews();
        PackageManager pm = getPackageManager();
        TreeMap<String, String> sorted = new TreeMap<>();
        for (String pkg : games()) {
            try {
                String label = pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
                sorted.put(label.toLowerCase(Locale.ROOT) + "\u0000" + pkg, pkg);
            } catch (PackageManager.NameNotFoundException gone) { setGame(pkg, false); }
        }
        final List<String> pkgs = new ArrayList<>(sorted.values());
        final List<CharSequence> labels = new ArrayList<>();
        final List<View> tiles = new ArrayList<>();
        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.setClipChildren(false);
        scroll.setClipToPadding(false);
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setClipChildren(false);
        row.setPadding(dp(14), dp(22), dp(14), dp(22));
        final TextView title = Ui.text(this, "", 24);
        title.setShadowLayer(14, 0, 0, Ui.NEON);
        title.setSingleLine();
        final Button session = Ui.button(this, "");
        final LinearLayout buttons = new LinearLayout(this);
        for (int i = 0; i < pkgs.size(); i++) {
            final int index = i;
            final String pkg = pkgs.get(i);
            Drawable icon = null;
            try { icon = pm.getApplicationIcon(pkg); labels.add(pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0))); }
            catch (PackageManager.NameNotFoundException gone) { labels.add(pkg); }
            FrameLayout tile = tile();
            ImageView v = new ImageView(this);
            v.setImageDrawable(icon);
            tile.addView(v, new FrameLayout.LayoutParams(dp(74), dp(74), Gravity.CENTER));
            tile.setOnClickListener(x -> {
                if (index == homeIndex) play(pkg, false);
                else selectTile(tiles, index, labels, scroll, title, buttons, pkgs, session);
            });
            tile.setOnFocusChangeListener((x, focus) -> {
                if (focus && index != homeIndex) selectTile(tiles, index, labels, scroll, title, buttons, pkgs, session);
            });
            tiles.add(tile);
            row.addView(tile, tileParams());
        }
        FrameLayout add = tile();
        TextView plus = Ui.text(this, "+", 40);
        plus.setGravity(Gravity.CENTER);
        plus.setTextColor(Ui.NEON);
        add.addView(plus, new FrameLayout.LayoutParams(-1, -1));
        add.setOnClickListener(x -> { category = APPS; item = 0; showCategory(); });
        row.addView(add, tileParams());
        scroll.addView(row);
        home.addView(scroll, new LinearLayout.LayoutParams(-1, -2));

        if (pkgs.isEmpty()) {
            TextView empty = Ui.text(this, getString(R.string.home_empty), 14);
            empty.setPadding(dp(18), dp(4), dp(18), 0);
            home.addView(empty);
            return;
        }
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-1, -2);
        tp.leftMargin = dp(18);
        home.addView(title, tp);
        buttons.setPadding(dp(14), dp(8), dp(14), dp(8));
        Button play = Ui.button(this, "▶  " + getString(R.string.play));
        play.setBackground(Ui.primary(this, 12));
        play.setTextColor(0xFFFFFFFF);
        play.setOnClickListener(x -> play(pkgs.get(homeIndex), false));
        Button fast = Ui.button(this, "⚡  " + getString(R.string.play_booster));
        fast.setOnClickListener(x -> play(pkgs.get(homeIndex), true));
        session.setOnClickListener(x -> {
            Ui.prefs(this).edit().putBoolean("session", !Ui.prefs(this).getBoolean("session", true)).apply();
            sessionText(session);
        });
        Button more = Ui.button(this, "⋯  " + getString(R.string.more));
        more.setOnClickListener(x -> gameMenu(pkgs.get(homeIndex), labels.get(homeIndex)));
        for (Button b : new Button[]{play, fast, session, more}) {
            b.setSingleLine();
            b.setTextSize(12);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, b == session ? 1.6f : 1);
            p.rightMargin = dp(8);
            buttons.addView(b, p);
        }
        home.addView(buttons, new LinearLayout.LayoutParams(-1, -2));
        if (homeIndex >= pkgs.size()) homeIndex = 0;
        selectTile(tiles, homeIndex, labels, scroll, title, buttons, pkgs, session);
        scroll.setTranslationX(dp(30));
        scroll.setAlpha(0);
        scroll.animate().translationX(0).alpha(1).setDuration(220);
    }

    private FrameLayout tile() {
        FrameLayout t = new FrameLayout(this);
        t.setFocusable(true);
        t.setClickable(true);
        t.setBackground(Ui.selectable(this, 22));
        return t;
    }

    private LinearLayout.LayoutParams tileParams() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(104), dp(104));
        p.setMargins(dp(8), 0, dp(8), 0);
        return p;
    }

    private void selectTile(List<View> tiles, int index, List<CharSequence> labels, HorizontalScrollView scroll,
                            TextView title, LinearLayout buttons, List<String> pkgs, Button session) {
        homeIndex = index;
        for (int k = 0; k < tiles.size(); k++) {
            View t = tiles.get(k);
            t.setSelected(k == index);
            t.animate().scaleX(k == index ? 1.18f : 1f).scaleY(k == index ? 1.18f : 1f).setDuration(150);
        }
        title.setText(labels.get(index));
        sessionText(session);
        final View t = tiles.get(index);
        scroll.post(() -> scroll.smoothScrollTo(Math.max(0, t.getLeft() - (scroll.getWidth() - t.getWidth()) / 2), 0));
    }

    private void sessionText(Button b) {
        boolean on = Ui.prefs(this).getBoolean("session", true);
        b.setText(on ? getString(R.string.session_on, String.format(Locale.US, "%.2fx", factor())) : getString(R.string.session_off));
    }

    // ---------- Jugar con sesion protegida ----------
    private void play(String pkg, boolean boosted) {
        if (boosted) Booster.on(this, msg -> { toast(msg); start(pkg); });
        else start(pkg);
    }

    private void start(String pkg) {
        if (isDestroyed()) return;
        boolean stretch = Ui.prefs(this).getBoolean("session", true);
        if (!Settings.canDrawOverlays(this)) {
            if (stretch) toast(getString(R.string.session_need_overlay));
            launch(pkg);
            return;
        }
        if (stretch && shell.ready() && shell.nativeSize != null) {
            int[] p = projection();
            note("session " + pkg + " " + p[0] + "x" + p[1]);
            // Si algo falla, el servicio restaura solo a los 25 s
            shell.apply(p[0], p[1], 25, Screen.fit(this), out -> {
                if (out.startsWith("ERROR")) report(out);
                launchWithMenu(pkg, !out.startsWith("ERROR"));
            });
        } else {
            if (stretch) toast(getString(R.string.need_ready));
            launchWithMenu(pkg, false);
        }
    }

    private void launchWithMenu(String pkg, boolean session) {
        Intent s = new Intent(this, OverlayService.class);
        if (session) s.putExtra("session", pkg);
        startForegroundService(s);
        launch(pkg);
    }

    // ---------- Lista de apps con iconos ----------
    private void appsPanel() {
        info(R.string.apps_info);
        final EditText search = new EditText(this);
        search.setHint(R.string.search_hint);
        search.setSingleLine();
        search.setTextSize(14);
        search.setTextColor(Ui.fg(this));
        search.setHintTextColor(0x88808080);
        search.setImeOptions(EditorInfo.IME_FLAG_NO_EXTRACT_UI | EditorInfo.IME_ACTION_DONE);
        search.setBackground(Ui.shape(this, Ui.dark(this) ? 0x66000000 : 0x66FFFFFF, 0x4419C99B, 12));
        search.setPadding(dp(14), dp(8), dp(14), dp(8));
        panel.addView(search, new LinearLayout.LayoutParams(-1, -2));
        final LinearLayout list = column();
        list.addView(Ui.text(this, "…", 13));
        panel.addView(list);
        final int token = ++appsToken;
        new Thread(() -> {
            PackageManager pm = getPackageManager();
            List<ResolveInfo> apps = pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0);
            Collections.sort(apps, new ResolveInfo.DisplayNameComparator(pm));
            final List<AppEntry> entries = new ArrayList<>();
            Set<String> seen = new HashSet<>();
            for (ResolveInfo app : apps) {
                String pkg = app.activityInfo.packageName;
                if (pkg.equals(getPackageName()) || !seen.add(pkg)) continue;
                entries.add(new AppEntry(pkg, app.loadLabel(pm).toString(), app.loadIcon(pm)));
            }
            runOnUiThread(() -> { if (!isDestroyed() && token == appsToken) fillApps(list, entries, search); });
        }).start();
    }

    private void fillApps(LinearLayout list, List<AppEntry> entries, EditText search) {
        list.removeAllViews();
        Set<String> g = games();
        List<AppEntry> ordered = new ArrayList<>();
        for (AppEntry e : entries) if (g.contains(e.pkg)) ordered.add(e);
        for (AppEntry e : entries) if (!g.contains(e.pkg)) ordered.add(e);
        final List<View> rows = new ArrayList<>();
        for (AppEntry e : ordered) {
            LinearLayout r = new LinearLayout(this);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(dp(10), dp(6), dp(8), dp(6));
            r.setBackground(Ui.selectable(this, 12));
            r.setTag((e.label + " " + e.pkg).toLowerCase(Locale.ROOT));
            ImageView icon = new ImageView(this);
            icon.setImageDrawable(e.icon);
            r.addView(icon, new LinearLayout.LayoutParams(dp(44), dp(44)));
            LinearLayout names = column();
            TextView name = Ui.text(this, e.label, 14);
            name.setSingleLine();
            TextView id = Ui.text(this, e.pkg, 10);
            id.setSingleLine();
            id.setAlpha(.55f);
            names.addView(name);
            names.addView(id);
            LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(0, -2, 1);
            np.leftMargin = dp(12);
            r.addView(names, np);
            final TextView star = Ui.text(this, "", 24);
            star.setPadding(dp(12), 0, dp(12), 0);
            starLook(star, g.contains(e.pkg));
            star.setOnClickListener(v -> {
                boolean on = !games().contains(e.pkg);
                setGame(e.pkg, on);
                starLook(star, on);
            });
            r.addView(star);
            Button open = Ui.button(this, getString(R.string.open_app));
            open.setTextSize(12);
            open.setMinHeight(dp(36));
            open.setMinimumHeight(dp(36));
            open.setOnClickListener(v -> play(e.pkg, false));
            r.addView(open);
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2);
            rp.topMargin = dp(6);
            list.addView(r, rp);
            rows.add(r);
        }
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) {
                String q = s.toString().trim().toLowerCase(Locale.ROOT);
                for (View r : rows) r.setVisibility(((String) r.getTag()).contains(q) ? View.VISIBLE : View.GONE);
            }
        });
    }

    private void starLook(TextView star, boolean on) {
        star.setText(on ? "★" : "☆");
        star.setTextColor(on ? Ui.NEON : Ui.fg(this));
    }

    // ---------- Game Booster ----------
    private void boosterPanel() {
        info(R.string.booster_info);
        LinearLayout hero = new LinearLayout(this);
        hero.setGravity(Gravity.CENTER_VERTICAL);
        ring = new BoostRing(this);
        ring.setBusy(boosting);
        hero.addView(ring, new LinearLayout.LayoutParams(dp(124), dp(124)));
        LinearLayout opts = column();
        opts.setPadding(dp(16), 0, 0, 0);
        for (int i = 0; i < Booster.KEYS.length; i++) {
            final String key = Booster.KEYS[i];
            final int label = BO_LABEL[i];
            final Button b = Ui.button(this, "");
            b.setTextSize(12);
            b.setMinHeight(dp(36));
            b.setMinimumHeight(dp(36));
            b.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
            optionLook(b, key, label);
            b.setOnClickListener(v -> {
                Ui.prefs(this).edit().putBoolean(key, !Booster.enabled(this, key)).apply();
                optionLook(b, key, label);
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
            p.bottomMargin = dp(4);
            opts.addView(b, p);
        }
        hero.addView(opts, new LinearLayout.LayoutParams(0, -2, 1));
        panel.addView(hero, new LinearLayout.LayoutParams(-1, -2));
        Button go = action(Booster.active(this) ? R.string.bo_off : R.string.bo_on, v -> runBooster());
        if (!Booster.active(this)) { go.setBackground(Ui.primary(this, 12)); go.setTextColor(0xFFFFFFFF); }
    }

    private void optionLook(Button b, String key, int label) {
        b.setText((Booster.enabled(this, key) ? "✓  " : "○  ") + getString(label));
    }

    private void runBooster() {
        if (boosting) return;
        boosting = true;
        if (ring != null) ring.setBusy(true);
        say(getString(R.string.bo_working));
        Booster.Result done = msg -> {
            boosting = false;
            if (isDestroyed()) return;
            toast(msg);
            if (category == 1) {
                showPanel();
                if (message != null) message.setText(msg);
            }
        };
        if (Booster.active(this)) Booster.off(this, done); else Booster.on(this, done);
    }

    private void lookPanel() {
        action(Ui.dark(this) ? R.string.theme_light : R.string.theme_dark, v -> {
            Ui.prefs(this).edit().putBoolean("dark", !Ui.dark(this)).apply();
            recreate();
        });
        boolean intro = Ui.prefs(this).getBoolean("intro", true);
        action(intro ? R.string.intro_off : R.string.intro_on, v -> {
            Ui.prefs(this).edit().putBoolean("intro", !intro).apply();
            showPanel();
        });
        action(R.string.language, v -> {
            String[] codes = {"es", "en", "pt"};
            new AlertDialog.Builder(this).setItems(new String[]{"Español", "English", "Português"}, (d, which) -> {
                Ui.prefs(this).edit().putString("lang", codes[which]).apply();
                boolean menu = OverlayService.active;
                if (menu) stopService(new Intent(this, OverlayService.class));
                recreate();
            }).show();
        });
    }

    // ---------- Acciones ----------
    private void run(String actionName, String arg) { shell.exec(actionName, arg, this::output); }

    private void output(String out) {
        note(out);
        say(out.isEmpty() ? getString(R.string.done) : out);
    }

    private void report(String out) {
        note(out);
        say(out.startsWith("ERROR") ? getString(R.string.failed) + "\n" + out : getString(R.string.done));
    }

    private void say(String s) {
        if (message != null && message.getParent() != null) message.setText(s);
        toast(s.length() > 160 ? s.substring(0, 160) : s);
    }

    private void boost(Runnable then) {
        long before = Ui.freeMb(this);
        shell.exec("kill_all", "", out -> {
            if (out.startsWith("ERROR")) { report(out); return; }
            main.postDelayed(() -> {
                if (isDestroyed()) return;
                say(getString(R.string.boost_done, before, Ui.freeMb(this)));
                if (then != null) then.run();
            }, 1200);
        });
    }

    private void animations(String value) {
        shell.put(this, "global", "window_animation_scale", value, a -> {
            if (a.startsWith("ERROR")) { report(a); return; }
            shell.put(this, "global", "transition_animation_scale", value, b -> {
                if (b.startsWith("ERROR")) { report(b); return; }
                shell.put(this, "global", "animator_duration_scale", value, this::report);
            });
        });
    }

    private void preset(String longPress, String multiPress) {
        shell.put(this, "secure", "long_press_timeout", longPress, a -> {
            if (a.startsWith("ERROR")) report(a);
            else shell.put(this, "secure", "multi_press_timeout", multiPress, this::report);
        });
    }

    private void restoreEverything() {
        if (!shell.ready()) { say(getString(R.string.need_ready)); return; }
        shell.restoreAll(this, a -> shell.reset(b -> report(a.startsWith("ERROR") ? a : b)));
    }

    private void authorize() {
        if (!shell.running()) {
            Intent i = getPackageManager().getLaunchIntentForPackage("moe.shizuku.privileged.api");
            if (i != null) startActivity(i); else say(getString(R.string.need_shizuku));
        } else if (!shell.granted()) {
            Shizuku.requestPermission(REQ);
        } else shell.connect();
    }

    private void startOverlayIfAllowed() {
        if (Settings.canDrawOverlays(this)) startForegroundService(new Intent(this, OverlayService.class));
    }

    private void startOverlay() {
        if (!Settings.canDrawOverlays(this)) {
            wantOverlay = true;
            open(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
            return;
        }
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        startOverlayIfAllowed();
        main.postDelayed(this::showPanel, 300);
    }

    private void open(Intent i) {
        try { startActivity(i); } catch (Exception e) { say(e.toString()); }
    }

    private void apply() {
        if (!shell.ready() || shell.nativeSize == null) return;
        int[] p = projection();
        note("apply " + p[0] + "x" + p[1]);
        shell.apply(p[0], p[1], REVERT_SECONDS, Screen.fit(this), out -> {
            if (out.startsWith("ERROR")) report(out);
            else if (!isDestroyed()) askToKeep();
        });
    }

    private int[] projection() {
        return Screen.projection(this, shell.nativeSize);
    }

    private double factor() { return Screen.factor(this); }

    private void askToKeep() {
        confirmDialog = new AlertDialog.Builder(this)
                .setTitle(R.string.keep_title)
                .setMessage(getString(R.string.keep_msg, REVERT_SECONDS))
                .setCancelable(false)
                .setPositiveButton(R.string.keep, (d, w) -> { countdown.cancel(); shell.confirm(); note("confirmed"); })
                .setNegativeButton(R.string.restore, (d, w) -> { countdown.cancel(); shell.reset(this::report); })
                .show();
        countdown = new CountDownTimer(REVERT_SECONDS * 1000L, 1000) {
            @Override public void onTick(long ms) { confirmDialog.setMessage(getString(R.string.keep_msg, (int) (ms / 1000) + 1)); }
            @Override public void onFinish() { confirmDialog.dismiss(); note("auto revert"); }
        }.start();
    }

    private void refresh() {
        if (status == null || isDestroyed()) return;
        String state = getString(!shell.running() ? R.string.shizuku_off : !shell.granted() ? R.string.shizuku_ask : R.string.shizuku_ok);
        status.setText(new SimpleDateFormat("HH:mm", Locale.US).format(new Date()) + "   RAM " + Ui.freeMb(this) + " MB   " + Ui.battery(this)
                + (shell.ready() ? "   ● Shizuku" : "   ○ Shizuku"));
        if (ring != null) {
            long total = Ui.totalMb(this);
            float used = total == 0 ? 0 : 1f - (float) Ui.freeMb(this) / total;
            ring.show(used, Math.round(used * 100) + "%", getString(R.string.bo_ram_used));
        }
        if (stateView != null) stateView.setText(state);
        if (factorView != null) factorView.setText(String.format(Locale.US, "%.2fx", factor()));
        if (sizeView != null) {
            if (shell.nativeSize == null) sizeView.setText(getString(R.string.nativ) + ": —");
            else {
                int[] p = projection();
                sizeView.setText(getString(R.string.nativ) + ": " + shell.nativeSize[0] + " × " + shell.nativeSize[1]
                        + "     " + getString(R.string.projection) + ": " + p[0] + " × " + p[1]);
            }
        }
        if (activate != null) {
            boolean ready = shell.ready() && shell.nativeSize != null;
            activate.setEnabled(ready);
            activate.setAlpha(ready ? 1f : .4f);
        }
    }

    // ---------- Captura de problemas: solo eventos de esta app, y solo si el usuario la inicia ----------
    private void toggleCapture() {
        if (!capturing) {
            capturing = true;
            log.setLength(0);
            note(Build.MANUFACTURER + " " + Build.MODEL + " / Android " + Build.VERSION.RELEASE);
            if (shell.nativeSize != null) note("native " + shell.nativeSize[0] + "x" + shell.nativeSize[1]);
            showPanel();
        } else {
            capturing = false;
            Intent i = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, log.toString());
            startActivity(Intent.createChooser(i, getString(R.string.capture)));
            showPanel();
        }
    }

    private void note(String s) {
        if (capturing) log.append(new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date())).append(' ').append(s).append('\n');
    }

    // ---------- Piezas ----------
    private abstract static class Seek implements SeekBar.OnSeekBarChangeListener {
        @Override public void onStartTrackingTouch(SeekBar s) {}
        @Override public void onStopTrackingTouch(SeekBar s) {}
    }

    private SeekBar bar(int max, int progress) {
        SeekBar bar = new SeekBar(this);
        bar.setMax(max);
        bar.setProgress(progress);
        bar.setProgressTintList(ColorStateList.valueOf(Ui.ACCENT));
        bar.setThumbTintList(ColorStateList.valueOf(Ui.NEON));
        bar.setPadding(dp(16), dp(10), dp(16), dp(10));
        return bar;
    }

    private void slider(int label, String ns, String key, int min, int max, int step, int start) {
        TextView t = Ui.text(this, getString(label) + ": " + start, 13);
        panel.addView(t);
        SeekBar bar = bar((max - min) / step, (start - min) / step);
        final boolean[] touched = {false};
        bar.setOnSeekBarChangeListener(new Seek() {
            @Override public void onProgressChanged(SeekBar s, int v, boolean user) {
                t.setText(getString(label) + ": " + (min + v * step));
                if (user) touched[0] = true;
            }
        });
        panel.addView(bar);
        action(R.string.apply, v -> shell.put(this, ns, key, String.valueOf(min + bar.getProgress() * step), this::report));
        // Muestra el valor actual del telefono, salvo que el usuario ya haya movido la barra
        shell.exec("get", ns + " " + key, now -> {
            try {
                int value = (int) Double.parseDouble(now);
                if (!touched[0]) {
                    bar.setProgress((value - min) / step);
                    t.setText(getString(label) + ": " + value);
                }
            } catch (NumberFormatException unset) { /* se queda el valor por defecto */ }
        });
    }

    private void toggle(int label, String key) {
        LinearLayout r = row();
        choice(r, getString(label) + ": " + getString(R.string.on), v -> shell.put(this, "system", key, "1", this::report));
        choice(r, getString(R.string.off), v -> shell.put(this, "system", key, "0", this::report));
    }

    private void confirm(int text, Runnable yes) {
        new AlertDialog.Builder(this).setMessage(text)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(android.R.string.ok, (d, w) -> yes.run()).show();
    }

    private void info(int res) {
        TextView t = Ui.text(this, getString(res), 13);
        t.setAlpha(.82f);
        t.setPadding(0, dp(6), 0, dp(8));
        panel.addView(t);
    }

    private Button action(int label, View.OnClickListener click) {
        Button b = Ui.button(this, label == 0 ? "" : getString(label));
        b.setOnClickListener(click);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(8);
        panel.addView(b, p);
        return b;
    }

    private LinearLayout row() {
        LinearLayout r = new LinearLayout(this);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(8);
        panel.addView(r, p);
        return r;
    }

    private Button choice(LinearLayout r, String label, View.OnClickListener click) {
        Button b = Ui.button(this, label);
        b.setOnClickListener(click);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, 1);
        p.rightMargin = dp(8);
        r.addView(b, p);
        return b;
    }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private int dp(int v) { return Ui.dp(this, v); }
    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
}
