package com.darkcat.app;

import android.animation.ValueAnimator;
import android.content.Context;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Pantalla de entrada estilo consola clasica, con marca propia de Dark Cat. Tocar para saltar. */
final class IntroView extends FrameLayout {
    private boolean closed;

    IntroView(Context c) {
        super(c);
        setClickable(true);
        setFocusable(true);
        addView(new WaveView(c));
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER);
        ImageView logo = new ImageView(c);
        logo.setImageResource(R.drawable.logo);
        col.addView(logo, new LinearLayout.LayoutParams(Ui.dp(c, 130), Ui.dp(c, 130)));
        TextView name = Ui.text(c, "DARK CAT", 34);
        name.setLetterSpacing(.45f);
        name.setGravity(Gravity.CENTER);
        name.setShadowLayer(24, 0, 0, Ui.NEON);
        col.addView(name);
        TextView hint = Ui.text(c, c.getString(R.string.tap_start), 12);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(0, Ui.dp(c, 22), 0, 0);
        col.addView(hint);
        addView(col, new LayoutParams(-1, -1));
        if (ValueAnimator.areAnimatorsEnabled()) {
            logo.setAlpha(0f); logo.setScaleX(.6f); logo.setScaleY(.6f);
            logo.animate().alpha(1).scaleX(1).scaleY(1).setStartDelay(300).setDuration(900);
            name.setAlpha(0f);
            name.animate().alpha(1).setStartDelay(900).setDuration(900);
            hint.setAlpha(0f);
            hint.animate().alpha(.8f).setStartDelay(1800).setDuration(600);
        }
        setOnClickListener(v -> close());
        postDelayed(this::close, 4200);
    }

    private void close() {
        if (closed) return;
        closed = true;
        animate().alpha(0).setDuration(350).withEndAction(() -> {
            ViewGroup parent = (ViewGroup) getParent();
            if (parent != null) parent.removeView(this);
        });
    }
}
