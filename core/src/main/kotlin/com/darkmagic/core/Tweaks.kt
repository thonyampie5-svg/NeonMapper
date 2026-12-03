package com.darkmagic.core

import kotlin.math.roundToInt

/** Estado de pantalla informado por "wm size" y "wm density". */
data class DisplayState(
    val physicalWidth: Int,
    val physicalHeight: Int,
    val overrideSize: Pair<Int, Int>?,
    val physicalDensity: Int,
    val overrideDensity: Int?,
) {
    val width: Int get() = overrideSize?.first ?: physicalWidth
    val height: Int get() = overrideSize?.second ?: physicalHeight
    val density: Int get() = overrideDensity ?: physicalDensity
}

data class TapPoint(val x: Int, val y: Int)

object Tweaks {
    const val MIN_DPI = 120
    const val MAX_DPI = 640

    fun parseDisplay(size: String, density: String): DisplayState? {
        fun pair(label: String) = Regex("$label size:\\s*(\\d+)x(\\d+)").find(size)
            ?.let { it.groupValues[1].toInt() to it.groupValues[2].toInt() }
        fun dpi(label: String) = Regex("$label density:\\s*(\\d+)").find(density)?.groupValues?.get(1)?.toInt()
        val physical = pair("Physical") ?: return null
        val physicalDensity = dpi("Physical") ?: return null
        return DisplayState(physical.first, physical.second, pair("Override"), physicalDensity, dpi("Override"))
    }

    /** Resolución y DPI reducidos en la misma proporción, para el modo píxel. */
    fun pixelMode(state: DisplayState, percent: Int): Pair<Pair<Int, Int>, Int> {
        val factor = percent.coerceIn(40, 100) / 100.0
        fun even(v: Int) = (v * factor).roundToInt() / 2 * 2
        val densityFactor = even(state.width).toDouble() / state.width
        return (even(state.width) to even(state.height)) to
            (state.density * densityFactor).roundToInt().coerceIn(MIN_DPI, MAX_DPI)
    }

    fun encodePoints(points: List<TapPoint>): String = points.joinToString(";") { "${it.x},${it.y}" }

    fun decodePoints(text: String?): List<TapPoint> = text.orEmpty().split(";").mapNotNull {
        val p = it.split(",")
        val x = p.getOrNull(0)?.toIntOrNull()
        val y = p.getOrNull(1)?.toIntOrNull()
        if (x == null || y == null) null else TapPoint(x, y)
    }.take(20)
}
