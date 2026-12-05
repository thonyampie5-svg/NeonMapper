package com.redmacro.space

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Point
import android.graphics.Rect
import android.graphics.Typeface
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min

/** Capa a pantalla completa para marcar una región o un punto sobre el juego (como "Batal / oke" del video). */
class PickView(ctx: Context, private val region: Boolean, private val onResult: (Rect?) -> Unit) : FrameLayout(ctx) {
    private var sx = 0f
    private var sy = 0f
    private var ex = 0f
    private var ey = 0f
    private var has = false
    private val dimP = Paint().apply { color = 0x99000000.toInt() }
    private val fillP = Paint().apply { color = 0x44FF9A2E }
    private val lineP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = ctx.dp(2).toFloat(); color = 0xFFFF9A2E.toInt()
    }
    private val redP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = C.RED; textSize = ctx.dp(13).toFloat(); typeface = Typeface.DEFAULT_BOLD
    }
    private val whiteP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt(); textSize = ctx.dp(15).toFloat(); textAlign = Paint.Align.CENTER
    }

    init {
        setWillNotDraw(false)
        val bar = LinearLayout(ctx)
        bar.orientation = LinearLayout.HORIZONTAL
        bar.background = ctx.shape(0xEE1B1B22.toInt(), 0, 20)
        bar.setPadding(ctx.dp(8), ctx.dp(4), ctx.dp(8), ctx.dp(4))
        fun b(t: String, f: () -> Unit): TextView {
            val v = TextView(ctx)
            v.text = t; v.textSize = 14f; v.setTextColor(C.TEXT)
            v.setPadding(ctx.dp(18), ctx.dp(8), ctx.dp(18), ctx.dp(8))
            v.setOnClickListener { f() }
            return v
        }
        bar.addView(b("Cancelar") { onResult(null) })
        bar.addView(b("OK") { confirm() })
        val lp = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.CENTER_HORIZONTAL)
        lp.topMargin = ctx.dp(10)
        addView(bar, lp)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { sx = e.x; sy = e.y; ex = e.x; ey = e.y; has = true }
            MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP -> { ex = e.x; ey = e.y }
        }
        invalidate()
        return true
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (!has) {
            c.drawRect(0f, 0f, w, h, dimP)
            c.drawText(if (region) "Arrastra para marcar la región a detectar" else "Toca el punto objetivo", w / 2, h / 2, whiteP)
            return
        }
        if (region) {
            val l = min(sx, ex); val t = min(sy, ey); val r = max(sx, ex); val b = max(sy, ey)
            c.drawRect(0f, 0f, w, t, dimP); c.drawRect(0f, b, w, h, dimP)
            c.drawRect(0f, t, l, b, dimP); c.drawRect(r, t, w, b, dimP)
            c.drawRect(l, t, r, b, fillP); c.drawRect(l, t, r, b, lineP)
        } else {
            c.drawRect(0f, 0f, w, h, dimP)
            val rad = context.dp(14).toFloat()
            c.drawCircle(ex, ey, rad, lineP)
            c.drawLine(ex - rad * 2, ey, ex + rad * 2, ey, lineP)
            c.drawLine(ex, ey - rad * 2, ex, ey + rad * 2, lineP)
            val loc = IntArray(2)
            getLocationOnScreen(loc)
            c.drawText("${(ex + loc[0]).toInt()}, ${(ey + loc[1]).toInt()}", ex - rad * 2, ey - rad * 2.2f, redP)
        }
    }

    private fun confirm() {
        if (!has) {
            context.toast(if (region) "Arrastra para marcar la región" else "Toca el punto objetivo")
            return
        }
        val loc = IntArray(2)
        getLocationOnScreen(loc)
        if (region) {
            onResult(
                Rect(
                    (min(sx, ex) + loc[0]).toInt(), (min(sy, ey) + loc[1]).toInt(),
                    (max(sx, ex) + loc[0]).toInt(), (max(sy, ey) + loc[1]).toInt()
                )
            )
        } else {
            val x = (ex + loc[0]).toInt()
            val y = (ey + loc[1]).toInt()
            onResult(Rect(x, y, x, y))
        }
    }
}

object Picker {
    private fun show(ctx: Context, region: Boolean, cb: (Rect?) -> Unit) {
        Handler(Looper.getMainLooper()).post {
            val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            var view: PickView? = null
            val v = PickView(ctx, region) { r ->
                view?.let { try { wm.removeView(it) } catch (_: Throwable) {} }
                cb(r)
            }
            view = v
            val lp = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
            )
            if (Build.VERSION.SDK_INT >= 28) {
                lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            try {
                wm.addView(v, lp)
            } catch (_: Throwable) {
                ctx.toast("Activa el permiso de superposición")
                cb(null)
            }
        }
    }

    fun pickRegion(ctx: Context, cb: (Rect?) -> Unit) = show(ctx, true, cb)
    fun pickPoint(ctx: Context, cb: (Point?) -> Unit) = show(ctx, false) { r -> cb(r?.let { Point(it.left, it.top) }) }
}

/** Flujos de creación de disparadores IA (captura -> región -> punto de toque). */
object TriggerFlow {
    private fun saveTpl(ctx: Context, shot: Bitmap, r: Rect, id: String): Boolean {
        val l = r.left.coerceIn(0, shot.width - 1)
        val t = r.top.coerceIn(0, shot.height - 1)
        val w = r.width().coerceAtMost(shot.width - l)
        val h = r.height().coerceAtMost(shot.height - t)
        if (w < 12 || h < 12) {
            ctx.toast("Región demasiado pequeña"); return false
        }
        val crop = Bitmap.createBitmap(shot, l, t, w, h)
        FileOutputStream(Store.tplFile(id)).use { crop.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val g = Matcher.grayOf(crop, 3)
        var mean = 0.0
        for (b in g.d) mean += (b.toInt() and 255)
        mean /= g.d.size
        var v = 0.0
        for (b in g.d) { val d = (b.toInt() and 255) - mean; v += d * d }
        if (Math.sqrt(v / g.d.size) < 10) ctx.toast("Región con poco contraste: puede dar falsos positivos")
        return true
    }

    fun create(ctx: Context, done: (Trigger?) -> Unit) {
        val shot = Capture.screenshot(ctx)
        if (shot == null) {
            ctx.toast("Activa primero la captura de pantalla"); done(null); return
        }
        Picker.pickRegion(ctx) { r ->
            if (r == null) { done(null); return@pickRegion }
            val t = Trigger(name = "Disparador ${Store.triggers.size + 1}")
            if (!saveTpl(ctx, shot, r, t.id)) { done(null); return@pickRegion }
            ctx.toast("Ahora toca el punto que se pulsará (o Cancelar para tocar el objeto detectado)")
            Picker.pickPoint(ctx) { p ->
                if (p != null) t.actions.add(TAction(ActKind.TAP, p.x, p.y))
                else t.actions.add(TAction(ActKind.MATCH))
                Store.triggers.add(t)
                Store.save()
                done(t)
            }
        }
    }

    fun recapture(ctx: Context, t: Trigger, done: (Boolean) -> Unit) {
        val shot = Capture.screenshot(ctx)
        if (shot == null) {
            ctx.toast("Activa primero la captura de pantalla"); done(false); return
        }
        Picker.pickRegion(ctx) { r ->
            if (r == null) { done(false); return@pickRegion }
            done(saveTpl(ctx, shot, r, t.id))
        }
    }
}
