package com.redmacro.space

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Path
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.app.ActivityManager
import android.util.DisplayMetrics
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.math.abs

// ---------------------------------------------------------------- Accesibilidad

class AutoService : AccessibilityService() {
    companion object {
        @Volatile
        var inst: AutoService? = null
    }

    override fun onServiceConnected() { inst = this }
    override fun onUnbind(intent: Intent?): Boolean { inst = null; return super.onUnbind(intent) }
    override fun onDestroy() { inst = null; super.onDestroy() }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    fun tap(x: Int, y: Int, ms: Long = 50): Boolean =
        gesture(Path().apply { moveTo(x.toFloat(), y.toFloat()) }, ms)

    fun swipe(x1: Int, y1: Int, x2: Int, y2: Int, ms: Long): Boolean =
        gesture(Path().apply { moveTo(x1.toFloat(), y1.toFloat()); lineTo(x2.toFloat(), y2.toFloat()) }, ms)

    /** Bloqueante: llamar solo desde hilos secundarios. */
    fun gesture(p: Path, dur: Long): Boolean {
        val latch = CountDownLatch(1)
        var ok = false
        val g = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(p, 0, dur.coerceAtLeast(1))).build()
        val posted = dispatchGesture(g, object : GestureResultCallback() {
            override fun onCompleted(d: GestureDescription?) { ok = true; latch.countDown() }
            override fun onCancelled(d: GestureDescription?) { latch.countDown() }
        }, null)
        if (!posted) return false
        latch.await(dur + 3000, TimeUnit.MILLISECONDS)
        return ok
    }
}

// ---------------------------------------------------------------- Macros

object MacroRunner {
    private val threads = ConcurrentHashMap<String, Thread>()
    @Volatile
    var onChange: (() -> Unit)? = null

    fun isRunning(id: String) = threads.containsKey(id)

    private fun post() {
        Handler(Looper.getMainLooper()).post { onChange?.invoke() }
    }

    fun start(ctx: Context, m: Macro) {
        if (isRunning(m.id)) return
        if (AutoService.inst == null) {
            ctx.toast("Activa el servicio de accesibilidad de Red Macro Space"); return
        }
        val t = Thread {
            try {
                var n = 0
                while (!Thread.currentThread().isInterrupted && (m.repeat == 0 || n < m.repeat)) {
                    if (m.steps.isEmpty()) break
                    for (s in m.steps.toList()) {
                        if (Thread.currentThread().isInterrupted) break
                        runStep(s)
                    }
                    n++
                }
            } catch (_: InterruptedException) {
            } finally {
                threads.remove(m.id)
                post()
            }
        }
        t.isDaemon = true
        threads[m.id] = t
        t.start()
        post()
    }

    private fun runStep(s: Step) {
        val a = AutoService.inst
        when (s.type) {
            StepType.TAP -> a?.tap(s.x, s.y, 50)
            StepType.LONG -> a?.tap(s.x, s.y, s.ms)
            StepType.SWIPE -> a?.swipe(s.x, s.y, s.x2, s.y2, s.ms)
            StepType.WAIT -> Thread.sleep(s.ms.coerceAtLeast(1))
        }
    }

    fun stop(id: String) { threads[id]?.interrupt() }
    fun stopAll() { threads.values.forEach { it.interrupt() } }
}

// ---------------------------------------------------------------- Captura de pantalla

object Capture {
    @Volatile
    var projection: MediaProjection? = null
    private var reader: ImageReader? = null
    private var vd: VirtualDisplay? = null
    private var held: Image? = null
    private var w = 0
    private var h = 0
    val active: Boolean get() = projection != null

    class Gray(val w: Int, val h: Int, val scale: Int, val d: ByteArray)

    @Synchronized
    fun attach(ctx: Context, p: MediaProjection) {
        projection = p
        ensure(ctx)
    }

    @Synchronized
    fun release() {
        try { held?.close() } catch (_: Throwable) {}
        held = null
        try { vd?.release() } catch (_: Throwable) {}
        try { reader?.close() } catch (_: Throwable) {}
        vd = null; reader = null; w = 0; h = 0
        val p = projection
        projection = null
        try { p?.stop() } catch (_: Throwable) {}
        TriggerEngine.stop()
    }

