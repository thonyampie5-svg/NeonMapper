package com.redmacro.space

import android.app.Activity
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout

class ButtonsActivity : Activity() {
    override fun onCreate(b: Bundle?) { super.onCreate(b); Store.init(this) }
    override fun onResume() { super.onResume(); render() }
    override fun onPause() { super.onPause(); changed() }

    private fun changed() {
        Store.save()
        OverlayService.instance?.refreshButtons()
    }

    private fun render() {
        screen("Botones flotantes") { r ->
            r.put(text("Cada botón ejecuta un macro al tocarlo (y lo detiene si ya está en marcha). Para moverlos: panel flotante → «Editar botones» y arrástralos.", 12f, C.DIM), 4)
            r.put(btn("+ Nuevo botón", true) {
                val n = Store.buttons.size
                Store.buttons.add(FloatBtn(name = "B${n + 1}", x = dp(120) + n * dp(12), y = dp(120) + n * dp(12)))
                changed(); render()
            }, 12)
            if (OverlayService.instance == null) {
                r.put(text("Inicia el panel flotante desde la pantalla principal para ver los botones.", 12f, C.DIM), 8)
            }
            val macroNames = listOf("(sin macro)") + Store.macros.map { it.name }
            for (b in Store.buttons.toList()) {
                val c = card()
                c.put(field("Nombre (máx. 4 letras visibles)", b.name) { b.name = it })
                val sel = Store.macros.indexOfFirst { it.id == b.macroId } + 1
                c.put(spinner(macroNames, sel) { pos ->
                    b.macroId = if (pos == 0) "" else Store.macros[pos - 1].id
                }, 8)
                val lbl = text("Tamaño: ${b.size} dp", 12f, C.DIM)
                c.put(lbl, 8)
                c.put(slider(36, 96, b.size) { v -> b.size = v; lbl.text = "Tamaño: $v dp" })
                val sw = hbox()
                for (col in C.SWATCHES) {
                    val dot = View(this)
                    dot.minimumHeight = dp(32)
                    dot.background = shape(col, if (col == b.color) 0xFFFFFFFF.toInt() else 0, 20, 2)
                    dot.setOnClickListener { b.color = col; changed(); render() }
                    sw.put(dot, 0, dp(32), 0f, 8)
                }
                c.put(sw, 8)
                val row = hbox()
                row.put(btn("Aplicar") { changed() }, 0, 0, 1f)
                row.put(btn("Eliminar") { Store.buttons.remove(b); changed(); render() }, 0, 0, 1f, 6)
                c.put(row, 10)
                r.put(c, 10)
            }
        }
    }
}
