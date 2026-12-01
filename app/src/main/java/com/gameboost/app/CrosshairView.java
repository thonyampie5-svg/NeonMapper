package com.gameboost.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** Mira dibujada segun las preferencias. */
final class CrosshairView extends View {
    static final int[] COLORS = {0xFF00FF66, 0xFFFF2D2D, 0xFF00E5FF, 0xFFFFEE00, 0xFFFF2BD6, 0xFFFFFFFF};
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    CrosshairView(Context c) {
        super(c);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        SharedPreferences p = L.prefs(getContext());
        int style = p.getInt("aim.style", 0);
        if (style == 0) return;
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        float r = Controls.dp(getContext(), p.getInt("aim.size", 16));
        float stroke = Controls.dp(getContext(), 2);
        paint.setColor(COLORS[p.getInt("aim.color", 0) % COLORS.length]);
        paint.setStrokeWidth(stroke);
        paint.setStyle(Paint.Style.STROKE);
        float gap = r / 3f;
        if (style == 1 || style == 5) {
            canvas.drawLine(cx - r, cy, cx - gap, cy, paint);
            canvas.drawLine(cx + gap, cy, cx + r, cy, paint);
            canvas.drawLine(cx, cy + gap, cx, cy + r, paint);
            if (style == 1) canvas.drawLine(cx, cy - r, cx, cy - gap, paint);
        }
        if (style == 3 || style == 4) canvas.drawCircle(cx, cy, r * 0.75f, paint);
        if (style == 2 || style == 4 || style == 5) {
            paint.setStyle(Paint.Style.FILL);
            canvas.drawCircle(cx, cy, style == 2 ? r / 4f : stroke, paint);
        }
    }
}
