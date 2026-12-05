package com.redmacro.space

import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.view.View
import android.widget.ScrollView
import kotlin.math.min

class GaugeView(ctx: Context, private val label: String, sizeDp: Int) : View(ctx) {
    var value = 0f
    var center = "--"
    private val px = (sizeDp * ctx.resources.displayMetrics.density).toInt()
    private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD }

    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(px, px)

    override fun onDraw(c: Canvas) {
        val s = px.toFloat()
        val sw = s * 0.09f
        arc.strokeWidth = sw
        val r = RectF(sw, sw, s - sw, s - sw)
        arc.color = 0xFF2A2A33.toInt()
        c.drawArc(r, 150f, 240f, false, arc)
        arc.color = C.RED
        c.drawArc(r, 150f, 240f * value.coerceIn(0f, 1f), false, arc)
        tp.color = C.TEXT; tp.textSize = s * 0.22f
        c.drawText(center, s / 2, s / 2 + s * 0.06f, tp)
        tp.color = C.DIM; tp.textSize = s * 0.12f
        c.drawText(label, s / 2, s * 0.92f, tp)
    }
}

class BubbleView(ctx: Context) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(c: Canvas) {
        val r = min(width, height) / 2f
        p.style = Paint.Style.FILL; p.color = 0xE60A0A0D.toInt()
        c.drawCircle(r, r, r - 3, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = r * 0.12f; p.color = C.RED
        c.drawCircle(r, r, r - 4, p)
        p.style = Paint.Style.FILL; p.textAlign = Paint.Align.CENTER; p.textSize = r * 0.9f
        p.typeface = Typeface.DEFAULT_BOLD
        c.drawText("M", r, r + r * 0.32f, p)
    }
}

class FloatButtonView(ctx: Context, val b: FloatBtn) : View(ctx) {
    var edit = false
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(c: Canvas) {
        val r = min(width, height) / 2f
        val run = MacroRunner.isRunning(b.macroId)
        p.style = Paint.Style.FILL
        p.color = (b.color and 0x00FFFFFF) or (if (run) 0xFF000000.toInt() else 0xA0000000.toInt())
        c.drawCircle(r, r, r - 4, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = r * 0.08f
        p.color = if (edit) 0xFFFFD60A.toInt() else 0xCCFFFFFF.toInt()
        c.drawCircle(r, r, r - 4, p)
        p.style = Paint.Style.FILL; p.color = 0xFFFFFFFF.toInt()
        p.textAlign = Paint.Align.CENTER; p.textSize = r * 0.55f; p.typeface = Typeface.DEFAULT_BOLD
        c.drawText(b.name.take(4).uppercase(), r, r + r * 0.2f, p)
    }
}

class TechFrame(private val cut: Float) : Drawable() {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun draw(c: Canvas) {
        val b = bounds
        val l = b.left + 3f; val t = b.top + 3f; val r = b.right - 3f; val bt = b.bottom - 3f
        val path = Path()
        path.moveTo(l + cut, t); path.lineTo(r, t); path.lineTo(r, bt - cut)
        path.lineTo(r - cut, bt); path.lineTo(l, bt); path.lineTo(l, t + cut); path.close()
        p.style = Paint.Style.FILL; p.color = 0xF0101015.toInt()
        c.drawPath(path, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = cut / 5f; p.color = 0x55FF1E2D
        c.drawPath(path, p)
        p.strokeWidth = cut / 10f; p.color = C.RED
        c.drawPath(path, p)
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(colorFilter: ColorFilter?) {}
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

class MaxScroll(ctx: Context, private val maxH: Int) : ScrollView(ctx) {
    override fun onMeasure(w: Int, h: Int) {
        super.onMeasure(w, MeasureSpec.makeMeasureSpec(maxH, MeasureSpec.AT_MOST))
    }
}
