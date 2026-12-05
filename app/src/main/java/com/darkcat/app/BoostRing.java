package com.darkcat.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.View;

/** Anillo de memoria en uso, estilo consola. Gira mientras el Game Booster trabaja. */
final class BoostRing extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint t = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private float used;
    private boolean busy;
    boolean hud;
    private String big = "", small = "";

    BoostRing(Context c) {
        super(c);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        t.setTextAlign(Paint.Align.CENTER);
    }

    void show(float used, String big, String small) {
        this.used = Math.max(0, Math.min(1, used));
        this.big = big;
        this.small = small;
        invalidate();
    }

    void setBusy(boolean on) { busy = on; invalidate(); }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), s = Math.min(w, h);
        float stroke = s * .075f, m = stroke * 1.8f;
        box.set((w - s) / 2 + m, (h - s) / 2 + m, (w + s) / 2 - m, (h + s) / 2 - m);
        p.setStrokeWidth(stroke);
        p.setColor(Color.parseColor(Ui.dark(getContext()) ? "#33FFFFFF" : "#33000000"));
        if (busy) c.drawArc(box, 0, 360, false, p); else c.drawArc(box, 135, 270, false, p);
        float start = busy ? 360f * (SystemClock.uptimeMillis() % 1400) / 1400f : 135f;
        float sweep = busy ? 110f : 270f * used;
        p.setColor(Ui.ACCENT);
        p.setAlpha(60);
        p.setStrokeWidth(stroke * 2.2f);
        c.drawArc(box, start, sweep, false, p);
        p.setColor(busy ? Ui.VIOLET : Ui.NEON);
        p.setStrokeWidth(stroke);
        c.drawArc(box, start, sweep, false, p);
        t.setColor(hud ? 0xFFEAF2F0 : Ui.fg(getContext()));
        t.setTextSize(s * .2f);
        c.drawText(big, w / 2, h / 2 + s * .04f, t);
        t.setTextSize(s * .085f);
        t.setAlpha(170);
        c.drawText(small, w / 2, h / 2 + s * .2f, t);
        if (busy) postInvalidateOnAnimation();
    }
}
