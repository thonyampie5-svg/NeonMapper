package com.darkcat.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.StateListDrawable;

/** Marco futurista: esquinas cortadas, borde neon en degradado, lineas de barrido y marcas. */
final class HudDrawable extends Drawable {
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final int color;
    private final float cut, unit;
    private boolean solid;

    HudDrawable(Context c, int color, float cutDp) {
        this.color = color;
        unit = Ui.dp(c, 1);
        cut = cutDp * unit;
        line.setStyle(Paint.Style.STROKE);
    }

    static StateListDrawable button(Context c) {
        HudDrawable hot = new HudDrawable(c, Ui.NEON, 9);
        hot.solid = true;
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_pressed}, hot);
        s.addState(new int[]{android.R.attr.state_selected}, hot);
        s.addState(new int[]{}, new HudDrawable(c, Ui.ACCENT, 9));
        return s;
    }

    @Override protected void onBoundsChange(Rect b) {
        float l = b.left + unit, t = b.top + unit, r = b.right - unit, d = b.bottom - unit;
        float k = Math.min(cut, Math.min(r - l, d - t) / 3);
        path.reset();
        path.moveTo(l + k, t); path.lineTo(r, t); path.lineTo(r, d - k); path.lineTo(r - k, d);
        path.lineTo(l, d); path.lineTo(l, t + k); path.close();
        fill.setShader(new LinearGradient(l, t, r, d,
                solid ? new int[]{0xF00E7A5E, 0xF03B2A8C} : new int[]{0xF205090F, 0xF20B1B22, 0xF2150D30},
                null, Shader.TileMode.CLAMP));
        line.setShader(new LinearGradient(l, t, r, d, new int[]{color, 0x333DFFC5, Ui.VIOLET}, null, Shader.TileMode.CLAMP));
    }

    @Override public void draw(Canvas c) {
        Rect b = getBounds();
        c.drawPath(path, fill);
        c.save();
        c.clipPath(path);
        Paint scan = new Paint();
        scan.setColor(0x0CFFFFFF);
        for (float y = b.top; y < b.bottom; y += 4 * unit) c.drawRect(b.left, y, b.right, y + unit, scan);
        c.restore();
        line.setStrokeWidth(1.4f * unit);
        c.drawPath(path, line);
        Paint mark = new Paint(Paint.ANTI_ALIAS_FLAG);
        mark.setColor(color);
        float w = Math.min(34 * unit, b.width() / 4f);
        c.drawRect(b.right - w - 8 * unit, b.top, b.right - 8 * unit, b.top + 3 * unit, mark);
        c.drawRect(b.left + 8 * unit, b.bottom - 3 * unit, b.left + 8 * unit + w, b.bottom, mark);
    }

    @Override public void setAlpha(int a) { fill.setAlpha(a); line.setAlpha(a); }
    @Override public void setColorFilter(ColorFilter f) { fill.setColorFilter(f); line.setColorFilter(f); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
