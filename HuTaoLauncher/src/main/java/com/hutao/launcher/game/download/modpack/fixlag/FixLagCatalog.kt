package com.hutao.launcher.game.download.modpack.fixlag

import androidx.annotation.StringRes
import com.hutao.launcher.R
import com.hutao.launcher.game.addons.modloader.ModLoader

enum class FixLagPresetProfile(
    @StringRes val titleRes: Int,
    @StringRes val subtitleRes: Int
) {
    ULTRA_FPS(
        titleRes = R.string.fixlag_profile_ultra_fps,
        subtitleRes = R.string.fixlag_profile_ultra_fps_desc
    ),
    BALANCED_SHADERS(
        titleRes = R.string.fixlag_profile_shaders,
        subtitleRes = R.string.fixlag_profile_shaders_desc
    ),
    LOW_RAM(
        titleRes = R.string.fixlag_profile_low_ram,
        subtitleRes = R.string.fixlag_profile_low_ram_desc
    )
}

data class FixLagModSpec(
    val modrinthSlug: String,
    val fallbackSlugs: List<String> = emptyList(),
    val canonicalModId: String,
    val displayName: String,
    @StringRes val roleRes: Int,
    val loaders: Set<ModLoader>,
    val profiles: Set<FixLagPresetProfile>,
    val minMc: String? = null,
    val maxMc: String? = null,
    val conflictsWith: Set<String> = emptySet(),
    val coreApi: Boolean = false
)

object FixLagCatalog {
    val POPULAR_VERSIONS: List<String> = listOf(
        "1.21.5",
        "1.21.4",
        "1.21.1",
        "1.20.6",
        "1.20.4",
        "1.20.1",
        "1.19.4",
        "1.19.2",
        "1.18.2",
        "1.16.5",
        "1.12.2",
        "1.8.9",
        "1.7.10"
    )

    val SUPPORTED_LOADERS: List<ModLoader> = listOf(
        ModLoader.FABRIC,
        ModLoader.NEOFORGE,
        ModLoader.FORGE,
        ModLoader.QUILT
    )

