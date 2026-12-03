package com.darkmagic.app.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.darkmagic.core.FrameStats
import com.darkmagic.core.Metrics
import com.darkmagic.core.Orientation
import com.darkmagic.core.Profile
import com.darkmagic.app.AppViewModel
import com.darkmagic.app.Tool
import com.darkmagic.app.system.Actions
import com.darkmagic.app.system.SystemReaders
import kotlin.math.roundToInt

@Composable
fun ToolScreen(model: AppViewModel, tool: Tool) {
    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            NeonButton("‹ Volver") { model.tool = null }
            Text(tool.title.uppercase(), fontWeight = FontWeight.Black, fontSize = 17.sp, color = White)
        }
        if (tool == Tool.GAMES) {
            GameManager(model)
        } else {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (tool) {
                    Tool.BOOST -> BoostTool(model)
                    Tool.CPU -> CpuTool(model)
                    Tool.GPU -> GpuTool(model)
                    Tool.RAM -> RamTool(model)
                    Tool.FPS -> FpsTool()
                    Tool.TEMP -> TempTool(model)
                    Tool.DEVICE -> DeviceTool()
                    Tool.RESOLUTION -> ResolutionTool()
                    Tool.DPI -> DpiTool(model)
                    Tool.TOUCH -> TouchTool()
                    Tool.NETWORK -> NetworkTool()
                    Tool.BATTERY -> BatteryTool()
                    Tool.RECORD -> RecordTool()
                    Tool.ROTATION -> RotationTool()
                    Tool.REMINDER -> ReminderTool()
                    Tool.GAMEPAD -> GamepadTool(model)
                    Tool.MAINTENANCE -> MaintenanceTool()
                    Tool.COOLING -> CoolingTool(model)
                    Tool.SETTINGS -> SettingsTool(model)
                    Tool.SHIZUKU -> ShizukuTool()
                    Tool.FLOATING -> FloatingTool()
                    Tool.CROSSHAIR -> CrosshairTool(model)
                    Tool.VISUAL -> VisualTool(model)
                    Tool.MACRO -> MacroTool(model)
                    Tool.SENSITIVITY -> SensitivityTool()
                    Tool.GAMES -> Unit
                }
                Box(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun SettingsButton(title: String, action: String) {
    val context = LocalContext.current
    NeonButton(title, Modifier.fillMaxWidth()) { Actions.openSettings(context, action) }
}

@Composable
private fun GameManager(model: AppViewModel) {
    var query by remember { mutableStateOf("") }
    var gamesOnly by remember { mutableStateOf(false) }
    OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), label = { Text("Buscar aplicación") }, singleLine = true)
    SwitchRow("Mostrar solo apps marcadas como juego", gamesOnly) { gamesOnly = it }
    val list = model.apps.filter { (!gamesOnly || it.isGame) && it.label.contains(query, ignoreCase = true) }
        .sortedByDescending { it.isGame }
    if (list.isEmpty()) Note(if (model.loading) "Cargando…" else "No hay resultados.")
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(list, key = { it.packageName }) { app ->
            val added = app.packageName in model.library
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GameIcon(app, 44)
                Column(Modifier.weight(1f)) {
                    Text(app.label, fontSize = 14.sp)
                    if (app.isGame) Text("JUEGO", fontSize = 10.sp, color = Neon)
                }
                NeonButton(if (added) "Quitar" else "Añadir", active = !added) { model.toggleLibrary(app.packageName) }
            }
        }
    }
}

@Composable
private fun BoostTool(model: AppViewModel) {
    val context = LocalContext.current
    val dnd = polled(1000L, false) { Actions.canControlDnd(context) }
    NeonPanel("Gaming Boost") {
        NeonButton("ACTIVAR BOOST", Modifier.fillMaxWidth(), active = model.profile == Profile.BOOST) { model.chooseProfile(Profile.BOOST) }
        InfoRow("Perfil actual", model.profile.title)
        InfoRow("Permiso No molestar", if (dnd) "Concedido" else "No concedido")
        if (!dnd) {
            Note("Sirve para silenciar interrupciones mientras juegas. Se restaura al volver a Dark Magic.")
            NeonButton("Conceder permiso", Modifier.fillMaxWidth()) { Actions.requestDnd(context) }
        }
        Note("BOOST pide el mayor refresco disponible para la ventana de Dark Magic, mantiene su pantalla encendida y activa No molestar al abrir un juego desde la biblioteca. No modifica el juego, la CPU ni la GPU.")
    }
    Profiles(model)
}

