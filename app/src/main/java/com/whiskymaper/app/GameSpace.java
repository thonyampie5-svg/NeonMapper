package com.whiskymaper.app;

import android.app.ActivityManager;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.media.AudioManager;
import android.net.TrafficStats;
import android.os.BatteryManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextClock;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.FileReader;
import java.util.Locale;
import java.util.function.IntConsumer;

/** Panel de juego a pantalla completa que se abre desde el botón flotante. */
final class GameSpace extends FrameLayout {
    private final OverlayService host;
    private final LinearLayout left = Ui.column(getContext());
    private final GridLayout right = new GridLayout(getContext());
    private final FrameLayout center = new FrameLayout(getContext());
    private final Core core;
    private View sheet;

    GameSpace(OverlayService host) {
        super(host);
        this.host = host;
        Context c = host;
        setBackgroundColor(0xe804050b);
        core = new Core(c);

        LinearLayout page = Ui.column(c);
        page.setPadding(Ui.dp(c, 14), Ui.dp(c, 6), Ui.dp(c, 14), Ui.dp(c, 4));
        addView(page);

        LinearLayout top = Ui.row(c);
        round(top, "⌂", () -> host.openApp());
        round(top, "✎", () -> host.openEditor());
        round(top, "⚙", this::keySettings);
        TextView title = Ui.text(c, "WHISKY MAPER · GAME SPACE", 13, Ui.TEXT, true);
        title.setGravity(Gravity.CENTER);
        top.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        round(top, "⌄", () -> host.closeMenu(true));
        page.addView(top);

        LinearLayout middle = Ui.row(c);
        ScrollView ls = new ScrollView(c), rs = new ScrollView(c);
        ls.addView(left);
        right.setColumnCount(2);
        rs.addView(right);
        middle.addView(ls, new LinearLayout.LayoutParams(Ui.dp(c, 92), -1));
        middle.addView(center, new LinearLayout.LayoutParams(0, -1, 1));
        middle.addView(rs, new LinearLayout.LayoutParams(Ui.dp(c, 144), -1));
        page.addView(middle, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout bottom = Ui.row(c);
        bottom.setGravity(Gravity.CENTER);
        TextClock clock = new TextClock(c);
        clock.setTextColor(Ui.TEXT);
        clock.setTextSize(11);
        bottom.addView(clock);
        TextView info = Ui.text(c, "", 11, Ui.DIM, false);
        info.setPadding(Ui.dp(c, 14), 0, 0, 0);
        bottom.addView(info);
        page.addView(bottom);

        center.addView(core);
        center.addView(new Level(c, "☀", brightness(), v ->
                Shell.run("settings put system screen_brightness_mode 0; settings put system screen_brightness " + Math.max(8, v * 255 / 100), null)),
                new FrameLayout.LayoutParams(Ui.dp(c, 44), Ui.dp(c, 130), Gravity.LEFT | Gravity.BOTTOM));
        AudioManager audio = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
        int max = Math.max(1, audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
        center.addView(new Level(c, "♪", audio.getStreamVolume(AudioManager.STREAM_MUSIC) * 100 / max, v -> {
            try { audio.setStreamVolume(AudioManager.STREAM_MUSIC, Math.round(v * max / 100f), 0); } catch (SecurityException ignored) { }
        }), new FrameLayout.LayoutParams(Ui.dp(c, 44), Ui.dp(c, 130), Gravity.RIGHT | Gravity.BOTTOM));
        modes(c);

        tools();
        toggles();

        // velocidad de red y batería reales, cada segundo
        post(new Runnable() {
            long bytes = TrafficStats.getTotalRxBytes();
            @Override public void run() {
                long now = TrafficStats.getTotalRxBytes();
                Intent b = c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
                int level = b == null ? 0 : b.getIntExtra(BatteryManager.EXTRA_LEVEL, 0);
                float temp = b == null ? 0 : b.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f;
                info.setText(String.format(Locale.US, "🔋 %d%%   %.1f °C   ↓ %.1f KB/s", level, temp, Math.max(0, now - bytes) / 1024f));
                bytes = now;
                core.sample();
                if (isAttachedToWindow()) postDelayed(this, 1000);
            }
        });

        left.setTranslationX(-Ui.dp(c, 110));
        left.animate().translationX(0).setDuration(300).setInterpolator(new DecelerateInterpolator(2)).start();
        rs.setTranslationX(Ui.dp(c, 160));
        rs.animate().translationX(0).setDuration(300).setInterpolator(new DecelerateInterpolator(2)).start();
        setAlpha(0);
        animate().alpha(1).setDuration(180).start();
    }

    private void round(LinearLayout bar, String glyph, Runnable r) {
        Context c = getContext();
        TextView t = Ui.button(c, glyph, 0xff1a1f36, r);
        t.setTextSize(17);
        t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        t.setPadding(0, 0, 0, 0);
        bar.addView(t, Ui.lp(c, Ui.dp(c, 38), Ui.dp(c, 38), 3));
    }

    // ---------- columna izquierda: herramientas ----------

    private void tools() {
        left.removeAllViews();
        tool("✎", "Editar teclas", Ui.RED, () -> host.openEditor());
        tool("☰", "Perfiles", 0xff7c5cff, this::profiles);
        tool("⚙", "Ajustes de teclas", 0xff35d6ff, this::keySettings);
        boolean typing = host.typing();
        add(left, new Hex(getContext(), "Aa", typing ? "Escribir: SÍ" : "Modo escribir", 0xff3dffa0, typing, () -> {
            host.setTyping(!host.typing());
            tools();
        }));
        tool("◐", "Imagen TV", 0xffffb020, () -> open("IMAGEN", Panels::picture));
        tool("⊕", "Mira", 0xffff6ad5, this::sights);
    }

    private void tool(String glyph, String name, int color, Runnable r) {
        add(left, new Hex(getContext(), glyph, name, color, false, r));
    }

    private void add(LinearLayout box, View v) {
        box.addView(v, Ui.lp(getContext(), -1, -2, 3));
    }

    // ---------- columna derecha: interruptores ----------

    private void toggles() {
        right.removeAllViews();
        Context c = getContext();
        boolean wifi = Settings.Global.getInt(c.getContentResolver(), "wifi_on", 0) != 0;
        tile("≋", "WiFi", wifi, () -> shell(wifi ? "svc wifi disable" : "svc wifi enable"));
        boolean hz = Profile.prefs(c).getBoolean("hz", false);
        tile("Hz", hz ? "Máximo" : "Normal", hz, () -> {
            float best = 60;
            for (android.view.Display.Mode m : getDisplay().getSupportedModes()) best = Math.max(best, m.getRefreshRate());
            Profile.prefs(c).edit().putBoolean("hz", !hz).apply();
            shell(hz ? "settings delete system min_refresh_rate" : "settings put system min_refresh_rate " + Math.round(best));
        });
        boolean info = Profile.prefs(c).getBoolean("info", false);
        tile("ⓘ", "Info en juego", info, () -> {
            Profile.prefs(c).edit().putBoolean("info", !info).apply();
            toggles();
        });
        boolean dnd = c.getSystemService(NotificationManager.class).getCurrentInterruptionFilter()
                > NotificationManager.INTERRUPTION_FILTER_ALL;
        tile("⊘", "No molestar", dnd, () -> shell("cmd notification set_dnd " + (dnd ? "off" : "priority")));
        boolean locked = Settings.System.getInt(c.getContentResolver(), Settings.System.ACCELEROMETER_ROTATION, 1) == 0;
        tile("⟳", "Bloqueo de giro", locked, () -> shell("settings put system accelerometer_rotation " + (locked ? 1 : 0)));
        boolean rec = Profile.prefs(c).getBoolean("rec", false);
        tile("●", rec ? "Detener" : "Grabar", rec, () -> {
            if (Link.engine == null) { toast("Conecta Shizuku"); return; }
            Profile.prefs(c).edit().putBoolean("rec", !rec).apply();
            if (rec) {
                shell("pkill -2 screenrecord");
                toast("Video guardado en Movies (máximo 3 min)");
            } else {
                host.closeMenu(true);
                Shell.run("mkdir -p /sdcard/Movies; screenrecord /sdcard/Movies/whisky_" + System.currentTimeMillis()
                        + ".mp4 >/dev/null 2>&1 &", null);
            }
        });
        tile("▣", "Captura", false, () -> {
            if (Link.engine == null) { toast("Conecta Shizuku"); return; }
            host.screenshot();
        });
        tile("➚", "Optimizar", false, () -> {
            long before = freeRam();
            Shell.run("am kill-all", out -> post(() ->
                    toast("Apps en segundo plano cerradas · RAM libre: " + before + " → " + freeRam() + " MB")));
        });
        boolean hints = Profile.prefs(c).getBoolean("hints", true);
        tile("⌨", "Ver teclas", hints, () -> {
            Profile.prefs(c).edit().putBoolean("hints", !hints).apply();
            toggles();
        });
        tile("✕", "Cerrar app", false, () -> host.stopSelf());
    }

    private void tile(String glyph, String name, boolean on, Runnable r) {
        GridLayout.LayoutParams p = new GridLayout.LayoutParams();
        p.width = Ui.dp(getContext(), 66);
        p.setMargins(Ui.dp(getContext(), 3), Ui.dp(getContext(), 3), Ui.dp(getContext(), 3), Ui.dp(getContext(), 3));
        right.addView(new Hex(getContext(), glyph, name, on ? Ui.RED : 0xff6b7499, on, r), p);
    }

    private void shell(String command) {
        if (Link.engine == null) { toast("Conecta Shizuku"); return; }
        Shell.run(command, out -> postDelayed(this::toggles, 700));
    }

    private long freeRam() {
        ActivityManager.MemoryInfo m = new ActivityManager.MemoryInfo();
        ((ActivityManager) getContext().getSystemService(Context.ACTIVITY_SERVICE)).getMemoryInfo(m);
        return m.availMem / 1048576;
    }

    // ---------- modo de rendimiento ----------

    private void modes(Context c) {
        LinearLayout row = Ui.row(c);
        String[] names = {"AHORRO", "BALANCE", "ASCENSO"};
        String[] values = {"battery", "standard", "performance"};
        String game = host.game();
        int current = Profile.prefs(c).getInt("mode:" + game, 1);
        for (int i = 0; i < names.length; i++) {
            final int n = i;
            row.addView(Ui.button(c, names[i], i == current ? 0xffb81432 : 0xff1a1f36, () -> {
                if (game.equals("general")) { toast("Abre el menú desde un juego (botón JUGAR)"); return; }
                if (Link.engine == null) { toast("Conecta Shizuku"); return; }
                Profile.prefs(c).edit().putInt("mode:" + game, n).apply();
                Shell.run("cmd game mode " + values[n] + " " + game, out -> post(() ->
                        toast("Modo " + names[n] + " pedido a Android. Su efecto depende del juego.")));
                for (int k = 0; k < row.getChildCount(); k++)
                    row.getChildAt(k).setBackground(Ui.shape(c, k == n ? 0xffb81432 : 0xff1a1f36, Ui.LINE, 22));
            }), Ui.lp(c, -2, -2, 3));
        }
        center.addView(row, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER_HORIZONTAL | Gravity.BOTTOM));
    }

    private int brightness() {
        return Settings.System.getInt(getContext().getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, 128) * 100 / 255;
    }

    // ---------- hojas centrales ----------

    private interface Filler { void fill(LinearLayout box); }

    private void open(String title, Filler filler) {
        Context c = getContext();
        if (sheet != null) center.removeView(sheet);
        LinearLayout panel = Ui.column(c);
        panel.setClickable(true);
        panel.setPadding(Ui.dp(c, 14), Ui.dp(c, 8), Ui.dp(c, 14), Ui.dp(c, 8));
        panel.setBackground(Ui.shape(c, 0xfa0d1122, 0x99ff2e4d, 16));
        LinearLayout head = Ui.row(c);
        head.addView(Ui.text(c, title, 14, Ui.TEXT, true), new LinearLayout.LayoutParams(0, -2, 1));
        head.addView(Ui.button(c, "✕", 0xff5a1426, () -> {
            center.removeView(sheet);
            sheet = null;
        }));
        panel.addView(head);
        ScrollView scroll = new ScrollView(c);
        LinearLayout box = Ui.column(c);
        scroll.addView(box);
        panel.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        filler.fill(box);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-1, -1);
        p.setMargins(Ui.dp(c, 10), 0, Ui.dp(c, 10), 0);
        center.addView(panel, p);
        sheet = panel;
        panel.setScaleX(.92f);
        panel.setScaleY(.92f);
        panel.animate().scaleX(1).scaleY(1).setDuration(180).start();
    }

