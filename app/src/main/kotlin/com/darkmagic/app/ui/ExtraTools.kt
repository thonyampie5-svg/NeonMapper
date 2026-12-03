package com.darkmagic.app.ui

import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.darkmagic.app.AppViewModel
import com.darkmagic.app.system.Actions
import com.darkmagic.app.system.CrosshairColorNames
import com.darkmagic.app.system.CrosshairColors
import com.darkmagic.app.system.CrosshairNames
import com.darkmagic.app.system.CrosshairView
import com.darkmagic.app.system.OverlayService
import com.darkmagic.app.system.Shell
import com.darkmagic.app.system.ShellResult
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Estado de Shizuku con botón para autorizar. */
@Composable
private fun ShizukuStatus() {
    val context = LocalContext.current
    val status = polled(1000L, "Comprobando…") { Shell.status() }
    NeonPanel("Shizuku") {
        InfoRow("Estado", status)
        if (status != "Activo") NeonButton("Autorizar Shizuku", Modifier.fillMaxWidth(), active = true) { Shell.requestPermission(context) }
    }
}

@Composable
private fun shellAction(): (suspend () -> ShellResult) -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    return { block ->
        scope.launch {
            val result = block()
            Actions.toast(context, if (result.ok) "Aplicado" else result.output.take(200))
        }
    }
}

@Composable
fun ShizukuTool() {
    val context = LocalContext.current
    ShizukuStatus()
    NeonPanel("Cómo activarlo sin PC") {
        Note("1. Instala Shizuku desde Play Store o shizuku.rikka.app.\n2. Activa Opciones de desarrollador (Acerca del teléfono > Información de software > toca 7 veces Número de compilación).\n3. Activa Depuración inalámbrica.\n4. En Shizuku usa \"Emparejar\" y luego \"Iniciar\".\n5. Vuelve aquí y pulsa Autorizar. Hay que iniciar Shizuku de nuevo tras reiniciar el teléfono.")
        NeonButton("Abrir Shizuku", Modifier.fillMaxWidth()) {
            val intent = context.packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")
            if (intent != null) context.startActivity(intent) else Actions.toast(context, "Shizuku no está instalado")
        }
        NeonButton("Opciones de desarrollador", Modifier.fillMaxWidth()) {
            Actions.openSettings(context, Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
        }
    }
}

@Composable
fun FloatingTool() {
    val context = LocalContext.current
    val allowed = polled(700L, false) { OverlayService.allowed(context) }
    NeonPanel("Menú flotante") {
        InfoRow("Permiso para mostrarse sobre otras apps", if (allowed) "Concedido" else "No concedido")
        if (!allowed) NeonButton("Conceder permiso", Modifier.fillMaxWidth(), active = true) { OverlayService.requestPermission(context) }
        NeonButton("ACTIVAR MENÚ FLOTANTE", Modifier.fillMaxWidth(), active = allowed) {
            if (!OverlayService.start(context)) OverlayService.requestPermission(context)
        }
        NeonButton("Cerrar menú flotante", Modifier.fillMaxWidth()) { OverlayService.stop(context) }
        Note("Burbuja DM: tócala para abrir el panel y arrástrala para moverla. Incluye miras, macros y color. Las miras no necesitan Shizuku; macros y color sí.")
    }
    ShizukuStatus()
}

@Composable
fun CrosshairTool(model: AppViewModel) {
    val context = LocalContext.current
    var version by remember { mutableStateOf(0) }
    val store = model.store
    fun refresh() {
        version++
        if (OverlayService.allowed(context)) OverlayService.start(context)
    }
    val style = version.let { store.crosshair }
    val color = version.let { store.crosshairColor.coerceIn(0, CrosshairColors.lastIndex) }
    val size = version.let { store.crosshairSize }
    NeonPanel("Vista previa") {
        Box(Modifier.fillMaxWidth().height(140.dp).background(Metal), contentAlignment = Alignment.Center) {
            val pixels = with(LocalDensity.current) { size.dp }
            androidx.compose.runtime.key(style, color, size) {
                AndroidView({ CrosshairView(it, style, CrosshairColors[color]) }, Modifier.size(pixels))
            }
        }
        InfoRow("Posición X / Y", version.let { "${store.crosshairX} / ${store.crosshairY}" })
    }
    NeonPanel("Estilo") {
        CrosshairNames.indices.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { NeonButton(CrosshairNames[it], Modifier.weight(1f), active = style == it) { store.crosshair = it; refresh() } }
            }
        }
    }
    NeonPanel("Color y tamaño") {
        CrosshairColorNames.indices.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { NeonButton(CrosshairColorNames[it], Modifier.weight(1f), active = color == it) { store.crosshairColor = it; refresh() } }
            }
        }
        Slider(size.toFloat(), { store.crosshairSize = it.roundToInt(); version++ }, valueRange = 20f..120f, onValueChangeFinished = { refresh() })
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            NeonButton("X −", Modifier.weight(1f)) { store.crosshairX -= 4; refresh() }
            NeonButton("X +", Modifier.weight(1f)) { store.crosshairX += 4; refresh() }
            NeonButton("Y −", Modifier.weight(1f)) { store.crosshairY -= 4; refresh() }
            NeonButton("Y +", Modifier.weight(1f)) { store.crosshairY += 4; refresh() }
        }
        NeonButton("Centrar", Modifier.fillMaxWidth()) { store.crosshairX = 0; store.crosshairY = 0; refresh() }
        NeonButton("MOSTRAR SOBRE LOS JUEGOS", Modifier.fillMaxWidth(), active = true) {
            if (!OverlayService.start(context)) OverlayService.requestPermission(context)
        }
        Note("Algunos juegos competitivos no permiten miras superpuestas. Revisa sus reglas antes de usarla.")
    }
}

