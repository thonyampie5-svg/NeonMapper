package com.darkcat.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/** Iconos propios de las categorias, dibujados con lineas. */
final class IconView extends View {
    static final int SCREEN = 0, BOOST = 1, TOUCH = 2, FLOAT = 3, GAMES = 4, SETTINGS = 5, HOME = 6, APPS = 7;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int icon;

    IconView(Context c, int icon) {
        super(c);
        this.icon = icon;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        setColor(Ui.fg(c));
    }

    void setColor(int color) { p.setColor(color); invalidate(); }

    @Override protected void onDraw(Canvas c) {
        float s = Math.min(getWidth(), getHeight()) / 24f;
        c.translate((getWidth() - 24 * s) / 2, (getHeight() - 24 * s) / 2);
        c.scale(s, s);
        p.setStrokeWidth(1.7f);
        Path q = new Path();
        switch (icon) {
            case SCREEN:
                c.drawRoundRect(new RectF(3, 5, 21, 17), 2, 2, p);
                q.moveTo(8, 21); q.lineTo(16, 21); q.moveTo(7, 11); q.lineTo(17, 11);
                q.moveTo(9, 9); q.lineTo(7, 11); q.lineTo(9, 13); q.moveTo(15, 9); q.lineTo(17, 11); q.lineTo(15, 13);
                break;
            case BOOST:
                q.moveTo(13.5f, 2); q.lineTo(5, 14); q.lineTo(11, 14); q.lineTo(10.5f, 22); q.lineTo(19, 10); q.lineTo(13, 10); q.close();
                break;
            case TOUCH:
                c.drawCircle(12, 12, 3, p); c.drawCircle(12, 12, 7, p);
                q.moveTo(12, 1.5f); q.lineTo(12, 5); q.moveTo(12, 19); q.lineTo(12, 22.5f);
                q.moveTo(1.5f, 12); q.lineTo(5, 12); q.moveTo(19, 12); q.lineTo(22.5f, 12);
                break;
            case FLOAT:
                c.drawRoundRect(new RectF(3, 3, 17, 17), 3, 3, p);
                c.drawCircle(17, 17, 4.5f, p);
                break;
            case GAMES:
                c.drawRoundRect(new RectF(2, 7, 22, 18), 5.5f, 5.5f, p);
                q.moveTo(6, 12.5f); q.lineTo(10, 12.5f); q.moveTo(8, 10.5f); q.lineTo(8, 14.5f);
                c.drawCircle(15.5f, 11.5f, .8f, p); c.drawCircle(17.8f, 13.8f, .8f, p);
                break;
            case HOME:
                q.moveTo(3, 11); q.lineTo(12, 3); q.lineTo(21, 11); q.moveTo(5.5f, 9.5f); q.lineTo(5.5f, 21); q.lineTo(18.5f, 21); q.lineTo(18.5f, 9.5f);
                q.moveTo(10, 21); q.lineTo(10, 14); q.lineTo(14, 14); q.lineTo(14, 21);
                break;
            case APPS:
                c.drawRoundRect(new RectF(3, 3, 10, 10), 2, 2, p); c.drawRoundRect(new RectF(14, 3, 21, 10), 2, 2, p);
                c.drawRoundRect(new RectF(3, 14, 10, 21), 2, 2, p); c.drawRoundRect(new RectF(14, 14, 21, 21), 2, 2, p);
                break;
            default:
                q.moveTo(3, 6); q.lineTo(21, 6); q.moveTo(3, 12); q.lineTo(21, 12); q.moveTo(3, 18); q.lineTo(21, 18);
                c.drawCircle(8, 6, 2.2f, p); c.drawCircle(16, 12, 2.2f, p); c.drawCircle(10, 18, 2.2f, p);
        }
        c.drawPath(q, p);
    }
}
