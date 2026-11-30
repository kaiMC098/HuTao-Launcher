/*
 * HuTao-launcher
 * Copyright (C) 2025-2026 kaiMC098 & contributors
 * Licensed under GNU GPLv3.
 */

package com.hutao.launcher.utils.logging

import junit.framework.TestCase.assertEquals
import junit.framework.TestCase.assertNotNull
import junit.framework.TestCase.assertTrue
import org.junit.Test

class HuTaoErrorAnalyzerTest {

    @Test
    fun detectsJavaVersionMismatchWithExactVersion() {
        val log = """
            [main/ERROR]: Failed to start Minecraft
            java.lang.UnsupportedClassVersionError: net/minecraft/client/main/Main has been compiled by a more recent version of the Java Runtime (class file version 65.0), this version of the Java Runtime only recognizes class file versions up to 61.0
        """.trimIndent()

        val vi = HuTaoErrorAnalyzer.analyzeText(log, isVietnamese = true)
        assertEquals(ErrorCategory.JAVA_VERSION, vi.category)
        assertTrue(vi.title.contains("Java 21"))
        assertTrue(vi.fixSteps.any { it.contains("Java 21") })
        assertNotNull(vi.matchedLogSnippet)
    }

    @Test
    fun detectsRendererOpenGlAndVulkanErrors() {
        val log = """
            [Render thread/ERROR]: GLFW error 65542: WGL: The driver does not appear to support OpenGL
            at org.lwjgl.glfw.GLFW.glfwCreateWindow
        """.trimIndent()

        val vi = HuTaoErrorAnalyzer.analyzeText(log, isVietnamese = true)
        assertEquals(ErrorCategory.RENDERER_GPU, vi.category)
        assertTrue(vi.fixSteps.any { it.contains("Krypton Wrapper") })
    }

    @Test
    fun detectsModLoaderAndMixinErrors() {
        val log = """
            [main/ERROR]: Mixin apply for mod sodium-extra failed mixins.sodium-extra.json:MixinWorldRenderer
            org.spongepowered.asm.mixin.transformer.throwables.MixinTransformerError: An unexpected critical error was encountered
        """.trimIndent()

        val en = HuTaoErrorAnalyzer.analyzeText(log, isVietnamese = false)
        assertEquals(ErrorCategory.MOD_CONFLICT, en.category)
        assertTrue(en.title.contains("sodium-extra"))
        assertTrue(en.fixSteps.isNotEmpty())
    }

    @Test
    fun detectsOutOfMemoryAndExit137() {
        val oom = HuTaoErrorAnalyzer.analyzeText("java.lang.OutOfMemoryError: Java heap space", isVietnamese = true)
        assertEquals(ErrorCategory.OUT_OF_MEMORY, oom.category)

        val killed = HuTaoErrorAnalyzer.analyzeText("Process exited unexpectedly", exitCode = 137, isVietnamese = true)
        assertEquals(ErrorCategory.OUT_OF_MEMORY, killed.category)
        assertTrue(killed.fixSteps.any { it.contains("RAM") })
    }

    @Test
    fun detectsNetworkAndStorageErrors() {
        val net = HuTaoErrorAnalyzer.analyzeText("HTTP 403 Forbidden from api.curseforge.com", isVietnamese = false)
        assertEquals(ErrorCategory.NETWORK_AUTH, net.category)

        val disk = HuTaoErrorAnalyzer.analyzeText("java.io.IOException: No space left on device", isVietnamese = true)
        assertEquals(ErrorCategory.STORAGE_PERMISSION, disk.category)
    }
}
