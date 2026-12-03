package com.darkmagic.app

import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.darkmagic.core.Profile
import com.darkmagic.app.ui.DarkMagicApp

class MainActivity : ComponentActivity() {
    private val model: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LaunchedEffect(model.profile, model.immersive) { applyWindow() }
            DarkMagicApp(model)
        }
    }

    override fun onResume() {
        super.onResume()
        model.store.endSession(this)
        model.reloadApps()
        applyWindow()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyWindow()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (model.tool == Tool.GAMEPAD && event.action == KeyEvent.ACTION_DOWN && KeyEvent.isGamepadButton(event.keyCode)) {
            model.keyLog.add(0, KeyEvent.keyCodeToString(event.keyCode))
            while (model.keyLog.size > 8) model.keyLog.removeAt(model.keyLog.lastIndex)
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    /** Ajustes que solo afectan a la ventana de Dark Magic. */
    private fun applyWindow() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (model.immersive) controller.hide(WindowInsetsCompat.Type.systemBars())
        else controller.show(WindowInsetsCompat.Type.systemBars())

        if (model.profile == Profile.BOOST) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        @Suppress("DEPRECATION")
        val display = windowManager.defaultDisplay
        val current = display.mode
        val sameSize = display.supportedModes.filter {
            it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight
        }
        val wanted = when (model.profile) {
            Profile.POWER_SAVE -> sameSize.minByOrNull { it.refreshRate }
            Profile.FPS, Profile.BOOST -> sameSize.maxByOrNull { it.refreshRate }
            Profile.BALANCED -> null
        }
        val attributes = window.attributes
        val id = wanted?.modeId ?: 0
        if (attributes.preferredDisplayModeId != id) {
            attributes.preferredDisplayModeId = id
            window.attributes = attributes
        }
    }
}
