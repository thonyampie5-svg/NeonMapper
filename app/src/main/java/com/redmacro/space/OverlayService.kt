package com.redmacro.space

import android.app.Activity
import android.app.ActivityManager
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.abs
import kotlin.math.min

/** Panel flotante estilo "Game Space": burbuja, panel con medidores y botones configurables. */
class OverlayService : Service() {
    companion object {
        @Volatile
        var instance: OverlayService? = null
    }

    private lateinit var wm: WindowManager
    private val main = Handler(Looper.getMainLooper())
    private var bubble: BubbleView? = null
    private var bubbleLp: WindowManager.LayoutParams? = null
    private var panel: View? = null
    private var panelBox: LinearLayout? = null
    private var page = 0
    private var diablo = false
    private var buttonsVisible = true
    private var editMode = false
    private val btnViews = LinkedHashMap<String, FloatButtonView>()
    private var cpuG: GaugeView? = null
    private var ramG: GaugeView? = null
    private var gpuG: GaugeView? = null
    private var info: TextView? = null

    private val ticker = object : Runnable {
        override fun run() {
            updateStats()
            main.postDelayed(this, 1000)
        }
    }

    override fun onBind(i: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        Store.init(this)
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        Notifs.startFg(this, 1, "Panel flotante activo")
        addBubble()
        refreshButtons()
        MacroRunner.onChange = { btnViews.values.forEach { it.invalidate() } }
    }

    override fun onStartCommand(i: Intent?, f: Int, s: Int): Int {
        if (i?.action == "stop") stopSelf()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        main.removeCallbacks(ticker)
        closePanel()
        btnViews.values.forEach { try { wm.removeView(it) } catch (_: Throwable) {} }
        btnViews.clear()
        bubble?.let { try { wm.removeView(it) } catch (_: Throwable) {} }
        TriggerEngine.stop()
        MacroRunner.stopAll()
        MacroRunner.onChange = null
        if (diablo) setDnd(false)
        instance = null
        super.onDestroy()
    }

