package com.darkmagic.app.data

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import androidx.core.graphics.drawable.toBitmap
import com.darkmagic.core.GameConfig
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
