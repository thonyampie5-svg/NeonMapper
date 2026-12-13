package com.whiskymaper.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;
import android.widget.LinearLayout;

/** Botón con icono hexagonal y nombre debajo. */
final class Hex extends LinearLayout {
    Hex(Context c, String glyph, String name, int color, boolean on, Runnable click) {
        super(c);
        setOrientation(VERTICAL);
        setGravity(android.view.Gravity.CENTER);
        setPadding(Ui.dp(c, 3), Ui.dp(c, 5), Ui.dp(c, 3), Ui.dp(c, 5));
        setBackground(Ui.shape(c, on ? 0xcc6e0f26 : 0xaa141a30, on ? Ui.RED : Ui.LINE, 12));
        addView(new Icon(c, glyph, color), new LayoutParams(Ui.dp(c, 34), Ui.dp(c, 34)));
        android.widget.TextView t = Ui.text(c, name, 9, on ? Ui.TEXT : 0xffc4cbe6, false);
        t.setGravity(android.view.Gravity.CENTER);
        t.setMaxLines(2);
        addView(t, new LayoutParams(-1, -2));
        setFocusable(true);
        setClickable(true);
        setOnClickListener(v -> click.run());
        Ui.springy(this);
    }

    private static final class Icon extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final String glyph;
        private final int color;

        Icon(Context c, String glyph, int color) {
            super(c);
            this.glyph = glyph;
            this.color = color;
        }

        @Override protected void onDraw(Canvas canvas) {
            float x = getWidth() / 2f, y = getHeight() / 2f, r = Math.min(x, y) - Ui.dp(getContext(), 1);
            path.reset();
            for (int i = 0; i < 6; i++) {
                double a = Math.PI / 3 * i - Math.PI / 2;
                float px = x + (float) Math.cos(a) * r, py = y + (float) Math.sin(a) * r;
                if (i == 0) path.moveTo(px, py); else path.lineTo(px, py);
            }
            path.close();
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xee070a16);
            canvas.drawPath(path, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Ui.dp(getContext(), 1.5f));
            paint.setColor(color);
            canvas.drawPath(path, paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Ui.TEXT);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(r * (glyph.length() > 2 ? .62f : .95f));
            canvas.drawText(glyph, x, y - (paint.ascent() + paint.descent()) / 2, paint);
        }
    }
}
