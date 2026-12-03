package com.darkmagic.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CoreTest {
    @Test fun ram() {
        assertEquals(75, RamInfo(4000, 1000).usedPercent)
        assertEquals(0, RamInfo(0, 0).usedPercent)
    }

    @Test fun parsers() {
        assertEquals(1800, Metrics.khzToMhz("1800000\n"))
        assertNull(Metrics.khzToMhz("x"))
        assertEquals(36.5, Metrics.parseTemperature("36500"))
        assertEquals(36.5, Metrics.parseTemperature("365"))
        assertNull(Metrics.parseTemperature("-40000"))
        assertEquals("1.5 KB", Metrics.formatBytes(1536))
    }

    @Test fun frames() {
        val s = Metrics.frameStats(List(10) { 16_666_667L }, 60.0)!!
        assertEquals(100, s.stability)
        assertEquals(0, s.slowFrames)
        assertNull(Metrics.frameStats(emptyList(), 60.0))
    }

    @Test fun config() {
        val c = GameConfig(Profile.BOOST, true, Orientation.LANDSCAPE, 45)
        assertEquals(c, GameConfig.decode(c.encode()))
        assertEquals(GameConfig(), GameConfig.decode(null))
    }
}
