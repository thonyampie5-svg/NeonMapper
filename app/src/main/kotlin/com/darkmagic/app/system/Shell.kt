package com.darkmagic.app.system

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import com.darkmagic.core.DisplayState
import com.darkmagic.core.Tweaks
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku

data class ShellResult(val ok: Boolean, val output: String)

/** Acceso a Shizuku. Solo se envían los comandos fijos de este archivo. */
object Shell {
    private var service: IShell? = null
    private var pending: CompletableDeferred<IShell>? = null
    private val lock = Mutex()

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, binder: IBinder) {
            val shell = IShell.Stub.asInterface(binder)
            service = shell
            pending?.complete(shell)
        }

        override fun onServiceDisconnected(name: ComponentName) {
            service = null
        }
    }

    fun running(): Boolean = runCatching { Shizuku.pingBinder() }.getOrDefault(false)

    fun ready(): Boolean = running() &&
        runCatching { Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED }.getOrDefault(false)

    fun status(): String = when {
        !running() -> "Shizuku no está en marcha"
        !ready() -> "Falta autorizar Dark Magic"
        else -> "Activo"
    }

    fun requestPermission(context: Context) {
        if (!running()) Actions.toast(context, "Abre Shizuku e inicia el servicio")
        else if (!ready()) runCatching { Shizuku.requestPermission(11) }
        else Actions.toast(context, "Shizuku ya está autorizado")
    }

    private suspend fun connect(context: Context): IShell? {
        service?.let { if (it.asBinder().pingBinder()) return it }
        val waiter = CompletableDeferred<IShell>()
        pending = waiter
        val args = Shizuku.UserServiceArgs(ComponentName(context.packageName, ShellService::class.java.name))
            .daemon(false)
            .processNameSuffix("shell")
            .version(1)
        withContext(Dispatchers.Main) { Shizuku.bindUserService(args, connection) }
        return withTimeoutOrNull(6000) { waiter.await() }
    }

    private suspend fun run(context: Context, vararg command: String): ShellResult {
        if (!ready()) return ShellResult(false, status())
        return runCatching {
            val shell = lock.withLock { connect(context.applicationContext) }
                ?: return ShellResult(false, "Shizuku no respondió")
            val text = withContext(Dispatchers.IO) { shell.run(arrayOf(*command)) }
            ShellResult(text.startsWith("OK"), text.substringAfter('\n', "").trim())
        }.getOrElse { ShellResult(false, it.message ?: "Error de Shizuku") }
    }

    suspend fun display(context: Context): DisplayState? {
        val size = run(context, "wm", "size")
        val density = run(context, "wm", "density")
        if (!size.ok || !density.ok) return null
        return Tweaks.parseDisplay(size.output, density.output)
    }

    suspend fun setSize(context: Context, size: Pair<Int, Int>?) =
        run(context, "wm", "size", size?.let { "${it.first}x${it.second}" } ?: "reset")

    suspend fun setDensity(context: Context, density: Int?) =
        run(context, "wm", "density", density?.coerceIn(Tweaks.MIN_DPI, Tweaks.MAX_DPI)?.toString() ?: "reset")

    /** Android solo permite bajar la saturación (0 a 100). */
    suspend fun setSaturation(context: Context, level: Int) =
        run(context, "cmd", "color_display", "set-saturation", level.coerceIn(0, 100).toString())

    suspend fun setPointerSpeed(context: Context, speed: Int) =
        run(context, "settings", "put", "system", "pointer_speed", speed.coerceIn(-7, 7).toString())

    suspend fun tap(context: Context, x: Int, y: Int) =
        run(context, "input", "tap", x.coerceAtLeast(0).toString(), y.coerceAtLeast(0).toString())
}
