package com.redmacro.space

import android.app.Activity
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity

class MainActivity : Activity() {
    private val h = Handler(Looper.getMainLooper())
    private var cpuG: GaugeView? = null
    private var ramG: GaugeView? = null
    private val tick = object : Runnable {
        override fun run() { upd(); h.postDelayed(this, 1000) }
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        Store.init(this)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1)
    }

    override fun onResume() {
        super.onResume()
        render()
        h.post(tick)
    }

    override fun onPause() {
        super.onPause()
        h.removeCallbacks(tick)
    }

    private fun upd() {
        val c = Stats.cpuGhz()
        cpuG?.let {
            if (c != null) { it.value = c.first / c.second; it.center = String.format("%.2f", c.first) }
            else { it.value = 0f; it.center = "N/D" }
            it.invalidate()
        }
        ramG?.let {
            val u = Stats.ramUsed(this)
            it.value = u; it.center = "${(u * 100).toInt()}%"
            it.invalidate()
        }
    }

    private fun render() {
        screen("RED MACRO SPACE") { r ->
            r.put(text("Panel de juego · macros · botones · disparadores por imagen", 12f, C.DIM), 2)

            val cg = GaugeView(this, "CPU GHz", 96)
            val rg = GaugeView(this, "RAM", 96)
            cpuG = cg; ramG = rg
            val g = hbox()
            g.gravity = Gravity.CENTER
            g.put(cg, 0, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT)
            g.put(rg, 0, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, 0f, 16)
            val gc = card()
            gc.addView(g)
            r.put(gc, 12)

            val perm = card()
            perm.put(text("Permisos", 15f, C.TEXT, true))
            fun row(name: String, ok: Boolean, act: () -> Unit) {
                val rw = hbox()
                rw.put(text((if (ok) "✔ " else "✖ ") + name, 13f, if (ok) C.GREEN else C.TEXT), 0, 0, 1f)
                if (!ok) rw.put(btn("Activar") { act() }, 0, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT)
                perm.put(rw, 8)
            }
            row("Superposición (panel flotante)", Settings.canDrawOverlays(this)) {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            }
            row("Accesibilidad (toques de macros)", AutoService.inst != null) {
                toast("Busca «Red Macro Space» y actívalo")
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
            row("Captura de pantalla (disparadores IA)", Capture.active) {
                startActivity(Intent(this, CaptureRequestActivity::class.java))
            }
            row("No molestar (bloquear mensajes)", getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted) {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
            }
            r.put(perm, 12)

            val on = OverlayService.instance != null
            r.put(btn(if (on) "Detener panel flotante" else "Iniciar panel flotante", true) {
                if (on) startService(Intent(this, OverlayService::class.java).setAction("stop"))
                else if (!Settings.canDrawOverlays(this)) toast("Activa primero el permiso de superposición")
                else startForegroundService(Intent(this, OverlayService::class.java))
                h.postDelayed({ render() }, 400)
            }, 12)

            r.put(btn("Macros") { startActivity(Intent(this, MacroListActivity::class.java)) }, 10)
            r.put(btn("Botones flotantes configurables") { startActivity(Intent(this, ButtonsActivity::class.java)) }, 8)
            r.put(btn("Disparadores IA (detección de imagen)") { startActivity(Intent(this, TriggersActivity::class.java)) }, 8)
            r.put(
                text(
                    "Los medidores muestran datos reales del dispositivo; «N/D» significa que tu sistema no permite leerlos.",
                    11f, C.DIM
                ), 14
            )
        }
    }
}
