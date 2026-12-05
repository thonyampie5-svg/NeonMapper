package com.darkcat.app;

import android.animation.ValueAnimator;
import android.app.ActivityManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.Build;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;

import java.util.Random;

/** Pantalla de entrada: tunel hexagonal, particulas, aros alrededor del logo y datos reales del telefono. */
final class IntroView extends View {
    private static final long LENGTH = 5200;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint back = new Paint();
    private final Paint glow = new Paint();
    private final Path path = new Path();
    private final RectF box = new RectF();
    private final Bitmap logo;
    private final float[] seed = new float[210];
    private final String[] lines;
    private final long born = SystemClock.uptimeMillis();
    private final boolean still = !ValueAnimator.areAnimatorsEnabled();
    private boolean closed;

    IntroView(Context c) {
        super(c);
        setClickable(true);
        setFocusable(true);
        logo = BitmapFactory.decodeResource(c.getResources(), R.drawable.logo);
        Random r = new Random(11);
        for (int i = 0; i < seed.length; i++) seed[i] = r.nextFloat();
        lines = new String[]{
                "> " + (Build.MANUFACTURER + " " + Build.MODEL).toUpperCase(java.util.Locale.ROOT),
                "> ANDROID " + Build.VERSION.RELEASE + " · " + Runtime.getRuntime().availableProcessors() + " CORES",
                "> RAM " + Ui.freeMb(c) + " / " + Ui.totalMb(c) + " MB",
                "> PANEL " + Hz.max(c) + " Hz MAX",
                "> SHIZUKU " + (Shell.get().running() ? "ONLINE" : "OFFLINE")};
        setOnClickListener(v -> close());
        postDelayed(this::close, LENGTH);
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        back.setShader(new LinearGradient(0, 0, w, h, new int[]{0xFF020308, 0xFF06141A, 0xFF13082B}, null, Shader.TileMode.CLAMP));
        glow.setShader(new RadialGradient(w / 2f, h * .42f, Math.max(1, h * .55f), 0x663DFFC5, 0x00000000, Shader.TileMode.CLAMP));
    }

    private static float ease(float x) {
        x = Math.max(0, Math.min(1, x));
        return 1 - (1 - x) * (1 - x) * (1 - x);
    }

    private void hexagon(float x, float y, float r, float turn) {
        path.reset();
        for (int i = 0; i < 6; i++) {
            double a = Math.PI / 3 * i + turn;
            float px = x + (float) Math.cos(a) * r, py = y + (float) Math.sin(a) * r;
            if (i == 0) path.moveTo(px, py); else path.lineTo(px, py);
        }
        path.close();
    }

    @Override protected void onDraw(Canvas c) {
        long ms = still ? 3600 : SystemClock.uptimeMillis() - born;
        float t = ms / 1000f, w = getWidth(), h = getHeight(), u = Ui.dp(getContext(), 1);
        float cx = w / 2, cy = h * .42f, size = h * .40f;
        c.drawRect(0, 0, w, h, back);
        c.drawRect(0, 0, w, h, glow);

        // Tunel de hexagonos
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.2f * u);
        for (int i = 0; i < 9; i++) {
            float k = (i / 9f + t * .16f) % 1f;
            p.setColor(i % 2 == 0 ? Ui.NEON : Ui.VIOLET);
            p.setAlpha((int) (110 * (1 - k) * Math.min(1, k * 4)));
            hexagon(cx, cy, size * .4f + k * k * w * .75f, k * .9f);
            c.drawPath(path, p);
        }

        // Particulas que convergen hacia el logo
        float in = ease(t / 1.4f);
        for (int i = 0; i < seed.length - 2; i += 3) {
            double a = seed[i] * Math.PI * 2 + t * .15f;
            float from = size * .8f + seed[i + 1] * w * .6f, to = size * (.62f + seed[i + 2] * .5f);
            float d = from + (to - from) * in;
            float x = cx + (float) Math.cos(a) * d, y = cy + (float) Math.sin(a) * d * .7f;
            p.setColor(Ui.NEON);
            p.setAlpha(60 + (int) (150 * Math.abs(Math.sin(t * 2 + i))));
            float tail = (1 - in) * 28 * u + 2 * u;
            p.setStrokeWidth((1 + seed[i + 2]) * u);
            c.drawLine(x, y, x + (float) Math.cos(a) * tail, y + (float) Math.sin(a) * tail * .7f, p);
        }

