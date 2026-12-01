/*
 * HuTao-launcher
 * Copyright (C) 2025-2026 kaiMC098 & contributors
 * Licensed under GNU GPLv3.
 */

package com.hutao.launcher.utils.animation

import junit.framework.TestCase.assertEquals
import junit.framework.TestCase.assertTrue
import org.junit.Test

class SwapTimelineTest {

    @Test
    fun timelineWindowIsSnappyAndConsistent() {
        assertEquals(
            SwapTimeline.EXIT_ITEM + SwapTimeline.EXIT_STAGGER_CAP,
            SwapTimeline.EXIT_WINDOW
        )
        assertTrue(SwapTimeline.EXIT_WINDOW + SwapTimeline.GAP <= 100)
        assertTrue(SwapTimeline.ENTER_ITEM > SwapTimeline.EXIT_ITEM)
        assertTrue(SwapTimeline.ENTER_ALPHA <= SwapTimeline.ENTER_ITEM)
    }
}
