package com.whiskyxy.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Bg = Color(0xFF070B12)
private val Panel = Color(0xFF101A27)
private val Cyan = Color(0xFF00E5FF)
private val Lime = Color(0xFFB6FF35)
private val Muted = Color(0xFF8EA3B8)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(7, 11, 18)
        window.navigationBarColor = android.graphics.Color.rgb(7, 11, 18)
        setContent { WhiskyXYApp() }
    }
}

@Composable
fun WhiskyXYApp() {
    var selected by remember { mutableStateOf("INICIO") }
    var sensX by remember { mutableFloatStateOf(2.60f) }
    var sensY by remember { mutableFloatStateOf(2.70f) }
    var touchGuides by remember { mutableStateOf(false) }
    var performanceMode by remember { mutableStateOf(false) }

    MaterialTheme(
        colorScheme = darkColorScheme(
            background = Bg, surface = Panel, primary = Cyan,
            secondary = Lime, onBackground = Color.White,
            onSurface = Color.White
        )
    ) {
        Surface(Modifier.fillMaxSize(), color = Bg) {
            Column(
                Modifier.fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color(0xFF101D2B), Bg, Color(0xFF080D15))))
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp)
            ) {
                Header()
                Spacer(Modifier.height(18.dp))
                when (selected) {
                    "INICIO" -> {
                        Image(
                            painter = painterResource(R.drawable.whisky_banner),
                            contentDescription = "WHISKY XY banner",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                                .border(1.dp, Cyan.copy(alpha = .4f), RoundedCornerShape(18.dp))
                        )
                        Spacer(Modifier.height(16.dp))
                        Text("CENTRO DE CONTROL", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            MetricCard("FPS", "—", "No disponible", Modifier.weight(1f))
                            MetricCard("CPU", "—", "No disponible", Modifier.weight(1f))
                            MetricCard("RAM", "—", "Android", Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(16.dp))
                        NeonButton("ACTIVAR PERFIL GAMING", performanceMode) { performanceMode = !performanceMode }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            if (performanceMode) "Perfil visual activado. No modifica automáticamente el rendimiento del juego."
                            else "Panel de herramientas y ajustes locales.",
                            color = Muted, fontSize = 12.sp
                        )
                        Spacer(Modifier.height(18.dp))
                        Text("MÓDULOS", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                        Spacer(Modifier.height(10.dp))
                        val modules = listOf(
                            Triple("SENSIBILIDAD XY", "Ajusta y guarda tus valores de referencia.", Icons.Default.Tune),
                            Triple("ASISTENTE DE MIRA", "Guías visuales de práctica.", Icons.Default.GpsFixed),
                            Triple("PANTALLA", "Información de resolución y orientación.", Icons.Default.PhoneAndroid),
                            Triple("SISTEMA", "Información básica del dispositivo.", Icons.Default.Memory),
                            Triple("CONTROLES", "Herramientas de configuración.", Icons.Default.Gamepad),
                            Triple("AJUSTES", "Preferencias de la aplicación.", Icons.Default.Settings)
                        )
                        modules.chunked(2).forEach { pair ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                pair.forEach { (name, desc, icon) ->
                                    ModuleCard(name, desc, icon, Modifier.weight(1f)) {
                                        selected = when (name) {
                                            "SENSIBILIDAD XY" -> "SENSIBILIDAD XY"
                                            "ASISTENTE DE MIRA" -> "ASISTENTE DE MIRA"
                                            "PANTALLA" -> "PANTALLA"
                                            "SISTEMA" -> "SISTEMA"
                                            "CONTROLES" -> "CONTROLES"
                                            else -> "AJUSTES"
                                        }
                                    }
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                            Spacer(Modifier.height(10.dp))
                        }
                    }
                    "SENSIBILIDAD XY" -> {
                        PageTitle("SENSIBILIDAD XY", "Perfiles de sensibilidad manual")
                        ValueSlider("EJE X · HORIZONTAL", sensX, { sensX = it })
                        ValueSlider("EJE Y · VERTICAL", sensY, { sensY = it })
                        NeonButton("RESTABLECER REFERENCIA", false) { sensX = 2.6f; sensY = 2.7f }
                        Spacer(Modifier.height(12.dp))
                        InfoCard("IMPORTANTE", "Estos valores se guardan como referencia dentro de WHISKY XY. Android no permite que una app normal cambie directamente la sensibilidad interna de Free Fire.")
                    }
                    "ASISTENTE DE MIRA" -> {
                        PageTitle("ASISTENTE DE MIRA", "Herramientas visuales de práctica")
                        SwitchRow("Mostrar guía de práctica", touchGuides) { touchGuides = it }
                        InfoCard("USO", "Este módulo puede mostrar referencias visuales dentro de WHISKY XY. No mueve la mira, no automatiza disparos y no modifica el juego.")
                    }
                    "PANTALLA" -> {
                        PageTitle("PANTALLA", "Información y opciones compatibles")
                        InfoCard("ORIENTACIÓN", "La orientación depende de la configuración de Android y de cada juego.")
                        InfoCard("RESOLUCIÓN", "La app puede mostrar información de pantalla. Los cambios globales de resolución o densidad requieren permisos especiales y no están habilitados en esta versión.")
                    }
                    "SISTEMA" -> {
                        PageTitle("SISTEMA", "Información disponible")
                        InfoCard("DISPOSITIVO", "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}")
                        InfoCard("ANDROID", "Versión ${android.os.Build.VERSION.RELEASE} · API ${android.os.Build.VERSION.SDK_INT}")
                        val runtime = Runtime.getRuntime()
                        val total = runtime.maxMemory() / (1024 * 1024)
                        InfoCard("MEMORIA DE LA APP", "Límite aproximado del proceso: ${total} MB. No representa toda la RAM física del teléfono.")
                    }
                    "CONTROLES" -> {
                        PageTitle("CONTROLES", "Accesos y configuración")
                        InfoCard("MAPEO DE TECLAS", "La edición de keymap depende del dispositivo de entrada y de permisos específicos. Esta versión no intercepta ni altera controles del juego.")
                        InfoCard("TOQUES", "Android tiene opciones de desarrollador para mostrar pulsaciones y ubicación del puntero.")
                    }
                    else -> {
                        PageTitle("AJUSTES", "Preferencias de WHISKY XY")
                        InfoCard("VERSIÓN", "WHISKY XY 1.0 · Cyber Edition")
                        InfoCard("PRIVACIDAD", "Esta versión no solicita cuenta, no recopila datos y guarda los ajustes solo en memoria durante la sesión.")
                        InfoCard("COMPATIBILIDAD", "Diseñada para Android 6.0 o superior. La disponibilidad de funciones depende del fabricante.")
                    }
                }
                Spacer(Modifier.height(20.dp))
                NavigationBar(selected) { selected = it }
                Spacer(Modifier.height(8.dp))
                Text("WHISKY XY  •  CYBER EDITION  •  v1.0", color = Color(0xFF526477), fontSize = 10.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
            }
        }
    }
}

