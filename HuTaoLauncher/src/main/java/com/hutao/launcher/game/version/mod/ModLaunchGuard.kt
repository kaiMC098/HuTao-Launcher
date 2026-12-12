/*
 * HuTao-launcher
 * Copyright (C) 2025-2026 kaiMC098 & contributors
 * Licensed under GNU GPLv3.
 */

package com.hutao.launcher.game.version.mod

import java.util.Locale

/**
 * Pre-launch guard for mod sets that cannot possibly work together.
 *
 * Installing many mods is fine, but a handful of combinations are fatal for
 * every renderer: two copies of the same mod, two competing OpenGL
 * replacements, or OptiFine next to Sodium/Iris. The game then dies while
 * creating the GL context, which the user sees as "renderer error". Catching
 * the combination here produces an actionable message instead of a crash log.
 */
object ModLaunchGuard {

    data class BlockingConflict(
        val modFiles: List<String>,
        val reason: String
    )

    /**
     * Pairs that must never be enabled together. IDs are the canonical mod IDs
     * used by the mod metadata (`fabric.mod.json`, `mods.toml`, ...).
     */
    private val mutuallyExclusivePairs: List<Pair<String, String>> = listOf(
        "optifine" to "sodium",
        "optifine" to "embeddium",
        "optifine" to "rubidium",
        "optifine" to "iris",
        "optifine" to "oculus",
        "optifine" to "immediatelyfast",
        "optifabric" to "sodium",
        "optifabric" to "iris",
        "sodium" to "embeddium",
        "sodium" to "rubidium",
        "embeddium" to "rubidium",
        "iris" to "oculus",
        "lithium" to "radium",
        "lithium" to "canary",
        "radium" to "canary",
        "starlight" to "phosphor",
        "starlight" to "scalablelux",
        "phosphor" to "scalablelux"
    )

    /**
     * @return blocking conflicts found among enabled mods; empty when the set is safe
     */
    fun findBlockingConflicts(mods: List<LocalMod>): List<BlockingConflict> {
        val enabled = mods.filter { it.file.isEnabled() && it.id.isNotBlank() }
        val byId = enabled.groupBy { it.id.lowercase(Locale.ROOT) }
        val conflicts = mutableListOf<BlockingConflict>()

        byId.forEach { (id, copies) ->
            if (copies.size > 1) {
                conflicts += BlockingConflict(
                    modFiles = copies.map { it.file.name }.sorted(),
                    reason = "multiple enabled files for mod '$id'"
                )
            }
        }

        for ((firstId, secondId) in mutuallyExclusivePairs) {
            val first = byId[firstId].orEmpty()
            val second = byId[secondId].orEmpty()
            if (first.isNotEmpty() && second.isNotEmpty()) {
                conflicts += BlockingConflict(
                    modFiles = (first + second).map { it.file.name }.sorted(),
                    reason = "$firstId is incompatible with $secondId"
                )
            }
        }
        return conflicts.distinctBy { it.reason to it.modFiles }
    }

    /**
     * User-facing message listing every conflict and what to do about it.
     */
    fun describe(conflicts: List<BlockingConflict>): String = buildString {
        appendLine("Mod conflict detected - the game would crash while starting the renderer.")
        conflicts.forEach { conflict ->
            append("• ").append(conflict.reason).append(": ")
            appendLine(conflict.modFiles.joinToString(", "))
        }
        append("Disable one mod of each conflicting pair (rename it to .jar.disabled) and launch again.")
    }
}