    private void option(LinearLayout box, String s, boolean on, Runnable r) {
        box.addView(Ui.button(getContext(), (on ? "◉  " : "○  ") + s, on ? Ui.BLUE : Ui.CARD, r), Ui.lp(getContext(), -1, -2, 3));
    }

    private void profiles() {
        open("PERFILES DE TECLAS", box -> {
            int current = Profile.slot(getContext(), host.game());
            for (int i = 1; i <= 4; i++) {
                final int n = i;
                option(box, "Mapa " + n, n == current, () -> {
                    host.useSlot(n);
                    profiles();
                });
            }
        });
    }

    private void keySettings() {
        open("AJUSTES DE TECLAS", box -> {
            Profile p = host.profile();
            Ui.slider(box, "Sensibilidad horizontal (X)", Math.round(p.sensX * 50), v -> {
                p.sensX = Math.max(.05f, v / 50f);
                host.saveProfile();
            });
            Ui.slider(box, "Sensibilidad vertical (Y)", Math.round(p.sensY * 50), v -> {
                p.sensY = Math.max(.05f, v / 50f);
                host.saveProfile();
            });
            Ui.slider(box, "Opacidad de teclas", Profile.prefs(getContext()).getInt("alpha", 75), v ->
                    Profile.prefs(getContext()).edit().putInt("alpha", v).apply());
            option(box, Link.state() + " (tocar para reintentar)", Link.engine != null, () -> Link.connect(getContext(), true));
        });
    }

