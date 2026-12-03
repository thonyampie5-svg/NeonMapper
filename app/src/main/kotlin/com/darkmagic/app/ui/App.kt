package com.darkmagic.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.darkmagic.app.AppViewModel

@Composable
fun DarkMagicApp(model: AppViewModel) = GameTheme {
    Box(Modifier.fillMaxSize().background(Black)) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                val page: @Composable (Pair<Int, com.darkmagic.app.Tool?>) -> Unit = { (tab, tool) ->
                    when {
                        tool != null -> ToolScreen(model, tool)
                        tab == 0 -> LobbyScreen(model)
                        else -> BaseScreen(model)
                    }
                }
                val key = model.tab to model.tool
                if (model.motion) Crossfade(key, animationSpec = tween(250), label = "page") { page(it) }
                else page(key)
            }
            Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("GAME LOBBY", "SUPER BASE").forEachIndexed { i, title ->
                    NeonButton(title, Modifier.weight(1f), active = model.tab == i) {
                        model.tab = i
                        model.tool = null
                    }
                }
            }
        }
        BoostWave(model.boostPulse, model.motion)
    }
    BackHandler(enabled = model.tool != null || model.tab != 0) {
        if (model.tool != null) model.tool = null else model.tab = 0
    }
}

/** Onda de energía al activar BOOST. */
@Composable
private fun BoostWave(trigger: Int, motion: Boolean) {
    val progress = remember { Animatable(1f) }
    val seen = remember { intArrayOf(trigger) }
    LaunchedEffect(trigger) {
        if (trigger != seen[0]) {
            seen[0] = trigger
            progress.snapTo(0f)
            progress.animateTo(1f, if (motion) tween(900) else snap())
        }
    }
    if (progress.value < 1f) {
        Canvas(Modifier.fillMaxSize()) {
            val p = progress.value
            for (i in 0..2) {
                hexagon(center, size.maxDimension * (p + i * 0.08f), 30f, Neon.copy(alpha = (1f - p).coerceIn(0f, 1f)), 14f)
            }
        }
    }
}
