package com.redmacro.space

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.LinearLayout

private const val WRAP = LinearLayout.LayoutParams.WRAP_CONTENT

class MacroListActivity : Activity() {
    override fun onCreate(b: Bundle?) { super.onCreate(b); Store.init(this) }
    override fun onResume() { super.onResume(); render() }

    private fun render() {
        screen("Macros") { r ->
            r.put(text("Secuencias de toques, pulsaciones, deslizamientos y esperas. Asígnalas a botones flotantes o disparadores.", 12f, C.DIM), 4)
            r.put(btn("+ Nuevo macro", true) {
                val m = Macro(name = "Macro ${Store.macros.size + 1}")
                Store.macros.add(m); Store.save()
                startActivity(Intent(this, MacroEditActivity::class.java).putExtra("id", m.id))
            }, 12)
            for (m in Store.macros.toList()) {
                val c = card()
                c.put(text(m.name, 16f, C.TEXT, true))
                c.put(text("${m.steps.size} pasos · repetir ${if (m.repeat == 0) "∞" else m.repeat.toString()}", 12f, C.DIM))
                val row = hbox()
                row.put(btn("▶ Probar (3 s)") {
                    toast("Se ejecutará en 3 s: abre tu juego o app")
                    val app = applicationContext
                    Handler(Looper.getMainLooper()).postDelayed({ MacroRunner.start(app, m) }, 3000)
                }, 0, 0, 1f)
                row.put(btn("■") { MacroRunner.stop(m.id) }, 0, WRAP, 0f, 6)
                row.put(btn("Editar") {
                    startActivity(Intent(this, MacroEditActivity::class.java).putExtra("id", m.id))
                }, 0, 0, 1f, 6)
                row.put(btn("✕") {
                    Store.macros.remove(m); Store.save(); render()
                }, 0, WRAP, 0f, 6)
                c.put(row, 8)
                r.put(c, 10)
            }
        }
    }
}

class MacroEditActivity : Activity() {
    private var m: Macro? = null

    override fun onCreate(b: Bundle?) { super.onCreate(b); Store.init(this) }

    override fun onResume() {
        super.onResume()
        m = Store.macro(intent.getStringExtra("id") ?: "")
        render()
    }

    override fun onNewIntent(i: Intent) { super.onNewIntent(i); setIntent(i) }
    override fun onPause() { super.onPause(); Store.save() }

    private fun render() {
        val mac = m ?: run { finish(); return }
        screen("Editar macro") { r ->
            r.put(field("Nombre", mac.name) { mac.name = it }, 10)
            val rep = hbox()
            rep.put(text("Repetir (0 = infinito)", 13f, C.DIM), 0, 0, 1f)
            rep.put(field("1", mac.repeat.toString(), true) { mac.repeat = it.toIntOrNull() ?: 1 }, 0, dp(80))
            r.put(rep, 10)
            r.put(text("Pasos", 15f, C.TEXT, true), 14)
            mac.steps.forEachIndexed { i, s -> r.put(stepCard(mac, i, s), 8) }

            val types = StepType.values()
            var i = 0
            while (i < types.size) {
                val row = hbox()
                for (k in 0..1) {
                    val t = types[i + k]
                    row.put(btn("+ ${t.label}") {
                        mac.steps.add(Step.default(t)); Store.save(); render()
                    }, 0, 0, 1f, if (k == 0) 0 else 6)
                }
                r.put(row, 8)
                i += 2
            }

            val run = hbox()
            run.put(btn("▶ Probar (3 s)", true) {
                toast("Se ejecutará en 3 s: abre tu juego o app")
                val app = applicationContext
                Handler(Looper.getMainLooper()).postDelayed({ MacroRunner.start(app, mac) }, 3000)
            }, 0, 0, 1f)
            run.put(btn("■ Detener") { MacroRunner.stop(mac.id) }, 0, 0, 1f, 6)
            r.put(run, 16)
            r.put(btn("Listo") { Store.save(); finish() }, 8)
        }
    }

    private fun stepCard(mac: Macro, i: Int, s: Step): View {
        val c = card()
        val head = hbox()
        head.put(text("${i + 1}. ${s.type.label}", 14f, C.RED, true), 0, 0, 1f)
        head.put(btn("↑") {
            if (i > 0) { val x = mac.steps.removeAt(i); mac.steps.add(i - 1, x); Store.save(); render() }
        }, 0, WRAP, 0f, 4)
        head.put(btn("↓") {
            if (i < mac.steps.size - 1) { val x = mac.steps.removeAt(i); mac.steps.add(i + 1, x); Store.save(); render() }
        }, 0, WRAP, 0f, 4)
        head.put(btn("✕") { mac.steps.removeAt(i); Store.save(); render() }, 0, WRAP, 0f, 4)
        c.put(head)

        fun num(label: String, v: Int, set: (Int) -> Unit): View {
            val col = vbox()
            col.put(text(label, 10f, C.DIM))
            col.put(field("0", v.toString(), true) { set(it.toIntOrNull() ?: 0) })
            return col
        }

        when (s.type) {
            StepType.TAP, StepType.LONG -> {
                val row = hbox()
                row.put(num("X", s.x) { s.x = it }, 0, 0, 1f)
                row.put(num("Y", s.y) { s.y = it }, 0, 0, 1f, 6)
                if (s.type == StepType.LONG) row.put(num("ms", s.ms.toInt()) { s.ms = it.toLong() }, 0, 0, 1f, 6)
                c.put(row, 6)
                c.put(btn("📍 Elegir en pantalla") { pick(s, false) }, 6)
            }
            StepType.SWIPE -> {
                val a = hbox()
                a.put(num("X inicio", s.x) { s.x = it }, 0, 0, 1f)
                a.put(num("Y inicio", s.y) { s.y = it }, 0, 0, 1f, 6)
                val b = hbox()
                b.put(num("X fin", s.x2) { s.x2 = it }, 0, 0, 1f)
                b.put(num("Y fin", s.y2) { s.y2 = it }, 0, 0, 1f, 6)
                b.put(num("ms", s.ms.toInt()) { s.ms = it.toLong() }, 0, 0, 1f, 6)
                c.put(a, 6); c.put(b, 6)
                c.put(btn("📍 Elegir inicio y fin") { pick(s, true) }, 6)
            }
            StepType.WAIT -> {
                c.put(num("Milisegundos", s.ms.toInt()) { s.ms = it.toLong() }, 6)
            }
        }
        return c
    }

    private fun pick(s: Step, swipe: Boolean) {
        val id = m?.id ?: return
        val app = applicationContext
        hideAndPick { p1 ->
            if (p1 == null) { bringBack(MacroEditActivity::class.java, id); return@hideAndPick }
            s.x = p1.x; s.y = p1.y
            if (swipe) {
                app.toast("Ahora toca el punto final")
                Picker.pickPoint(app) { p2 ->
                    if (p2 != null) { s.x2 = p2.x; s.y2 = p2.y }
                    Store.save()
                    app.bringBack(MacroEditActivity::class.java, id)
                }
            } else {
                Store.save()
                app.bringBack(MacroEditActivity::class.java, id)
            }
        }
    }
}