@Composable
fun Header() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(
                painter = painterResource(R.drawable.whisky_logo),
                contentDescription = "WHISKY XY",
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(48.dp).clip(RoundedCornerShape(14.dp))
                    .border(1.dp, Cyan.copy(alpha = .7f), RoundedCornerShape(14.dp))
            )
            Spacer(Modifier.width(11.dp))
            Column {
                Text("WHISKY XY", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                Text("CYBER GAMING PANEL", color = Lime, fontSize = 9.sp, letterSpacing = 2.sp)
            }
        }
        Icon(Icons.Default.Bolt, contentDescription = null, tint = Lime, modifier = Modifier.size(30.dp))
    }
}

@Composable
fun MetricCard(label: String, value: String, foot: String, modifier: Modifier = Modifier) {
    Column(modifier.background(Panel, RoundedCornerShape(14.dp)).border(1.dp, Cyan.copy(alpha = .25f), RoundedCornerShape(14.dp)).padding(10.dp)) {
        Text(label, color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Text(value, color = Cyan, fontSize = 22.sp, fontWeight = FontWeight.Black)
        Text(foot, color = Muted, fontSize = 8.sp)
    }
}

@Composable
fun NeonButton(text: String, active: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick, modifier = Modifier.fillMaxWidth().height(52.dp),
        colors = ButtonDefaults.buttonColors(containerColor = if (active) Color(0xFF24412A) else Color(0xFF103541)),
        shape = RoundedCornerShape(13.dp)
    ) { Text(text, color = if (active) Lime else Cyan, fontWeight = FontWeight.Black, letterSpacing = 1.sp) }
}

