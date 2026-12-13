package com.whiskymaper.app;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import java.util.function.IntConsumer;

final class Ui {
    static final int BG = 0xff05070f, PANEL = 0xf20b0f1e, CARD = 0xff121830, LINE = 0x33a9c4ff;
    static final int RED = 0xffff2e4d, CYAN = 0xff35d6ff, BLUE = 0xff2f6bff, TEXT = 0xfff4f6ff, DIM = 0xff8e99bd;
    private static Typeface display;

    static Typeface font(Context c) {
        if (display == null) display = Typeface.createFromAsset(c.getAssets(), "orbitron.ttf");
        return display;
    }

    static int dp(Context c, float v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    static GradientDrawable shape(Context c, int fill, int stroke, float radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(dp(c, radius));
        if (stroke != 0) d.setStroke(dp(c, 1), stroke);
        return d;
    }

    static TextView text(Context c, String s, float size, int color, boolean title) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        if (title) t.setTypeface(font(c), Typeface.BOLD);
        return t;
    }

    static TextView button(Context c, String s, int fill, Runnable click) {
        TextView t = text(c, s, 12, TEXT, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(c, 16), dp(c, 10), dp(c, 16), dp(c, 10));
        t.setBackground(shape(c, fill, LINE, 22));
        t.setFocusable(true);
        t.setClickable(true);
        t.setOnClickListener(v -> click.run());
        springy(t);
        t.setOnFocusChangeListener((v, f) -> v.animate().scaleX(f ? 1.08f : 1).scaleY(f ? 1.08f : 1).setDuration(140).start());
        return t;
    }

    static void springy(View v) {
        v.setOnTouchListener((view, e) -> {
            if (e.getAction() == MotionEvent.ACTION_DOWN) view.animate().scaleX(.93f).scaleY(.93f).setDuration(70).start();
            if (e.getAction() == MotionEvent.ACTION_UP || e.getAction() == MotionEvent.ACTION_CANCEL)
                view.animate().scaleX(1).scaleY(1).setDuration(160).start();
            return false;
        });
    }

