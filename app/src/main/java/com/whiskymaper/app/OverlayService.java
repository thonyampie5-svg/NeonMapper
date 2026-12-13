package com.whiskymaper.app;

import android.app.ActivityManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ServiceInfo;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Point;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/** Botón flotante, menú dentro del juego, editor de controles y HUD. */
public class OverlayService extends Service {
    private final Handler main = new Handler(Looper.getMainLooper());
    private final List<View> buttons = new ArrayList<>();
    private WindowManager wm;
    private View bubble, menu, hud;
    private Editor editor;
    private Profile profile;
    private String game = "general";
    private boolean typing;
    private long since;

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public void onCreate() {
        super.onCreate();
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        NotificationManager n = getSystemService(NotificationManager.class);
        n.createNotificationChannel(new NotificationChannel("wm", "Menú de juego", NotificationManager.IMPORTANCE_LOW));
        Notification note = new Notification.Builder(this, "wm").setSmallIcon(R.drawable.logo)
                .setContentTitle("Whisky Maper activo").setContentText("Toca el botón flotante dentro del juego").build();
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, note, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        else startForeground(1, note);
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        countTime();
        if (intent != null && intent.getStringExtra("game") != null) game = intent.getStringExtra("game");
        since = SystemClock.elapsedRealtime();
        typing = false;
        profile = Profile.load(this, game);
        Link.connect(this, false);
        closeEditor();
        closeMenu(false);
        if (bubble == null) addBubble();
        // da tiempo a que el juego gire a horizontal antes de medir la pantalla
        main.postDelayed(this::resume, 2500);
        return START_STICKY;
    }

    /** Tiempo jugado real por juego, mientras el menú está activo. */
    private void countTime() {
        if (since == 0) return;
        long now = SystemClock.elapsedRealtime();
        Profile.prefs(this).edit().putLong("time:" + game, Profile.prefs(this).getLong("time:" + game, 0) + now - since).apply();
        since = now;
    }

    @Override public void onDestroy() {
        countTime();
        if (Profile.prefs(this).getBoolean("rec", false)) {
            Profile.prefs(this).edit().putBoolean("rec", false).apply();
            Shell.run("pkill -2 screenrecord", null);
        }
        main.removeCallbacksAndMessages(null);
        stopEngine();
        remove(bubble);
        remove(menu);
        remove(editor);
        clearHud();
        ColorLab.send("service call SurfaceFlinger 1015 i32 0");
        super.onDestroy();
    }