    private void sights() {
        open("MIRA EN PANTALLA", box -> {
            String[] styles = {"Sin mira", "Punto", "Cruz", "Cruz con anillo"};
            int current = Profile.prefs(getContext()).getInt("cross", 0);
            for (int i = 0; i < styles.length; i++) {
                final int n = i;
                option(box, styles[i], n == current, () -> {
                    Profile.prefs(getContext()).edit().putInt("cross", n).apply();
                    sights();
                });
            }
        });
    }

    private void toast(String s) { Toast.makeText(getContext(), s, Toast.LENGTH_SHORT).show(); }

    // ---------- centro: medidores y alas ----------

    private static String readLine(String path) {
        try (BufferedReader r = new BufferedReader(new FileReader(path))) {
            return r.readLine();
        } catch (Exception e) {
            return null;
        }
    }

    private final class Core extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final long start = System.currentTimeMillis();
        private float ghz, ram, shownGhz, shownRam;

        Core(Context c) { super(c); }

        void sample() {
            float best = 0;
            for (int i = 0; i < 16; i++) {
                String s = readLine("/sys/devices/system/cpu/cpu" + i + "/cpufreq/scaling_cur_freq");
                try { if (s != null) best = Math.max(best, Float.parseFloat(s.trim()) / 1_000_000f); } catch (NumberFormatException ignored) { }
            }
            ghz = best;
            ActivityManager.MemoryInfo m = new ActivityManager.MemoryInfo();
            ((ActivityManager) getContext().getSystemService(Context.ACTIVITY_SERVICE)).getMemoryInfo(m);
            ram = 100f * (m.totalMem - m.availMem) / m.totalMem;
        }

