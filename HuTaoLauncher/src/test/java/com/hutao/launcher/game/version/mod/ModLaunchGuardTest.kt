/*
 * HuTao-launcher
 * Copyright (C) 2025-2026 kaiMC098 & contributors
 * Licensed under GNU GPLv3.
 */

package com.hutao.launcher.game.version.mod

import com.hutao.launcher.game.addons.modloader.ModLoader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ModLaunchGuardTest {

    private fun mod(id: String, fileName: String = "$id.jar"): LocalMod =
        LocalMod(
            modFile = File(fileName),
            fileSize = 0L,
            id = id,
            loader = ModLoader.FABRIC,
            name = id,
            authors = emptyList()
        )

    @Test
    fun unrelatedModsAreSafe() {
        val conflicts = ModLaunchGuard.findBlockingConflicts(
            listOf(mod("sodium"), mod("lithium"), mod("fabric-api"))
        )
        assertTrue(conflicts.isEmpty())
    }

    @Test
    fun optifineAndSodiumAreBlocked() {
        val conflicts = ModLaunchGuard.findBlockingConflicts(listOf(mod("optifine"), mod("sodium")))
        assertEquals(1, conflicts.size)
        assertEquals(listOf("optifine.jar", "sodium.jar"), conflicts.first().modFiles)
    }

    @Test
    fun duplicateRendererIsBlocked() {
        val conflicts = ModLaunchGuard.findBlockingConflicts(listOf(mod("sodium"), mod("embeddium")))
        assertEquals(1, conflicts.size)
    }

    @Test
    fun duplicateModIdIsBlocked() {
        val conflicts = ModLaunchGuard.findBlockingConflicts(
            listOf(mod("sodium", "sodium-1.0.jar"), mod("sodium", "sodium-2.0.jar"))
        )
        assertEquals(1, conflicts.size)
        assertTrue(conflicts.first().reason.contains("multiple enabled files"))
    }

    @Test
    fun disabledCopyIsIgnored() {
        val conflicts = ModLaunchGuard.findBlockingConflicts(
            listOf(
                mod("sodium", "sodium-1.0.jar"),
                mod("sodium", "sodium-2.0.jar.disabled")
            )
        )
        assertTrue(conflicts.isEmpty())
    }
}