@Composable
private fun CpuTool(model: AppViewModel) {
    var history by remember { mutableStateOf(emptyList<Float>()) }
    val cores = polled(model.profile.refreshMillis, emptyList()) { SystemReaders.cores() }
    val known = cores.mapNotNull { c -> c.currentMhz?.let { now -> c.maxMhz?.let { max -> now.toFloat() / max } } }
    LaunchedEffect(cores) { if (known.isNotEmpty()) history = Metrics.push(history, known.average().toFloat()) }
    NeonPanel("Procesador") {
        InfoRow("Chip", SystemReaders.processorName())
        InfoRow("Arquitectura", Build.SUPPORTED_ABIS.firstOrNull() ?: "No informada")
        InfoRow("Núcleos disponibles", "${Runtime.getRuntime().availableProcessors()}")
        InfoRow("Uso total de CPU", "No accesible")
        Note("Android 8 y posteriores no permiten a las apps leer el uso total de CPU sin root.")
    }
    NeonPanel("Frecuencia media respecto al máximo") {
        if (known.isEmpty()) Note("Este dispositivo no permite leer las frecuencias.")
        else {
            InfoRow("Ahora", "${(known.average() * 100).roundToInt()}% (no equivale a uso de CPU)")
            LineChart(history, 1f)
        }
    }
    NeonPanel("Núcleos") {
        cores.forEach { c ->
            InfoRow("CPU ${c.index}", c.currentMhz?.let { "$it MHz (máx. ${c.maxMhz ?: "?"})" } ?: "No accesible")
            if (c.currentMhz != null && c.maxMhz != null) PerfBar(c.currentMhz.toFloat() / c.maxMhz, model.motion)
        }
    }
}

@Composable
private fun GpuTool(model: AppViewModel) {
    val info = remember { SystemReaders.gpuInfo() }
    val dynamic = polled(model.profile.refreshMillis, null as Pair<String?, Int?>?) { SystemReaders.gpuLoad() to SystemReaders.gpuMhz() }
    NeonPanel("Gráficos") {
        if (info == null) Note("No se pudo consultar OpenGL ES.")
        else {
            InfoRow("Fabricante", info.vendor)
            InfoRow("GPU", info.renderer)
            InfoRow("OpenGL ES", info.version)
            InfoRow("Textura máxima", "${info.maxTexture} px")
        }
        InfoRow("Carga de GPU", dynamic?.first ?: "No accesible")
        InfoRow("Frecuencia de GPU", dynamic?.second?.let { "$it MHz" } ?: "No accesible")
    }
}

@Composable
private fun RamTool(model: AppViewModel) {
    val context = LocalContext.current
    val ram = polled(model.profile.refreshMillis, SystemReaders.ram(context)) { SystemReaders.ram(context) }
    var history by remember { mutableStateOf(emptyList<Float>()) }
    LaunchedEffect(ram) { history = Metrics.push(history, ram.usedPercent.toFloat()) }
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Reactor(ram.usedPercent, "RAM EN USO", model.motion) }
    NeonPanel("Memoria") {
        InfoRow("Total", Metrics.formatBytes(ram.total))
        InfoRow("Disponible", Metrics.formatBytes(ram.available))
        InfoRow("Usada", Metrics.formatBytes(ram.used))
        InfoRow("Porcentaje", "${ram.usedPercent}%")
        PerfBar(ram.usedPercent / 100f, model.motion)
        LineChart(history, 100f)
        Note("Android gestiona la memoria por sí mismo; usar RAM es normal.")
    }
}