@Composable
fun VisualTool(model: AppViewModel) {
    val context = LocalContext.current
    val act = shellAction()
    var saturation by remember { mutableStateOf(100f) }
    ShizukuStatus()
    NeonPanel("Saturación de color") {
        Text("${saturation.roundToInt()}%")
        Slider(saturation, { saturation = it }, valueRange = 0f..100f, onValueChangeFinished = {
            act { Shell.setSaturation(context, saturation.roundToInt()) }
        })
        NeonButton("Restaurar color normal", Modifier.fillMaxWidth()) { saturation = 100f; act { Shell.setSaturation(context, 100) } }
        Note("Afecta a toda la pantalla. Android solo permite reducirla. Para colores más vivos en Samsung usa Ajustes > Pantalla > Modo de pantalla > Vívido.")
        NeonButton("Ajustes de pantalla", Modifier.fillMaxWidth()) { Actions.openSettings(context, Settings.ACTION_DISPLAY_SETTINGS) }
    }
    NeonPanel("Modo píxel") {
        Note("Baja la resolución para un aspecto más pixelado. Actívalo por juego: Game Lobby > Ajustes > Modo píxel. Se restaura al volver a Dark Magic. Algunos juegos deben reiniciarse para notarlo.")
        NeonButton("RESTAURAR PANTALLA", Modifier.fillMaxWidth(), active = true) { model.restoreDisplay() }
        model.displayMessage?.let { Note(it) }
    }
    NeonPanel("Modo cartoon") {
        Note("No disponible: una app no puede aplicar filtros de dibujo a la imagen de otro juego sin modificarlo.")
    }
}

@Composable
fun DensityPanel(model: AppViewModel) {
    val current = LocalContext.current.resources.displayMetrics.densityDpi
    var wanted by remember { mutableStateOf(current.toFloat().coerceIn(280f, 600f)) }
    ShizukuStatus()
    NeonPanel("Cambiar DPI de pantalla") {
        Text("${wanted.roundToInt()} DPI")
        Slider(wanted, { wanted = it }, valueRange = 280f..600f)
        NeonButton("PROBAR (15 s)", Modifier.fillMaxWidth(), active = true) { model.tryDensity(wanted.roundToInt()) }
        NeonButton("CONSERVAR", Modifier.fillMaxWidth()) { model.confirmDensity() }
        NeonButton("RESTAURAR", Modifier.fillMaxWidth()) { model.restoreDisplay() }
        model.displayMessage?.let { Note(it) }
        Note("Si la pantalla queda mal y no puedes usar la app, el comando de recuperación por ADB o Shizuku es: wm density reset")
    }
}

@Composable
fun SensitivityTool() {
    val context = LocalContext.current
    val act = shellAction()
    var speed by remember {
        mutableStateOf(Settings.System.getInt(context.contentResolver, "pointer_speed", 0).toFloat())
    }
    ShizukuStatus()
    NeonPanel("Velocidad del puntero (mouse)") {
        Text("${speed.roundToInt()}  (de -7 a 7)")
        Slider(speed, { speed = it }, valueRange = -7f..7f, steps = 13, onValueChangeFinished = {
            act { Shell.setPointerSpeed(context, speed.roundToInt()) }
        })
        NeonButton("Valor normal (0)", Modifier.fillMaxWidth()) { speed = 0f; act { Shell.setPointerSpeed(context, 0) } }
        Note("Los DPI físicos de un mouse se cambian en el propio mouse o con el programa del fabricante. Aquí se ajusta la velocidad del puntero de Android.")
    }
    NeonPanel("Sensibilidad X / Y en juegos") {
        Note("La sensibilidad de cámara X/Y la controla cada juego: ajústala en sus opciones. Dark Magic no puede cambiarla sin modificar el juego, algo que puede causar baneos. La mira sí se puede mover en X/Y.")
    }
}

@Composable
fun MacroTool(model: AppViewModel) {
    val context = LocalContext.current
    var version by remember { mutableStateOf(0) }
    val store = model.store
    val points = polled(1000L, store.macro) { store.macro }
    ShizukuStatus()
    NeonPanel("Macro de toques") {
        InfoRow("Puntos grabados", "${points.size}")
        InfoRow("Pausa entre toques", version.let { "${store.macroDelay} ms" })
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            NeonButton("Pausa −50", Modifier.weight(1f)) { store.macroDelay -= 50; version++ }
            NeonButton("Pausa +50", Modifier.weight(1f)) { store.macroDelay += 50; version++ }
        }
        InfoRow("Repeticiones", version.let { "${store.macroRepeats}" })
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            NeonButton("Rep. −1", Modifier.weight(1f)) { store.macroRepeats -= 1; version++ }
            NeonButton("Rep. +1", Modifier.weight(1f)) { store.macroRepeats += 1; version++ }
        }
        NeonButton("Abrir menú flotante para grabar", Modifier.fillMaxWidth(), active = true) {
            if (!OverlayService.start(context)) OverlayService.requestPermission(context)
        }
        NeonButton("Borrar macro", Modifier.fillMaxWidth()) { store.macro = emptyList() }
        Note("Graba y ejecuta desde la burbuja DM, con el juego en pantalla. Toca la burbuja para detener. La velocidad real depende del teléfono.")
        Note("AVISO: muchos juegos online prohíben macros y pueden banear tu cuenta. Úsalas solo donde estén permitidas.")
    }
}
