package com.darkmagic.app.system

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.GLES20
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import android.view.InputDevice
import com.darkmagic.core.Metrics
import com.darkmagic.core.RamInfo
import java.io.File

/** Lecturas del sistema. Cuando Android bloquea un dato se devuelve null: nunca se estima. */

data class CpuCore(val index: Int, val currentMhz: Int?, val minMhz: Int?, val maxMhz: Int?)

data class BatteryState(
    val percent: Int?,
    val charging: Boolean,
    val temperature: Double?,
    val voltageMv: Int?,
    val technology: String?,
    val health: String,
)

data class NetworkState(
    val type: String,
    val wifi: Boolean,
    val validated: Boolean,
    val downKbps: Int?,
    val upKbps: Int?,
    val signalDbm: Int?,
)

data class GpuInfo(val vendor: String, val renderer: String, val version: String, val maxTexture: Int)

data class ThermalZone(val name: String, val celsius: Double)

private fun readText(path: String): String? = runCatching { File(path).readText().trim() }.getOrNull()

object SystemReaders {
    fun deviceName(): String {
        val maker = Build.MANUFACTURER.replaceFirstChar { it.uppercase() }
        return if (Build.MODEL.startsWith(maker, ignoreCase = true)) Build.MODEL else "$maker ${Build.MODEL}"
    }

    fun processorName(): String {
        if (Build.VERSION.SDK_INT >= 31 && Build.SOC_MODEL != Build.UNKNOWN) {
            return "${Build.SOC_MANUFACTURER} ${Build.SOC_MODEL}"
        }
        return Build.HARDWARE
    }

    fun cores(): List<CpuCore> = (0 until Runtime.getRuntime().availableProcessors()).map { i ->
        val base = "/sys/devices/system/cpu/cpu$i/cpufreq"
        CpuCore(
            i,
            Metrics.khzToMhz(readText("$base/scaling_cur_freq")),
            Metrics.khzToMhz(readText("$base/cpuinfo_min_freq")),
            Metrics.khzToMhz(readText("$base/cpuinfo_max_freq")),
        )
    }

    fun ram(context: Context): RamInfo {
        val info = ActivityManager.MemoryInfo()
        context.getSystemService(ActivityManager::class.java).getMemoryInfo(info)
        return RamInfo(info.totalMem, info.availMem)
    }