/** Mide los fotogramas que dibuja esta pantalla. No puede medir otras apps. */
@Composable
private fun FpsTool() {
    val view = LocalView.current
    var running by remember { mutableStateOf(false) }
    var stats by remember { mutableStateOf<FrameStats?>(null) }
    var history by remember { mutableStateOf(emptyList<Float>()) }
    var tick by remember { mutableStateOf(0f) }
    val hz = view.display?.refreshRate?.toDouble() ?: 60.0
    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        val frames = ArrayList<Long>()
        var previous = withFrameNanos { it }
        var windowStart = previous
        while (true) {
            val now = withFrameNanos { it }
            frames.add(now - previous)
            previous = now
            tick = (now / 1_000_000 % 1000) / 1000f
            if (now - windowStart >= 1_000_000_000L) {
                Metrics.frameStats(frames, hz)?.let {
                    stats = it
                    history = Metrics.push(history, it.fps.toFloat())
                }
                frames.clear()
                windowStart = now
            }
        }
    }
    NeonPanel("FPS de Dark Magic") {
        Note("Estos datos son de la interfaz de Dark Magic. Android no permite leer los FPS de un juego ajeno sin root o herramientas de depuración.")
        NeonButton(if (running) "DETENER PRUEBA" else "INICIAR PRUEBA", Modifier.fillMaxWidth(), active = running) { running = !running }
        if (running) PerfBar(tick, false)
        InfoRow("Refresco de pantalla", "${hz.roundToInt()} Hz")
        InfoRow("FPS", stats?.fps?.roundToInt()?.toString() ?: "Sin medición")
        InfoRow("Tiempo medio", stats?.let { "${(it.averageMs * 10).roundToInt() / 10.0} ms" } ?: "-")
        InfoRow("Peor fotograma", stats?.let { "${(it.worstMs * 10).roundToInt() / 10.0} ms" } ?: "-")
        InfoRow("Estabilidad", stats?.let { "${it.stability}%" } ?: "-")
        InfoRow("Fotogramas lentos", stats?.slowFrames?.toString() ?: "-")
        stats?.let { PerfBar(it.stability / 100f, false) }
        LineChart(history, hz.toFloat() * 1.1f)
    }
}

@Composable
private fun TempTool(model: AppViewModel) {
    val context = LocalContext.current
    val battery = polled(3000L, SystemReaders.battery(context)) { SystemReaders.battery(context) }
    val status = polled(3000L, SystemReaders.thermalStatus(context)) { SystemReaders.thermalStatus(context) }
    val zones = polled(5000L, emptyList()) { SystemReaders.thermalZones() }
    NeonPanel("Temperatura") {
        InfoRow("Estado térmico", SystemReaders.thermalLabel(status))
        InfoRow("Batería", battery.temperature?.let { "$it °C" } ?: "No disponible")
        battery.temperature?.let { PerfBar((it / 60).toFloat(), model.motion) }
        Note("La barra usa una escala de 0 a 60 °C.")
    }
    NeonPanel("Sensores accesibles") {
        if (zones.isEmpty()) Note("El sistema no permite leer zonas térmicas adicionales.")
        zones.forEach { InfoRow(it.name, "${(it.celsius * 10).roundToInt() / 10.0} °C") }
    }
}