        @Override protected void onDraw(Canvas canvas) {
            float w = getWidth(), h = getHeight(), d = Ui.dp(getContext(), 1);
            float t = (System.currentTimeMillis() - start) / 1000f;
            shownGhz += (ghz - shownGhz) * .08f;
            shownRam += (ram - shownRam) * .08f;
            paint.setShader(new RadialGradient(w / 2, h * .5f, h * .7f, 0x44c4142f, 0, Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, w, h, paint);
            paint.setShader(null);
            wing(canvas, w, h, d, t, true);
            wing(canvas, w, h, d, t, false);
            gauge(canvas, w * .2f, h * .24f, d, t, ghz == 0 ? "—" : String.format(Locale.US, "%.2f", shownGhz), "GHz  CPU", shownGhz / 3f);
            gauge(canvas, w * .8f, h * .24f, d, -t, String.valueOf(Math.round(shownRam)), "%  RAM", shownRam / 100f);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTypeface(Ui.font(getContext()));
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Ui.TEXT);
            paint.setTextSize(21 * d);
            canvas.drawText("WHISKY CORE", w / 2, h * .45f, paint);
            paint.setTextSize(10 * d);
            paint.setColor(0xffc4cbe6);
            canvas.drawText(Link.engine != null ? "Motor de teclas listo" : "Shizuku sin conectar", w / 2, h * .56f, paint);
            canvas.drawText(host.profile().controls.size() + " controles · Mapa " + Profile.slot(getContext(), host.game()), w / 2, h * .64f, paint);
            if (isShown()) postInvalidateOnAnimation();
        }

