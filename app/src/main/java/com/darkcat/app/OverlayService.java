package com.darkcat.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.content.res.ColorStateList;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Locale;

/** Menu flotante: burbuja arrastrable con panel horizontal y mira opcional. */
public class OverlayService extends Service {
    static final String STOP = "stop", RESTORE = "restore";
    static boolean active;
    private static final int REVERT = 15;

    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable shellChanged = this::update;
    private Context ui;
    private WindowManager wm;
    private View bubble, cross;
    private View panel, chipH, chipV, axisBox;
    private boolean axisIsH;
    private int tab;
    private BoostRing ramGauge, tempGauge, hzGauge;
    private WindowManager.LayoutParams bubbleAt;
    private TextView stats;
    private Button keep;
    private long since;
    private int pending;
    private boolean dnd, polling, seen;
    private String sessionPkg;
    private long sessionAt;
    private int away, ticks;
    private TextView factorText, sizeText;

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            update();
            if (sessionPkg != null && ++ticks % 2 == 0 && !polling) { polling = true; Shell.get().exec("top", "", OverlayService.this::onTop); }
            main.postDelayed(this, 1000);
        }
    };

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public void onCreate() {
        super.onCreate();
        ui = new android.view.ContextThemeWrapper(Ui.localized(this), android.R.style.Theme_Material);
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        since = SystemClock.elapsedRealtime();
    }

    @Override public int onStartCommand(Intent intent, int flags, int id) {
        foreground();
        String action = intent == null ? null : intent.getAction();
        if (STOP.equals(action)) { closeMenu(); return START_NOT_STICKY; }
        if (!Settings.canDrawOverlays(this)) { stopSelf(); return START_NOT_STICKY; }
        String game = intent == null ? null : intent.getStringExtra("session");
        if (game != null && Tweaks.pkg(game)) { sessionPkg = game; seen = false; away = 0; sessionAt = SystemClock.elapsedRealtime(); }
        if (!active) {
            active = true;
            Shell.get().retain(this, shellChanged);
            showBubble();
            main.post(tick);
        }
        syncChips();
        if (RESTORE.equals(action)) restoreScreen();
        return START_NOT_STICKY;
    }

    @Override public void onDestroy() {
        main.removeCallbacksAndMessages(null);
        remove(panel); remove(bubble); remove(cross); remove(chipH); remove(chipV); remove(axisBox);
        panel = null; bubble = null; cross = null; chipH = null; chipV = null; axisBox = null;
        if (active) { active = false; Shell.get().release(shellChanged); }
        super.onDestroy();
    }

    @Override public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        for (View v : new View[]{bubble, chipH, chipV}) {
            if (v == null) continue;
            WindowManager.LayoutParams at = (WindowManager.LayoutParams) v.getLayoutParams();
            clamp(at);
            wm.updateViewLayout(v, at);
        }
        if (panel != null) { closePanel(); openPanel(); }
    }

    private PendingIntent action(String name, int code) {
        return PendingIntent.getService(this, code, new Intent(this, OverlayService.class).setAction(name), PendingIntent.FLAG_IMMUTABLE);
    }

    private void foreground() {
        NotificationManager n = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        n.createNotificationChannel(new NotificationChannel("overlay", ui.getString(R.string.float_menu), NotificationManager.IMPORTANCE_LOW));
        Notification note = new Notification.Builder(this, "overlay")
                .setSmallIcon(R.drawable.ic_fg)
                .setContentTitle("Dark Cat")
                .setContentText(ui.getString(R.string.float_on))
                .setContentIntent(PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE))
                .addAction(new Notification.Action.Builder(null, ui.getString(R.string.restore), action(RESTORE, 1)).build())
                .addAction(new Notification.Action.Builder(null, ui.getString(R.string.close), action(STOP, 2)).build())
                .setOngoing(true)
                .build();
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, note, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        else startForeground(1, note);
    }

    private WindowManager.LayoutParams params(int w, int h, int extra) {
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(w, h,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | extra, PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.START;
        return p;
    }

    private void remove(View v) { if (v != null && v.isAttachedToWindow()) wm.removeView(v); }

    private void clamp(WindowManager.LayoutParams at) {
        DisplayMetrics m = getResources().getDisplayMetrics();
        at.x = Math.max(0, Math.min(at.x, m.widthPixels - at.width));
        at.y = Math.max(0, Math.min(at.y, m.heightPixels - at.height));
    }

    private interface Moved { void tap(); }

    /** Hace arrastrable una ventana flotante y distingue el toque. */
    private void drag(View view, WindowManager.LayoutParams at, String key, Moved moved) {
        int slop = ViewConfiguration.get(ui).getScaledTouchSlop();
        view.setOnTouchListener(new View.OnTouchListener() {
            float downX, downY; int fromX, fromY; boolean dragging;
            @Override public boolean onTouch(View v, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downX = e.getRawX(); downY = e.getRawY(); fromX = at.x; fromY = at.y; dragging = false;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        float dx = e.getRawX() - downX, dy = e.getRawY() - downY;
                        if (Math.abs(dx) > slop || Math.abs(dy) > slop) dragging = true;
                        if (dragging) { at.x = fromX + (int) dx; at.y = fromY + (int) dy; clamp(at); wm.updateViewLayout(v, at); }
                        return true;
                    case MotionEvent.ACTION_UP:
                        if (dragging) Ui.prefs(OverlayService.this).edit().putInt(key + "x", at.x).putInt(key + "y", at.y).apply();
                        else moved.tap();
                        return true;
                    default: return false;
                }
            }
        });
    }

    private WindowManager.LayoutParams floating(int w, int h, String key, int x, int y) {
        WindowManager.LayoutParams p = params(w, h, 0);
        p.x = Ui.prefs(this).getInt(key + "x", x);
        p.y = Ui.prefs(this).getInt(key + "y", y);
        clamp(p);
        return p;
    }

    private void showBubble() {
        bubble = new OrbView(ui);
        int size = Ui.dp(ui, 58);
        bubbleAt = floating(size, size, "b", 0, Ui.dp(ui, 90));
        drag(bubble, bubbleAt, "b", () -> { if (panel == null) openPanel(); else closePanel(); });
        wm.addView(bubble, bubbleAt);
    }

    // ---------- Botones flotantes de eje horizontal y vertical ----------
    private void syncChips() {
        boolean want = Ui.prefs(this).getBoolean("axis_buttons", false);
        if (want && chipH == null) { chipH = chip(true); chipV = chip(false); }
        else if (!want) { remove(chipH); remove(chipV); remove(axisBox); chipH = null; chipV = null; axisBox = null; }
        chipText();
    }

    private TextView chip(boolean horizontal) {
        TextView t = Ui.text(ui, "", 12);
        t.setGravity(Gravity.CENTER);
        t.setTextColor(Color.WHITE);
        t.setBackground(new HudDrawable(ui, horizontal ? Ui.NEON : Ui.VIOLET, 10));
        String key = horizontal ? "ch" : "cv";
        WindowManager.LayoutParams at = floating(Ui.dp(ui, 66), Ui.dp(ui, 40), key, 0, Ui.dp(ui, horizontal ? 158 : 206));
        drag(t, at, key, () -> openAxis(horizontal));
        wm.addView(t, at);
        return t;
    }

    private void chipText() {
        if (chipH != null) ((TextView) chipH).setText("↔ H " + Screen.axis(this, true));
        if (chipV != null) ((TextView) chipV).setText("↕ V " + Screen.axis(this, false));
    }

    private void openAxis(boolean horizontal) {
        boolean same = axisBox != null && axisIsH == horizontal;
        remove(axisBox);
        axisBox = null;
        if (same) return;
        axisIsH = horizontal;
        LinearLayout box = column();
        box.setBackground(new HudDrawable(ui, horizontal ? Ui.NEON : Ui.VIOLET, 18));
        int pad = Ui.dp(ui, 14);
        box.setPadding(pad, pad, pad, pad);
        axisControl(box, horizontal);
        LinearLayout r = row(box);
        add(r, R.string.apply, v -> stretchScreen());
        add(r, R.string.close, v -> { remove(axisBox); axisBox = null; });
        WindowManager.LayoutParams p = params(Ui.dp(ui, 300), -2, 0);
        p.gravity = Gravity.CENTER;
        axisBox = box;
        wm.addView(box, p);
    }

    private void axisControl(LinearLayout into, boolean horizontal) {
        TextView t = label("", 13);
        into.addView(t);
        SeekBar bar = bar(Screen.AXIS_MAX - Screen.AXIS_MIN, Screen.axis(this, horizontal) - Screen.AXIS_MIN, horizontal ? Ui.NEON : Ui.VIOLET);
        Runnable show = () -> t.setText(ui.getString(horizontal ? R.string.axis_h : R.string.axis_v) + ": " + Screen.axis(this, horizontal) + "%");
        show.run();
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int v, boolean user) {
                Screen.axis(OverlayService.this, horizontal, Screen.AXIS_MIN + v);
                show.run(); chipText(); factor();
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        into.addView(bar);
    }

    // ---------- Panel HUD con pestanas ----------
    private void openPanel() {
        LinearLayout box = column();
        box.setBackground(new HudDrawable(ui, Ui.NEON, 22));
        int pad = Ui.dp(ui, 16);
        box.setPadding(pad, Ui.dp(ui, 12), pad, pad);

        LinearLayout head = new LinearLayout(ui);
        head.setGravity(Gravity.CENTER_VERTICAL);
        ImageView mark = new ImageView(ui);
        mark.setImageResource(R.drawable.logo);
        head.addView(mark, new LinearLayout.LayoutParams(Ui.dp(ui, 28), Ui.dp(ui, 28)));
        TextView title = label("DARK CAT // HUD", 14);
        title.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        title.setShadowLayer(14, 0, 0, Ui.NEON);
        title.setPadding(Ui.dp(ui, 8), 0, 0, 0);
        head.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        TextView x = label("✕", 18);
        x.setPadding(Ui.dp(ui, 14), Ui.dp(ui, 2), Ui.dp(ui, 4), Ui.dp(ui, 2));
        x.setOnClickListener(v -> closePanel());
        head.addView(x);
        box.addView(head);

        LinearLayout gauges = new LinearLayout(ui);
        gauges.setGravity(Gravity.CENTER);
        ramGauge = gauge(gauges);
        tempGauge = gauge(gauges);
        hzGauge = gauge(gauges);
        box.addView(gauges);
        stats = label("", 11);
        stats.setTypeface(Typeface.MONOSPACE);
        stats.setGravity(Gravity.CENTER);
        box.addView(stats);

        LinearLayout tabs = row(box);
        LinearLayout body = column();
        int[] names = {R.string.cat_boost, R.string.cat_screen, R.string.tab_tools};
        Button[] buttons = new Button[names.length];
        for (int i = 0; i < names.length; i++) {
            final int index = i;
            buttons[i] = add(tabs, names[i], v -> { tab = index; fillTab(body, buttons); });
        }
        box.addView(body);
        keep = hud("");
        keep.setVisibility(pending > 0 ? View.VISIBLE : View.GONE);
        keep.setOnClickListener(v -> { Shell.get().confirm(); pending = 0; keep.setVisibility(View.GONE); });
        box.addView(keep);
        fillTab(body, buttons);

        ScrollView scroll = new ScrollView(ui);
        scroll.addView(box);
        panel = scroll;
        DisplayMetrics m = getResources().getDisplayMetrics();
        WindowManager.LayoutParams p = params(Math.min(Ui.dp(ui, 440), m.widthPixels - Ui.dp(ui, 24)), -2, 0);
        p.gravity = Gravity.CENTER;
        wm.addView(panel, p);
        scroll.setAlpha(0); scroll.setScaleX(.9f); scroll.setScaleY(.9f);
        scroll.animate().alpha(1).scaleX(1).scaleY(1).setDuration(180);
        update();
    }

    private BoostRing gauge(LinearLayout into) {
        BoostRing r = new BoostRing(ui);
        r.hud = true;
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Ui.dp(ui, 84), Ui.dp(ui, 84));
        p.setMargins(Ui.dp(ui, 8), 0, Ui.dp(ui, 8), 0);
        into.addView(r, p);
        return r;
    }

    private void fillTab(LinearLayout body, Button[] tabs) {
        for (int i = 0; i < tabs.length; i++) tabs[i].setSelected(i == tab);
        body.removeAllViews();
        factorText = null; sizeText = null;
        if (tab == 0) {
            LinearLayout a = row(body), b = row(body);
            add(a, Booster.active(ui) ? R.string.bo_off : R.string.bo_on, v -> {
                Booster.Result done = msg -> { toast(msg); if (panel != null) fillTab(body, tabs); };
                if (Booster.active(ui)) Booster.off(ui, done); else Booster.on(ui, done);
            });
            add(b, R.string.hz_short, v -> Hz.unlock(ui, this::toast));
            add(b, R.string.boost, v -> {
                long before = Ui.freeMb(this);
                Shell.get().exec("kill_all", "", out -> {
                    if (!failed(out)) main.postDelayed(() -> toast(ui.getString(R.string.boost_done, before, Ui.freeMb(this))), 1200);
                });
            });
        } else if (tab == 1) {
            LinearLayout mult = new LinearLayout(ui);
            mult.setGravity(Gravity.CENTER_VERTICAL);
            mult.addView(label(ui.getString(R.string.multiplier), 12), new LinearLayout.LayoutParams(0, -2, 1));
            factorText = label("", 24);
            factorText.setTextColor(Ui.NEON);
            mult.addView(factorText);
            body.addView(mult);
            SeekBar bar = bar(29, Ui.prefs(this).getInt("progress", 14), Ui.NEON);
            bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar s, int v, boolean user) {
                    Ui.prefs(OverlayService.this).edit().putInt("progress", v).apply();
                    factor();
                }
                @Override public void onStartTrackingTouch(SeekBar s) {}
                @Override public void onStopTrackingTouch(SeekBar s) {}
            });
            body.addView(bar);
            axisControl(body, true);
            axisControl(body, false);
            sizeText = label("", 11);
            body.addView(sizeText);
            LinearLayout r = row(body);
            add(r, R.string.activate, v -> stretchScreen());
            add(r, R.string.restore, v -> restoreScreen());
            factor();
        } else {
            LinearLayout a = row(body), b = row(body);
            add(a, dnd ? R.string.dnd_off : R.string.dnd_on, v -> {
                boolean want = !dnd;
                Shell.get().dnd(this, want, out -> {
                    if (failed(out)) return;
                    dnd = want;
                    ((Button) v).setText(ui.getString(dnd ? R.string.dnd_off : R.string.dnd_on));
                });
            });
            add(a, R.string.crosshair, v -> toggleCross());
            boolean chips = Ui.prefs(this).getBoolean("axis_buttons", false);
            add(b, chips ? R.string.axis_buttons_off : R.string.axis_buttons_on, v -> {
                Ui.prefs(this).edit().putBoolean("axis_buttons", !chips).apply();
                syncChips();
                fillTab(body, tabs);
            });
            add(b, R.string.exit_short, v -> closeMenu());
        }
    }

    private void closePanel() {
        remove(panel);
        panel = null; stats = null; keep = null; factorText = null; sizeText = null;
        ramGauge = null; tempGauge = null; hzGauge = null;
    }

    /** Muestra el multiplicador elegido y la resolucion que resultaria. */
    private void factor() {
        if (factorText != null) factorText.setText(String.format(Locale.US, "%.2fx", Screen.factor(this)));
        if (sizeText != null) {
            int[] nat = Shell.get().nativeSize;
            if (nat == null) sizeText.setText("—");
            else {
                int[] p = Screen.projection(this, nat);
                sizeText.setText(nat[0] + " × " + nat[1] + "  →  " + p[0] + " × " + p[1]);
            }
        }
    }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(ui);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private LinearLayout row(LinearLayout into) {
        LinearLayout r = new LinearLayout(ui);
        into.addView(r);
        return r;
    }

    private TextView label(String s, float sp) {
        TextView t = Ui.text(ui, s, sp);
        t.setTextColor(0xFFEAF2F0);
        return t;
    }

    private SeekBar bar(int max, int progress, int color) {
        SeekBar bar = new SeekBar(ui);
        bar.setMax(max);
        bar.setProgress(progress);
        bar.setProgressTintList(ColorStateList.valueOf(color));
        bar.setThumbTintList(ColorStateList.valueOf(color));
        bar.setPadding(Ui.dp(ui, 14), Ui.dp(ui, 8), Ui.dp(ui, 14), Ui.dp(ui, 8));
        return bar;
    }

    private Button hud(String text) {
        Button b = Ui.button(ui, text);
        b.setTextColor(Color.WHITE);
        b.setBackground(HudDrawable.button(ui));
        return b;
    }

    private Button add(LinearLayout r, int label, View.OnClickListener click) {
        Button b = hud(ui.getString(label));
        b.setTextSize(11);
        b.setSingleLine();
        b.setPadding(Ui.dp(ui, 4), Ui.dp(ui, 4), Ui.dp(ui, 4), Ui.dp(ui, 4));
        b.setMinHeight(Ui.dp(ui, 40));
        b.setMinimumHeight(Ui.dp(ui, 40));
        b.setOnClickListener(click);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1);
        p.setMargins(Ui.dp(ui, 3), Ui.dp(ui, 3), Ui.dp(ui, 3), Ui.dp(ui, 3));
        r.addView(b, p);
        return b;
    }

    // ---------- Sesion protegida: al salir del juego se restaura la pantalla ----------
    private void onTop(String out) {
        polling = false;
        if (sessionPkg == null || out.isEmpty() || out.startsWith("ERROR")) return;
        if (out.equals(sessionPkg)) {
            away = 0;
            if (!seen) { seen = true; Shell.get().confirm(); }
            return;
        }
        if (!seen && SystemClock.elapsedRealtime() - sessionAt < 25000) return;
        if (++away >= 2) endSession(null);
    }

    private void endSession(Runnable then) {
        sessionPkg = null;
        pending = 0;
        if (keep != null) keep.setVisibility(View.GONE);
        Shell.get().reset(out -> {
            if (!failed(out)) toast(ui.getString(R.string.session_ended));
            if (then != null) then.run();
        });
    }

    private void closeMenu() {
        if (sessionPkg != null) endSession(this::stopSelf); else stopSelf();
    }

    private void update() {
        if (pending > 0 && --pending == 0 && keep != null) keep.setVisibility(View.GONE);
        if (keep != null && pending > 0) keep.setText(ui.getString(R.string.keep_count, pending));
        if (stats == null) return;
        long total = Ui.totalMb(this), free = Ui.freeMb(this);
        float used = total == 0 ? 0 : 1f - (float) free / total;
        ramGauge.show(used, Math.round(used * 100) + "%", "RAM");
        float temp = Ui.temperature(this);
        tempGauge.show(temp / 55f, Math.round(temp) + "°", "BAT");
        hzGauge.show(Hz.current(this) / (float) Math.max(60, Hz.max(this)), String.valueOf(Hz.current(this)), "Hz");
        long s = (SystemClock.elapsedRealtime() - since) / 1000;
        stats.setText(String.format(Locale.US, "%s  ·  %02d:%02d:%02d%s", Ui.battery(this), s / 3600, s / 60 % 60, s % 60,
                Shell.get().ready() ? "" : "\n" + ui.getString(R.string.need_ready)));
    }

    private boolean failed(String out) {
        if (!out.startsWith("ERROR")) return false;
        toast(out);
        return true;
    }

    private void stretchScreen() {
        int[] nat = Shell.get().nativeSize;
        if (nat == null || !Shell.get().ready()) { toast(ui.getString(R.string.need_ready)); return; }
        int[] p = Screen.projection(this, nat);
        Shell.get().apply(p[0], p[1], REVERT, Screen.fit(this), out -> {
            if (failed(out)) return;
            pending = REVERT;
            remove(axisBox);
            axisBox = null;
            if (panel == null) openPanel();
            keep.setText(ui.getString(R.string.keep_count, pending));
            keep.setVisibility(View.VISIBLE);
        });
    }

    private void restoreScreen() {
        pending = 0;
        if (keep != null) keep.setVisibility(View.GONE);
        Shell.get().reset(this::failed);
    }

    private void toggleCross() {
        if (cross != null) { remove(cross); cross = null; return; }
        cross = new View(ui) {
            private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas c) {
                float x = getWidth() / 2f, y = getHeight() / 2f, u = Ui.dp(ui, 1);
                p.setColor(Ui.NEON);
                p.setStrokeWidth(2 * u);
                c.drawLine(x - 12 * u, y, x - 4 * u, y, p); c.drawLine(x + 4 * u, y, x + 12 * u, y, p);
                c.drawLine(x, y - 12 * u, x, y - 4 * u, p); c.drawLine(x, y + 4 * u, x, y + 12 * u, p);
                c.drawCircle(x, y, 1.5f * u, p);
            }
        };
        int size = Ui.dp(ui, 32);
        WindowManager.LayoutParams p = params(size, size, WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);
        p.gravity = Gravity.CENTER;
        // Android 12+ exige opacidad <= 0.8 para que los toques pasen a traves
        p.alpha = .8f;
        wm.addView(cross, p);
    }

    private void toast(String s) { Toast.makeText(ui, s, Toast.LENGTH_LONG).show(); }
}