    static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    static LinearLayout.LayoutParams lp(Context c, int w, int h, float margin) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.setMargins(dp(c, margin), dp(c, margin), dp(c, margin), dp(c, margin));
        return p;
    }

    static void slider(LinearLayout parent, String name, int value, IntConsumer change) {
        Context c = parent.getContext();
        LinearLayout head = row(c);
        head.addView(text(c, name, 12, TEXT, false), new LinearLayout.LayoutParams(0, -2, 1));
        TextView number = text(c, String.valueOf(value), 12, CYAN, true);
        head.addView(number);
        parent.addView(head, lp(c, -1, -2, 2));
        SeekBar bar = new SeekBar(c);
        bar.setMax(100);
        bar.setProgress(value);
        bar.getProgressDrawable().setTint(CYAN);
        bar.getThumb().setTint(TEXT);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean user) {
                number.setText(String.valueOf(p));
                if (user) change.accept(p);
            }
            @Override public void onStartTrackingTouch(SeekBar s) { }
            @Override public void onStopTrackingTouch(SeekBar s) { }
        });
        parent.addView(bar, new LinearLayout.LayoutParams(-1, dp(c, 30)));
    }

    static void enter(View v, int delay) {
        v.setAlpha(0);
        v.setTranslationY(dp(v.getContext(), 18));
        v.animate().alpha(1).translationY(0).setStartDelay(delay).setDuration(320).setInterpolator(new DecelerateInterpolator()).start();
    }

    /** Fondo vivo: degradado, ondas tipo consola y partículas. */
    static class Backdrop extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final long start = System.currentTimeMillis();

        Backdrop(Context c) { super(c); }

        @Override protected void onDraw(Canvas canvas) {
            int w = getWidth(), h = getHeight();
            float t = (System.currentTimeMillis() - start) / 1000f;
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(new LinearGradient(0, 0, w, h, new int[]{0xff03040a, 0xff0a1440, 0xff1a0715}, null, Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, w, h, paint);
            paint.setShader(null);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(getContext(), 1));
            for (int i = 0; i < 9; i++) {
                path.reset();
                for (int x = 0; x <= w; x += w / 24 + 1) {
                    float y = h * .66f + (float) Math.sin(x * 4.2f / w + t * .55f + i * .33f) * h * .11f + i * h * .018f;
                    if (x == 0) path.moveTo(x, y); else path.lineTo(x, y);
                }
                paint.setColor(i % 3 == 0 ? 0x44ff2e4d : 0x3335a8ff);
                canvas.drawPath(path, paint);
            }
            paint.setStyle(Paint.Style.FILL);
            for (int i = 0; i < 46; i++) {
                float x = ((i * 97.13f + t * (7 + i % 5 * 4)) % 1000) / 1000f * w;
                float y = (1 - ((i * 53.7f + t * (12 + i % 7 * 3)) % 700) / 700f) * h;
                paint.setColor(i % 6 == 0 ? 0x77ff5a70 : 0x55bfe6ff);
                canvas.drawCircle(x, y, dp(getContext(), 1 + i % 3 * .5f), paint);
            }
            if (isShown()) postInvalidateOnAnimation();
        }
    }

    /** Entrada estilo consola gamer. */
    static class Splash extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.drawable.Drawable logo;
        private float t;

        Splash(Context c, Runnable done) {
            super(c);
            logo = c.getDrawable(R.drawable.logo);
            ValueAnimator a = ValueAnimator.ofFloat(0, 1);
            a.setDuration(3000);
            a.addUpdateListener(v -> { t = (float) v.getAnimatedValue(); invalidate(); });
            a.addListener(new android.animation.AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(android.animation.Animator animation) { done.run(); }
            });
            a.start();
            setOnClickListener(v -> a.end());
        }

        private static float ease(float a, float b, float t) {
            float x = Math.max(0, Math.min(1, (t - a) / (b - a)));
            return 1 - (1 - x) * (1 - x) * (1 - x);
        }

        @Override protected void onDraw(Canvas canvas) {
            float w = getWidth(), h = getHeight(), cx = w / 2, cy = h * .43f, d = dp(getContext(), 1);
            canvas.drawColor(0xff020308);
            // líneas de velocidad hacia el centro
            float burst = ease(0, .45f, t);
            for (int i = 0; i < 70; i++) {
                double a = i * 2.39996;
                float far = Math.max(w, h) * (1 - (t * 2.2f + i * .037f) % 1);
                float len = d * (20 + i % 6 * 14);
                paint.setColor(i % 2 == 0 ? RED : CYAN);
                paint.setAlpha((int) (150 * (1 - ease(.55f, .8f, t))));
                paint.setStrokeWidth(d * (1 + i % 3));
                float r1 = far + h * .22f, r2 = r1 + len;
                canvas.drawLine(cx + (float) Math.cos(a) * r1, cy + (float) Math.sin(a) * r1,
                        cx + (float) Math.cos(a) * r2, cy + (float) Math.sin(a) * r2, paint);
            }
            // anillos hexagonales
            paint.setStyle(Paint.Style.STROKE);
            for (int ring = 0; ring < 3; ring++) {
                float radius = h * (.27f + ring * .055f) * (2.2f - 1.2f * burst);
                canvas.save();
                canvas.rotate((ring % 2 == 0 ? 1 : -1) * (t * 120 + ring * 20), cx, cy);
                paint.setStrokeWidth(d * (ring == 0 ? 3 : 1.2f));
                paint.setColor(ring == 1 ? CYAN : RED);
                for (int s = 0; s < 6; s++) {
                    if (ring > 0 && s % 2 == ring % 2) continue;
                    double a = s * Math.PI / 3, b = a + Math.PI / 3 * burst;
                    canvas.drawLine(cx + (float) Math.cos(a) * radius, cy + (float) Math.sin(a) * radius,
                            cx + (float) Math.cos(b) * radius, cy + (float) Math.sin(b) * radius, paint);
                }
                canvas.restore();
            }
            paint.setStyle(Paint.Style.FILL);
            float show = ease(.2f, .55f, t);
            int size = (int) (h * .4f * (1.6f - .6f * show));
            int glitch = t > .42f && t < .6f ? (int) (Math.sin(t * 260) * 9 * d) : 0;
            logo.setAlpha((int) (255 * show));
            logo.setBounds((int) cx - size / 2 + glitch, (int) cy - size / 2, (int) cx + size / 2 + glitch, (int) cy + size / 2);
            logo.draw(canvas);
            paint.setTypeface(font(getContext()));
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setFakeBoldText(true);
            paint.setTextSize(h * .075f);
            paint.setLetterSpacing(.55f - .4f * ease(.45f, .75f, t));
            paint.setColor(TEXT);
            paint.setAlpha((int) (255 * ease(.45f, .7f, t)));
            canvas.drawText("WHISKY MAPER", cx, h * .79f, paint);
            paint.setLetterSpacing(0);
            float bar = w * .22f;
            paint.setColor(0x33ffffff);
            canvas.drawRoundRect(cx - bar, h * .87f, cx + bar, h * .87f + d * 4, d * 2, d * 2, paint);
            paint.setColor(RED);
            canvas.drawRoundRect(cx - bar, h * .87f, cx - bar + 2 * bar * ease(.1f, .97f, t), h * .87f + d * 4, d * 2, d * 2, paint);
        }
    }
}
