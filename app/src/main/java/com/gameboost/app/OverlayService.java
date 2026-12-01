package com.gameboost.app;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.content.res.Configuration;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.*;

/** Burbuja flotante con panel de control sobre otras apps. */
public class OverlayService extends Service {
    static OverlayService running;
    private CrosshairView aim;
    private TextView hud;
    private boolean polling = false;
    private final Runnable hudTick = new Runnable() {
        @Override public void run() {
            if (hud == null) return;
            if (!polling) {
                polling = true;
                Shell.call(s -> String.valueOf(s.fps()), text -> {
                    polling = false;
                    if (hud != null) hud.setText(Stats.read(OverlayService.this, Stats.parse(text), "  |  "));
                });
            }
            handler.postDelayed(this, 1000);
        }
    };
    private WindowManager wm;
    private Context ui;
    private ImageView bubble;
    private View panel;
    private TextView stats;
    private WindowManager.LayoutParams bubbleParams;
    private boolean opening = false;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (stats == null) return;
            Shell.call(s -> String.valueOf(s.fps()), text -> {
                if (stats != null) stats.setText(Stats.read(OverlayService.this, Stats.parse(text), "\n"));
            });
            handler.postDelayed(this, 2000);
        }
    };

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override
    public void onCreate() {
        super.onCreate();
        L.load(this);
        foreground();
        if (!Settings.canDrawOverlays(this)) { stopSelf(); return; }
        ui = new ContextThemeWrapper(this, android.R.style.Theme_Material);
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        if (Shell.service == null) Shell.connect(this);

        bubble = new ImageView(ui);
        bubble.setImageResource(R.drawable.icono);
        bubble.setAlpha(0.85f);
        bubble.setContentDescription("Menu GameBoost");
        int size = Controls.dp(this, 52);
        bubbleParams = params(size, size);
        bubbleParams.gravity = Gravity.TOP | Gravity.LEFT;
        bubbleParams.y = Controls.dp(this, 120);
        bubble.setOnTouchListener(new View.OnTouchListener() {
            float downX, downY;
            int startX, startY;
            boolean moved;
            @Override public boolean onTouch(View v, MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_DOWN) {
                    downX = e.getRawX(); downY = e.getRawY();
                    startX = bubbleParams.x; startY = bubbleParams.y;
                    moved = false;
                } else if (e.getAction() == MotionEvent.ACTION_MOVE) {
                    float dx = e.getRawX() - downX, dy = e.getRawY() - downY;
                    if (Math.abs(dx) + Math.abs(dy) > Controls.dp(OverlayService.this, 10)) moved = true;
                    if (moved) {
                        bubbleParams.x = Math.max(0, startX + (int) dx);
                        bubbleParams.y = Math.max(0, startY + (int) dy);
                        wm.updateViewLayout(bubble, bubbleParams);
                    }
                } else if (e.getAction() == MotionEvent.ACTION_UP && !moved) {
                    open();
                }
                return true;
            }
        });
        wm.addView(bubble, bubbleParams);
        running = this;
        refresh();
    }

    /** Ventana que deja pasar los toques. Android 12+ exige opacidad de 0.8 o menos. */
    private WindowManager.LayoutParams passThrough(int w, int h) {
        WindowManager.LayoutParams p = params(w, h);
        p.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS;
        p.alpha = 0.8f;
        if (Build.VERSION.SDK_INT >= 28) {
            p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        return p;
    }

    /** Muestra, mueve u oculta la mira y las estadisticas. */
    void refresh() {
        if (wm == null) return;
        android.content.SharedPreferences prefs = L.prefs(this);
        if (prefs.getInt("aim.style", 0) != 0) {
            int size = Controls.dp(this, 80);
            WindowManager.LayoutParams p = passThrough(size, size);
            p.gravity = Gravity.CENTER;
            p.x = Controls.dp(this, prefs.getInt("aim.x", 0));
            p.y = Controls.dp(this, prefs.getInt("aim.y", 0));
            if (aim == null) {
                aim = new CrosshairView(ui);
                wm.addView(aim, p);
            } else {
                wm.updateViewLayout(aim, p);
                aim.invalidate();
            }
        } else if (aim != null) {
            wm.removeView(aim);
            aim = null;
        }
        if (prefs.getBoolean("hud", false)) {
            if (hud == null) {
                hud = new TextView(ui);
                hud.setTextColor(Controls.CYAN);
                hud.setTextSize(11);
                hud.setBackgroundColor(0xCC050816);
                int pad = Controls.dp(this, 6);
                hud.setPadding(pad, pad / 2, pad, pad / 2);
                WindowManager.LayoutParams p = passThrough(-2, -2);
                p.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
                wm.addView(hud, p);
                handler.post(hudTick);
            }
        } else if (hud != null) {
            handler.removeCallbacks(hudTick);
            wm.removeView(hud);
            hud = null;
        }
    }

    private void foreground() {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(new NotificationChannel("menu", "Menu flotante", NotificationManager.IMPORTANCE_LOW));
            b = new Notification.Builder(this, "menu");
        } else {
            b = new Notification.Builder(this);
        }
        PendingIntent stop = PendingIntent.getService(this, 0,
                new Intent(this, OverlayService.class).setAction("stop"), PendingIntent.FLAG_IMMUTABLE);
        Notification n = b.setSmallIcon(android.R.drawable.ic_media_play)
                .setContentTitle(L.t("GameBoost activo", "GameBoost active", "GameBoost ativo"))
                .setContentText(L.t("Toca para cerrar el menu flotante", "Tap to close the floating menu", "Toque para fechar o menu"))
                .setContentIntent(stop).build();
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        else startForeground(1, n);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && "stop".equals(intent.getAction())) stopSelf();
        return START_NOT_STICKY;
    }

    private WindowManager.LayoutParams params(int w, int h) {
        int type = Build.VERSION.SDK_INT >= 26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;
        return new WindowManager.LayoutParams(w, h, type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
    }

    /** Lee los valores activos y despues dibuja el panel. */
    private void open() {
        if (panel != null || opening) return;
        if (Shell.service == null) {
            Shell.connect(this);
            toast(L.t("Conectando con Shizuku, toca de nuevo", "Connecting to Shizuku, tap again", "Conectando ao Shizuku, toque de novo"));
            return;
        }
        opening = true;
        final Map<String, String> values = new HashMap<>();
        Shell.call(s -> {
            for (String key : Controls.KEYS) {
                String v = s.get(key);
                if (!v.isEmpty()) values.put(key, v);
            }
            return "";
        }, error -> {
            if (!opening) return;
            opening = false;
            if (error.isEmpty()) show(values);
            else toast(error);
        });
    }

    private void show(Map<String, String> values) {
        LinearLayout box = new LinearLayout(ui);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = Controls.dp(this, 14);
        box.setPadding(pad, pad, pad, pad);

        Button hide = Controls.button(ui, L.t("Ocultar panel", "Hide panel", "Ocultar painel"), true);
        hide.setOnClickListener(v -> close());
        box.addView(hide);
        stats = Controls.label(ui, box, Stats.read(this, -1, "\n"));

        Controls.build(ui, box, values, (key, value) -> Shell.call(s -> s.set(key, value), this::toast));

        Controls.overlayOptions(ui, box, this::refresh);

        action(box, L.t("Limpiar memoria", "Clean memory", "Limpar memoria"), v -> Shell.call(s -> s.action("clean"), this::toast));
        action(box, L.t("Captura de pantalla", "Screenshot", "Captura de tela"), v -> {
            close();
            bubble.setVisibility(View.INVISIBLE);
            if (aim != null) aim.setVisibility(View.INVISIBLE);
            if (hud != null) hud.setVisibility(View.INVISIBLE);
            handler.postDelayed(() -> Shell.call(s -> s.action("shot"), text -> {
                bubble.setVisibility(View.VISIBLE);
                if (aim != null) aim.setVisibility(View.VISIBLE);
                if (hud != null) hud.setVisibility(View.VISIBLE);
                toast(text);
            }), 500);
        });
        action(box, L.t("Restaurar todo", "Restore all", "Restaurar tudo"), v -> {
            close();
            Shell.call(s -> s.restore(), this::toast);
        });
        action(box, L.t("Cerrar menu flotante", "Close floating menu", "Fechar menu flutuante"), v -> stopSelf());

        ScrollView scroll = new ScrollView(ui);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xEE050816);
        bg.setStroke(Controls.dp(this, 2), Controls.CYAN);
        bg.setCornerRadius(Controls.dp(this, 16));
        scroll.setBackground(bg);
        scroll.addView(box);

        android.util.DisplayMetrics m = getResources().getDisplayMetrics();
        WindowManager.LayoutParams p = params(Math.min(Controls.dp(this, 320), m.widthPixels * 9 / 10),
                (int) (m.heightPixels * 0.85f));
        p.gravity = Gravity.CENTER;
        panel = scroll;
        wm.addView(panel, p);
        handler.postDelayed(tick, 2000);
    }

    private void action(LinearLayout box, String text, View.OnClickListener click) {
        Button b = Controls.button(ui, text, false);
        b.setOnClickListener(click);
        box.addView(b);
    }

    private void close() {
        opening = false;
        handler.removeCallbacks(tick);
        stats = null;
        if (panel != null) wm.removeView(panel);
        panel = null;
    }

    @Override
    public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        if (bubble == null) return;
        close();
        android.util.DisplayMetrics m = getResources().getDisplayMetrics();
        bubbleParams.x = Math.min(bubbleParams.x, Math.max(0, m.widthPixels - bubbleParams.width));
        bubbleParams.y = Math.min(bubbleParams.y, Math.max(0, m.heightPixels - bubbleParams.height * 2));
        wm.updateViewLayout(bubble, bubbleParams);
    }

    @Override
    public void onDestroy() {
        if (wm != null) {
            close();
            handler.removeCallbacksAndMessages(null);
            if (aim != null) wm.removeView(aim);
            if (hud != null) wm.removeView(hud);
            aim = null;
            hud = null;
            if (bubble != null) wm.removeView(bubble);
        }
        running = null;
        super.onDestroy();
    }

    private void toast(String text) {
        if (!text.isEmpty()) Toast.makeText(this, text, Toast.LENGTH_SHORT).show();
    }
}