@Composable
fun ModuleCard(title: String, desc: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier.height(126.dp).background(Panel, RoundedCornerShape(15.dp))
            .border(1.dp, Color(0xFF1B5360), RoundedCornerShape(15.dp))
            .clickable { onClick() }.padding(12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Icon(icon, contentDescription = null, tint = Cyan, modifier = Modifier.size(25.dp))
        Column {
            Text(title, color = Lime, fontSize = 10.sp, fontWeight = FontWeight.Black)
            Text(desc, color = Muted, fontSize = 9.sp, lineHeight = 12.sp)
        }
    }
}

@Composable
fun PageTitle(title: String, subtitle: String) {
    Text(title, color = Cyan, fontSize = 21.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
    Text(subtitle, color = Muted, fontSize = 12.sp)
    Spacer(Modifier.height(18.dp))
}

@Composable
fun ValueSlider(label: String, value: Float, onChange: (Float) -> Unit) {
    Column(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(15.dp)).padding(15.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text("%.2f".format(value), color = Lime, fontSize = 18.sp, fontWeight = FontWeight.Black)
        }
        Slider(value = value, onValueChange = onChange, valueRange = 0.5f..10f, colors = SliderDefaults.colors(thumbColor = Cyan, activeTrackColor = Cyan))
        Text("Rango de referencia: 0.50 – 10.00", color = Muted, fontSize = 10.sp)
    }
    Spacer(Modifier.height(12.dp))
}

@Composable
fun InfoCard(title: String, body: String) {
    Column(Modifier.fillMaxWidth().padding(bottom = 12.dp).background(Panel, RoundedCornerShape(14.dp)).border(1.dp, Cyan.copy(alpha = .2f), RoundedCornerShape(14.dp)).padding(15.dp)) {
        Text(title, color = Lime, fontWeight = FontWeight.Black, fontSize = 12.sp)
        Spacer(Modifier.height(5.dp))
        Text(body, color = Color(0xFFD0DCE6), fontSize = 12.sp, lineHeight = 18.sp)
    }
}

@Composable
fun SwitchRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(14.dp)).padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(title, color = Color.White, fontSize = 13.sp)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun NavigationBar(selected: String, onSelect: (String) -> Unit) {
    val items = listOf("INICIO" to Icons.Default.Home, "SENSIBILIDAD XY" to Icons.Default.Tune, "SISTEMA" to Icons.Default.Memory, "AJUSTES" to Icons.Default.Settings)
    Row(Modifier.fillMaxWidth().background(Color(0xFF0D1722), RoundedCornerShape(16.dp)).padding(5.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
        items.forEach { (name, icon) ->
            val active = selected == name
            Column(
                Modifier.weight(1f).clickable { onSelect(name) }.padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(icon, contentDescription = name, tint = if (active) Cyan else Muted, modifier = Modifier.size(20.dp))
                Text(if (name == "SENSIBILIDAD XY") "XY" else name, color = if (active) Cyan else Muted, fontSize = 8.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
