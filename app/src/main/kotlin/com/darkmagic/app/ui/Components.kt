package com.darkmagic.app.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlin.math.cos
import kotlin.math.sin

val Black = Color(0xFF050507)
val Panel = Color(0xFF121216)
val Metal = Color(0xFF3A3B43)
val Silver = Color(0xFFA6A8B3)
val Neon = Color(0xFFFF1F3D)
val DeepRed = Color(0xFF5C0715)
val White = Color(0xFFF5F5F7)

@Composable
fun GameTheme(content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = darkColorScheme(
        primary = Neon, onPrimary = White, secondary = Silver,
        background = Black, onBackground = White,
        surface = Panel, onSurface = White,
        surfaceVariant = Panel, onSurfaceVariant = Silver,
        outline = Metal,
    ),
    content = content,
)

/** Repite una lectura solo mientras la pantalla está visible. */
@Composable
fun <T> polled(intervalMillis: Long, initial: T, read: () -> T): T {
    val owner = LocalLifecycleOwner.current
    val reader by rememberUpdatedState(read)
    val value by produceState(initial, intervalMillis, owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (isActive) {
                value = withContext(Dispatchers.IO) { reader() }
                delay(intervalMillis)
            }
        }
    }
    return value
}

val PanelShape = CutCornerShape(topStart = 16.dp, bottomEnd = 16.dp)

@Composable
fun NeonPanel(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(PanelShape)
            .background(Brush.linearGradient(listOf(Color(0xFF1B1216), Panel)))
            .border(BorderStroke(1.dp, Brush.linearGradient(listOf(Neon, Metal, DeepRed))), PanelShape)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(title.uppercase(), color = Neon, fontWeight = FontWeight.Black, fontSize = 13.sp, letterSpacing = 2.sp)
        content()
    }
}

@Composable
fun NeonButton(text: String, modifier: Modifier = Modifier, active: Boolean = false, onClick: () -> Unit) {
    val shape = CutCornerShape(topStart = 10.dp, bottomEnd = 10.dp)
    Box(
        modifier
            .clip(shape)
            .background(if (active) Brush.horizontalGradient(listOf(Neon, DeepRed)) else Brush.horizontalGradient(listOf(Panel, Color(0xFF202027))))
            .border(1.dp, if (active) Neon else Metal, shape)
            .clickable(onClick = onClick)
            .heightIn(min = 44.dp)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = White, fontWeight = FontWeight.Bold, fontSize = 12.sp, textAlign = TextAlign.Center)
    }
}

@Composable
fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, Modifier.weight(1f), color = Silver, fontSize = 13.sp)
        Text(value, Modifier.weight(1.3f), color = White, fontSize = 13.sp, fontFamily = FontFamily.Monospace, textAlign = TextAlign.End)
    }
}

@Composable
fun Note(text: String) = Text(text, color = Silver, fontSize = 12.sp, lineHeight = 17.sp)

@Composable
fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), fontSize = 14.sp)
        Switch(checked, onChange)
    }
}

@Composable
fun PerfBar(fraction: Float, motion: Boolean) {
    val shown by animateFloatAsState(fraction.coerceIn(0f, 1f), if (motion) tween(500) else snap(), label = "bar")
    Canvas(Modifier.fillMaxWidth().height(12.dp)) {
        val segments = 28
        val width = size.width / segments
        for (i in 0 until segments) {
            val on = i < (shown * segments + 0.5f).toInt()
            drawRect(if (on) Neon else Metal.copy(alpha = 0.45f), Offset(i * width, 0f), Size(width * 0.7f, size.height))
        }
    }
}

/** Gráfico de línea. Los valores van de 0 a [max]. */
@Composable
fun LineChart(values: List<Float>, max: Float) {
    Canvas(Modifier.fillMaxWidth().height(110.dp).background(Black)) {
        for (i in 0..4) {
            val y = size.height * i / 4
            drawLine(Metal.copy(alpha = 0.5f), Offset(0f, y), Offset(size.width, y), 1f)
        }
        if (values.size < 2 || max <= 0f) return@Canvas
        val step = size.width / (values.size - 1)
        val path = Path()
        values.forEachIndexed { i, v ->
            val y = size.height * (1f - (v / max).coerceIn(0f, 1f))
            if (i == 0) path.moveTo(0f, y) else path.lineTo(i * step, y)
        }
        drawPath(path, Neon.copy(alpha = 0.25f), style = Stroke(9f, cap = StrokeCap.Round))
        drawPath(path, Neon, style = Stroke(3f, cap = StrokeCap.Round))
    }
}

fun DrawScope.hexagon(center: Offset, radius: Float, rotation: Float, color: Color, width: Float) {
    val path = Path()
    for (i in 0..5) {
        val a = Math.toRadians((60.0 * i + rotation))
        val x = center.x + radius * cos(a).toFloat()
        val y = center.y + radius * sin(a).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, color, style = Stroke(width))
}

@Composable
private fun spinning(): Pair<Float, Float> {
    val transition = rememberInfiniteTransition(label = "reactor")
    val angle by transition.animateFloat(0f, 360f, infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "angle")
    val pulse by transition.animateFloat(0f, 1f, infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "pulse")
    return angle to pulse
}

/** Reactor central. El anillo exterior refleja el porcentaje real de RAM usada. */
@Composable
fun Reactor(percent: Int, caption: String, motion: Boolean, modifier: Modifier = Modifier) {
    val (angle, pulse) = if (motion) spinning() else (0f to 0.5f)
    Box(modifier.size(220.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val r = size.minDimension / 2
            drawCircle(Brush.radialGradient(listOf(Neon.copy(alpha = 0.18f + 0.22f * pulse), Color.Transparent), center, r), r)
            val inset = r * 0.08f
            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
            drawArc(Metal, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(r * 0.06f))
            drawArc(Neon, -90f, percent * 3.6f, false, Offset(inset, inset), arcSize, style = Stroke(r * 0.06f, cap = StrokeCap.Round))
            for (i in 0 until 8) {
                drawArc(
                    White.copy(alpha = 0.7f), angle + i * 45f, 16f, false,
                    Offset(r * 0.2f, r * 0.2f), Size(size.width - r * 0.4f, size.height - r * 0.4f), style = Stroke(3f),
                )
            }
            hexagon(center, r * 0.66f, -angle, Neon, 4f)
            hexagon(center, r * 0.55f, angle, DeepRed, 7f)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$percent%", fontSize = 38.sp, fontWeight = FontWeight.Black, color = White)
            Text(caption, fontSize = 11.sp, color = Silver, letterSpacing = 2.sp)
        }
    }
}
