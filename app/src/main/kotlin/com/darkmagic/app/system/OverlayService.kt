package com.darkmagic.app.system

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.darkmagic.app.MainActivity
import com.darkmagic.app.R
import com.darkmagic.app.data.Store
import com.darkmagic.core.Metrics
import com.darkmagic.core.TapPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

val CrosshairNames = listOf("Desactivada", "Punto", "Cruz", "Cruz abierta", "Círculo", "Hexágono", "Chevron")
val CrosshairColors = listOf(0xFFFF1F3D, 0xFF39FF14, 0xFF00E5FF, 0xFFFFFFFF, 0xFFFFE600, 0xFFFF00E5).map { it.toInt() }
val CrosshairColorNames = listOf("Rojo", "Verde", "Cian", "Blanco", "Amarillo", "Magenta")

/** Dibuja la mira. No recibe toques ni lee lo que hay debajo. */
class CrosshairView(context: Context, private val style: Int, color: Int) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        strokeCap = Paint.Cap.ROUND
        setShadowLayer(4f, 0f, 0f, Color.BLACK)
    }

    override fun onDraw(canvas: Canvas) {
        val c = width / 2f
        val r = width * 0.42f
        paint.strokeWidth = (width * 0.045f).coerceAtLeast(2f)
        paint.style = Paint.Style.STROKE
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) = canvas.drawLine(c + x1, c + y1, c + x2, c + y2, paint)
        fun dot(size: Float) {
            paint.style = Paint.Style.FILL
            canvas.drawCircle(c, c, size, paint)
            paint.style = Paint.Style.STROKE
        }
        when (style) {
            1 -> dot(width * 0.09f)
            2 -> { line(-r, 0f, r, 0f); line(0f, -r, 0f, r) }
            3 -> {
                val g = r * 0.35f
                line(-r, 0f, -g, 0f); line(g, 0f, r, 0f); line(0f, -r, 0f, -g); line(0f, g, 0f, r); dot(width * 0.035f)
            }
            4 -> { canvas.drawCircle(c, c, r * 0.8f, paint); dot(width * 0.05f) }
            5 -> {
                val h = r * 0.87f
                line(r, 0f, r / 2, h); line(r / 2, h, -r / 2, h); line(-r / 2, h, -r, 0f)
                line(-r, 0f, -r / 2, -h); line(-r / 2, -h, r / 2, -h); line(r / 2, -h, r, 0f); dot(width * 0.04f)
            }
            6 -> { line(-r * 0.7f, r * 0.55f, 0f, 0f); line(0f, 0f, r * 0.7f, r * 0.55f) }
        }
    }
}