@Composable
private fun DeviceTool() {
    val context = LocalContext.current
    val storage = remember { SystemReaders.storage() }
    NeonPanel("Teléfono") {
        InfoRow("Dispositivo", SystemReaders.deviceName())
        InfoRow("Android", "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        InfoRow("Parche de seguridad", Build.VERSION.SECURITY_PATCH)
        InfoRow("Procesador", SystemReaders.processorName())
        InfoRow("Placa", Build.BOARD)
        InfoRow("RAM total", Metrics.formatBytes(SystemReaders.ram(context).total))
        InfoRow("Almacenamiento libre", "${Metrics.formatBytes(storage.second)} de ${Metrics.formatBytes(storage.first)}")
    }
    SettingsButton("Acerca del teléfono", Settings.ACTION_DEVICE_INFO_SETTINGS)
}

@Composable
private fun ResolutionTool() {
    val view = LocalView.current
    val metrics = LocalContext.current.resources.displayMetrics
    NeonPanel("Resolución") {
        val mode = view.display?.mode
        InfoRow("Resolución física", mode?.let { "${it.physicalWidth} × ${it.physicalHeight}" } ?: "No disponible")
        InfoRow("Área de la app", "${metrics.widthPixels} × ${metrics.heightPixels}")
        view.display?.supportedModes?.forEach {
            InfoRow("Modo ${it.modeId}", "${it.physicalWidth}×${it.physicalHeight} @ ${it.refreshRate.roundToInt()} Hz")
        }
        Note("Sin root, Dark Magic no cambia la resolución. Si tu teléfono ofrece opciones, están en Ajustes de pantalla.")
    }
    SettingsButton("Ajustes de pantalla", Settings.ACTION_DISPLAY_SETTINGS)
}

@Composable
private fun DpiTool(model: AppViewModel) {
    val m = LocalContext.current.resources.displayMetrics
    val c = LocalContext.current.resources.configuration
    NeonPanel("Densidad") {
        InfoRow("DPI lógico", "${m.densityDpi}")
        InfoRow("Escala", "${m.density}")
        InfoRow("DPI físico X / Y", "${m.xdpi.roundToInt()} / ${m.ydpi.roundToInt()}")
        InfoRow("Ancho mínimo", "${c.smallestScreenWidthDp} dp")
        InfoRow("Escala de fuente", "${c.fontScale}")
    }
    DensityPanel(model)
    SettingsButton("Ajustes de pantalla", Settings.ACTION_DISPLAY_SETTINGS)
}

@Composable
private fun TouchTool() {
    var fingers by remember { mutableStateOf(0) }
    var maximum by remember { mutableStateOf(0) }
    NeonPanel("Prueba táctil") {
        Box(
            Modifier.fillMaxWidth().height(180.dp).background(Black).border(1.dp, Neon, PanelShape)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown().consume()
                        do {
                            val event = awaitPointerEvent()
                            fingers = event.changes.count { it.pressed }
                            maximum = maxOf(maximum, fingers)
                            event.changes.forEach { it.consume() }
                        } while (event.changes.any { it.pressed })
                    }
                },
            contentAlignment = Alignment.Center,
        ) { Text("Toca con varios dedos\nActivos: $fingers · Máximo: $maximum") }
        Note("Una app sin root no puede acelerar el panel táctil. Algunos Samsung ofrecen \"Sensibilidad táctil\" en Ajustes > Pantalla.")
    }
    SettingsButton("Ajustes de pantalla", Settings.ACTION_DISPLAY_SETTINGS)
    SettingsButton("Accesibilidad", Settings.ACTION_ACCESSIBILITY_SETTINGS)
}

@Composable
private fun NetworkTool() {
    val context = LocalContext.current
    val network = polled(2000L, SystemReaders.network(context)) { SystemReaders.network(context) }
    val last = remember { arrayOfNulls<Pair<Long, Pair<Long, Long>>>(1) }
    var history by remember { mutableStateOf(emptyList<Float>()) }
    val speed = polled(1000L, null as Pair<Long, Long>?) {
        val total = SystemReaders.traffic() ?: return@polled null
        val now = android.os.SystemClock.elapsedRealtime()
        val before = last[0]
        last[0] = now to total
        if (before == null || now <= before.first) null
        else {
            val ms = now - before.first
            (total.first - before.second.first) * 1000 / ms to (total.second - before.second.second) * 1000 / ms
        }
    }
    LaunchedEffect(speed) { speed?.let { history = Metrics.push(history, it.first.toFloat()) } }
    NeonPanel("Red") {
        InfoRow("Tipo", network.type)
        InfoRow("Internet verificado", if (network.validated) "Sí" else "No")
        InfoRow("Señal", network.signalDbm?.let { "$it dBm" } ?: "No disponible")
        InfoRow("Capacidad estimada ↓", network.downKbps?.let { "${it / 1000} Mbps" } ?: "No disponible")
        InfoRow("Capacidad estimada ↑", network.upKbps?.let { "${it / 1000} Mbps" } ?: "No disponible")
        InfoRow("Tráfico actual ↓", speed?.let { Metrics.formatBytes(it.first) + "/s" } ?: "-")
        InfoRow("Tráfico actual ↑", speed?.let { Metrics.formatBytes(it.second) + "/s" } ?: "-")
        LineChart(history, (history.maxOrNull() ?: 1f).coerceAtLeast(1f))
    }
    SettingsButton("Ajustes Wi-Fi", Settings.ACTION_WIFI_SETTINGS)
}

