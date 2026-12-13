package com.whiskymaper.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.Toast;

/** Paneles compartidos entre la app y el menú dentro del juego. */
final class Panels {
    static void picture(LinearLayout box) {
        Context c = box.getContext();
        box.removeAllViews();
        box.addView(Ui.text(c, "MODO DE IMAGEN", 12, Ui.CYAN, true), Ui.lp(c, -1, -2, 4));
        android.widget.HorizontalScrollView scroll = new android.widget.HorizontalScrollView(c);
        LinearLayout modes = Ui.row(c);
        scroll.addView(modes);
        box.addView(scroll);
        for (int i = 0; i < ColorLab.MODES.length; i++) {
            final int mode = i;
            modes.addView(Ui.button(c, ColorLab.MODES[i], Ui.CARD, () -> {
                ColorLab.preset(c, mode);
                push(c);
                picture(box);
            }), Ui.lp(c, -2, -2, 3));
        }
        Preview preview = new Preview(c);
        box.addView(preview, Ui.lp(c, -1, Ui.dp(c, 64), 6));
        for (int i = 0; i < ColorLab.NAMES.length; i++) {
            final int index = i;
            Ui.slider(box, ColorLab.NAMES[i], ColorLab.get(c, i), v -> {
                ColorLab.set(c, index, v);
                preview.invalidate();
                if (Link.engine != null) ColorLab.apply(c);
            });
        }
        box.addView(Ui.button(c, "RESTABLECER PANTALLA", 0xff5a1426, () -> {
            ColorLab.preset(c, 0);
            push(c);
            picture(box);
        }), Ui.lp(c, -1, -2, 6));
        box.addView(Ui.text(c, "50 = neutro. Se aplica a toda la pantalla con Shizuku y se pierde al reiniciar el teléfono. "
                + "Nitidez no está incluida: Android no permite aplicarla sobre otras apps.", 10, Ui.DIM, false), Ui.lp(c, -1, -2, 4));
    }

    private static void push(Context c) {
        if (Link.engine != null) ColorLab.apply(c);
        else Toast.makeText(c, "Guardado. Conecta Shizuku para aplicarlo a la pantalla.", Toast.LENGTH_SHORT).show();
    }

    /** Barras de color para ver el efecto. */
    static class Preview extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        Preview(Context c) { super(c); }

        @Override protected void onDraw(Canvas canvas) {
            float[] m = ColorLab.matrix(getContext()).clone();
            for (int row = 0; row < 3; row++) m[row * 5 + 4] *= 255;
            // si Shizuku ya lo aplica a toda la pantalla no se filtra dos veces
            paint.setColorFilter(Link.engine == null ? new ColorMatrixColorFilter(m) : null);
            int[] colors = {0xffe8283c, 0xffff9d1e, 0xfff5e642, 0xff2ecc71, 0xff25c4f4, 0xff3457e0, 0xffa243d9, 0xffe0ac8b};
            float w = getWidth() / (float) colors.length, h = getHeight();
            paint.setShader(null);
            for (int i = 0; i < colors.length; i++) {
                paint.setColor(colors[i]);
                canvas.drawRect(i * w, 0, (i + 1) * w, h * .66f, paint);
            }
            paint.setShader(new LinearGradient(0, 0, getWidth(), 0, 0xff000000, 0xffffffff, Shader.TileMode.CLAMP));
            canvas.drawRect(0, h * .66f, getWidth(), h, paint);
        }
    }
}