    @Override public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        if (menu == null && editor == null) main.postDelayed(this::resume, 400);
    }

    // ---------- ventanas ----------

    private WindowManager.LayoutParams params(int w, int h, boolean touchable) {
        int flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED;
        if (!touchable) flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(w, h,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, flags, PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.LEFT;
        if (Build.VERSION.SDK_INT >= 30) {
            p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
            p.setFitInsetsTypes(0);
        } else if (Build.VERSION.SDK_INT >= 28) {
            p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        return p;
    }

    private void remove(View v) {
        if (v != null && v.isAttachedToWindow()) wm.removeView(v);
    }

    private Point screen() {
        Point p = new Point();
        wm.getDefaultDisplay().getRealSize(p);
        return p;
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    // ---------- motor ----------

    private void resume() {
        if (menu != null || editor != null || bubble == null) return;
        buildHud();
        if (typing) { stopEngine(); return; }
        IEngine e = Link.engine;
        if (e == null) { toast("Whisky Maper: Shizuku sin conectar"); return; }
        try {
            Point s = screen();
            toast(e.start(profile.serialize(), s.x, s.y));
            if (!ColorLab.neutral(this)) ColorLab.apply(this);
        } catch (Exception ex) {
            toast("No se pudo iniciar el motor");
        }
    }

    private void stopEngine() {
        IEngine e = Link.engine;
        if (e == null) return;
        try { e.stop(); } catch (Exception ignored) { }
    }

    // ---------- HUD ----------

    private void clearHud() {
        remove(hud);
        hud = null;
        for (View v : buttons) remove(v);
        buttons.clear();
    }

    private void buildHud() {
        clearHud();
        Point s = screen();
        boolean hints = Profile.prefs(this).getBoolean("hints", true);
        int cross = Profile.prefs(this).getInt("cross", 0);
        boolean info = Profile.prefs(this).getBoolean("info", false);
        // una sola ventana: varias superpuestas harían que Android bloquee los toques
        hud = new View(this) {
            private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas canvas) {
                float d = Ui.dp(getContext(), 1);
                if (hints) for (Profile.Control c : profile.controls) {
                    if (c.onScreen) continue;
                    float x = c.x * getWidth(), y = c.y * getHeight();
                    paint.setStyle(Paint.Style.FILL);
                    paint.setColor(0x99060914);
                    canvas.drawRoundRect(x - 20 * d, y - 10 * d, x + 20 * d, y + 10 * d, 8 * d, 8 * d, paint);
                    paint.setColor(Profile.COLORS[c.type]);
                    paint.setTextAlign(Paint.Align.CENTER);
                    paint.setTextSize(10 * d);
                    canvas.drawText(c.label(), x, y + 4 * d, paint);
                }
                if (cross > 0) crosshair(canvas, paint, cross, getWidth() / 2f, getHeight() / 2f, d);
                if (info) {
                    ActivityManager.MemoryInfo mem = new ActivityManager.MemoryInfo();
                    ((ActivityManager) getSystemService(Context.ACTIVITY_SERVICE)).getMemoryInfo(mem);
                    Intent b = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
                    String line = b == null ? "" : b.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) + "%  ·  "
                            + b.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10 + " °C  ·  ";
                    paint.setStyle(Paint.Style.FILL);
                    paint.setColor(0xff3dffa0);
                    paint.setTextAlign(Paint.Align.CENTER);
                    paint.setTextSize(10 * d);
                    canvas.drawText(line + "RAM libre " + mem.availMem / 1048576 + " MB", getWidth() / 2f, 14 * d, paint);
                    postInvalidateDelayed(2000);
                }
            }
        };
        WindowManager.LayoutParams p = params(s.x, s.y, false);
        // nunca por encima de 0.8: Android bloquearía los toques
        p.alpha = Math.min(.8f, .2f + Profile.prefs(this).getInt("alpha", 75) * .006f);
        wm.addView(hud, p);
        for (int i = 0; i < profile.controls.size(); i++) {
            Profile.Control c = profile.controls.get(i);
            if (!c.onScreen) continue;
            final int index = i;
            int size = Ui.dp(this, 54);
            TextView b = Ui.text(this, c.type == Profile.TURBO ? "⚡" : "M", 18, Ui.TEXT, true);
            b.setGravity(Gravity.CENTER);
            b.setBackground(Ui.shape(this, 0x88101630, Profile.COLORS[c.type], 30));
            b.setOnTouchListener((v, e) -> {
                IEngine engine = Link.engine;
                int action = e.getActionMasked();
                boolean down = action == MotionEvent.ACTION_DOWN;
                if (engine != null && (down || action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL)) {
                    v.setScaleX(down ? .88f : 1);
                    v.setScaleY(down ? .88f : 1);
                    try { engine.press(index, down); } catch (Exception ignored) { }
                }
                return true;
            });
            WindowManager.LayoutParams bp = params(size, size, true);
            bp.x = s.x - size * 2;
            bp.y = s.y / 4 + buttons.size() * (size + 12);
            buttons.add(b);
            wm.addView(b, bp);
        }
    }

    private static void crosshair(Canvas c, Paint p, int style, float x, float y, float d) {
        p.setColor(0xff3dffa0);
        p.setStrokeWidth(2 * d);
        p.setStyle(Paint.Style.STROKE);
        if (style == 1) {
            p.setStyle(Paint.Style.FILL);
            c.drawCircle(x, y, 3 * d, p);
            return;
        }
        if (style == 3) c.drawCircle(x, y, 11 * d, p);
        c.drawLine(x - 14 * d, y, x - 5 * d, y, p);
        c.drawLine(x + 5 * d, y, x + 14 * d, y, p);
        c.drawLine(x, y - 14 * d, x, y - 5 * d, p);
        c.drawLine(x, y + 5 * d, x, y + 14 * d, p);
    }

    // ---------- botón flotante ----------

    private void addBubble() {
        ImageView b = new ImageView(this);
        b.setImageResource(R.drawable.logo);
        int size = Ui.dp(this, 46);
        WindowManager.LayoutParams p = params(size, size, true);
        p.x = Ui.dp(this, 8);
        p.y = Ui.dp(this, 60);
        p.alpha = .85f;
        final float[] from = new float[4];
        final boolean[] moved = {false};
        b.setOnTouchListener((v, e) -> {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    from[0] = e.getRawX();
                    from[1] = e.getRawY();
                    from[2] = p.x;
                    from[3] = p.y;
                    moved[0] = false;
                    break;
                case MotionEvent.ACTION_MOVE:
                    float dx = e.getRawX() - from[0], dy = e.getRawY() - from[1];
                    if (Math.hypot(dx, dy) > Ui.dp(this, 8)) moved[0] = true;
                    if (moved[0]) {
                        p.x = (int) (from[2] + dx);
                        p.y = (int) (from[3] + dy);
                        wm.updateViewLayout(v, p);
                    }
                    break;
                case MotionEvent.ACTION_UP:
                    if (!moved[0]) openMenu();
                    break;
                default:
                    break;
            }
            return true;
        });
        bubble = b;
        wm.addView(b, p);
    }

    // ---------- menú dentro del juego ----------

    private void openMenu() {
        if (menu != null) return;
        stopEngine();
        clearHud();
        countTime();
        bubble.setVisibility(View.GONE);
        Point s = screen();
        menu = new GameSpace(this);
        wm.addView(menu, params(s.x, s.y, true));
    }

    void closeMenu(boolean restart) {
        if (menu == null) return;
        remove(menu);
        menu = null;
        if (bubble != null) bubble.setVisibility(View.VISIBLE);
        if (restart) resume();
    }

    // ---------- acciones del panel ----------

    String game() { return game; }

    Profile profile() { return profile; }

    void saveProfile() { profile.save(this, game); }

    boolean typing() { return typing; }

    void setTyping(boolean value) {
        typing = value;
        toast(value ? "Teclas en pausa: puedes escribir" : "Teclas activas al cerrar el panel");
    }

    void useSlot(int n) {
        Profile.prefs(this).edit().putInt("slot:" + game, n).apply();
        profile = Profile.load(this, game);
    }

    void openApp() {
        closeMenu(true);
        startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    void screenshot() {
        closeMenu(false);
        bubble.setVisibility(View.GONE);
        main.postDelayed(() -> Shell.run("mkdir -p /sdcard/Pictures; screencap -p /sdcard/Pictures/whisky_"
                + System.currentTimeMillis() + ".png", out -> main.post(() -> {
            if (bubble != null) bubble.setVisibility(View.VISIBLE);
            toast("Captura guardada en Pictures");
            resume();
        })), 400);
    }

    // ---------- editor ----------

    void openEditor() {
        closeMenu(false);
        bubble.setVisibility(View.GONE);
        Point s = screen();
        editor = new Editor();
        wm.addView(editor, params(s.x, s.y, true));
        editor.setAlpha(0);
        editor.animate().alpha(1).setDuration(200).start();
    }

    private void closeEditor() {
        if (editor == null) return;
        main.removeCallbacks(editor.poll);
        remove(editor);
        editor = null;
        if (bubble != null) bubble.setVisibility(View.VISIBLE);
    }

    private class Editor extends FrameLayout {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final LinearLayout top = Ui.row(OverlayService.this), bottom = Ui.row(OverlayService.this);
        private Profile.Control selected, binding;
        private boolean recording;
        private long lastStep;

        final Runnable poll = new Runnable() {
            @Override public void run() {
                IEngine e = Link.engine;
                if (binding == null || e == null) return;
                try {
                    int key = e.takeKey();
                    if (key != 0) {
                        binding.key = key;
                        binding = null;
                        e.stop();
                        changed();
                        return;
                    }
                } catch (Exception ignored) { }
                main.postDelayed(this, 80);
            }
        };

        Editor() {
            super(OverlayService.this);
            setWillNotDraw(false);
            add(top, "SALIR", 0xff2a2f55, () -> {
                profile = Profile.load(OverlayService.this, game);
                finish();
            });
            add(top, "＋ AÑADIR", Ui.BLUE, this::picker);
            add(top, "GUARDAR", 0xff2a2f55, () -> {
                profile.save(OverlayService.this, game);
                toast("Guardado");
                finish();
            });
            HorizontalScrollView a = new HorizontalScrollView(OverlayService.this), b = new HorizontalScrollView(OverlayService.this);
            a.addView(top);
            b.addView(bottom);
            addView(a, new LayoutParams(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL));
            addView(b, new LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));
            tools();
        }

        private void add(LinearLayout bar, String s, int color, Runnable r) {
            bar.addView(Ui.button(OverlayService.this, s, color, r), Ui.lp(OverlayService.this, -2, -2, 3));
        }

        private View dialog;

        private void finish() {
            stopEngine();
            closeEditor();
            resume();
        }

        private void closePicker() {
            if (dialog != null) removeView(dialog);
            dialog = null;
        }

        private void picker() {
            closePicker();
            Context c = OverlayService.this;
            FrameLayout shade = new FrameLayout(c);
            shade.setBackgroundColor(0x99000000);
            shade.setOnClickListener(v -> closePicker());
            LinearLayout panel = Ui.column(c);
            panel.setClickable(true);
            panel.setPadding(Ui.dp(c, 14), Ui.dp(c, 10), Ui.dp(c, 14), Ui.dp(c, 10));
            panel.setBackground(Ui.shape(c, 0xfa14183a, 0xff5560ff, 14));
            TextView title = Ui.text(c, "Añadir componente", 16, Ui.TEXT, true);
            title.setGravity(Gravity.CENTER);
            panel.addView(title);
            android.widget.GridLayout grid = new android.widget.GridLayout(c);
            grid.setColumnCount(5);
            String[] glyphs = {"☝", "✥", "◎", "×10", "</>", "⇢", "⊕", "123", "◉"};
            int[] order = {Profile.TAP, Profile.SWIPE, Profile.STICK, Profile.CAMERA, Profile.LOOK,
                    Profile.TURBO, Profile.MACRO, Profile.ORDER, Profile.ZOOM};
            for (int type : order)
                pick(grid, glyphs[type], Profile.NAMES[type], Profile.COLORS[type], () -> profile.add(type));
            pick(grid, "➶", "Fuego", Ui.RED, () -> preset("Fuego", 313, .86f, .68f));
            pick(grid, "⌖", "Mira", Ui.RED, () -> preset("Mira", 312, .93f, .4f));
            pick(grid, "▤", "Mochila/Mapa", Ui.RED, () -> preset("Mochila", 314, .08f, .25f));
            pick(grid, "⤓", "Bajar vehículo", Ui.RED, () -> preset("Bajar", 33, .75f, .5f));
            panel.addView(grid);
            LinearLayout row = Ui.row(c);
            row.setGravity(Gravity.CENTER);
            add(row, "RESTABLECER", 0xff2a2f55, () -> {
                profile.controls.clear();
                profile.add(Profile.STICK);
                profile.add(Profile.CAMERA);
                selected = null;
                closePicker();
                changed();
            });
            add(row, "BORRAR TODO", 0xff5a1426, () -> {
                profile.controls.clear();
                selected = null;
                closePicker();
                changed();
            });
            panel.addView(row);
            ScrollView scroll = new ScrollView(c);
            scroll.addView(panel);
            shade.addView(scroll, new LayoutParams(-2, -2, Gravity.CENTER));
            dialog = shade;
            addView(shade);
            panel.setScaleX(.85f);
            panel.setScaleY(.85f);
            panel.animate().scaleX(1).scaleY(1).setDuration(180).start();
        }

        private void pick(android.widget.GridLayout grid, String glyph, String name, int color,
                          java.util.function.Supplier<Profile.Control> make) {
            Context c = OverlayService.this;
            android.widget.GridLayout.LayoutParams p = new android.widget.GridLayout.LayoutParams();
            p.width = Ui.dp(c, 82);
            p.setMargins(Ui.dp(c, 4), Ui.dp(c, 4), Ui.dp(c, 4), Ui.dp(c, 4));
            grid.addView(new Hex(c, glyph, name, color, false, () -> {
                selected = make.get();
                closePicker();
                changed();
            }), p);
        }

        private Profile.Control preset(String tag, int key, float x, float y) {
            Profile.Control control = profile.add(Profile.TAP);
            control.tag = tag;
            control.key = key;
            control.x = x;
            control.y = y;
            return control;
        }

        private void changed() {
            tools();
            invalidate();
        }

        private void tools() {
            bottom.removeAllViews();
            if (recording) {
                add(bottom, "Toca los puntos en orden (" + selected.steps.size() + ")", Ui.CARD, () -> { });
                add(bottom, "✔ TERMINAR", Ui.BLUE, () -> { recording = false; changed(); });
                return;
            }
            if (selected == null) {
                add(bottom, "Toca AÑADIR o un control. Arrástralo sobre el botón del juego.", Ui.CARD, () -> { });
                return;
            }
            Profile.Control c = selected;
            if (c.type != Profile.STICK && c.type != Profile.CAMERA) {
                add(bottom, binding == c ? "Pulsa una tecla o botón…" : "TECLA: " + c.label(), Ui.BLUE, () -> {
                    IEngine e = Link.engine;
                    if (e == null) { toast("Conecta Shizuku para asignar teclas"); return; }
                    try {
                        e.listen();
                        binding = c;
                        main.removeCallbacks(poll);
                        main.postDelayed(poll, 80);
                        tools();
                    } catch (Exception ex) {
                        toast("No se pudo escuchar la tecla");
                    }
                });
            }
            add(bottom, "− tamaño", Ui.CARD, () -> { c.size = Math.max(.03f, c.size - .02f); changed(); });
            add(bottom, "+ tamaño", Ui.CARD, () -> { c.size = Math.min(.45f, c.size + .02f); changed(); });
            if (c.type == Profile.TURBO || c.type == Profile.MACRO)
                add(bottom, c.onScreen ? "Botón en pantalla: SÍ" : "Botón en pantalla: NO", Ui.CARD, () -> { c.onScreen = !c.onScreen; changed(); });
            if (c.type == Profile.MACRO || c.type == Profile.ORDER)
                add(bottom, "● GRABAR (" + c.steps.size() + ")", 0xffb81432, () -> {
                    c.steps.clear();
                    recording = true;
                    lastStep = 0;
                    changed();
                });
            add(bottom, "BORRAR", 0xff5a1426, () -> {
                profile.controls.remove(c);
                selected = null;
                binding = null;
                changed();
            });
        }

        @Override protected void onDraw(Canvas canvas) {
            float w = getWidth(), h = getHeight(), d = Ui.dp(getContext(), 1);
            canvas.drawColor(0x99030612);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(d);
            paint.setColor(0x1835d6ff);
            for (float x = 0; x < w; x += 40 * d) canvas.drawLine(x, 0, x, h, paint);
            for (float y = 0; y < h; y += 40 * d) canvas.drawLine(0, y, w, y, paint);
            paint.setTextAlign(Paint.Align.CENTER);
            for (Profile.Control c : profile.controls) {
                float x = c.x * w, y = c.y * h, r = c.type == Profile.SWIPE ? 24 * d : c.size * h;
                int color = Profile.COLORS[c.type];
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(color & 0x00ffffff | 0x44000000);
                canvas.drawCircle(x, y, r, paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth((c == selected ? 4 : 2) * d);
                paint.setColor(c == selected ? Ui.TEXT : color);
                canvas.drawCircle(x, y, r, paint);
                if (c.type == Profile.SWIPE) canvas.drawLine(x, y, x, y - c.size * h, paint);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(Ui.TEXT);
                paint.setTextSize(13 * d);
                canvas.drawText(c.label(), x, y, paint);
                paint.setTextSize(9 * d);
                canvas.drawText(c.tag.isEmpty() ? Profile.NAMES[c.type] : c.tag, x, y + 13 * d, paint);
            }
            if (selected != null && (selected.type == Profile.MACRO || selected.type == Profile.ORDER)) {
                int n = 1;
                for (float[] p : selected.steps) {
                    paint.setColor(0xff3dffa0);
                    canvas.drawCircle(p[0] * w, p[1] * h, 11 * d, paint);
                    paint.setColor(0xff000000);
                    paint.setTextSize(11 * d);
                    canvas.drawText(String.valueOf(n++), p[0] * w, p[1] * h + 4 * d, paint);
                }
            }
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            float x = e.getX() / getWidth(), y = e.getY() / getHeight();
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                if (recording) {
                    long now = SystemClock.uptimeMillis();
                    // la espera se guarda en el punto anterior
                    if (!selected.steps.isEmpty())
                        selected.steps.get(selected.steps.size() - 1)[2] = Math.max(30, Math.min(1500, now - lastStep));
                    lastStep = now;
                    if (selected.steps.size() < 16) selected.steps.add(new float[]{x, y, 60});
                    changed();
                    return true;
                }
                selected = null;
                binding = null;
                float best = Float.MAX_VALUE;
                for (Profile.Control c : profile.controls) {
                    float distance = (float) Math.hypot((c.x - x) * getWidth(), (c.y - y) * getHeight());
                    float reach = Math.max(Ui.dp(getContext(), 30), c.size * getHeight());
                    if (distance <= reach && distance < best) { best = distance; selected = c; }
                }
                tools();
                invalidate();
            } else if (e.getActionMasked() == MotionEvent.ACTION_MOVE && selected != null && !recording) {
                selected.x = Math.max(0, Math.min(1, x));
                selected.y = Math.max(0, Math.min(1, y));
                invalidate();
            }
            return true;
        }
    }
}
