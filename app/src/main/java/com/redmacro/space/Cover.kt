package com.redmacro.space

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.WindowManager

/** Portada de la app: fondo negro, chevrones rojos neón y título. */
class CoverView(ctx: Context) : View(ctx) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private var t = 0f

    fun progress(v: Float) { t = v; invalidate() }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        p.shader = LinearGradient(0f, 0f, 0f, h, 0xFF14060A.toInt(), 0xFF050507.toInt(), Shader.TileMode.CLAMP)
        p.style = Paint.Style.FILL
        c.drawRect(0f, 0f, w, h, p)
        p.shader = null

        // Chevrones laterales
        val a = (255 * t).toInt().coerceIn(0, 255)
        for (i in 0 until 5) {
            val off = h * 0.07f * i + (1f - t) * h * 0.1f
            val path = Path()
            val y0 = h * 0.18f + off
            path.moveTo(0f, y0); path.lineTo(w * 0.34f, y0 + h * 0.10f); path.lineTo(0f, y0 + h * 0.20f)
            p.style = Paint.Style.STROKE
            p.strokeWidth = w * 0.012f
            p.color = (C.RED and 0x00FFFFFF) or ((a * (255 - i * 40) / 255).coerceIn(0, 255) shl 24)
            c.drawPath(path, p)
            val path2 = Path()
            path2.moveTo(w, y0); path2.lineTo(w * 0.66f, y0 + h * 0.10f); path2.lineTo(w, y0 + h * 0.20f)
            c.drawPath(path2, p)
        }

        // Logo M
        val cx = w / 2
        val cy = h * 0.40f
        val r = w * 0.20f
        p.style = Paint.Style.STROKE; p.strokeWidth = r * 0.10f
        p.color = (C.RED and 0x00FFFFFF) or (0x55 shl 24)
        c.drawCircle(cx, cy, r * 1.08f, p)
        p.strokeWidth = r * 0.05f; p.color = C.RED
        c.drawCircle(cx, cy, r, p)
        p.style = Paint.Style.FILL
        p.textAlign = Paint.Align.CENTER; p.typeface = Typeface.DEFAULT_BOLD
        p.textSize = r * 1.4f
        c.drawText("M", cx, cy + r * 0.48f, p)

        // Títulos
        p.color = 0xFFFFFFFF.toInt(); p.textSize = w * 0.085f
        c.drawText("RED MACRO", cx, h * 0.63f, p)
        p.color = C.RED; p.textSize = w * 0.085f
        c.drawText("SPACE", cx, h * 0.63f + w * 0.11f, p)
        p.color = C.DIM; p.textSize = w * 0.032f; p.typeface = Typeface.DEFAULT
        c.drawText("MACROS  ·  BOTONES  ·  DISPARADORES IA", cx, h * 0.63f + w * 0.19f, p)

        // Barra de carga
        val bw = w * 0.5f
        val by = h * 0.90f
        p.style = Paint.Style.FILL
        p.color = 0xFF2A2A33.toInt()
        c.drawRect(cx - bw / 2, by, cx + bw / 2, by + h * 0.004f + 3f, p)
        p.color = C.RED
        c.drawRect(cx - bw / 2, by, cx - bw / 2 + bw * t, by + h * 0.004f + 3f, p)
    }
}

class SplashActivity : Activity() {
    private val h = Handler(Looper.getMainLooper())

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
        val v = CoverView(this)
        setContentView(v)
        val start = System.currentTimeMillis()
        val tick = object : Runnable {
            override fun run() {
                val t = ((System.currentTimeMillis() - start) / 1800f).coerceAtMost(1f)
                v.progress(t)
                if (t < 1f) h.postDelayed(this, 16)
                else {
                    startActivity(Intent(this@SplashActivity, MainActivity::class.java))
                    finish()
                }
            }
        }
        h.post(tick)
    }

    override fun onDestroy() {
        h.removeCallbacksAndMessages(null)
        super.onDestroy()
    }
}