    private fun params(w: Int, h: Int, flags: Int, x: Int = 0, y: Int = 0): WindowManager.LayoutParams {
        val lp = WindowManager.LayoutParams(
            w, h, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.TOP or Gravity.START
        lp.x = x
        lp.y = y
        return lp
    }

    // ------------------------------------------------------------ burbuja

    private fun addBubble() {
        val sz = dp(46)
        val v = BubbleView(this)
        val lp = params(sz, sz, WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            Store.sp.getInt("bx", dp(8)), Store.sp.getInt("by", dp(120)))
        bubbleLp = lp
        var dx = 0f
        var dy = 0f
        var ox = 0
        var oy = 0
        var moved = false
        v.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { dx = e.rawX; dy = e.rawY; ox = lp.x; oy = lp.y; moved = false; true }
                MotionEvent.ACTION_MOVE -> {
                    val mx = (e.rawX - dx).toInt()
                    val my = (e.rawY - dy).toInt()
                    if (abs(mx) > 10 || abs(my) > 10) moved = true
                    if (moved) { lp.x = ox + mx; lp.y = oy + my; wm.updateViewLayout(v, lp) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) togglePanel()
                    else Store.sp.edit().putInt("bx", lp.x).putInt("by", lp.y).apply()
                    true
                }
                else -> false
            }
        }
        wm.addView(v, lp)
        bubble = v
    }

    private fun setKeepAwake(on: Boolean) {
        val lp = bubbleLp ?: return
        val v = bubble ?: return
        lp.flags = if (on) lp.flags or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        else lp.flags and WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON.inv()
        wm.updateViewLayout(v, lp)
    }

    // ------------------------------------------------------------ botones configurables

    fun refreshButtons() {
        btnViews.values.forEach { try { wm.removeView(it) } catch (_: Throwable) {} }
        btnViews.clear()
        if (!buttonsVisible) return
        for (b in Store.buttons.toList()) {
            val sz = dp(b.size)
            val v = FloatButtonView(this, b)
            v.edit = editMode
            val lp = params(sz, sz, WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, b.x, b.y)
            var dx = 0f
            var dy = 0f
            var ox = 0
            var oy = 0
            var moved = false
            v.setOnTouchListener { _, e ->
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> { dx = e.rawX; dy = e.rawY; ox = lp.x; oy = lp.y; moved = false; true }
                    MotionEvent.ACTION_MOVE -> {
                        if (editMode) {
                            lp.x = ox + (e.rawX - dx).toInt()
                            lp.y = oy + (e.rawY - dy).toInt()
                            moved = true
                            wm.updateViewLayout(v, lp)
                        }
                        true
                    }
                    MotionEvent.ACTION_UP -> {
                        if (editMode) {
                            if (moved) { b.x = lp.x; b.y = lp.y; Store.save() }
                        } else click(b)
                        true
                    }
                    else -> false
                }
            }
            try { wm.addView(v, lp); btnViews[b.id] = v } catch (_: Throwable) {}
        }
    }

    private fun click(b: FloatBtn) {
        val m = Store.macro(b.macroId)
        if (m == null) { toast("Este botón no tiene macro asignado"); return }
        if (MacroRunner.isRunning(m.id)) MacroRunner.stop(m.id) else MacroRunner.start(this, m)
    }

    // ------------------------------------------------------------ panel

    private fun togglePanel() { if (panel != null) closePanel() else openPanel() }

    private fun openPanel() {
        if (panel != null) return
        val dm = resources.displayMetrics
        val scroll = MaxScroll(this, (dm.heightPixels * 0.94f).toInt())
        scroll.background = TechFrame(dp(16).toFloat())
        scroll.setPadding(dp(14), dp(12), dp(14), dp(12))
        scroll.isVerticalScrollBarEnabled = false
        val box = vbox()
        scroll.addView(box)
        panelBox = box
        panel = scroll
        page = 0
        val w = min(dp(330), (dm.widthPixels * 0.62f).toInt())
        wm.addView(scroll, params(w, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL, dp(60), dp(6)))
        renderPanel()
        main.post(ticker)
    }

    private fun closePanel() {
        main.removeCallbacks(ticker)
        panel?.let { try { wm.removeView(it) } catch (_: Throwable) {} }
        panel = null; panelBox = null
        cpuG = null; ramG = null; gpuG = null; info = null
    }

    private fun renderPanel() {
        val box = panelBox ?: return
        box.removeAllViews()
        if (page == 0) page0(box) else page1(box)
    }

    private fun tile(label: String, on: Boolean, click: () -> Unit): TextView {
        val v = TextView(this)
        v.text = label
        v.textSize = 12f
        v.gravity = Gravity.CENTER
        v.setTextColor(if (on) 0xFFFFFFFF.toInt() else C.TEXT)
        v.background = shape(if (on) C.RED_DARK else 0xFF1B1B22.toInt(), if (on) C.RED else C.EDGE, 10, 1)
        v.setPadding(dp(6), dp(12), dp(6), dp(12))
        v.setOnClickListener { click() }
        return v
    }

    private fun grid(box: LinearLayout, tiles: List<View>) {
        var i = 0
        while (i < tiles.size) {
            val r = hbox()
            r.put(tiles[i], 0, 0, 1f)
            if (i + 1 < tiles.size) r.put(tiles[i + 1], 0, 0, 1f, 6) else r.put(View(this), 0, 0, 1f, 6)
            box.put(r, 6)
            i += 2
        }
    }

    private fun page0(box: LinearLayout) {
        val head = hbox()
        head.put(text("RED MACRO SPACE", 15f, C.RED, true), 0, 0, 1f)
        val close = text("✕", 18f)
        close.setPadding(dp(10), 0, dp(4), 0)
        close.setOnClickListener { closePanel() }
        head.put(close, 0, LinearLayout.LayoutParams.WRAP_CONTENT)
        box.put(head)

        val cg = GaugeView(this, "CPU GHz", 78)
        val rg = GaugeView(this, "RAM", 78)
        val gg = GaugeView(this, "GPU", 78)
        cpuG = cg; ramG = rg; gpuG = gg
        val g = hbox()
        g.gravity = Gravity.CENTER
        g.put(cg, 0, LinearLayout.LayoutParams.WRAP_CONTENT)
        g.put(rg, 0, LinearLayout.LayoutParams.WRAP_CONTENT, 0f, 6)
        g.put(gg, 0, LinearLayout.LayoutParams.WRAP_CONTENT, 0f, 6)
        box.put(g, 6)
        val inf = text("", 11f, C.DIM)
        inf.gravity = Gravity.CENTER
        info = inf
        box.put(inf, 2)

        grid(box, listOf(
            tile("🔥 Modo Diablo", diablo) { toggleDiablo() },
            tile("🔕 Bloquear mensajes", dndOn()) { toggleDnd() },
            tile("🎯 Disparadores IA", TriggerEngine.active) { toggleTriggers() },
            tile("◉ Botones", buttonsVisible) { buttonsVisible = !buttonsVisible; refreshButtons(); renderPanel() },
            tile("✥ Editar botones", editMode) {
                editMode = !editMode
                btnViews.values.forEach { it.edit = editMode; it.invalidate() }
                renderPanel()
            },
            tile("⚙ Macros ▸", false) { page = 1; renderPanel() },
            tile("＋ Nuevo disparador", false) { newTrigger() },
            tile("⏹ Detener macros", false) { MacroRunner.stopAll() },
            tile("📷 Captura " + if (Capture.active) "ON" else "OFF", Capture.active) { requestCapture() },
            tile("Abrir app", false) { openApp() }
        ))
        updateStats()
    }

    private fun page1(box: LinearLayout) {
        val head = hbox()
        val back = text("‹ Volver", 14f, C.RED, true)
        back.setOnClickListener { page = 0; renderPanel() }
        head.put(back, 0, 0, 1f)
        box.put(head)
        box.put(text("Macros", 15f, C.TEXT, true), 6)
        if (Store.macros.isEmpty()) box.put(text("Aún no hay macros. Créalos en la app.", 12f, C.DIM), 6)
        for (m in Store.macros.toList()) {
            val run = MacroRunner.isRunning(m.id)
            val r = hbox()
            r.put(text(m.name, 13f), 0, 0, 1f)
            r.put(tile(if (run) "■ Parar" else "▶ Ejecutar", run) {
                if (MacroRunner.isRunning(m.id)) MacroRunner.stop(m.id) else MacroRunner.start(this, m)
                main.postDelayed({ if (page == 1) renderPanel() }, 250)
            }, 0, LinearLayout.LayoutParams.WRAP_CONTENT)
            box.put(r, 6)
        }
    }

    private fun updateStats() {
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
        gpuG?.let {
            val g = Stats.gpuPercent()
            if (g != null) { it.value = g / 100f; it.center = "$g%" } else { it.value = 0f; it.center = "N/D" }
            it.invalidate()
        }
        val b = Stats.battery(this)
        info?.text = "BAT ${b.first}% · ${String.format("%.1f", b.second)}°C"
    }

    // ------------------------------------------------------------ acciones del panel

    private fun nm() = getSystemService(NotificationManager::class.java)

    private fun dndOn(): Boolean {
        val f = nm().currentInterruptionFilter
        return f != NotificationManager.INTERRUPTION_FILTER_ALL && f != NotificationManager.INTERRUPTION_FILTER_UNKNOWN
    }

    private fun setDnd(on: Boolean): Boolean {
        if (!nm().isNotificationPolicyAccessGranted) {
            toast("Concede acceso a «No molestar» a Red Macro Space")
            startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return false
        }
        nm().setInterruptionFilter(
            if (on) NotificationManager.INTERRUPTION_FILTER_ALARMS else NotificationManager.INTERRUPTION_FILTER_ALL
        )
        return true
    }

    private fun toggleDnd() {
        setDnd(!dndOn())
        main.postDelayed({ renderPanel() }, 300)
    }

    private fun toggleDiablo() {
        diablo = !diablo
        setKeepAwake(diablo)
        if (diablo) {
            cleanRam()
            if (nm().isNotificationPolicyAccessGranted) setDnd(true)
            toast("Modo Diablo: pantalla activa, limpieza de RAM y mensajes bloqueados")
        } else {
            if (nm().isNotificationPolicyAccessGranted) setDnd(false)
        }
        renderPanel()
    }

    private fun cleanRam() {
        val am = getSystemService(ActivityManager::class.java)
        for (ai in packageManager.getInstalledApplications(0)) {
            if (ai.packageName != packageName && (ai.flags and ApplicationInfo.FLAG_SYSTEM) == 0) {
                try { am.killBackgroundProcesses(ai.packageName) } catch (_: Throwable) {}
            }
        }
    }

    private fun toggleTriggers() {
        if (TriggerEngine.active) {
            TriggerEngine.stop()
        } else if (!Capture.active) {
            toast("Primero activa la captura de pantalla")
            requestCapture()
        } else if (Store.triggers.isEmpty()) {
            toast("Crea un disparador primero")
        } else {
            TriggerEngine.start(this)
        }
        renderPanel()
    }

    private fun requestCapture() {
        startActivity(Intent(this, CaptureRequestActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun openApp() {
        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun newTrigger() {
        if (!Capture.active) { toast("Primero activa la captura de pantalla"); requestCapture(); return }
        closePanel()
        main.postDelayed({
            TriggerFlow.create(this) { t ->
                if (t != null) {
                    startActivity(Intent(this, TriggerEditActivity::class.java).putExtra("id", t.id)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }
        }, 350)
    }
}

// ---------------------------------------------------------------- Captura de pantalla (MediaProjection)

class CaptureService : Service() {
    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, f: Int, s: Int): Int {
        if (i?.action == "stop") {
            Capture.release()
            stopForeground(true)
            stopSelf()
            return START_NOT_STICKY
        }
        val type = if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION else 0
        Notifs.startFg(this, 2, "Captura de pantalla activa", type)
        @Suppress("DEPRECATION")
        val data = i?.getParcelableExtra<Intent>("data")
        val code = i?.getIntExtra("code", 0) ?: 0
        if (data != null) {
            val mp = (getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager).getMediaProjection(code, data)
            mp.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() {
                    Capture.release()
                    stopSelf()
                }
            }, Handler(Looper.getMainLooper()))
            Capture.attach(this, mp)
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        Capture.release()
        super.onDestroy()
    }
}

class CaptureRequestActivity : Activity() {
    override fun onCreate(b: android.os.Bundle?) {
        super.onCreate(b)
        val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        startActivityForResult(mpm.createScreenCaptureIntent(), 1)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(rc: Int, res: Int, data: Intent?) {
        super.onActivityResult(rc, res, data)
        if (rc == 1 && res == RESULT_OK && data != null) {
            startForegroundService(Intent(this, CaptureService::class.java).putExtra("code", res).putExtra("data", data))
        }
        finish()
    }
}