    fun battery(context: Context): BatteryState {
        val i = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = i?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val status = i?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val temp = i?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val volt = i?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
        val health = when (i?.getIntExtra(BatteryManager.EXTRA_HEALTH, -1)) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Buena"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Sobrecalentada"
            BatteryManager.BATTERY_HEALTH_COLD -> "Fría"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Agotada"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Sobrevoltaje"
            else -> "No informada"
        }
        return BatteryState(
            percent = if (level >= 0 && scale > 0) level * 100 / scale else null,
            charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL,
            temperature = if (temp > 0) temp / 10.0 else null,
            voltageMv = volt.takeIf { it > 0 },
            technology = i?.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY),
            health = health,
        )
    }

    fun network(context: Context): NetworkState {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        val caps = cm.getNetworkCapabilities(cm.activeNetwork)
            ?: return NetworkState("Sin conexión", false, false, null, null, null)
        val wifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
        val type = when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
            wifi -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Datos móviles"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> "Otra red"
        }
        val signal = if (Build.VERSION.SDK_INT >= 29) {
            caps.signalStrength.takeIf { it != NetworkCapabilities.SIGNAL_STRENGTH_UNSPECIFIED }
        } else null
        return NetworkState(
            type, wifi,
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED),
            caps.linkDownstreamBandwidthKbps.takeIf { it > 0 },
            caps.linkUpstreamBandwidthKbps.takeIf { it > 0 },
            signal,
        )
    }

    /** Bytes recibidos y enviados desde el arranque, o null si no está soportado. */
    fun traffic(): Pair<Long, Long>? {
        val rx = TrafficStats.getTotalRxBytes()
        val tx = TrafficStats.getTotalTxBytes()
        return if (rx < 0 || tx < 0) null else rx to tx
    }

    fun thermalStatus(context: Context): Int? =
        if (Build.VERSION.SDK_INT >= 29) context.getSystemService(PowerManager::class.java).currentThermalStatus else null

    fun thermalLabel(status: Int?): String = when (status) {
        null -> "No disponible (requiere Android 10)"
        PowerManager.THERMAL_STATUS_NONE -> "Normal"
        PowerManager.THERMAL_STATUS_LIGHT -> "Ligero"
        PowerManager.THERMAL_STATUS_MODERATE -> "Moderado"
        PowerManager.THERMAL_STATUS_SEVERE -> "Severo"
        PowerManager.THERMAL_STATUS_CRITICAL -> "Crítico"
        PowerManager.THERMAL_STATUS_EMERGENCY -> "Emergencia"
        PowerManager.THERMAL_STATUS_SHUTDOWN -> "Apagado inminente"
        else -> "Desconocido"
    }

    fun thermalZones(): List<ThermalZone> = (0..60).mapNotNull { i ->
        val base = "/sys/class/thermal/thermal_zone$i"
        val celsius = Metrics.parseTemperature(readText("$base/temp")) ?: return@mapNotNull null
        ThermalZone(readText("$base/type") ?: "zona $i", celsius)
    }

    /** Rutas conocidas de Adreno y Mali. Normalmente bloqueadas sin root. */
    fun gpuLoad(): String? = readText("/sys/class/kgsl/kgsl-3d0/gpu_busy_percentage")?.takeIf { it.isNotEmpty() }

    fun gpuMhz(): Int? = readText("/sys/class/kgsl/kgsl-3d0/gpuclk")?.toLongOrNull()
        ?.takeIf { it > 0 }?.let { (it / 1_000_000).toInt() }

    /** Consulta OpenGL ES mediante un contexto fuera de pantalla que se libera al terminar. */
    fun gpuInfo(): GpuInfo? = runCatching {
        val display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        val version = IntArray(2)
        check(EGL14.eglInitialize(display, version, 0, version, 1))
        val configs = arrayOfNulls<EGLConfig>(1)
        val count = IntArray(1)
        val attributes = intArrayOf(
            EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
            EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
            EGL14.EGL_NONE,
        )
        check(EGL14.eglChooseConfig(display, attributes, 0, configs, 0, 1, count, 0) && count[0] > 0)
        val context = EGL14.eglCreateContext(
            display, configs[0], EGL14.EGL_NO_CONTEXT,
            intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE), 0,
        )
        val surface = EGL14.eglCreatePbufferSurface(
            display, configs[0], intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE), 0,
        )
        try {
            check(EGL14.eglMakeCurrent(display, surface, surface, context))
            val max = IntArray(1)
            GLES20.glGetIntegerv(GLES20.GL_MAX_TEXTURE_SIZE, max, 0)
            GpuInfo(
                GLES20.glGetString(GLES20.GL_VENDOR) ?: "No informado",
                GLES20.glGetString(GLES20.GL_RENDERER) ?: "No informado",
                GLES20.glGetString(GLES20.GL_VERSION) ?: "No informada",
                max[0],
            )
        } finally {
            EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
            EGL14.eglDestroySurface(display, surface)
            EGL14.eglDestroyContext(display, context)
            EGL14.eglReleaseThread()
        }
    }.getOrNull()

    /** Total y libre del almacenamiento interno. */
    fun storage(): Pair<Long, Long> {
        val stat = StatFs(Environment.getDataDirectory().path)
        return stat.totalBytes to stat.availableBytes
    }

    fun gamepads(): List<String> = InputDevice.getDeviceIds().toList().mapNotNull { InputDevice.getDevice(it) }
        .filter {
            !it.isVirtual && (it.supportsSource(InputDevice.SOURCE_GAMEPAD) || it.supportsSource(InputDevice.SOURCE_JOYSTICK))
        }
        .map { it.name }
}