    @Synchronized
    private fun ensure(ctx: Context): Boolean {
        val p = projection ?: return false
        val dm = DisplayMetrics()
        ctx.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY).getRealMetrics(dm)
        if (reader != null && dm.widthPixels == w && dm.heightPixels == h) return true
        try { held?.close() } catch (_: Throwable) {}
        held = null
        try { vd?.release() } catch (_: Throwable) {}
        try { reader?.close() } catch (_: Throwable) {}
        w = dm.widthPixels; h = dm.heightPixels
        val r = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 3)
        reader = r
        vd = p.createVirtualDisplay(
            "rm", w, h, dm.densityDpi, DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            r.surface, null, null
        )
        return true
    }

    private fun frame(): Image? {
        val r = reader ?: return held
        val n = try { r.acquireLatestImage() } catch (_: Throwable) { null }
        if (n != null) {
            try { held?.close() } catch (_: Throwable) {}
            held = n
        }
        return held
    }

    @Synchronized
    fun grabGray(ctx: Context, scale: Int): Gray? {
        if (!ensure(ctx)) return null
        val img = frame() ?: return null
        val pl = img.planes[0]
        val buf = pl.buffer
        val rs = pl.rowStride
        val ps = pl.pixelStride
        val gw = img.width / scale
        val gh = img.height / scale
        val out = ByteArray(gw * gh)
        val area = scale * scale
        for (yy in 0 until gh) {
            for (xx in 0 until gw) {
                var sum = 0
                for (dy in 0 until scale) {
                    var o = (yy * scale + dy) * rs + xx * scale * ps
                    for (dx in 0 until scale) {
                        val r = buf.get(o).toInt() and 255
                        val g = buf.get(o + 1).toInt() and 255
                        val b = buf.get(o + 2).toInt() and 255
                        sum += r * 30 + g * 59 + b * 11
                        o += ps
                    }
                }
                out[yy * gw + xx] = (sum / (area * 100)).toByte()
            }
        }
        return Gray(gw, gh, scale, out)
    }

    /** Captura completa de pantalla (espera hasta 1 s al primer fotograma). */
    fun screenshot(ctx: Context): Bitmap? {
        for (i in 0 until 20) {
            synchronized(this) {
                if (!ensure(ctx)) return null
                val img = frame()
                if (img != null) {
                    val pl = img.planes[0]
                    val bw = pl.rowStride / pl.pixelStride
                    val bmp = Bitmap.createBitmap(bw, img.height, Bitmap.Config.ARGB_8888)
                    pl.buffer.position(0)
                    bmp.copyPixelsFromBuffer(pl.buffer)
                    if (bw == img.width) return bmp
                    val out = Bitmap.createBitmap(bmp, 0, 0, img.width, img.height)
                    bmp.recycle()
                    return out
                }
            }
            Thread.sleep(50)
        }
        return null
    }
}

// ---------------------------------------------------------------- Coincidencia de imagen

object Matcher {
    class Match(val x: Int, val y: Int, val score: Float)

    fun grayOf(bm: Bitmap, scale: Int): Capture.Gray {
        val gw = (bm.width / scale).coerceAtLeast(1)
        val gh = (bm.height / scale).coerceAtLeast(1)
        val px = IntArray(bm.width * bm.height)
        bm.getPixels(px, 0, bm.width, 0, 0, bm.width, bm.height)
        val out = ByteArray(gw * gh)
        for (yy in 0 until gh) for (xx in 0 until gw) {
            var sum = 0
            var n = 0
            for (dy in 0 until scale) for (dx in 0 until scale) {
                val sx = xx * scale + dx
                val sy = yy * scale + dy
                if (sx < bm.width && sy < bm.height) {
                    val c = px[sy * bm.width + sx]
                    sum += ((c shr 16) and 255) * 30 + ((c shr 8) and 255) * 59 + (c and 255) * 11
                    n++
                }
            }
            out[yy * gw + xx] = (sum / (n.coerceAtLeast(1) * 100)).toByte()
        }
        return Capture.Gray(gw, gh, scale, out)
    }

    /** Mejor coincidencia por suma de diferencias absolutas (esquina superior izquierda en px reales). */
    fun find(s: Capture.Gray, t: Capture.Gray): Match? {
        if (t.w > s.w || t.h > s.h) return null
        var best = Long.MAX_VALUE
        var bx = 0
        var by = 0
        val sd = s.d
        val td = t.d
        for (y in 0..(s.h - t.h)) {
            for (x in 0..(s.w - t.w)) {
                var sad = 0L
                var ty = 0
                while (ty < t.h) {
                    val so = (y + ty) * s.w + x
                    val to = ty * t.w
                    var tx = 0
                    while (tx < t.w) {
                        sad += abs((sd[so + tx].toInt() and 255) - (td[to + tx].toInt() and 255))
                        tx++
                    }
                    if (sad >= best) break
                    ty++
                }
                if (ty == t.h && sad < best) { best = sad; bx = x; by = y }
            }
        }
        val mean = best.toFloat() / (t.w * t.h)
        return Match(bx * s.scale, by * s.scale, 100f - 100f * mean / 255f)
    }
}

// ---------------------------------------------------------------- Disparadores IA

object TriggerEngine {
    private const val SCALE = 3
    @Volatile
    var active = false
    private var thread: Thread? = null
    private val cache = HashMap<String, Pair<Long, Capture.Gray>>()
    private val last = HashMap<String, Long>()

    fun start(ctx: Context) {
        if (active) return
        active = true
        val app = ctx.applicationContext
        thread = Thread {
            while (active) {
                try { scan(app) } catch (e: InterruptedException) { break } catch (_: Throwable) {}
                try { Thread.sleep(300) } catch (e: InterruptedException) { break }
            }
        }.also { it.isDaemon = true; it.start() }
    }

