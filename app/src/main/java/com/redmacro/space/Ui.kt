package com.redmacro.space

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Point
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast

object C {
    val BG = 0xFF0A0A0D.toInt()
    val BG2 = 0xFF111116.toInt()
    val PANEL = 0xFF16161C.toInt()
    val EDGE = 0xFF2C2C36.toInt()
    val RED = 0xFFFF1E2D.toInt()
    val RED_DARK = 0xFF6E0C16.toInt()
    val TEXT = 0xFFEDEDED.toInt()
    val DIM = 0xFF8A8A94.toInt()
    val GREEN = 0xFF2EE66B.toInt()
    val SWATCHES = intArrayOf(
        0xFFFF1E2D.toInt(), 0xFFFF8A00.toInt(), 0xFFFFD60A.toInt(),
        0xFF2EE66B.toInt(), 0xFF22C3FF.toInt(), 0xFFB04DFF.toInt()
    )
}

fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density + 0.5f).toInt()

fun Context.toast(s: String) {
    val app = applicationContext
    Handler(Looper.getMainLooper()).post { Toast.makeText(app, s, Toast.LENGTH_SHORT).show() }
}

fun Context.shape(fill: Int, stroke: Int = 0, r: Int = 12, sw: Int = 1): GradientDrawable {
    val g = GradientDrawable()
    g.setColor(fill)
    g.cornerRadius = dp(r).toFloat()
    if (stroke != 0) g.setStroke(dp(sw), stroke)
    return g
}

fun Context.text(t: String, sp: Float = 14f, color: Int = C.TEXT, bold: Boolean = false): TextView {
    val v = TextView(this)
    v.text = t
    v.textSize = sp
    v.setTextColor(color)
    if (bold) v.setTypeface(v.typeface, Typeface.BOLD)
    return v
}

fun Context.btn(t: String, filled: Boolean = false, onClick: () -> Unit): TextView {
    val v = TextView(this)
    v.text = t
    v.textSize = 13f
    v.gravity = Gravity.CENTER
    v.setTextColor(if (filled) 0xFFFFFFFF.toInt() else C.RED)
    v.setPadding(dp(12), dp(10), dp(12), dp(10))
    v.background = shape(if (filled) C.RED_DARK else C.PANEL, C.RED, 10, 1)
    v.setOnClickListener { onClick() }
    return v
}

fun Context.vbox(): LinearLayout {
    val l = LinearLayout(this)
    l.orientation = LinearLayout.VERTICAL
    return l
}

fun Context.hbox(): LinearLayout {
    val l = LinearLayout(this)
    l.orientation = LinearLayout.HORIZONTAL
    l.gravity = Gravity.CENTER_VERTICAL
    return l
}

fun Context.card(): LinearLayout {
    val l = vbox()
    l.background = shape(C.PANEL, C.EDGE, 14, 1)
    l.setPadding(dp(14), dp(12), dp(14), dp(12))
    return l
}

fun LinearLayout.put(
    v: View, top: Int = 0, w: Int = LinearLayout.LayoutParams.MATCH_PARENT,
    weight: Float = 0f, left: Int = 0
): LinearLayout {
    val lp = LinearLayout.LayoutParams(w, LinearLayout.LayoutParams.WRAP_CONTENT, weight)
    lp.topMargin = context.dp(top)
    lp.leftMargin = context.dp(left)
    addView(v, lp)
    return this
}

fun Context.field(hint: String, value: String, number: Boolean = false, onChange: (String) -> Unit): EditText {
    val e = EditText(this)
    e.setText(value)
    e.hint = hint
    e.setTextColor(C.TEXT)
    e.setHintTextColor(C.DIM)
    e.textSize = 14f
    e.background = shape(C.BG2, C.EDGE, 8, 1)
    e.setPadding(dp(10), dp(8), dp(10), dp(8))
    e.setSingleLine()
    if (number) e.inputType = InputType.TYPE_CLASS_NUMBER
    e.addTextChangedListener(object : TextWatcher {
        override fun afterTextChanged(s: Editable?) { onChange(s.toString()) }
        override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
    })
    return e
}

fun Context.slider(lo: Int, hi: Int, v: Int, onChange: (Int) -> Unit): SeekBar {
    val s = SeekBar(this)
    s.max = hi - lo
    s.progress = v - lo
    s.progressTintList = ColorStateList.valueOf(C.RED)
    s.thumbTintList = ColorStateList.valueOf(C.RED)
    s.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) { onChange(p + lo) }
        override fun onStartTrackingTouch(sb: SeekBar?) {}
        override fun onStopTrackingTouch(sb: SeekBar?) {}
    })
    return s
}

fun Context.spinner(items: List<String>, sel: Int, onSel: (Int) -> Unit): Spinner {
    val sp = Spinner(this)
    sp.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, items)
    sp.setSelection(sel.coerceIn(0, (items.size - 1).coerceAtLeast(0)))
    sp.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
        override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) { onSel(pos) }
        override fun onNothingSelected(p: AdapterView<*>?) {}
    }
    return sp
}

fun Activity.screen(title: String, build: (LinearLayout) -> Unit) {
    val root = vbox()
    root.setPadding(dp(16), dp(16), dp(16), dp(28))
    root.put(text(title, 22f, C.RED, true))
    build(root)
    val sv = ScrollView(this)
    sv.setBackgroundColor(C.BG)
    sv.isFillViewport = true
    sv.addView(root)
    setContentView(sv)
    window.statusBarColor = C.BG
    window.navigationBarColor = C.BG
}

/** Vuelve a traer una pantalla de la app (tras elegir coordenadas sobre otra app). */
fun Context.bringBack(cls: Class<*>, id: String = "") {
    val app = applicationContext
    val i = Intent(app, cls).putExtra("id", id)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    app.startActivity(i)
}

/** Oculta la app y muestra el selector de punto sobre lo que haya detrás (p. ej. el juego). */
fun Activity.hideAndPick(cb: (Point?) -> Unit) {
    val app = applicationContext
    moveTaskToBack(true)
    Handler(Looper.getMainLooper()).postDelayed({ Picker.pickPoint(app, cb) }, 700)
}