@Composable
private fun BatteryTool() {
    val context = LocalContext.current
    val b = polled(3000L, SystemReaders.battery(context)) { SystemReaders.battery(context) }
    NeonPanel("Batería") {
        InfoRow("Nivel", b.percent?.let { "$it%" } ?: "No disponible")
        InfoRow("Cargando", if (b.charging) "Sí" else "No")
        InfoRow("Temperatura", b.temperature?.let { "$it °C" } ?: "No disponible")
        InfoRow("Voltaje", b.voltageMv?.let { "$it mV" } ?: "No disponible")
        InfoRow("Tecnología", b.technology ?: "No informada")
        InfoRow("Salud informada", b.health)
    }
    SettingsButton("Ahorro de batería", Settings.ACTION_BATTERY_SAVER_SETTINGS)
}

@Composable
private fun RecordTool() {
    NeonPanel("Grabación de pantalla") {
        Note("Android no ofrece un acceso directo público al grabador del sistema. En Samsung: desliza dos dedos desde arriba y toca \"Grabar pantalla\". Si no aparece, edita los botones del panel rápido y añádelo. También puedes usar Game Booster de Samsung.")
    }
    SettingsButton("Abrir Ajustes", Settings.ACTION_SETTINGS)
}

@Composable
private fun RotationTool() {
    val context = LocalContext.current
    val state = polled(700L, false to true) { Actions.canWriteSettings(context) to Actions.autoRotate(context) }
    NeonPanel("Bloqueo de orientación") {
        InfoRow("Rotación automática", if (state.second) "Activada" else "Bloqueada")
        if (!state.first) {
            Note("Para bloquear la rotación del teléfono, Android pide el permiso \"Modificar ajustes del sistema\". Solo se cambia la rotación.")
            NeonButton("Conceder permiso", Modifier.fillMaxWidth(), active = true) { Actions.requestWriteSettings(context) }
        } else {
            NeonButton("Bloquear vertical", Modifier.fillMaxWidth()) { Actions.lockOrientation(context, Orientation.PORTRAIT) }
            NeonButton("Bloquear horizontal", Modifier.fillMaxWidth()) { Actions.lockOrientation(context, Orientation.LANDSCAPE) }
            NeonButton("Rotación automática", Modifier.fillMaxWidth()) { Actions.setRotation(context, true, Actions.userRotation(context)) }
        }
        Note("Algunos juegos imponen su propia orientación.")
    }
}

private fun notificationsAllowed(context: Context) = Build.VERSION.SDK_INT < 33 ||
    context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