    val MOD_SPECS: List<FixLagModSpec> = listOf(
        // Renderers (mutually exclusive: Sodium vs Embeddium)
        FixLagModSpec(
            modrinthSlug = "sodium",
            canonicalModId = "sodium",
            displayName = "Sodium",
            roleRes = R.string.fixlag_role_renderer,
            loaders = setOf(ModLoader.FABRIC, ModLoader.QUILT, ModLoader.NEOFORGE),
            profiles = FixLagPresetProfile.entries.toSet(),
            minMc = "1.16.1",
            conflictsWith = setOf("embeddium", "rubidium", "optifine", "optifabric")
        ),
        FixLagModSpec(
            modrinthSlug = "embeddium",
            canonicalModId = "embeddium",
            displayName = "Embeddium",
            roleRes = R.string.fixlag_role_renderer,
            loaders = setOf(ModLoader.FORGE, ModLoader.NEOFORGE),
            profiles = FixLagPresetProfile.entries.toSet(),
            minMc = "1.16.5",
            maxMc = "1.20.4",
            conflictsWith = setOf("sodium", "rubidium", "optifine")
        ),
        // Shaders (only in BALANCED_SHADERS profile)
        FixLagModSpec(
            modrinthSlug = "iris",
            canonicalModId = "iris",
            displayName = "Iris Shaders",
            roleRes = R.string.fixlag_role_shaders,
            loaders = setOf(ModLoader.FABRIC, ModLoader.QUILT, ModLoader.NEOFORGE),
            profiles = setOf(FixLagPresetProfile.BALANCED_SHADERS),
            minMc = "1.16.5",
            conflictsWith = setOf("oculus", "optifine", "optifabric")
        ),
        FixLagModSpec(
            modrinthSlug = "oculus",
            canonicalModId = "oculus",
            displayName = "Oculus",
            roleRes = R.string.fixlag_role_shaders,
            loaders = setOf(ModLoader.FORGE),
            profiles = setOf(FixLagPresetProfile.BALANCED_SHADERS),
            minMc = "1.16.5",
            maxMc = "1.20.1",
            conflictsWith = setOf("iris", "optifine")
        ),
        // Tick & Physics Optimizations
        FixLagModSpec(
            modrinthSlug = "lithium",
            canonicalModId = "lithium",
            displayName = "Lithium",
            roleRes = R.string.fixlag_role_tick_ai,
            loaders = setOf(ModLoader.FABRIC, ModLoader.QUILT, ModLoader.NEOFORGE),
            profiles = setOf(FixLagPresetProfile.ULTRA_FPS, FixLagPresetProfile.BALANCED_SHADERS),
            minMc = "1.15.2",
            conflictsWith = setOf("radium", "canary")
        ),
        FixLagModSpec(
            modrinthSlug = "radium",
            fallbackSlugs = listOf("canary"),
            canonicalModId = "radium",
            displayName = "Radium Reforged",
            roleRes = R.string.fixlag_role_tick_ai,
            loaders = setOf(ModLoader.FORGE),
            profiles = setOf(FixLagPresetProfile.ULTRA_FPS, FixLagPresetProfile.BALANCED_SHADERS),
            minMc = "1.18.2",
            maxMc = "1.20.1",
            conflictsWith = setOf("lithium", "canary")
        ),
        // RAM & Model Baking Reduction (1.16.5+)
        FixLagModSpec(
            modrinthSlug = "ferrite-core",
            canonicalModId = "ferritecore",
            displayName = "FerriteCore",
            roleRes = R.string.fixlag_role_memory,
            loaders = setOf(ModLoader.FABRIC, ModLoader.QUILT, ModLoader.NEOFORGE, ModLoader.FORGE),
            profiles = FixLagPresetProfile.entries.toSet(),
            minMc = "1.16.5"
        ),
        // ModernFix (Fast Startup, RAM & DFU)
        FixLagModSpec(
            modrinthSlug = "modernfix",
            canonicalModId = "modernfix",
            displayName = "ModernFix",
            roleRes = R.string.fixlag_role_modernfix,
            loaders = setOf(ModLoader.FABRIC, ModLoader.QUILT, ModLoader.NEOFORGE, ModLoader.FORGE),
            profiles = FixLagPresetProfile.entries.toSet(),
            minMc = "1.16.5"
        ),
        // Entity & TileEntity Occlusion
        FixLagModSpec(
            modrinthSlug = "entityculling",
            canonicalModId = "entityculling",
            displayName = "EntityCulling",
            roleRes = R.string.fixlag_role_entity_cull,
            loaders = setOf(ModLoader.FABRIC, ModLoader.QUILT, ModLoader.NEOFORGE, ModLoader.FORGE),
            profiles = FixLagPresetProfile.entries.toSet(),
            minMc = "1.12.2"
        ),
        // OpenGL Immediate Mode GUI / HUD / Font Batching (Critical on Mobile GPUs)
        FixLagModSpec(
            modrinthSlug = "immediatelyfast",
            canonicalModId = "immediatelyfast",
            displayName = "ImmediatelyFast",
            roleRes = R.string.fixlag_role_gl_batch,
            loaders = setOf(ModLoader.FABRIC, ModLoader.QUILT, ModLoader.NEOFORGE, ModLoader.FORGE),
            profiles = FixLagPresetProfile.entries.toSet(),
            minMc = "1.18.2",
            conflictsWith = setOf("optifine")
        ),
        // Face & Item Culling
        FixLagModSpec(
            modrinthSlug = "moreculling",
            canonicalModId = "moreculling",
            displayName = "MoreCulling",
            roleRes = R.string.fixlag_role_face_cull,
            loaders = setOf(ModLoader.FABRIC, ModLoader.QUILT, ModLoader.NEOFORGE, ModLoader.FORGE),
            profiles = setOf(FixLagPresetProfile.ULTRA_FPS, FixLagPresetProfile.BALANCED_SHADERS),
            minMc = "1.19"
        ),
        // Lighting Engine (1.20.5+ ScalableLux vs <=1.20.4 Starlight vs <=1.19.4 Phosphor)
        FixLagModSpec(
            modrinthSlug = "scalablelux",
            canonicalModId = "scalablelux",
            displayName = "ScalableLux",
            roleRes = R.string.fixlag_role_lighting,
            loaders = setOf(ModLoader.FABRIC, ModLoader.NEOFORGE),
            profiles = setOf(FixLagPresetProfile.ULTRA_FPS, FixLagPresetProfile.BALANCED_SHADERS),
            minMc = "1.20.5",
            conflictsWith = setOf("starlight", "phosphor")
        ),
        FixLagModSpec(
            modrinthSlug = "starlight",
            canonicalModId = "starlight",
            displayName = "Starlight",
            roleRes = R.string.fixlag_role_lighting,
            loaders = setOf(ModLoader.FABRIC, ModLoader.QUILT, ModLoader.FORGE),
            profiles = setOf(FixLagPresetProfile.ULTRA_FPS, FixLagPresetProfile.BALANCED_SHADERS),
            minMc = "1.18",
            maxMc = "1.20.4",
            conflictsWith = setOf("scalablelux", "phosphor")
        ),
        // Chunk Biome & Noise Generation
        FixLagModSpec(
            modrinthSlug = "noisium",
            canonicalModId = "noisium",
            displayName = "Noisium",
            roleRes = R.string.fixlag_role_worldgen,
            loaders = setOf(ModLoader.FABRIC, ModLoader.QUILT, ModLoader.NEOFORGE, ModLoader.FORGE),
            profiles = setOf(FixLagPresetProfile.ULTRA_FPS, FixLagPresetProfile.BALANCED_SHADERS),
            minMc = "1.19.2"
        ),
        // Battery & Heat Saver when Paused/Unfocused
        FixLagModSpec(
            modrinthSlug = "dynamic-fps",
            canonicalModId = "dynamic_fps",
            displayName = "Dynamic FPS",
            roleRes = R.string.fixlag_role_battery,
            loaders = setOf(ModLoader.FABRIC, ModLoader.QUILT, ModLoader.NEOFORGE, ModLoader.FORGE),
            profiles = FixLagPresetProfile.entries.toSet(),
            minMc = "1.16.5"
        ),
        // Network Compression
        FixLagModSpec(
            modrinthSlug = "krypton",
            canonicalModId = "krypton",
            displayName = "Krypton",
            roleRes = R.string.fixlag_role_network,
            loaders = setOf(ModLoader.FABRIC, ModLoader.QUILT),
            profiles = setOf(FixLagPresetProfile.ULTRA_FPS, FixLagPresetProfile.BALANCED_SHADERS),
            minMc = "1.17.1"
        ),
        // Memory Leak Patches
        FixLagModSpec(
            modrinthSlug = "memoryleakfix",
            canonicalModId = "memoryleakfix",
            displayName = "MemoryLeakFix",
            roleRes = R.string.fixlag_role_memory,
            loaders = setOf(ModLoader.FABRIC, ModLoader.QUILT, ModLoader.FORGE),
            profiles = setOf(FixLagPresetProfile.LOW_RAM, FixLagPresetProfile.ULTRA_FPS),
            minMc = "1.17",
            maxMc = "1.20.4"
        ),
        // Legacy Forge Optimization Stack (1.7.10 - 1.12.2)
        FixLagModSpec(
            modrinthSlug = "vintagefix",
            canonicalModId = "vintagefix",
            displayName = "VintageFix",
            roleRes = R.string.fixlag_role_modernfix,
            loaders = setOf(ModLoader.FORGE),
            profiles = FixLagPresetProfile.entries.toSet(),
            minMc = "1.12",
            maxMc = "1.12.2"
        ),
        FixLagModSpec(
            modrinthSlug = "nothirium",
            canonicalModId = "nothirium",
            displayName = "Nothirium",
            roleRes = R.string.fixlag_role_renderer,
            loaders = setOf(ModLoader.FORGE),
            profiles = setOf(FixLagPresetProfile.ULTRA_FPS, FixLagPresetProfile.LOW_RAM),
            minMc = "1.12",
            maxMc = "1.12.2"
        ),
        FixLagModSpec(
            modrinthSlug = "alfheim-lighting-engine",
            canonicalModId = "alfheim",
            displayName = "Alfheim Lighting Engine",
            roleRes = R.string.fixlag_role_lighting,
            loaders = setOf(ModLoader.FORGE),
            profiles = FixLagPresetProfile.entries.toSet(),
            minMc = "1.12",
            maxMc = "1.12.2"
        ),
        FixLagModSpec(
            modrinthSlug = "ai-improvements",
            canonicalModId = "aiimprovements",
            displayName = "AI Improvements",
            roleRes = R.string.fixlag_role_tick_ai,
            loaders = setOf(ModLoader.FORGE, ModLoader.NEOFORGE),
            profiles = FixLagPresetProfile.entries.toSet(),
            minMc = "1.7.10",
            maxMc = "1.21.5"
        ),
        FixLagModSpec(
            modrinthSlug = "foamfix-law-abiding-edition",
            fallbackSlugs = listOf("loliasm", "censoredasm"),
            canonicalModId = "foamfix",
            displayName = "FoamFix / LoliASM",
            roleRes = R.string.fixlag_role_memory,
            loaders = setOf(ModLoader.FORGE),
            profiles = FixLagPresetProfile.entries.toSet(),
            minMc = "1.7.10",
            maxMc = "1.12.2"
        ),
        // Core Loader API Libraries
        FixLagModSpec(
            modrinthSlug = "fabric-api",
            canonicalModId = "fabric-api",
            displayName = "Fabric API",
            roleRes = R.string.fixlag_role_core_api,
            loaders = setOf(ModLoader.FABRIC),
            profiles = FixLagPresetProfile.entries.toSet(),
            minMc = "1.14",
            coreApi = true
        ),
        FixLagModSpec(
            modrinthSlug = "qsl",
            canonicalModId = "quilted_fabric_api",
            displayName = "Quilted Fabric API (QSL)",
            roleRes = R.string.fixlag_role_core_api,
            loaders = setOf(ModLoader.QUILT),
            profiles = FixLagPresetProfile.entries.toSet(),
            minMc = "1.18.2",
            coreApi = true
        )
    )

    fun compareMcVersion(a: String, b: String): Int {
        val pa = parseVersionParts(a)
        val pb = parseVersionParts(b)
        val maxLen = maxOf(pa.size, pb.size)
        for (i in 0 until maxLen) {
            val va = pa.getOrElse(i) { 0 }
            val vb = pb.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }

    private fun parseVersionParts(version: String): List<Int> {
        val clean = version.trim().substringBefore('-').substringBefore(' ')
        return clean.split('.').map { part ->
            part.takeWhile { it.isDigit() }.toIntOrNull() ?: 0
        }
    }

    fun filterSpecs(
        mcVersion: String,
        loader: ModLoader,
        profile: FixLagPresetProfile
    ): List<FixLagModSpec> {
        return MOD_SPECS.filter { spec ->
            if (loader !in spec.loaders) return@filter false
            if (profile !in spec.profiles) return@filter false
            val minOk = spec.minMc == null || compareMcVersion(mcVersion, spec.minMc) >= 0
            val maxOk = spec.maxMc == null || compareMcVersion(mcVersion, spec.maxMc) <= 0
            minOk && maxOk
        }
    }
}
