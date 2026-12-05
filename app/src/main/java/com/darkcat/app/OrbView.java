package com.darkcat.app;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.View;

/** Burbuja flotante: logo dentro de aros giratorios. Se redibuja a ~20 fps para no restar rendimiento. */
final class OrbView extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF box = new RectF();
    private final Path clip = new Path();
    private final Bitmap logo;

    OrbView(Context c) {
        super(c);
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inSampleSize = 4;
        logo = BitmapFactory.decodeResource(c.getResources(), R.drawable.logo, o);
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), r = Math.min(w, h) / 2, u = Ui.dp(getContext(), 1);
        float spin = (SystemClock.uptimeMillis() % 4000) / 4000f * 360;
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xD9070D12);
        c.drawCircle(w / 2, h / 2, r - 2 * u, p);
        float in = r - 9 * u;
        clip.reset();
        clip.addCircle(w / 2, h / 2, in, Path.Direction.CW);
        c.save();
        c.clipPath(clip);
        box.set(w / 2 - in, h / 2 - in, w / 2 + in, h / 2 + in);
        p.setColor(0xFFFFFFFF);
        if (logo != null) c.drawBitmap(logo, (Rect) null, box, p);
        c.restore();
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.4f * u);
        ring(c, w, h, r - 3 * u, spin, Ui.NEON);
        p.setStrokeWidth(1.2f * u);
        ring(c, w, h, r - 7 * u, -spin * 2, Ui.VIOLET);
        if (ValueAnimator.areAnimatorsEnabled()) postInvalidateDelayed(50);
    }

    private void ring(Canvas c, float w, float h, float r, float start, int color) {
        box.set(w / 2 - r, h / 2 - r, w / 2 + r, h / 2 + r);
        p.setColor(color);
        for (int i = 0; i < 3; i++) c.drawArc(box, start + i * 120, 70, false, p);
    }
}
