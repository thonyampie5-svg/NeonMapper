package com.darkmagic.app.data

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import androidx.core.graphics.drawable.toBitmap
import com.darkmagic.core.DisplayState
import com.darkmagic.core.GameConfig
import com.darkmagic.core.TapPoint
import com.darkmagic.core.Tweaks
import com.darkmagic.app.system.Shell
import com.darkmagic.app.system.ShellResult
import com.darkmagic.core.Orientation
import com.darkmagic.core.Profile
import com.darkmagic.app.system.Actions

data class AppEntry(val packageName: String, val label: String, val isGame: Boolean, val icon: Bitmap?)

enum class SortMode(val title: String) { FAVORITES("Favoritos"), NAME("Nombre"), RECENT("Recientes") }

object Apps {
    /** Apps visibles en el lanzador. Llamar fuera del hilo principal. */
    fun launchable(context: Context): List<AppEntry> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        @Suppress("DEPRECATION")
        return pm.queryIntentActivities(intent, 0)
            .distinctBy { it.activityInfo.packageName }
            .filter { it.activityInfo.packageName != context.packageName }
            .map {
                val app = it.activityInfo.applicationInfo
                @Suppress("DEPRECATION")
                val game = app.category == ApplicationInfo.CATEGORY_GAME || (app.flags and ApplicationInfo.FLAG_IS_GAME) != 0
                AppEntry(
                    app.packageName,
                    it.loadLabel(pm).toString(),
                    game,
                    runCatching { it.loadIcon(pm).toBitmap(96, 96) }.getOrNull(),
                )
            }
            .sortedBy { it.label.lowercase() }
    }
}

class Store(context: Context) {
    private val prefs = context.getSharedPreferences("darkmagic", Context.MODE_PRIVATE)

    var library: Set<String>
        get() = prefs.getStringSet("library", emptySet())!!.toSet()
        set(v) = prefs.edit().putStringSet("library", v).apply()

    var favorites: Set<String>
        get() = prefs.getStringSet("favorites", emptySet())!!.toSet()
        set(v) = prefs.edit().putStringSet("favorites", v).apply()

    var profile: Profile
        get() = Profile.from(prefs.getString("profile", null))
        set(v) = prefs.edit().putString("profile", v.name).apply()

    var animations: Boolean
        get() = prefs.getBoolean("animations", true)
        set(v) = prefs.edit().putBoolean("animations", v).apply()

    var immersive: Boolean
        get() = prefs.getBoolean("immersive", false)
        set(v) = prefs.edit().putBoolean("immersive", v).apply()

    var sort: SortMode
        get() = SortMode.entries.firstOrNull { it.name == prefs.getString("sort", null) } ?: SortMode.FAVORITES
        set(v) = prefs.edit().putString("sort", v.name).apply()

    var crosshair: Int
        get() = prefs.getInt("cross:style", 0)
        set(v) = prefs.edit().putInt("cross:style", v).apply()
    var crosshairColor: Int
        get() = prefs.getInt("cross:color", 0)
        set(v) = prefs.edit().putInt("cross:color", v).apply()
    var crosshairSize: Int
        get() = prefs.getInt("cross:size", 48)
        set(v) = prefs.edit().putInt("cross:size", v.coerceIn(20, 120)).apply()
    var crosshairX: Int
        get() = prefs.getInt("cross:x", 0)
        set(v) = prefs.edit().putInt("cross:x", v.coerceIn(-500, 500)).apply()
    var crosshairY: Int
        get() = prefs.getInt("cross:y", 0)
        set(v) = prefs.edit().putInt("cross:y", v.coerceIn(-500, 500)).apply()

    var macro: List<TapPoint>
        get() = Tweaks.decodePoints(prefs.getString("macro:points", null))
        set(v) = prefs.edit().putString("macro:points", Tweaks.encodePoints(v)).apply()
    var macroDelay: Int
        get() = prefs.getInt("macro:delay", 250)
        set(v) = prefs.edit().putInt("macro:delay", v.coerceIn(100, 2000)).apply()
    var macroRepeats: Int
        get() = prefs.getInt("macro:repeats", 1)
        set(v) = prefs.edit().putInt("macro:repeats", v.coerceIn(1, 50)).apply()