@Composable
private fun ReminderTool() {
    val context = LocalContext.current
    var pending by remember { mutableStateOf(0) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            Actions.scheduleReminder(context, pending)
            Actions.toast(context, "Recordatorio en unos $pending minutos")
        } else Actions.toast(context, "Sin permiso de notificaciones no se puede avisar")
    }
    NeonPanel("Recordatorios") {
        Note("El permiso de notificaciones se usa solo para avisarte. La hora es aproximada para ahorrar batería. Para un recordatorio ligado a un juego, usa sus Ajustes en la biblioteca.")
        listOf(15, 30, 60, 90).forEach { minutes ->
            NeonButton("Avisar en $minutes minutos", Modifier.fillMaxWidth()) {
                pending = minutes
                if (notificationsAllowed(context)) {
                    Actions.scheduleReminder(context, minutes)
                    Actions.toast(context, "Recordatorio en unos $minutes minutos")
                } else if (Build.VERSION.SDK_INT >= 33) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        NeonButton("Cancelar recordatorio", Modifier.fillMaxWidth()) {
            Actions.cancelReminder(context)
            Actions.toast(context, "Recordatorio cancelado")
        }
    }
}

@Composable
private fun GamepadTool(model: AppViewModel) {
    val pads = polled(1500L, emptyList()) { SystemReaders.gamepads() }
    NeonPanel("Mandos conectados") {
        if (pads.isEmpty()) Note("No se detecta ningún mando.")
        pads.forEach { Text(it) }
    }
    NeonPanel("Prueba de botones") {
        if (model.keyLog.isEmpty()) Note("Pulsa un botón del mando.")
        model.keyLog.forEach { Text(it, fontSize = 13.sp) }
        Note("Dark Magic no reasigna controles dentro de los juegos.")
    }
    SettingsButton("Ajustes Bluetooth", Settings.ACTION_BLUETOOTH_SETTINGS)
}

@Composable
private fun MaintenanceTool() {
    val context = LocalContext.current
    var result by remember { mutableStateOf<String?>(null) }
    val storage = polled(3000L, SystemReaders.storage()) { SystemReaders.storage() }
    NeonPanel("Optimización segura") {
        InfoRow("Almacenamiento libre", Metrics.formatBytes(storage.second))
        PerfBar(1f - storage.second.toFloat() / storage.first, false)
        NeonButton("Limpiar caché de Dark Magic", Modifier.fillMaxWidth(), active = true) {
            val files = context.cacheDir.walkBottomUp().filter { it.isFile }.toList()
            var freed = 0L
            files.forEach { val size = it.length(); if (it.delete()) freed += size }
            result = "Liberado: ${Metrics.formatBytes(freed)}"
        }
        result?.let { Text(it) }
        Note("Android no permite a una app borrar la caché de otras ni cerrar sus procesos de forma fiable. Usa los accesos oficiales.")
    }
    SettingsButton("Administrar almacenamiento", Settings.ACTION_INTERNAL_STORAGE_SETTINGS)
    SettingsButton("Administrar aplicaciones", Settings.ACTION_APPLICATION_SETTINGS)
    SettingsButton("Ahorro de batería", Settings.ACTION_BATTERY_SAVER_SETTINGS)
}

@Composable
private fun CoolingTool(model: AppViewModel) {
    TempTool(model)
    NeonPanel("Refrigeración / Ventilador") {
        Note("Dark Magic no controla ventiladores. El Galaxy A16 no tiene ventilador interno y una app no puede enfriar el teléfono.")
        Note("Si está caliente: pausa el juego, quita la funda, evita jugar mientras carga, baja el brillo y los gráficos.")
        NeonButton("Activar POWER SAVE en Dark Magic", Modifier.fillMaxWidth()) { model.chooseProfile(Profile.POWER_SAVE) }
    }
}

@Composable
private fun SettingsTool(model: AppViewModel) {
    val context = LocalContext.current
    NeonPanel("Configuración") {
        SwitchRow("Animaciones", model.animations) { model.changeAnimations(it) }
        SwitchRow("Modo inmersivo en Dark Magic", model.immersive) { model.changeImmersive(it) }
    }
    Profiles(model)
    NeonPanel("Permisos") {
        Note("No molestar: silenciar interrupciones al jugar. Modificar ajustes: bloquear rotación. Notificaciones: recordatorios. Todos son opcionales. La app no usa Internet ni root.")
        NeonButton("No molestar", Modifier.fillMaxWidth()) { Actions.requestDnd(context) }
        NeonButton("Modificar ajustes del sistema", Modifier.fillMaxWidth()) { Actions.requestWriteSettings(context) }
        NeonButton("Información de la app", Modifier.fillMaxWidth()) {
            Actions.openSettings(context, Settings.ACTION_APPLICATION_DETAILS_SETTINGS, ownPackage = true)
        }
    }
}