        private void wing(Canvas canvas, float w, float h, float d, float t, boolean leftSide) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.BUTT);
            float edge = leftSide ? w * .33f : w * .67f, bend = leftSide ? w * .06f : -w * .06f;
            int segments = 14;
            for (int i = 0; i < segments; i++) {
                float a = i / (float) segments, b = (i + .72f) / segments;
                float glow = .5f + .5f * (float) Math.sin(t * 5 - i * .6f);
                paint.setStrokeWidth(9 * d);
                paint.setColor(((int) (70 + 170 * glow) << 24) | 0xff2440);
                canvas.drawLine(edge + bend * (1 - Math.abs(a - .5f) * 2), a * h,
                        edge + bend * (1 - Math.abs(b - .5f) * 2), b * h, paint);
            }
            float outer = edge + (leftSide ? -13 * d : 13 * d);
            paint.setStrokeWidth(d);
            paint.setColor(0x66ff5a70);
            path.reset();
            path.moveTo(outer, 0);
            path.lineTo(outer + bend, h / 2);
            path.lineTo(outer, h);
            canvas.drawPath(path, paint);
        }

        private void gauge(Canvas canvas, float x, float y, float d, float t, String value, String unit, float level) {
            paint.setStyle(Paint.Style.STROKE);
            for (int i = 0; i < 3; i++) {
                float rx = (44 - i * 9) * d, ry = rx * .32f, cy = y + 24 * d + i * 2 * d;
                paint.setStrokeWidth((i == 0 ? 3 : 1.5f) * d);
                paint.setColor(i == 1 ? 0x99ff8090 : 0xccff2440);
                canvas.drawArc(x - rx, cy - ry, x + rx, cy + ry, t * (60 + i * 40) % 360, i == 0 ? 360 * Math.max(.05f, Math.min(1, level)) : 250, false, paint);
            }
            paint.setStyle(Paint.Style.FILL);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTypeface(Ui.font(getContext()));
            paint.setColor(Ui.TEXT);
            paint.setTextSize(24 * d);
            canvas.drawText(value, x, y, paint);
            paint.setTextSize(9 * d);
            paint.setColor(Ui.DIM);
            canvas.drawText(unit, x, y + 13 * d, paint);
        }
    }

    /** Control vertical de barras (brillo y volumen). */
    private static final class Level extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final String glyph;
        private final IntConsumer change;
        private int value;

        Level(Context c, String glyph, int value, IntConsumer change) {
            super(c);
            this.glyph = glyph;
            this.value = value;
            this.change = change;
        }

        @Override protected void onDraw(Canvas canvas) {
            float w = getWidth(), h = getHeight(), d = Ui.dp(getContext(), 1);
            float area = h - 20 * d, step = area / 16;
            for (int i = 0; i < 16; i++) {
                paint.setColor(i * 100 / 16 < value ? Ui.TEXT : 0x44ffffff);
                float y = area - (i + 1) * step;
                canvas.drawRect(w * .15f, y + step * .35f, w * (.55f + .3f * i / 16f), y + step * .8f, paint);
            }
            paint.setColor(Ui.TEXT);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(14 * d);
            canvas.drawText(glyph, w / 2, h - 3 * d, paint);
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            float area = getHeight() - Ui.dp(getContext(), 20);
            value = Math.max(0, Math.min(100, Math.round((area - e.getY()) * 100 / area)));
            invalidate();
            if (e.getActionMasked() == MotionEvent.ACTION_UP) change.accept(value);
            return true;
        }
    }
}
