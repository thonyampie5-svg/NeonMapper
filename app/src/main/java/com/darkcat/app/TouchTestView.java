package com.darkcat.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayDeque;

/** Mide cuantas muestras tactiles por segundo entrega Android mientras se desliza el dedo. */
final class TouchTestView extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final ArrayDeque<float[]> trail = new ArrayDeque<>();
    private long start;
    private int samples, hz, best, fingers;

    TouchTestView(Context c) {
        super(c);
        setBackground(Ui.selectable(c, 12));
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        int action = e.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            getParent().requestDisallowInterceptTouchEvent(true);
            requestUnbufferedDispatch(e);
            start = e.getEventTime(); samples = 0; hz = 0; trail.clear();
        }
        fingers = action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL ? 0 : e.getPointerCount();
        if (action == MotionEvent.ACTION_MOVE) {
            samples += e.getHistorySize() + 1;
            long ms = e.getEventTime() - start;
            if (ms >= 500) {
                hz = Math.round(samples * 1000f / ms);
                best = Math.max(best, hz);
                start = e.getEventTime(); samples = 0;
            }
        }
        trail.add(new float[]{e.getX(), e.getY()});
        while (trail.size() > 120) trail.poll();
        invalidate();
        return true;
    }

    @Override protected void onDraw(Canvas c) {
        p.setColor(Ui.NEON);
        int i = 0;
        for (float[] q : trail) {
            p.setAlpha(30 + 225 * ++i / trail.size());
            c.drawCircle(q[0], q[1], Ui.dp(getContext(), 4), p);
        }
        p.setAlpha(255);
        p.setColor(Ui.fg(getContext()));
        p.setTextSize(Ui.dp(getContext(), 14));
        c.drawText(getContext().getString(R.string.touch_result, hz, best, fingers), Ui.dp(getContext(), 12), Ui.dp(getContext(), 24), p);
    }
}
