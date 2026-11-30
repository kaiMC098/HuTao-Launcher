/*
 * HuTao-launcher
 * Copyright (C) 2025-2026 kaiMC098 & contributors
 * Licensed under GNU GPLv3.
 */

package com.hutao.launcher.rust

import com.hutao.launcher.game.renderer.renderers.GL4ESRenderer
import com.hutao.launcher.game.renderer.renderers.NGGL4ESRenderer
import junit.framework.TestCase.assertEquals
import junit.framework.TestCase.assertFalse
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

    @Test
    fun patchOptionsContentPreservesUserSettingsAndFixesGraphics() {
        val legacyOptions = """
            fov:0.5
            renderDistance:4
            fancyGraphics:false
            ao:0
            mipmapLevels:0
            key_key.attack:key.mouse.left
        """.trimIndent()

        val patched = HuTaoOptimizer.patchOptionsContent(legacyOptions, GraphicsPreset.HD_QUALITY)
        assertTrue(patched.contains("fov:0.5"))
        assertTrue(patched.contains("key_key.attack:key.mouse.left"))
        assertTrue(patched.contains("renderDistance:12"))
        assertTrue(patched.contains("fancyGraphics:true"))
        assertTrue(patched.contains("ao:2"))
        assertTrue(patched.contains("mipmapLevels:4"))
        assertFalse(patched.contains("ao:0"))
    }

    @Test
    fun rendererMappingResolvesBuiltInRenderers() {
        assertEquals(
            NGGL4ESRenderer.getUniqueIdentifier(),
            HuTaoOptimizer.resolveRendererUniqueId("opengles3")
        )
        assertEquals(
            GL4ESRenderer.getUniqueIdentifier(),
            HuTaoOptimizer.resolveRendererUniqueId("opengles2")
        )
        assertTrue(HuTaoOptimizer.resolveRendererDisplayName("opengles3").contains("Krypton Wrapper"))
    }
}
