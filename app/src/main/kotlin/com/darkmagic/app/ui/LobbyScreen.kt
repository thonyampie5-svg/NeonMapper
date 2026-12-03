package com.darkmagic.app.ui

import android.Manifest
import android.os.Build
import android.provider.Settings
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.darkmagic.core.GameConfig
import com.darkmagic.core.Metrics
import com.darkmagic.core.Orientation
import com.darkmagic.core.Profile
import com.darkmagic.app.AppViewModel
import com.darkmagic.app.R
import com.darkmagic.app.Tool
import com.darkmagic.app.data.AppEntry
import com.darkmagic.app.data.SortMode
import com.darkmagic.app.system.Actions
import com.darkmagic.app.system.OverlayService
import com.darkmagic.app.system.Shell
import com.darkmagic.app.system.SystemReaders
import java.util.Date

@Composable
fun LobbyScreen(model: AppViewModel) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth > maxHeight && maxWidth >= 600.dp) {
            Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Header()
                    Status(model)
                }
                Column(Modifier.weight(1.2f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Games(model)
                    Profiles(model)
                    QuickButtons(model)
                }
            }
        } else {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Header()
                Status(model)
                Games(model)
                Profiles(model)
                QuickButtons(model)
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}

@Composable
private fun Header() {
    val context = LocalContext.current
    val time = polled(1000L, "--:--") { DateFormat.getTimeFormat(context).format(Date()) }
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(R.drawable.ic_foreground), null, Modifier.size(46.dp))
                Text("DARK ", fontSize = 26.sp, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic, color = White)
                Text("MAGIC", fontSize = 26.sp, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic, color = Neon)
            }
            Text("GAMING SPACE V2.1", fontSize = 10.sp, letterSpacing = 3.sp, color = Silver)
            Text(SystemReaders.deviceName(), fontSize = 12.sp, color = White)
        }
        Text(time, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = White)
    }
}

@Composable
private fun Status(model: AppViewModel) {
    val context = LocalContext.current
    val interval = model.profile.refreshMillis
    val ram = polled(interval, SystemReaders.ram(context)) { SystemReaders.ram(context) }
    val battery = polled(5000L, SystemReaders.battery(context)) { SystemReaders.battery(context) }
    val network = polled(3000L, SystemReaders.network(context)) { SystemReaders.network(context) }
    val cores = polled(interval, emptyList()) { SystemReaders.cores() }
    val fastest = cores.mapNotNull { it.currentMhz }.maxOrNull()

    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Reactor(ram.usedPercent, "RAM EN USO", model.motion)
    }
    NeonPanel("Estado del sistema") {
        InfoRow("Batería", (battery.percent?.let { "$it%" } ?: "No disponible") + if (battery.charging) " · cargando" else "")
        InfoRow("Wi-Fi", if (network.wifi) "Conectado" else "No activo (${network.type})")
        InfoRow("RAM libre", "${Metrics.formatBytes(ram.available)} de ${Metrics.formatBytes(ram.total)}")
        PerfBar(ram.usedPercent / 100f, model.motion)
        InfoRow("Procesador", SystemReaders.processorName())
        InfoRow("Núcleos / frecuencia máx. actual", "${Runtime.getRuntime().availableProcessors()} / " + (fastest?.let { "$it MHz" } ?: "no accesible"))
        InfoRow("Estado térmico", SystemReaders.thermalLabel(SystemReaders.thermalStatus(context)))
    }
}

@Composable
fun GameIcon(app: AppEntry, size: Int) {
    val image = remember(app.packageName) { app.icon?.asImageBitmap() }
    if (image != null) Image(image, app.label, Modifier.size(size.dp).clip(PanelShape))
    else Box(Modifier.size(size.dp).background(DeepRed, PanelShape), contentAlignment = Alignment.Center) {
        Text(app.label.take(1), fontWeight = FontWeight.Black)
    }
}

