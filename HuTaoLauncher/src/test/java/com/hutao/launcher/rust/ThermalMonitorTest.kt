/*
 * HuTao-launcher
 * Copyright (C) 2025-2026 kaiMC098 & contributors
 * Licensed under GNU GPLv3.
 */

package com.hutao.launcher.rust

import junit.framework.TestCase.assertEquals
import org.junit.Test

class ThermalMonitorTest {

    @Test
    fun classifyTemperatureThresholds() {
        assertEquals(ThermalLevel.NORMAL, ThermalMonitor.classify(0f, 0))
        assertEquals(ThermalLevel.NORMAL, ThermalMonitor.classify(36.2f, 0))
        assertEquals(ThermalLevel.WARM, ThermalMonitor.classify(39.5f, 0))
        assertEquals(ThermalLevel.WARM, ThermalMonitor.classify(42.9f, 0))
        assertEquals(ThermalLevel.HOT, ThermalMonitor.classify(43.0f, 0))
        assertEquals(ThermalLevel.HOT, ThermalMonitor.classify(46.4f, 0))
        assertEquals(ThermalLevel.CRITICAL, ThermalMonitor.classify(46.5f, 0))
        assertEquals(ThermalLevel.CRITICAL, ThermalMonitor.classify(52.0f, 0))
    }
}
