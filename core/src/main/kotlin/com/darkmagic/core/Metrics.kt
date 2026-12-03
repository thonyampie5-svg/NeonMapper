package com.darkmagic.core

import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Memoria en bytes. Todos los valores derivan de lo que informa el sistema. */
data class RamInfo(val total: Long, val available: Long) {
    val used: Long get() = (total - available).coerceAtLeast(0)
    val usedPercent: Int get() = if (total <= 0) 0 else (used * 100.0 / total).roundToInt().coerceIn(0, 100)
}

data class FrameStats(val fps: Double, val averageMs: Double, val worstMs: Double, val stability: Int, val slowFrames: Int)

object Metrics {
    /** cpufreq entrega kHz. Devuelve MHz o null si el texto no es un valor válido. */
    fun khzToMhz(text: String?): Int? =
        text?.trim()?.toLongOrNull()?.takeIf { it > 0 }?.let { (it / 1000).toInt() }

    /** Las zonas térmicas usan milésimas, décimas o grados. Valores imposibles se descartan. */
    fun parseTemperature(text: String?): Double? {
        val raw = text?.trim()?.toDoubleOrNull() ?: return null
        val celsius = when {
            raw >= 1000 -> raw / 1000
            raw >= 200 -> raw / 10
            else -> raw
        }
        return celsius.takeIf { it > 0 && it < 150 }
    }

    /** Estadísticas a partir de duraciones de fotograma en nanosegundos. */
    fun frameStats(durationsNanos: List<Long>, refreshHz: Double): FrameStats? {
        val ms = durationsNanos.filter { it > 0 }.map { it / 1_000_000.0 }
        if (ms.size < 2) return null
        val average = ms.average()
        val deviation = sqrt(ms.sumOf { (it - average) * (it - average) } / ms.size)
        val budget = if (refreshHz > 0) 1000.0 / refreshHz else 1000.0 / 60
        return FrameStats(
            fps = 1000.0 / average,
            averageMs = average,
            worstMs = ms.maxOrNull() ?: average,
            stability = (100 - deviation / average * 100).roundToInt().coerceIn(0, 100),
            slowFrames = ms.count { it > budget * 1.5 },
        )
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val units = listOf("KB", "MB", "GB", "TB")
        var value = bytes / 1024.0
        var index = 0
        while (value >= 1024 && index < units.lastIndex) {
            value /= 1024
            index++
        }
        val tenths = (value * 10).roundToInt()
        return "${tenths / 10}.${tenths % 10} ${units[index]}"
    }

    fun push(history: List<Float>, value: Float, limit: Int = 40): List<Float> = (history + value).takeLast(limit)
}