        // Aros giratorios
        float grow = ease((t - .3f) / 1f);
        for (int n = 0; n < 3; n++) {
            float r = size * (.60f + n * .09f) * grow;
            box.set(cx - r, cy - r, cx + r, cy + r);
            p.setColor(n == 1 ? Ui.VIOLET : Ui.NEON);
            p.setAlpha(230 - n * 60);
            p.setStrokeWidth((3.2f - n) * u);
            float start = t * (90 - n * 28) * (n == 1 ? -1 : 1);
            int parts = 2 + n;
            for (int i = 0; i < parts; i++) c.drawArc(box, start + i * 360f / parts, 300f / parts - 25, false, p);
        }

        // Logo
        float show = ease((t - .8f) / .9f), s = size * (.7f + .3f * show);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFFFFFFF);
        p.setAlpha((int) (255 * show));
        path.reset();
        path.addCircle(cx, cy, s / 2, Path.Direction.CW);
        c.save();
        c.clipPath(path);
        box.set(cx - s / 2, cy - s / 2, cx + s / 2, cy + s / 2);
        if (logo != null) c.drawBitmap(logo, (Rect) null, box, p);
        float sweep = cy - s / 2 + ((t * .7f) % 1f) * s;
        p.setColor(Ui.NEON);
        p.setAlpha(90);
        c.drawRect(cx - s / 2, sweep, cx + s / 2, sweep + 3 * u, p);
        c.restore();

        // Titulo con efecto de interferencia
        float title = ease((t - 1.5f) / .7f);
        p.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(h * .095f);
        p.setLetterSpacing(.35f);
        float jitter = (t % 1.7f < .12f || title < 1) ? (1.2f - title) * 14 * u : 1.2f * u;
        float ty = h * .82f;
        p.setColor(Ui.VIOLET); p.setAlpha((int) (200 * title)); c.drawText("DARK CAT", cx - jitter, ty, p);
        p.setColor(Ui.HOT); p.setAlpha((int) (150 * title)); c.drawText("DARK CAT", cx + jitter, ty, p);
        p.setColor(0xFFFFFFFF); p.setAlpha((int) (255 * title)); c.drawText("DARK CAT", cx, ty, p);

        // Datos reales del dispositivo
        p.setTypeface(Typeface.MONOSPACE);
        p.setLetterSpacing(.05f);
        p.setTextAlign(Paint.Align.LEFT);
        p.setTextSize(h * .028f);
        p.setColor(Ui.NEON);
        for (int i = 0; i < lines.length; i++) {
            int chars = (int) Math.max(0, Math.min(lines[i].length(), (t - .4f - i * .42f) * 45));
            c.drawText(lines[i], 0, chars, 28 * u, h * .10f + i * h * .047f, p);
        }

        // Barra de carga segmentada
        float load = Math.min(1, ms / (float) (LENGTH - 700));
        float bw = w * .46f, left = cx - bw / 2, top = h * .875f;
        for (int i = 0; i < 32; i++) {
            p.setColor(i / 32f < load ? (i < 20 ? Ui.NEON : Ui.VIOLET) : 0x33FFFFFF);
            float x = left + i * bw / 32;
            c.drawRect(x, top, x + bw / 32 - 2 * u, top + 6 * u, p);
        }
        p.setTextAlign(Paint.Align.CENTER);
        p.setColor(0xFFEAF2F0);
        p.setAlpha(load < 1 ? 200 : (int) (130 + 120 * Math.abs(Math.sin(t * 4))));
        c.drawText(load < 1 ? Math.round(load * 100) + "%" : getContext().getString(R.string.tap_start), cx, h * .95f, p);

        // Esquinas
        p.setColor(Ui.NEON);
        float m = 10 * u, len = 34 * u, th = 2 * u;
        c.drawRect(m, m, m + len, m + th, p); c.drawRect(m, m, m + th, m + len, p);
        c.drawRect(w - m - len, m, w - m, m + th, p); c.drawRect(w - m - th, m, w - m, m + len, p);
        c.drawRect(m, h - m - th, m + len, h - m, p); c.drawRect(m, h - m - len, m + th, h - m, p);
        c.drawRect(w - m - len, h - m - th, w - m, h - m, p); c.drawRect(w - m - th, h - m - len, w - m, h - m, p);

        if (!still && !closed) postInvalidateOnAnimation();
    }

    private void close() {
        if (closed) return;
        closed = true;
        animate().alpha(0).scaleX(1.12f).scaleY(1.12f).setDuration(400).withEndAction(() -> {
            ViewGroup parent = (ViewGroup) getParent();
            if (parent != null) parent.removeView(this);
        });
    }
}