@Composable
private fun Games(model: AppViewModel) {
    val context = LocalContext.current
    var configuring by remember { mutableStateOf<AppEntry?>(null) }
    val games = model.games
    val current = games.firstOrNull { it.packageName == model.selected } ?: games.firstOrNull()

    NeonPanel("Biblioteca de juegos") {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SortMode.entries.forEach { mode ->
                NeonButton(mode.title, Modifier.weight(1f), active = model.sort == mode) { model.changeSort(mode) }
            }
        }
        if (games.isEmpty()) {
            Note(if (model.loading) "Cargando aplicaciones…" else "Tu biblioteca está vacía. Pulsa AÑADIR JUEGOS.")
        } else {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                games.forEach { game ->
                    val chosen = game.packageName == current?.packageName
                    Column(
                        Modifier.width(92.dp)
                            .border(if (chosen) 2.dp else 1.dp, if (chosen) Neon else Metal, PanelShape)
                            .clickable { model.selected = game.packageName }
                            .padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        GameIcon(game, 60)
                        Text(
                            (if (game.packageName in model.favorites) "★ " else "") + game.label,
                            fontSize = 11.sp, maxLines = 2, minLines = 2,
                            overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
        if (current != null) {
            NeonButton("▶  START GAME · ${current.label}", Modifier.fillMaxWidth(), active = true) {
                model.launchGame(context, current.packageName)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                NeonButton(if (current.packageName in model.favorites) "★ Favorito" else "☆ Favorito", Modifier.weight(1f)) {
                    model.toggleFavorite(current.packageName)
                }
                NeonButton("Ajustes", Modifier.weight(1f)) { configuring = current }
                NeonButton("Quitar", Modifier.weight(1f)) { model.toggleLibrary(current.packageName) }
            }
        }
        NeonButton("+ AÑADIR JUEGOS", Modifier.fillMaxWidth()) { model.tool = Tool.GAMES }
    }
    configuring?.let { game -> ConfigDialog(model, game) { configuring = null } }
}

@Composable
private fun ConfigDialog(model: AppViewModel, game: AppEntry, close: () -> Unit) {
    val context = LocalContext.current
    var config by remember { mutableStateOf(model.store.config(game.packageName)) }
    val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) Actions.toast(context, "Sin permiso de notificaciones no se mostrará el recordatorio")
    }
    AlertDialog(
        onDismissRequest = close,
        containerColor = Panel,
        title = { Text(game.label) },
        confirmButton = {
            TextButton({ model.store.saveConfig(game.packageName, config); close() }) { Text("Guardar") }
        },
        dismissButton = { TextButton(close) { Text("Cancelar") } },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Note("Perfil")
                Profile.entries.forEach {
                    NeonButton(it.title, Modifier.fillMaxWidth(), active = config.profile == it) { config = config.copy(profile = it) }
                }
                SwitchRow("No molestar durante el juego", config.doNotDisturb) {
                    config = config.copy(doNotDisturb = it)
                    if (it && !Actions.canControlDnd(context)) Actions.requestDnd(context)
                }
                Note("Orientación (requiere \"Modificar ajustes del sistema\")")
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Orientation.entries.forEach {
                        NeonButton(it.title, Modifier.weight(1f), active = config.orientation == it) {
                            config = config.copy(orientation = it)
                            if (it != Orientation.SYSTEM && !Actions.canWriteSettings(context)) Actions.requestWriteSettings(context)
                        }
                    }
                }
                Note("Recordatorio de descanso")
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(0, 30, 60, 90).forEach {
                        NeonButton(if (it == 0) "No" else "$it m", Modifier.weight(1f), active = config.reminderMinutes == it) {
                            config = config.copy(reminderMinutes = it)
                            if (it > 0 && Build.VERSION.SDK_INT >= 33) notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                }
                Note("Modo píxel (resolución reducida, requiere Shizuku)")
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(100, 75, 60, 45).forEach {
                        NeonButton(if (it == 100) "No" else "$it%", Modifier.weight(1f), active = config.pixelPercent == it) {
                            config = config.copy(pixelPercent = it)
                            if (it < 100 && !Shell.ready()) Shell.requestPermission(context)
                        }
                    }
                }
                SwitchRow("Abrir menú flotante", config.floatingMenu) {
                    config = config.copy(floatingMenu = it)
                    if (it && !OverlayService.allowed(context)) OverlayService.requestPermission(context)
                }
                TextButton({ config = GameConfig() }) { Text("Restablecer") }
            }
        },
    )
}

@Composable
fun Profiles(model: AppViewModel) {
    NeonPanel("Perfil de rendimiento") {
        Profile.entries.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { NeonButton(it.title, Modifier.weight(1f), active = model.profile == it) { model.chooseProfile(it) } }
            }
        }
        Note(model.profile.description)
        Note("Los perfiles no cambian la velocidad del procesador ni garantizan más FPS.")
    }
}

@Composable
private fun QuickButtons(model: AppViewModel) {
    val context = LocalContext.current
    val buttons: List<Pair<String, () -> Unit>> = listOf(
        "MENÚ FLOTANTE" to { model.tool = Tool.FLOATING },
        "MIRAS" to { model.tool = Tool.CROSSHAIR },
        "MACROS" to { model.tool = Tool.MACRO },
        "WIFI" to { Actions.openSettings(context, Settings.ACTION_WIFI_SETTINGS) },
        "ACTIVE MODE" to { model.chooseProfile(Profile.BOOST) },
        "DEFAULT" to { model.chooseProfile(Profile.BALANCED) },
        "INFO" to { model.tool = Tool.DEVICE },
        "COOLING" to { model.tool = Tool.COOLING },
        "FAN" to { model.tool = Tool.COOLING },
        "ROTATION LOCK" to { model.tool = Tool.ROTATION },
        "SCREEN RECORDER" to { model.tool = Tool.RECORD },
        "OPTIMIZE" to { model.tool = Tool.MAINTENANCE },
        "TOUCH ACCELERATION" to { model.tool = Tool.TOUCH },
        "REMINDER" to { model.tool = Tool.REMINDER },
        "GAMEPAD" to { model.tool = Tool.GAMEPAD },
    )
    NeonPanel("Accesos rápidos") {
        buttons.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { (title, action) -> NeonButton(title, Modifier.weight(1f).height(56.dp), onClick = action) }
            }
        }
    }
}
