package com.redmacro.space

import android.app.Activity
import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Switch

private const val WRAP = LinearLayout.LayoutParams.WRAP_CONTENT

class TriggersActivity : Activity() {
    override fun onCreate(b: Bundle?) { super.onCreate(b); Store.init(this) }
    override fun onResume() { super.onResume(); render() }

    private fun newFlow() {
        if (!Capture.active) {
            toast("Activa primero la captura de pantalla"); return
        }
        val app = applicationContext
        moveTaskToBack(true)
        Handler(Looper.getMainLooper()).postDelayed({
            TriggerFlow.create(app) { t ->
                if (t != null) {
                    app.startActivity(Intent(app, TriggerEditActivity::class.java).putExtra("id", t.id)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }
        }, 700)
    }

    private fun render() {
        screen("Disparadores IA") { r ->
            r.put(text("Detecta una imagen que tú marcas en pantalla (plantilla) y ejecuta toques o macros cuando aparece.", 12f, C.DIM), 4)
            val st = card()
            st.put(text(if (Capture.active) "✔ Captura de pantalla activa" else "✖ Captura de pantalla inactiva",
                13f, if (Capture.active) C.GREEN else C.TEXT))
            val row = hbox()
            if (!Capture.active) row.put(btn("Activar captura") {
                startActivity(Intent(this, CaptureRequestActivity::class.java))
            }, 0, 0, 1f)
            row.put(btn(if (TriggerEngine.active) "Detener motor" else "Iniciar motor", TriggerEngine.active) {
                if (TriggerEngine.active) TriggerEngine.stop()
                else if (!Capture.active) toast("Activa la captura primero")
                else TriggerEngine.start(this)
                render()
            }, 0, 0, 1f, if (Capture.active) 0 else 6)
            st.put(row, 8)
            r.put(st, 10)
            r.put(btn("+ Nuevo disparador (marcar región en pantalla)", true) { newFlow() }, 10)

            for (t in Store.triggers.toList()) {
                val c = card()
                c.put(text(t.name, 16f, C.TEXT, true))
                c.put(text("${t.actions.size} acciones · precisión ${t.accuracy}% · intervalo ${t.interval} s", 12f, C.DIM))
                val sw = Switch(this)
                sw.text = "Activo"
                sw.setTextColor(C.TEXT)
                sw.isChecked = t.enabled
                sw.setOnCheckedChangeListener { _, v -> t.enabled = v; Store.save() }
                c.put(sw, 6)
                val br = hbox()
                br.put(btn("Editar") {
                    startActivity(Intent(this, TriggerEditActivity::class.java).putExtra("id", t.id))
                }, 0, 0, 1f)
                br.put(btn("Eliminar") {
                    Store.triggers.remove(t); Store.tplFile(t.id).delete(); Store.save(); render()
                }, 0, 0, 1f, 6)
                c.put(br, 8)
                r.put(c, 10)
            }
        }
    }
}

class TriggerEditActivity : Activity() {
    private var t: Trigger? = null

    override fun onCreate(b: Bundle?) { super.onCreate(b); Store.init(this) }

    override fun onResume() {
        super.onResume()
        val id = intent.getStringExtra("id") ?: ""
        t = Store.triggers.firstOrNull { it.id == id }
        render()
    }

    override fun onNewIntent(i: Intent) { super.onNewIntent(i); setIntent(i) }
    override fun onPause() { super.onPause(); Store.save() }

    private fun pickPoint(a: TAction) {
        val id = t?.id ?: return
        val app = applicationContext
        hideAndPick { p ->
            if (p != null) { a.x = p.x; a.y = p.y }
            Store.save()
            app.bringBack(TriggerEditActivity::class.java, id)
        }
    }

    private fun render() {
        val tr = t ?: run { finish(); return }
        screen("Disparador IA") { r ->
            r.put(field("Nombre", tr.name) { tr.name = it }, 10)

            val bm = BitmapFactory.decodeFile(Store.tplFile(tr.id).path)
            if (bm != null) {
                val iv = ImageView(this)
                iv.setImageBitmap(bm)
                iv.adjustViewBounds = true
                iv.maxHeight = dp(90)
                iv.scaleType = ImageView.ScaleType.FIT_START
                iv.background = shape(C.BG2, C.EDGE, 6, 1)
                iv.setPadding(dp(4), dp(4), dp(4), dp(4))
                r.put(iv, 10, WRAP)
            }
            r.put(btn("Recapturar región") {
                if (!Capture.active) { toast("Activa primero la captura de pantalla"); return@btn }
                val app = applicationContext
                val id = tr.id
                moveTaskToBack(true)
                Handler(Looper.getMainLooper()).postDelayed({
                    TriggerFlow.recapture(app, tr) { app.bringBack(TriggerEditActivity::class.java, id) }
                }, 700)
            }, 8)

            val accL = text("Precisión del patrón: ${tr.accuracy}%", 13f, C.DIM)
            r.put(accL, 14)
            r.put(slider(80, 100, tr.accuracy.coerceIn(80, 100)) { v -> tr.accuracy = v; accL.text = "Precisión del patrón: $v%" })
            val intL = text("Intervalo mínimo entre disparos: ${tr.interval} s", 13f, C.DIM)
            r.put(intL, 10)
            r.put(slider(1, 60, tr.interval.coerceIn(1, 60)) { v -> tr.interval = v; intL.text = "Intervalo mínimo entre disparos: $v s" })

            r.put(text("Acciones al detectar", 15f, C.TEXT, true), 16)
            val kinds = ActKind.values().map { it.label }
            val macroNames = listOf("(sin macro)") + Store.macros.map { it.name }
            tr.actions.toList().forEach { a ->
                val c = card()
                c.put(spinner(kinds, a.kind.ordinal) { pos ->
                    if (a.kind.ordinal != pos) {
                        a.kind = ActKind.values()[pos]; Store.save()
                        window.decorView.post { render() }
                    }
                })
                when (a.kind) {
                    ActKind.TAP -> {
                        val row = hbox()
                        row.put(text("(${a.x}, ${a.y})", 13f), 0, 0, 1f)
                        row.put(btn("📍 Elegir") { pickPoint(a) }, 0, WRAP)
                        c.put(row, 8)
                    }
                    ActKind.MATCH -> c.put(text("Toca el centro del objeto detectado.", 12f, C.DIM), 8)
                    ActKind.MACRO -> {
                        val sel = Store.macros.indexOfFirst { it.id == a.macroId } + 1
                        c.put(spinner(macroNames, sel) { pos ->
                            a.macroId = if (pos == 0) "" else Store.macros[pos - 1].id
                        }, 8)
                    }
                }
                c.put(btn("Eliminar acción") { tr.actions.remove(a); Store.save(); render() }, 8)
                r.put(c, 8)
            }
            r.put(btn("+ Añadir acción") { tr.actions.add(TAction()); Store.save(); render() }, 8)

            val row = hbox()
            row.put(btn("Probar (3 s)") {
                toast("Prueba en 3 s: muestra en pantalla lo que quieres detectar")
                val app = applicationContext
                Handler(Looper.getMainLooper()).postDelayed({
                    Thread { app.toast(TriggerEngine.test(app, tr)) }.start()
                }, 3000)
            }, 0, 0, 1f)
            row.put(btn("Eliminar") {
                Store.triggers.remove(tr); Store.tplFile(tr.id).delete(); Store.save(); finish()
            }, 0, 0, 1f, 6)
            r.put(row, 16)
            r.put(btn("Listo", true) { Store.save(); finish() }, 8)
        }
    }
}