    /** Guarda la pantalla original antes de cambiarla, para poder restaurarla incluso tras cerrar la app. */
    private fun rememberDisplay(state: DisplayState) {
        if (prefs.contains("display:saved")) return
        prefs.edit()
            .putString("display:saved", "${state.overrideSize?.first ?: 0},${state.overrideSize?.second ?: 0},${state.overrideDensity ?: 0}")
            .commit()
    }

    val displayChanged: Boolean get() = prefs.contains("display:saved")

    suspend fun applyDisplay(context: Context, percent: Int?, density: Int?): ShellResult {
        val state = Shell.display(context) ?: return ShellResult(false, "No se pudo leer la pantalla: ${Shell.status()}")
        rememberDisplay(state)
        if (percent != null) {
            val (size, dpi) = Tweaks.pixelMode(state, percent)
            val first = Shell.setSize(context, size)
            return if (first.ok) Shell.setDensity(context, dpi) else first
        }
        return Shell.setDensity(context, density)
    }

    suspend fun restoreDisplay(context: Context): ShellResult {
        val saved = prefs.getString("display:saved", null)?.split(",")?.mapNotNull { it.toIntOrNull() }
            ?: return ShellResult(true, "")
        val width = saved.getOrElse(0) { 0 }
        val size = Shell.setSize(context, if (width > 0) width to saved.getOrElse(1) { 0 } else null)
        val density = Shell.setDensity(context, saved.getOrElse(2) { 0 }.takeIf { it > 0 })
        val ok = size.ok && density.ok
        if (ok) prefs.edit().remove("display:saved").apply()
        return ShellResult(ok, if (ok) "" else size.output + " " + density.output)
    }

    fun config(pkg: String) = GameConfig.decode(prefs.getString("config:$pkg", null))
    fun saveConfig(pkg: String, config: GameConfig) = prefs.edit().putString("config:$pkg", config.encode()).apply()

    fun lastPlayed(pkg: String) = prefs.getLong("played:$pkg", 0)
    fun markPlayed(pkg: String) = prefs.edit().putLong("played:$pkg", System.currentTimeMillis()).apply()

    /**
     * Aplica los ajustes de la sesión y guarda el estado anterior para restaurarlo
     * al volver a Dark Magic. Devuelve avisos sobre lo que no se pudo aplicar.
     */
    fun startSession(context: Context, config: GameConfig): List<String> {
        endSession(context)
        val warnings = mutableListOf<String>()
        val edit = prefs.edit()
        if (config.doNotDisturb || config.profile == Profile.BOOST) {
            if (Actions.canControlDnd(context)) {
                val manager = context.getSystemService(NotificationManager::class.java)
                if (manager.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_ALL) {
                    manager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
                    edit.putBoolean("session:dnd", true)
                }
            } else warnings += "No molestar sin permiso"
        }
        if (config.orientation != Orientation.SYSTEM) {
            if (Actions.canWriteSettings(context)) {
                edit.putBoolean("session:rotation", true)
                    .putBoolean("session:auto", Actions.autoRotate(context))
                    .putInt("session:user", Actions.userRotation(context))
                Actions.lockOrientation(context, config.orientation)
            } else warnings += "Orientación sin permiso"
        }
        if (config.reminderMinutes > 0) {
            Actions.scheduleReminder(context, config.reminderMinutes)
            edit.putBoolean("session:reminder", true)
        }
        edit.apply()
        return warnings
    }

    fun endSession(context: Context) {
        val edit = prefs.edit()
        if (prefs.getBoolean("session:dnd", false) && Actions.canControlDnd(context)) {
            context.getSystemService(NotificationManager::class.java)
                .setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
            edit.remove("session:dnd")
        }
        if (prefs.getBoolean("session:rotation", false) && Actions.canWriteSettings(context)) {
            Actions.setRotation(context, prefs.getBoolean("session:auto", true), prefs.getInt("session:user", 0))
            edit.remove("session:rotation")
        }
        if (prefs.getBoolean("session:reminder", false)) {
            Actions.cancelReminder(context)
            edit.remove("session:reminder")
        }
        edit.apply()
    }
}
