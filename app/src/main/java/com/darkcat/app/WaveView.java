package com.darkcat.app;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;

import java.util.Random;

/** Fondo animado original: cintas de luz, rejilla en perspectiva y particulas. Limitado a ~30 fps. */
final class WaveView extends View {
    private static final int DOTS = 36;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint back = new Paint();
    private final Path path = new Path();
    private final float[] dots = new float[DOTS * 3];
    private final boolean dark;
    private boolean running = true;

    WaveView(Context c) {
        super(c);
        dark = Ui.dark(c);
        line.setStyle(Paint.Style.STROKE);
        Random r = new Random(7);
        for (int i = 0; i < dots.length; i++) dots[i] = r.nextFloat();
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        back.setShader(new LinearGradient(0, 0, w, h,
                dark ? new int[]{Color.parseColor("#05070C"), Color.parseColor("#0A1A1F"), Color.parseColor("#120B2A")}
                     : new int[]{Color.parseColor("#F4F8FA"), Color.parseColor("#DDF3EE"), Color.parseColor("#E9E4FF")},
                null, Shader.TileMode.CLAMP));
    }

    void setRunning(boolean on) { running = on; if (on) invalidate(); }

    @Override protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        float t = (SystemClock.uptimeMillis() % 600000) / 1000f;
        c.drawRect(0, 0, w, h, back);

        line.setStrokeWidth(1);
        line.setColor(Ui.ACCENT);
        line.setAlpha(26);
        float horizon = h * .72f;
        for (int i = -10; i <= 10; i++) c.drawLine(w / 2f + i * w * .03f, horizon, w / 2f + i * w * .16f, h, line);
        for (int i = 0; i < 7; i++) {
            float k = ((i + (t * .35f) % 1f) / 7f);
            float y = horizon + (h - horizon) * k * k;
            c.drawLine(0, y, w, y, line);
        }

        for (int n = 0; n < 3; n++) {
            path.reset();
            float base = h * (.50f + n * .07f), amp = h * (.09f - n * .018f);
            for (int s = 0; s <= 48; s++) {
                float x = w * s / 48f;
                float y = base + (float) (Math.sin(s * .13f + t * (.5f + n * .17f) + n * 2) * amp
                        + Math.sin(s * .29f - t * .33f + n) * amp * .35f);
                if (s == 0) path.moveTo(x, y); else path.lineTo(x, y);
            }
            line.setStrokeWidth(Ui.dp(getContext(), 1.5f));
            line.setColor(n == 1 ? Ui.VIOLET : Ui.NEON);
            line.setAlpha(120 - n * 25);
            c.drawPath(path, line);
            path.lineTo(w, base + h * .16f);
            path.lineTo(0, base + h * .16f);
            path.close();
            fill.setColor(n == 1 ? Ui.VIOLET : Ui.ACCENT);
            fill.setAlpha(18);
            c.drawPath(path, fill);
        }

        fill.setColor(Ui.NEON);
        for (int i = 0; i < DOTS; i++) {
            float x = ((dots[i * 3] + t * .008f * (1 + dots[i * 3 + 2])) % 1f) * w;
            float y = dots[i * 3 + 1] * h;
            fill.setAlpha((int) (40 + 100 * Math.abs(Math.sin(t * .7f + i))));
            c.drawCircle(x, y, Ui.dp(getContext(), .6f + dots[i * 3 + 2]), fill);
        }
        if (running && ValueAnimator.areAnimatorsEnabled()) postInvalidateDelayed(33);
    }
}