/** Menú flotante. Vive solo mientras el usuario lo mantiene activo y muestra una notificación. */
class OverlayService : Service() {
    private lateinit var windows: WindowManager
    private lateinit var store: Store
    private val scope: CoroutineScope = MainScope()
    private var bubble: TextView? = null
    private var panel: View? = null
    private var crosshair: View? = null
    private var recorder: View? = null
    private var macro: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windows = getSystemService(WindowManager::class.java)
        store = Store(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == STOP || !allowed(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        showNotification()
        if (bubble == null) addBubble()
        drawCrosshair()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        listOf(bubble, panel, crosshair, recorder).forEach(::remove)
        super.onDestroy()
    }

    private fun showNotification() {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel("overlay", "Menú flotante", NotificationManager.IMPORTANCE_LOW),
        )
        val open = PendingIntent.getActivity(this, 1, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getService(
            this, 2, Intent(this, OverlayService::class.java).setAction(STOP), PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = Notification.Builder(this, "overlay")
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle("Dark Magic: menú flotante activo")
            .setContentIntent(open)
            .addAction(Notification.Action.Builder(null, "Cerrar menú", stop).build())
            .build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(5, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(5, notification)
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).roundToInt()

    private fun params(width: Int, height: Int, extraFlags: Int = 0) = WindowManager.LayoutParams(
        width, height, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or extraFlags, PixelFormat.TRANSLUCENT,
    ).apply {
        if (Build.VERSION.SDK_INT >= 28) {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
    }

    private fun remove(view: View?) {
        if (view != null && view.isAttachedToWindow) runCatching { windows.removeView(view) }
    }

    private fun background(fill: Int) = GradientDrawable().apply {
        setColor(fill)
        cornerRadius = dp(14).toFloat()
        setStroke(dp(2), 0xFFFF1F3D.toInt())
    }

    private fun label(text: String, action: (() -> Unit)? = null) = TextView(this).apply {
        this.text = text
        setTextColor(Color.WHITE)
        textSize = 13f
        setPadding(dp(14), dp(9), dp(14), dp(9))
        if (action != null) {
            background = background(0xFF1B1216.toInt())
            setOnClickListener { action() }
        }
    }

    private fun addBubble() {
        val view = label("DM").apply {
            gravity = Gravity.CENTER
            background = background(0xDD0A0A0D.toInt())
        }
        val layout = params(dp(48), dp(48)).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 0
            y = dp(120)
        }
        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        var moved = false
        view.setOnTouchListener { v, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX; downY = event.rawY; startX = layout.x; startY = layout.y; moved = false
                }
                MotionEvent.ACTION_MOVE -> {
                    val x = event.rawX - downX
                    val y = event.rawY - downY
                    if (abs(x) + abs(y) > dp(8)) moved = true
                    if (moved) {
                        layout.x = startX + x.roundToInt()
                        layout.y = startY + y.roundToInt()
                        windows.updateViewLayout(v, layout)
                    }
                }
                MotionEvent.ACTION_UP -> if (!moved) {
                    v.performClick()
                    when {
                        macro?.isActive == true -> stopMacro()
                        panel == null -> openPanel()
                        else -> closePanel()
                    }
                }
            }
            true
        }
        windows.addView(view, layout)
        bubble = view
    }

    private fun openPanel() {
        closePanel()
        val list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(10), dp(10), dp(10))
        }
        fun add(view: View) = list.addView(
            view,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                .apply { bottomMargin = dp(6) },
        )
        val ram = SystemReaders.ram(this)
        val battery = SystemReaders.battery(this)
        add(label("DARK MAGIC\nRAM libre ${Metrics.formatBytes(ram.available)}\nBatería ${battery.percent ?: "?"}% · ${battery.temperature ?: "?"} °C"))
        add(label("Mira: ${CrosshairNames[store.crosshair.coerceIn(0, CrosshairNames.lastIndex)]}") {
            store.crosshair = (store.crosshair + 1) % CrosshairNames.size
            drawCrosshair(); openPanel()
        })
        add(label("Color: ${CrosshairColorNames[store.crosshairColor.coerceIn(0, CrosshairColors.lastIndex)]}") {
            store.crosshairColor = (store.crosshairColor + 1) % CrosshairColors.size
            drawCrosshair(); openPanel()
        })
        add(label("Tamaño +") { store.crosshairSize += 8; drawCrosshair() })
        add(label("Tamaño −") { store.crosshairSize -= 8; drawCrosshair() })
        add(label("◀ Mira X") { store.crosshairX -= 4; drawCrosshair() })
        add(label("Mira X ▶") { store.crosshairX += 4; drawCrosshair() })
        add(label("▲ Mira Y") { store.crosshairY -= 4; drawCrosshair() })
        add(label("Mira Y ▼") { store.crosshairY += 4; drawCrosshair() })
        add(label("● Grabar puntos de macro") { closePanel(); recordMacro() })
        add(label("▶ Ejecutar macro (${store.macro.size} puntos)") { closePanel(); playMacro() })
        add(label("Color normal") { shell { Shell.setSaturation(this@OverlayService, 100) } })
        add(label("Color suave 60%") { shell { Shell.setSaturation(this@OverlayService, 60) } })
        add(label("Blanco y negro") { shell { Shell.setSaturation(this@OverlayService, 0) } })
        add(label("Restaurar pantalla") { shell { store.restoreDisplay(this@OverlayService) } })
        add(label("Ocultar panel") { closePanel() })
        add(label("Cerrar menú flotante") { stopSelf() })
        val scroll = ScrollView(this).apply {
            background = background(0xEE0A0A0D.toInt())
            addView(list)
        }
        val height = (resources.displayMetrics.heightPixels * 0.75f).roundToInt()
        windows.addView(scroll, params(dp(230), height).apply { gravity = Gravity.CENTER_VERTICAL or Gravity.END })
        panel = scroll
    }

    private fun closePanel() {
        remove(panel)
        panel = null
    }

    private fun shell(block: suspend () -> ShellResult) {
        scope.launch {
            val result = block()
            if (!result.ok) Actions.toast(this@OverlayService, result.output)
        }
    }

    private fun drawCrosshair() {
        remove(crosshair)
        crosshair = null
        if (store.crosshair == 0) return
        val view = CrosshairView(this, store.crosshair, CrosshairColors[store.crosshairColor.coerceIn(0, CrosshairColors.lastIndex)])
        view.setLayerType(View.LAYER_TYPE_SOFTWARE, null)
        val size = dp(store.crosshairSize)
        val flags = WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        windows.addView(view, params(size, size, flags).apply {
            gravity = Gravity.CENTER
            x = store.crosshairX
            y = store.crosshairY
            // Android 12+ solo deja pasar los toques si la ventana no supera 0.8 de opacidad.
            alpha = 0.8f
        })
        crosshair = view
    }

    /** Capa a pantalla completa que anota dónde toca el usuario. */
    private fun recordMacro() {
        stopMacro()
        remove(recorder)
        val points = mutableListOf<TapPoint>()
        val hint = label("Toca los puntos en orden (máx. 20).\nToca la franja superior para guardar.").apply {
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(16), dp(36), dp(16), dp(16))
            setBackgroundColor(0x66000000)
        }
        hint.setOnTouchListener { v, event ->
            if (event.action == MotionEvent.ACTION_DOWN) {
                if (event.rawY < dp(110)) {
                    if (points.isNotEmpty()) store.macro = points
                    Actions.toast(this, if (points.isEmpty()) "Sin cambios" else "Macro guardada: ${points.size} puntos")
                    v.performClick()
                    remove(v)
                    recorder = null
                } else if (points.size < 20) {
                    points.add(TapPoint(event.rawX.roundToInt(), event.rawY.roundToInt()))
                    (v as TextView).text = "Puntos: ${points.size}\nToca la franja superior para guardar."
                }
            }
            true
        }
        val full = WindowManager.LayoutParams.MATCH_PARENT
        windows.addView(
            hint,
            params(full, full, WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS),
        )
        recorder = hint
    }

    private fun playMacro() {
        val points = store.macro
        if (points.isEmpty()) return Actions.toast(this, "Primero graba los puntos")
        if (!Shell.ready()) return Actions.toast(this, "Las macros necesitan Shizuku: ${Shell.status()}")
        stopMacro()
        bubble?.text = "■"
        macro = scope.launch {
            try {
                repeat(store.macroRepeats) {
                    for (point in points) {
                        if (!Shell.tap(this@OverlayService, point.x, point.y).ok) return@launch
                        delay(store.macroDelay.toLong())
                    }
                }
            } finally {
                bubble?.text = "DM"
            }
        }
    }

    private fun stopMacro() {
        macro?.cancel()
        macro = null
        bubble?.text = "DM"
    }

    companion object {
        private const val STOP = "com.darkmagic.app.STOP_OVERLAY"

        fun allowed(context: Context) = Settings.canDrawOverlays(context)

        fun requestPermission(context: Context) =
            Actions.openSettings(context, Settings.ACTION_MANAGE_OVERLAY_PERMISSION, ownPackage = true)

        fun start(context: Context): Boolean {
            if (!allowed(context)) return false
            return runCatching { context.startForegroundService(Intent(context, OverlayService::class.java)) }.isSuccess
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, OverlayService::class.java))
        }
    }
}
