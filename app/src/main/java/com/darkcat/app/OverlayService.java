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
    private LinearLayout panel;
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
        if (RESTORE.equals(action)) restoreScreen();
        return START_NOT_STICKY;
    }

    @Override public void onDestroy() {
        main.removeCallbacksAndMessages(null);
        remove(panel); remove(bubble); remove(cross);
        panel = null; bubble = null; cross = null;
        if (active) { active = false; Shell.get().release(shellChanged); }
        super.onDestroy();
    }

    @Override public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        if (bubble != null) { clamp(); wm.updateViewLayout(bubble, bubbleAt); }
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

    private void clamp() {
        DisplayMetrics m = getResources().getDisplayMetrics();
        bubbleAt.x = Math.max(0, Math.min(bubbleAt.x, m.widthPixels - bubbleAt.width));
        bubbleAt.y = Math.max(0, Math.min(bubbleAt.y, m.heightPixels - bubbleAt.height));
    }

    private void showBubble() {
        ImageView b = new ImageView(ui);
        b.setImageResource(R.drawable.logo);
        b.setBackground(Ui.shape(ui, Color.parseColor("#CC0B1216"), Ui.NEON, 26));
        b.setPadding(Ui.dp(ui, 3), Ui.dp(ui, 3), Ui.dp(ui, 3), Ui.dp(ui, 3));
        b.setAlpha(.85f);
        int size = Ui.dp(ui, 50);
        bubbleAt = params(size, size, 0);
        bubbleAt.x = Ui.prefs(this).getInt("bx", 0);
        bubbleAt.y = Ui.prefs(this).getInt("by", Ui.dp(ui, 90));
        clamp();
        int slop = ViewConfiguration.get(ui).getScaledTouchSlop();
        b.setOnTouchListener(new View.OnTouchListener() {
            float downX, downY; int fromX, fromY; boolean moved;
            @Override public boolean onTouch(View v, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downX = e.getRawX(); downY = e.getRawY(); fromX = bubbleAt.x; fromY = bubbleAt.y; moved = false;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        float dx = e.getRawX() - downX, dy = e.getRawY() - downY;
                        if (Math.abs(dx) > slop || Math.abs(dy) > slop) moved = true;
                        if (moved) { bubbleAt.x = fromX + (int) dx; bubbleAt.y = fromY + (int) dy; clamp(); wm.updateViewLayout(v, bubbleAt); }
                        return true;
                    case MotionEvent.ACTION_UP:
                        if (moved) Ui.prefs(OverlayService.this).edit().putInt("bx", bubbleAt.x).putInt("by", bubbleAt.y).apply();
                        else if (panel == null) openPanel(); else closePanel();
                        return true;
                    default: return false;
                }
            }
        });
        bubble = b;
        wm.addView(bubble, bubbleAt);
    }

    private void openPanel() {
        panel = new LinearLayout(ui);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackground(Ui.shape(ui, Color.parseColor(Ui.dark(this) ? "#F0080D12" : "#F4F4FAFA"), Ui.NEON, 18, 1.6f));
        int pad = Ui.dp(ui, 12);
        panel.setPadding(pad, pad, pad, pad);

        LinearLayout head = new LinearLayout(ui);
        head.setGravity(Gravity.CENTER_VERTICAL);
        ImageView mark = new ImageView(ui);
        mark.setImageResource(R.drawable.logo);
        head.addView(mark, new LinearLayout.LayoutParams(Ui.dp(ui, 26), Ui.dp(ui, 26)));
        TextView title = Ui.text(ui, "DARK CAT", 14);
        title.setLetterSpacing(.3f);
        title.setPadding(Ui.dp(ui, 8), 0, 0, 0);
        head.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        TextView x = Ui.text(ui, "✕", 17);
        x.setPadding(Ui.dp(ui, 12), Ui.dp(ui, 2), Ui.dp(ui, 4), Ui.dp(ui, 2));
        x.setOnClickListener(v -> closePanel());
        head.addView(x);
        panel.addView(head);
        stats = Ui.text(ui, "", 11);
        stats.setAlpha(.8f);
        panel.addView(stats);

        LinearLayout mult = new LinearLayout(ui);
        mult.setGravity(Gravity.CENTER_VERTICAL);
        TextView label = Ui.text(ui, ui.getString(R.string.multiplier), 11);
        mult.addView(label, new LinearLayout.LayoutParams(0, -2, 1));
        factorText = Ui.text(ui, "", 26);
        factorText.setTextColor(Ui.NEON);
        mult.addView(factorText);
        panel.addView(mult);
        SeekBar bar = new SeekBar(ui);
        bar.setMax(29);
        bar.setProgress(Ui.prefs(this).getInt("progress", 14));
        bar.setProgressTintList(ColorStateList.valueOf(Ui.ACCENT));
        bar.setThumbTintList(ColorStateList.valueOf(Ui.NEON));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int v, boolean user) {
                Ui.prefs(OverlayService.this).edit().putInt("progress", v).apply();
                factor();
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        panel.addView(bar);
        sizeText = Ui.text(ui, "", 11);
        sizeText.setAlpha(.8f);
        panel.addView(sizeText);
        factor();

        LinearLayout a = row(), b = row();
        add(a, R.string.activate, v -> stretchScreen());
        add(a, R.string.restore, v -> restoreScreen());
        add(b, R.string.bo_short, v -> {
            if (Booster.active(ui)) Booster.off(ui, this::toast); else Booster.on(ui, this::toast);
        });
        add(b, dnd ? R.string.dnd_off : R.string.dnd_on, v -> {
            boolean want = !dnd;
            Shell.get().dnd(this, want, out -> {
                if (failed(out)) return;
                dnd = want;
                ((Button) v).setText(ui.getString(dnd ? R.string.dnd_off : R.string.dnd_on));
            });
        });
        add(b, R.string.crosshair, v -> toggleCross());
        add(b, R.string.exit_short, v -> closeMenu());
        keep = Ui.button(ui, "");
        keep.setVisibility(View.GONE);
        keep.setOnClickListener(v -> { Shell.get().confirm(); pending = 0; keep.setVisibility(View.GONE); });
        panel.addView(keep);

        DisplayMetrics m = getResources().getDisplayMetrics();
        WindowManager.LayoutParams p = params(Math.min(Ui.dp(ui, 430), m.widthPixels - Ui.dp(ui, 24)), -2, 0);
        p.gravity = Gravity.CENTER;
        wm.addView(panel, p);
        update();
    }

    private void closePanel() { remove(panel); panel = null; stats = null; keep = null; factorText = null; sizeText = null; }

    /** Muestra el multiplicador elegido y la resolucion que resultaria. */
    private void factor() {
        double f = (101 + Ui.prefs(this).getInt("progress", 14)) / 100.0;
        if (factorText != null) factorText.setText(String.format(Locale.US, "%.2fx", f));
        if (sizeText != null) {
            int[] nat = Shell.get().nativeSize;
            if (nat == null) sizeText.setText("—");
            else {
                int[] p = Projection.compute(nat, f, Ui.prefs(this).getBoolean("stretch", true));
                sizeText.setText(nat[0] + " × " + nat[1] + "  →  " + p[0] + " × " + p[1]);
            }
        }
    }

    private LinearLayout row() {
        LinearLayout r = new LinearLayout(ui);
        panel.addView(r);
        return r;
    }

    private void add(LinearLayout r, int label, View.OnClickListener click) {
        Button b = Ui.button(ui, ui.getString(label));
        b.setTextSize(11);
        b.setSingleLine();
        b.setPadding(Ui.dp(ui, 4), Ui.dp(ui, 4), Ui.dp(ui, 4), Ui.dp(ui, 4));
        b.setMinHeight(Ui.dp(ui, 38));
        b.setMinimumHeight(Ui.dp(ui, 38));
        b.setOnClickListener(click);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1);
        p.setMargins(Ui.dp(ui, 3), Ui.dp(ui, 3), Ui.dp(ui, 3), Ui.dp(ui, 3));
        r.addView(b, p);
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
        long s = (SystemClock.elapsedRealtime() - since) / 1000;
        stats.setText(String.format(Locale.US, "RAM %d/%d MB  ·  %s  ·  %02d:%02d:%02d%s",
                Ui.freeMb(this), Ui.totalMb(this), Ui.battery(this), s / 3600, s / 60 % 60, s % 60,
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
        int[] p = Projection.compute(nat, (101 + Ui.prefs(this).getInt("progress", 14)) / 100.0,
                Ui.prefs(this).getBoolean("stretch", true));
        Shell.get().apply(p[0], p[1], REVERT, out -> {
            if (failed(out)) return;
            pending = REVERT;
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
