/*
 * HuTao-launcher
 * Copyright (C) 2025-2026 kaiMC098 & contributors
 * Licensed under GNU GPLv3.
 */

package com.hutao.launcher.rust

import junit.framework.TestCase.assertEquals
import junit.framework.TestCase.assertTrue
import org.junit.Test

class HuTaoOptimizerTest {

    @Test
    fun computeRecommendedJvmRamRespectsTierCapsAndHeadroom() {
        assertEquals(1024, HuTaoOptimizer.computeRecommendedJvmRamMb(2048L, 1200L))
        assertEquals(1536, HuTaoOptimizer.computeRecommendedJvmRamMb(4096L, 2800L))
        assertEquals(2304, HuTaoOptimizer.computeRecommendedJvmRamMb(6144L, 4200L))
        assertEquals(3072, HuTaoOptimizer.computeRecommendedJvmRamMb(8192L, 5800L))
        assertEquals(4096, HuTaoOptimizer.computeRecommendedJvmRamMb(12288L, 8400L))
        assertTrue(HuTaoOptimizer.computeRecommendedJvmRamMb(8192L, 2000L) <= 1536)
    }
}
