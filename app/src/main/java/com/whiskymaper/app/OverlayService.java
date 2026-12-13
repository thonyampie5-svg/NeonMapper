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
    private int tab;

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
        if (intent != null && intent.getStringExtra("game") != null) game = intent.getStringExtra("game");
        profile = Profile.load(this, game);
        Link.connect(this, false);
        closeEditor();
        closeMenu(false);
        if (bubble == null) addBubble();
        // da tiempo a que el juego gire a horizontal antes de medir la pantalla
        main.postDelayed(this::resume, 2500);
        return START_STICKY;
    }

    @Override public void onDestroy() {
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
            }
        };
        WindowManager.LayoutParams p = params(s.x, s.y, false);
        p.alpha = .75f;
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
        bubble.setVisibility(View.GONE);
        Point s = screen();
        FrameLayout shade = new FrameLayout(this);
        shade.setBackgroundColor(0x55000000);
        shade.setOnClickListener(v -> closeMenu(true));
        LinearLayout panel = Ui.row(this);
        panel.setGravity(Gravity.NO_GRAVITY);
        panel.setClickable(true);
        panel.setBackground(Ui.shape(this, Ui.PANEL, 0x99ff2e4d, 20));
        LinearLayout rail = Ui.column(this);
        rail.setGravity(Gravity.CENTER_HORIZONTAL);
        rail.setPadding(Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 10));
        LinearLayout side = Ui.column(this);
        side.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 8));
        String[] names = {"MAPEO", "IMAGEN", "MIRA", "INFO"};
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.logo);
        rail.addView(logo, Ui.lp(this, Ui.dp(this, 40), Ui.dp(this, 40), 4));
        LinearLayout box = Ui.column(this);
        List<TextView> chips = new ArrayList<>();
        for (int i = 0; i < names.length; i++) {
            final int n = i;
            TextView chip = Ui.button(this, names[i], Ui.CARD, () -> fill(box, chips, n));
            chips.add(chip);
            rail.addView(chip, Ui.lp(this, Ui.dp(this, 92), -2, 3));
        }
        ScrollView railScroll = new ScrollView(this);
        railScroll.addView(rail);
        panel.addView(railScroll, new LinearLayout.LayoutParams(-2, -1));
        side.addView(Ui.text(this, "WHISKY MAPER", 16, Ui.TEXT, true));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(box);
        side.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        panel.addView(side, new LinearLayout.LayoutParams(0, -1, 1));
        int width = Math.min(Ui.dp(this, 450), (int) (s.x * .7f));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(width, -1);
        lp.setMargins(Ui.dp(this, 10), Ui.dp(this, 10), 0, Ui.dp(this, 10));
        shade.addView(panel, lp);
        menu = shade;
        wm.addView(shade, params(s.x, s.y, true));
        panel.setTranslationX(-width);
        panel.animate().translationX(0).setDuration(260).setInterpolator(new DecelerateInterpolator(2)).start();
        fill(box, chips, tab);
    }

    private void closeMenu(boolean restart) {
        if (menu == null) return;
        remove(menu);
        menu = null;
        if (bubble != null) bubble.setVisibility(View.VISIBLE);
        if (restart) resume();
    }

    private void fill(LinearLayout box, List<TextView> chips, int which) {
        tab = which;
        for (int i = 0; i < chips.size(); i++)
            chips.get(i).setBackground(Ui.shape(this, i == which ? 0xffb81432 : Ui.CARD, i == which ? Ui.RED : Ui.LINE, 22));
        box.removeAllViews();
        if (which == 0) {
            box.addView(Ui.text(this, Link.state() + "  ·  " + profile.controls.size() + " controles", 11, Ui.DIM, false), Ui.lp(this, -1, -2, 4));
            item(box, "✎  EDITAR CONTROLES", Ui.BLUE, this::openEditor);
            Ui.slider(box, "Sensibilidad horizontal (X)", Math.round(profile.sensX * 50), v -> {
                profile.sensX = Math.max(.05f, v / 50f);
                profile.save(this, game);
            });
            Ui.slider(box, "Sensibilidad vertical (Y)", Math.round(profile.sensY * 50), v -> {
                profile.sensY = Math.max(.05f, v / 50f);
                profile.save(this, game);
            });
            boolean hints = Profile.prefs(this).getBoolean("hints", true);
            item(box, hints ? "Teclas visibles: SÍ" : "Teclas visibles: NO", Ui.CARD, () -> {
                Profile.prefs(this).edit().putBoolean("hints", !hints).apply();
                fill(box, chips, 0);
            });
            if (Link.engine == null) item(box, "REINTENTAR SHIZUKU", Ui.CARD, () -> {
                Link.connect(this, true);
                main.postDelayed(() -> { if (menu != null) fill(box, chips, 0); }, 1200);
            });
            item(box, "CERRAR WHISKY MAPER", 0xff5a1426, this::stopSelf);
        } else if (which == 1) {
            Panels.picture(box);
        } else if (which == 2) {
            String[] styles = {"Sin mira", "Punto", "Cruz", "Cruz con anillo"};
            int current = Profile.prefs(this).getInt("cross", 0);
            for (int i = 0; i < styles.length; i++) {
                final int n = i;
                item(box, (n == current ? "◉  " : "○  ") + styles[i], n == current ? Ui.BLUE : Ui.CARD, () -> {
                    Profile.prefs(this).edit().putInt("cross", n).apply();
                    fill(box, chips, 2);
                });
            }
        } else {
            Intent battery = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            ActivityManager.MemoryInfo mem = new ActivityManager.MemoryInfo();
            ((ActivityManager) getSystemService(Context.ACTIVITY_SERVICE)).getMemoryInfo(mem);
            if (battery != null) {
                stat(box, "Batería", battery.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) + " %");
                stat(box, "Temperatura de batería", battery.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f + " °C");
            }
            stat(box, "RAM libre", String.format("%.1f de %.1f GB", mem.availMem / 1e9, mem.totalMem / 1e9));
            stat(box, "Refresco de pantalla", Math.round(wm.getDefaultDisplay().getRefreshRate()) + " Hz");
        }
        for (int i = 0; i < box.getChildCount() && i < 8; i++) Ui.enter(box.getChildAt(i), i * 30);
    }

    private void item(LinearLayout box, String s, int color, Runnable r) {
        box.addView(Ui.button(this, s, color, r), Ui.lp(this, -1, -2, 4));
    }

    private void stat(LinearLayout box, String name, String value) {
        LinearLayout row = Ui.row(this);
        row.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 10));
        row.setBackground(Ui.shape(this, Ui.CARD, Ui.LINE, 12));
        row.addView(Ui.text(this, name, 12, Ui.DIM, false), new LinearLayout.LayoutParams(0, -2, 1));
        row.addView(Ui.text(this, value, 14, Ui.CYAN, true));
        box.addView(row, Ui.lp(this, -1, -2, 3));
    }

    // ---------- editor ----------

    private void openEditor() {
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
            for (int i = 0; i < Profile.NAMES.length; i++) {
                final int type = i;
                add(top, "+ " + Profile.NAMES[i], Ui.CARD, () -> {
                    selected = profile.add(type);
                    changed();
                });
            }
            add(top, "✔ LISTO", Ui.BLUE, () -> {
                profile.save(OverlayService.this, game);
                stopEngine();
                closeEditor();
                resume();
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

        private void changed() {
            profile.save(OverlayService.this, game);
            tools();
            invalidate();
        }

        private void tools() {
            bottom.removeAllViews();
            if (recording) {
                add(bottom, "Toca los puntos de la macro (" + selected.steps.size() + ")", Ui.CARD, () -> { });
                add(bottom, "✔ TERMINAR", Ui.BLUE, () -> { recording = false; changed(); });
                return;
            }
            if (selected == null) {
                add(bottom, "Añade un control o toca uno. Arrástralo sobre el botón del juego.", Ui.CARD, () -> { });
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
            if (c.type == Profile.MACRO)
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
                canvas.drawText(Profile.NAMES[c.type], x, y + 13 * d, paint);
            }
            if (selected != null && selected.type == Profile.MACRO) {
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
            } else if (e.getActionMasked() == MotionEvent.ACTION_UP && !recording) {
                profile.save(OverlayService.this, game);
            }
            return true;
        }
    }
}