    fun stop() {
        active = false
        thread?.interrupt()
        thread = null
    }

    private fun tpl(t: Trigger): Capture.Gray? {
        val f = Store.tplFile(t.id)
        if (!f.exists()) return null
        val c = cache[t.id]
        if (c != null && c.first == f.lastModified()) return c.second
        val bm = BitmapFactory.decodeFile(f.path) ?: return null
        val g = Matcher.grayOf(bm, SCALE)
        bm.recycle()
        cache[t.id] = Pair(f.lastModified(), g)
        return g
    }

    private fun scan(ctx: Context) {
        val now = SystemClock.elapsedRealtime()
        val due = Store.triggers.filter { it.enabled && now - (last[it.id] ?: 0L) >= it.interval * 1000L }
        if (due.isEmpty()) return
        val scr = Capture.grabGray(ctx, SCALE) ?: return
        for (t in due) {
            val tg = tpl(t) ?: continue
            val m = Matcher.find(scr, tg) ?: continue
            if (m.score >= t.accuracy) {
                last[t.id] = now
                fire(ctx, t, m, tg)
            }
        }
    }

    private fun fire(ctx: Context, t: Trigger, m: Matcher.Match, tg: Capture.Gray) {
        val cx = m.x + tg.w * tg.scale / 2
        val cy = m.y + tg.h * tg.scale / 2
        Thread {
            for (a in t.actions.toList()) {
                when (a.kind) {
                    ActKind.TAP -> AutoService.inst?.tap(a.x, a.y, 50)
                    ActKind.MATCH -> AutoService.inst?.tap(cx, cy, 50)
                    ActKind.MACRO -> Store.macro(a.macroId)?.let { MacroRunner.start(ctx, it) }
                }
            }
        }.start()
    }

    fun test(ctx: Context, t: Trigger): String {
        val tg = tpl(t) ?: return "Este disparador no tiene plantilla"
        if (!Capture.active) return "La captura de pantalla está inactiva"
        val scr = Capture.grabGray(ctx, SCALE) ?: return "Aún no hay imagen de pantalla"
        val m = Matcher.find(scr, tg) ?: return "La plantilla es mayor que la pantalla"
        return "Mejor coincidencia ${m.score.toInt()}% en (${m.x}, ${m.y}); mínimo exigido ${t.accuracy}%"
    }
}

// ---------------------------------------------------------------- Estadísticas reales del dispositivo

object Stats {
    private fun readLong(p: String): Long? = try { File(p).readText().trim().toLong() } catch (_: Throwable) { null }

    /** (actual GHz, máxima GHz) o null si el kernel no deja leerlo. */
    fun cpuGhz(): Pair<Float, Float>? {
        var cur = 0L
        var max = 0L
        for (i in 0 until Runtime.getRuntime().availableProcessors()) {
            val c = readLong("/sys/devices/system/cpu/cpu$i/cpufreq/scaling_cur_freq")
            val m = readLong("/sys/devices/system/cpu/cpu$i/cpufreq/cpuinfo_max_freq")
            if (c != null && c > cur) cur = c
            if (m != null && m > max) max = m
        }
        return if (cur > 0 && max > 0) Pair(cur / 1e6f, max / 1e6f) else null
    }

    fun gpuPercent(): Int? {
        val paths = listOf(
            "/sys/class/kgsl/kgsl-3d0/gpu_busy_percentage",
            "/sys/class/misc/mali0/device/utilisation",
            "/sys/kernel/gpu/gpu_busy"
        )
        for (p in paths) try {
            val s = File(p).readText()
            val n = Regex("\\d+").find(s)?.value?.toInt()
            if (n != null) return n.coerceIn(0, 100)
        } catch (_: Throwable) {}
        return null
    }

    fun ramUsed(ctx: Context): Float {
        val mi = ActivityManager.MemoryInfo()
        ctx.getSystemService(ActivityManager::class.java).getMemoryInfo(mi)
        return if (mi.totalMem > 0) 1f - mi.availMem.toFloat() / mi.totalMem else 0f
    }

    /** (nivel %, temperatura °C) */
    fun battery(ctx: Context): Pair<Int, Float> {
        val i = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val lvl = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val sc = i?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val tmp = (i?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f
        return Pair(if (lvl >= 0) lvl * 100 / sc else -1, tmp)
    }
}

// ---------------------------------------------------------------- Notificación de primer plano

object Notifs {
    fun build(ctx: Context, text: String): Notification {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("rm", "Red Macro Space", NotificationManager.IMPORTANCE_LOW))
        val pi = PendingIntent.getActivity(ctx, 0, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(ctx, "rm").setSmallIcon(android.R.drawable.ic_menu_manage)
            .setContentTitle("Red Macro Space").setContentText(text).setContentIntent(pi).setOngoing(true).build()
    }

    fun startFg(s: Service, id: Int, text: String, type: Int = 0) {
        val n = build(s, text)
        if (Build.VERSION.SDK_INT >= 29 && type != 0) s.startForeground(id, n, type) else s.startForeground(id, n)
    }
}
