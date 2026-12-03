package com.darkmagic.app

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.darkmagic.core.GameConfig
import com.darkmagic.core.Profile
import com.darkmagic.app.data.AppEntry
import com.darkmagic.app.data.Apps
import com.darkmagic.app.data.SortMode
import com.darkmagic.app.data.Store
import com.darkmagic.app.system.Actions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Tool(val title: String, val code: String) {
    BOOST("Gaming Boost", "BST"),
    CPU("CPU Monitor", "CPU"),
    GPU("GPU Info", "GPU"),
    RAM("RAM Monitor", "RAM"),
    FPS("FPS Monitor", "FPS"),
    TEMP("Temperature Monitor", "°C"),
    DEVICE("Device Information", "INF"),
    GAMES("Game Manager", "LIB"),
    RESOLUTION("Resolution Settings", "RES"),
    DPI("DPI Information", "DPI"),
    TOUCH("Touch Settings", "TCH"),
    NETWORK("Network Monitor", "NET"),
    BATTERY("Battery Information", "BAT"),
    RECORD("Screen Recording", "REC"),
    ROTATION("Rotation Lock", "ROT"),
    REMINDER("Gaming Reminders", "TMR"),
    GAMEPAD("Gamepad Support", "PAD"),
    MAINTENANCE("Maintenance Center", "MNT"),
    COOLING("Cooling / Fan", "FAN"),
    SETTINGS("Panel de configuración", "CFG"),
}

class AppViewModel(app: Application) : AndroidViewModel(app) {
    val store = Store(app)

    var apps by mutableStateOf<List<AppEntry>>(emptyList())
        private set
    var loading by mutableStateOf(true)
        private set
    var library by mutableStateOf(store.library)
        private set
    var favorites by mutableStateOf(store.favorites)
        private set
    var profile by mutableStateOf(store.profile)
        private set
    var animations by mutableStateOf(store.animations)
        private set
    var immersive by mutableStateOf(store.immersive)
        private set
    var sort by mutableStateOf(store.sort)
        private set
    var selected by mutableStateOf<String?>(null)
    var tab by mutableStateOf(0)
    var tool by mutableStateOf<Tool?>(null)
    var boostPulse by mutableStateOf(0)
        private set
    val keyLog = mutableStateListOf<String>()

    val motion: Boolean get() = animations && profile.decorativeAnimations

    val games: List<AppEntry>
        get() {
            val list = apps.filter { it.packageName in library }
            return when (sort) {
                SortMode.NAME -> list
                SortMode.FAVORITES -> list.sortedByDescending { it.packageName in favorites }
                SortMode.RECENT -> list.sortedByDescending { store.lastPlayed(it.packageName) }
            }
        }

    fun reloadApps() {
        viewModelScope.launch {
            apps = withContext(Dispatchers.IO) { Apps.launchable(getApplication()) }
            loading = false
        }
    }

    fun toggleLibrary(pkg: String) {
        library = if (pkg in library) library - pkg else library + pkg
        store.library = library
        if (pkg !in library && selected == pkg) selected = null
    }

    fun toggleFavorite(pkg: String) {
        favorites = if (pkg in favorites) favorites - pkg else favorites + pkg
        store.favorites = favorites
    }

    fun chooseProfile(value: Profile) {
        profile = value
        store.profile = value
        if (value == Profile.BOOST) boostPulse++
    }

    fun changeAnimations(value: Boolean) { animations = value; store.animations = value }
    fun changeImmersive(value: Boolean) { immersive = value; store.immersive = value }
    fun changeSort(value: SortMode) { sort = value; store.sort = value }

    fun launchGame(context: Context, pkg: String) {
        val intent = context.packageManager.getLaunchIntentForPackage(pkg)
        if (intent == null) {
            Actions.toast(context, "El juego ya no está instalado")
            return
        }
        val config: GameConfig = store.config(pkg)
        chooseProfile(config.profile)
        val warnings = store.startSession(context, config)
        runCatching { context.startActivity(intent) }
            .onSuccess {
                store.markPlayed(pkg)
                if (warnings.isNotEmpty()) Actions.toast(context, warnings.joinToString(", "))
            }
            .onFailure {
                store.endSession(context)
                Actions.toast(context, "No se pudo abrir el juego")
            }
    }
}
