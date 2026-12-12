package com.hutao.launcher.game.download.modpack.fixlag

import android.content.Context
import com.hutao.launcher.game.addons.modloader.ModLoader
import com.hutao.launcher.game.addons.modloader.fabriclike.fabric.FabricVersions
import com.hutao.launcher.game.addons.modloader.fabriclike.quilt.QuiltVersions
import com.hutao.launcher.game.addons.modloader.forgelike.forge.ForgeVersions
import com.hutao.launcher.game.addons.modloader.forgelike.neoforge.NeoForgeVersions
import com.hutao.launcher.game.download.addon.DependencyRequest
import com.hutao.launcher.game.download.addon.downloadDependenciesForVersions
import com.hutao.launcher.game.download.addon.platform.Platform
import com.hutao.launcher.game.download.addon.platform.PlatformClasses
import com.hutao.launcher.game.download.addon.platform.PlatformDependencyType
import com.hutao.launcher.game.download.addon.platform.modrinth.MCIM_MODRINTH_API
import com.hutao.launcher.game.download.addon.platform.modrinth.ModrinthSearcher
import com.hutao.launcher.game.download.addon.platform.modrinth.models.ModrinthVersion
import com.hutao.launcher.game.download.game.GameDownloadInfo
import com.hutao.launcher.game.version.installed.Version
import com.hutao.launcher.game.version.installed.VersionFolders
import com.hutao.launcher.game.version.mod.diagnostics.InstalledModDescriptorDto
import com.hutao.launcher.game.version.mod.diagnostics.ModConstraintDto
import com.hutao.launcher.game.version.mod.diagnostics.ModDiagnosticsEngine
import com.hutao.launcher.game.version.mod.diagnostics.ModDiagnosticsInputDto
import com.hutao.launcher.game.version.mod.diagnostics.ModDiagnosticsReportDto
import com.hutao.launcher.utils.logging.Logger
import com.hutao.launcher.utils.platform.recommendRamForModCount
import com.hutao.launcher.viewmodel.ErrorViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

private const val TAG = "FixLagSynthesizer"
private const val PARALLEL_MODRINTH_LOOKUPS = 4

data class ResolvedFixLagMod(
    val modrinthSlug: String,
    val canonicalModId: String,
    val displayName: String,
    val projectId: String,
    val version: ModrinthVersion,
    val fileName: String,
    val fileSizeBytes: Long,
    val roleRes: Int?,
    val autoAddedDependency: Boolean = false,
    val requiredBy: List<String> = emptyList(),
    val alreadyInstalled: Boolean = false,
    val conflictsWith: Set<String> = emptySet(),
    val depends: List<ModConstraintDto> = emptyList(),
    val selected: Boolean = !alreadyInstalled
)

data class SkippedFixLagMod(
    val spec: FixLagModSpec,
    val reason: String
)

data class SynthesizedFixLagPlan(
    val mcVersion: String,
    val loader: ModLoader,
    val profile: FixLagPresetProfile,
    val existingTargetVersion: Version?,
    val existingInstalledMods: List<InstalledModDescriptorDto>,
    val mods: List<ResolvedFixLagMod>,
    val skippedMods: List<SkippedFixLagMod>,
    val diagnostics: ModDiagnosticsReportDto
)

object FixLagSynthesizer {

    private fun ModLoader.toModrinthFacetValue(): String = when (this) {
        ModLoader.FABRIC -> "fabric"
        ModLoader.NEOFORGE -> "neoforge"
        ModLoader.FORGE -> "forge"
        ModLoader.QUILT -> "quilt"
        else -> "fabric"
    }

    private fun ModLoader.toDiagnosticLoaderValue(): String = toModrinthFacetValue()

    /**
     * Synthesizes a version-accurate Fix-Lag Modpack from curated optimization mods,
     * resolves required transitive dependencies (e.g., Fabric API, Cloth Config, Architectury),
     * checks existing mods in [existingVersion] if provided, and runs the Rust
     * [ModDiagnosticsEngine] conflict & missing-dependency validator.
     */
    suspend fun synthesizePlan(
        mcVersion: String,
        loader: ModLoader,
        profile: FixLagPresetProfile,
        existingVersion: Version? = null
    ): SynthesizedFixLagPlan = withContext(Dispatchers.IO) {
        val cleanMc = mcVersion.trim()
        val existingDescriptors = if (existingVersion != null) {
            val modsDir = VersionFolders.MOD.getDir(existingVersion.getGameDir())
            modsDir.listFiles()
                ?.filter { it.isFile && it.name.endsWith(".jar", true) }
                ?.mapNotNull { ModDiagnosticsEngine.extractDescriptorFromJar(it) }
                .orEmpty()
        } else {
            emptyList()
        }
        val existingIds = existingDescriptors
            .flatMap { listOf(it.modId.lowercase(Locale.ROOT)) + it.provides.map { p -> p.lowercase(Locale.ROOT) } }
            .toSet()

        val specs = FixLagCatalog.filterSpecs(cleanMc, loader, profile)
        val loaderFacet = loader.toModrinthFacetValue()
        val semaphore = Semaphore(PARALLEL_MODRINTH_LOOKUPS)
        val searchers = listOf(
            ModrinthSearcher(),
            ModrinthSearcher(api = MCIM_MODRINTH_API, source = "MCIM Modrinth")
        )

        val resolvedPrimary = ConcurrentHashMap<String, ResolvedFixLagMod>()
        val skipped = mutableListOf<SkippedFixLagMod>()

        suspend fun fetchCompatibleVersion(slugCandidates: List<String>): Pair<String, ModrinthVersion>? {
            for (slug in slugCandidates) {
                for (searcher in searchers) {
                    val versions = runCatching {
                        searcher.getProjectVersions(
                            projectID = slug,
                            loaders = listOf(loaderFacet),
                            gameVersions = listOf(cleanMc),
                            featured = null,
                            includeChangelog = false
                        )
                    }.getOrNull().orEmpty()
                    val best = versions.firstOrNull {
                        runCatching { it.initFile(it.projectId) }.getOrDefault(false)
                    }
                    if (best != null) {
                        return slug to best
                    }
                }
            }
            return null
        }

        coroutineScope {
            specs.map { spec ->
                async {
                    semaphore.withPermit {
                        val candidates = listOf(spec.modrinthSlug) + spec.fallbackSlugs
                        val match = fetchCompatibleVersion(candidates)
                        if (match != null) {
                            val (matchedSlug, versionObj) = match
                            val fileName = runCatching { versionObj.platformFileName() }.getOrElse { "$matchedSlug.jar" }
                            val fileSize = runCatching { versionObj.platformFileSize() }.getOrDefault(0L)
                            val alreadyPresent = spec.canonicalModId.lowercase(Locale.ROOT) in existingIds
                            val deps = versionObj.dependencies
                                .filter { it.dependencyType == PlatformDependencyType.REQUIRED && !it.projectId.isNullOrBlank() }
                                .map { ModConstraintDto(it.projectId.orEmpty(), "*", true) }

                            resolvedPrimary[spec.canonicalModId.lowercase(Locale.ROOT)] = ResolvedFixLagMod(
                                modrinthSlug = matchedSlug,
                                canonicalModId = spec.canonicalModId,
                                displayName = spec.displayName,
                                projectId = versionObj.projectId,
                                version = versionObj,
                                fileName = fileName,
                                fileSizeBytes = fileSize,
                                roleRes = spec.roleRes,
                                autoAddedDependency = false,
                                alreadyInstalled = alreadyPresent,
                                conflictsWith = spec.conflictsWith,
                                depends = deps,
                                selected = !alreadyPresent
                            )
                        } else {
                            synchronized(skipped) {
                                skipped += SkippedFixLagMod(
                                    spec = spec,
                                    reason = "No release for $cleanMc (${loader.displayName})"
                                )
                            }
                        }
                    }
                }
            }.awaitAll()
        }

        // Resolve transitive required Modrinth project dependencies (max depth 2)
        // Concurrent set: the dependency frontier resolves in parallel coroutines.
        val knownProjectIds: MutableSet<String> = ConcurrentHashMap.newKeySet()
        knownProjectIds.addAll(resolvedPrimary.values.map { it.projectId })
        val autoDeps = ConcurrentHashMap<String, ResolvedFixLagMod>()
        var frontier = resolvedPrimary.values.toList()
        repeat(2) {
            val depRequests = mutableListOf<Pair<String, String>>() // depProjectId -> parentName
            for (mod in frontier) {
                for (dep in mod.version.dependencies) {
                    val depProjId = dep.projectId ?: continue
                    if (dep.dependencyType == PlatformDependencyType.REQUIRED && depProjId !in knownProjectIds) {
                        depRequests += depProjId to mod.displayName
                    }
                }
            }
            if (depRequests.isEmpty()) return@repeat
            val nextFrontier = mutableListOf<ResolvedFixLagMod>()
            val grouped = depRequests.groupBy({ it.first }, { it.second })

            coroutineScope {
                grouped.entries.map { (depProjId, parents) ->
                    async {
                        semaphore.withPermit {
                            if (!knownProjectIds.add(depProjId)) return@withPermit
                            var projectTitle = depProjId
                            var projectSlug = depProjId
                            for (searcher in searchers) {
                                runCatching { searcher.getProject(depProjId) }.getOrNull()?.let { proj ->
                                    projectTitle = proj.platformTitle()
                                    projectSlug = proj.platformSlug()
                                }
                                if (projectSlug != depProjId) break
                            }
                            val match = fetchCompatibleVersion(listOf(depProjId, projectSlug)) ?: return@withPermit
                            val (_, depVer) = match
                            val fileName = runCatching { depVer.platformFileName() }.getOrElse { "$projectSlug.jar" }
                            val fileSize = runCatching { depVer.platformFileSize() }.getOrDefault(0L)
                            val canonicalId = projectSlug.lowercase(Locale.ROOT)
                            // Already provided by a primary mod in this plan: do not add a second copy.
                            if (resolvedPrimary.values.any {
                                    it.canonicalModId.equals(canonicalId, ignoreCase = true) ||
                                        it.modrinthSlug.equals(projectSlug, ignoreCase = true)
                                }
                            ) {
                                return@withPermit
                            }
                            val alreadyPresent = canonicalId in existingIds ||
                                (canonicalId == "fabric-api" && ("fabric-api" in existingIds || "fabric" in existingIds))
                            val resolved = ResolvedFixLagMod(
                                modrinthSlug = projectSlug,
                                canonicalModId = canonicalId,
                                displayName = projectTitle,
                                projectId = depVer.projectId,
                                version = depVer,
                                fileName = fileName,
                                fileSizeBytes = fileSize,
                                roleRes = null,
                                autoAddedDependency = true,
                                requiredBy = parents.distinct(),
                                alreadyInstalled = alreadyPresent,
                                depends = depVer.dependencies
                                    .filter { it.dependencyType == PlatformDependencyType.REQUIRED && !it.projectId.isNullOrBlank() }
                                    .map { ModConstraintDto(it.projectId.orEmpty(), "*", true) },
                                selected = !alreadyPresent
                            )
                            val isNewDependency = synchronized(autoDeps) {
                                val previous = autoDeps[depVer.projectId]
                                if (previous == null) {
                                    autoDeps[depVer.projectId] = resolved
                                    true
                                } else {
                                    autoDeps[depVer.projectId] = previous.copy(
                                        requiredBy = (previous.requiredBy + resolved.requiredBy).distinct()
                                    )
                                    false
                                }
                            }
                            if (isNewDependency) {
                                synchronized(nextFrontier) { nextFrontier += resolved }
                            }
                        }
                    }
                }.awaitAll()
            }
            frontier = nextFrontier
        }

        // Order: core APIs & auto-added dependencies first, then primary FPS mods sorted alphabetically
        val allMods = pruneConflictingDefaults(
            mods = (resolvedPrimary.values + autoDeps.values).sortedWith(
                compareByDescending<ResolvedFixLagMod> { it.autoAddedDependency || it.canonicalModId == "fabric-api" || it.canonicalModId == "quilted_fabric_api" }
                    .thenBy { it.displayName }
            ),
            existing = existingDescriptors,
            loader = loader
        )

        val report = validateModSelectionDiagnostics(
            mcVersion = cleanMc,
            loader = loader,
            existingInstalledMods = existingDescriptors,
            planMods = allMods
        )

        SynthesizedFixLagPlan(
            mcVersion = cleanMc,
            loader = loader,
            profile = profile,
            existingTargetVersion = existingVersion,
            existingInstalledMods = existingDescriptors,
            mods = allMods,
            skippedMods = skipped.sortedBy { it.spec.displayName },
            diagnostics = report
        )
    }

    /**
     * Instantly re-evaluates conflict & dependency integrity via Rust [ModDiagnosticsEngine]
     * whenever the user toggles mods in the preview list.
     *
     * [planMods] must contain the whole plan (selected and unselected): dependency
     * declarations reference Modrinth project IDs, and the unselected entries are
     * needed to translate them into canonical mod IDs before validation.
     */
    fun validateModSelectionDiagnostics(
        mcVersion: String,
        loader: ModLoader,
        existingInstalledMods: List<InstalledModDescriptorDto>,
        planMods: List<ResolvedFixLagMod>
    ): ModDiagnosticsReportDto {
        val loaderKey = loader.toDiagnosticLoaderValue()
        val selectedMods = planMods.filter { it.selected }

        fun canonical(id: String): String = id.lowercase(Locale.ROOT)

        val projectIdToCanonical = buildMap {
            planMods.forEach { put(canonical(it.projectId), canonical(it.canonicalModId)) }
            existingInstalledMods.forEach { descriptor ->
                put(canonical(descriptor.modId), canonical(descriptor.modId))
                descriptor.provides.forEach { put(canonical(it), canonical(it)) }
            }
        }
        val installedIds = existingInstalledMods
            .flatMap { listOf(canonical(it.modId)) + it.provides.map { p -> canonical(p) } }
            .toSet()

        fun resolveDependencyId(dependencyId: String): String {
            val raw = canonical(dependencyId)
            projectIdToCanonical[raw]?.let { return it }
            existingInstalledMods.firstOrNull {
                raw == canonical(it.modId) || it.provides.any { provide -> canonical(provide) == raw }
            }?.let { return canonical(it.modId) }
            return raw
        }

        val combined = mutableListOf<InstalledModDescriptorDto>().apply {
            addAll(existingInstalledMods)
            selectedMods.forEach { mod ->
                add(
                    InstalledModDescriptorDto(
                        fileName = mod.fileName,
                        modId = mod.canonicalModId,
                        name = mod.displayName,
                        version = mod.version.versionNumber,
                        enabled = true,
                        loader = loaderKey,
                        depends = mod.depends.map { d ->
                            d.copy(modId = resolveDependencyId(d.modId))
                        },
                        conflicts = mod.conflictsWith.map { ModConstraintDto(it, "*", true) }
                    )
                )
            }
        }
        Logger.debug(
            TAG,
            "Validating ${selectedMods.size}/${planMods.size} FixLag mods " +
                "(${installedIds.size} ids already installed) on $mcVersion/$loaderKey"
        )
        return ModDiagnosticsEngine.analyzeDescriptors(
            ModDiagnosticsInputDto(
                minecraftVersion = mcVersion,
                modLoader = loaderKey,
                mods = combined
            )
        )
    }

    /**
     * Turns off default selections that would ship a known-broken combination:
     * a mod already installed, a mod conflicting with an installed one, or two
     * mutually exclusive renderers/engines downloaded together (e.g. Sodium +
     * Embeddium). Disabled entries stay visible in the list so the user can
     * deliberately re-enable them.
     */
    private fun pruneConflictingDefaults(
        mods: List<ResolvedFixLagMod>,
        existing: List<InstalledModDescriptorDto>,
        loader: ModLoader
    ): List<ResolvedFixLagMod> {
        val result = mods.map { it.copy() }.toMutableList()
        val existingIds = existing
            .flatMap { listOf(it.modId.lowercase(Locale.ROOT)) + it.provides.map { p -> p.lowercase(Locale.ROOT) } }
            .toSet()
        val existingConflicts = existing
            .flatMap { descriptor -> descriptor.conflicts.map { it.modId.lowercase(Locale.ROOT) } }
            .toSet()

        fun disable(index: Int, reason: String) {
            val mod = result[index]
            if (!mod.selected) return
            result[index] = mod.copy(selected = false)
            Logger.info(TAG, "FixLag default: unchecked ${mod.displayName} (${mod.fileName}) - $reason")
        }

        // Conflicts against what is already installed in the target version.
        result.forEachIndexed { index, mod ->
            val id = mod.canonicalModId.lowercase(Locale.ROOT)
            when {
                id in existingIds -> disable(index, "already installed")
                mod.conflictsWith.any { it.lowercase(Locale.ROOT) in existingIds } ->
                    disable(index, "conflicts with an installed mod")
                id in existingConflicts -> disable(index, "an installed mod declares a conflict")
            }
        }

        // Pairwise conflicts inside the plan itself.
        for (i in result.indices) {
            for (j in i + 1 until result.size) {
                val a = result[i]
                val b = result[j]
                if (!a.selected || !b.selected) continue
                val conflicts = a.conflictsWith.any { it.equals(b.canonicalModId, ignoreCase = true) } ||
                    b.conflictsWith.any { it.equals(a.canonicalModId, ignoreCase = true) }
                if (!conflicts) continue
                if (conflictPriority(a, loader) >= conflictPriority(b, loader)) {
                    disable(j, "conflicts with ${a.displayName}")
                } else {
                    disable(i, "conflicts with ${b.displayName}")
                }
            }
        }
        return result
    }

    /**
     * Higher score wins when two mods conflict. Renderer/engine mods get a
     * loader-aware preference so Fix-Lag picks Sodium on Fabric/Quilt and
     * Embeddium on Forge, instead of downloading both.
     */
    private fun conflictPriority(mod: ResolvedFixLagMod, loader: ModLoader): Int {
        var score = if (mod.autoAddedDependency) 0 else 10
        when (mod.canonicalModId.lowercase(Locale.ROOT)) {
            "sodium" -> if (loader != ModLoader.FORGE) score += 5
            "embeddium", "rubidium" -> if (loader == ModLoader.FORGE) score += 5
            "iris" -> if (loader != ModLoader.FORGE) score += 5
            "oculus" -> if (loader == ModLoader.FORGE) score += 5
            "fabric-api", "quilted_fabric_api" -> score += 4
        }
        return score
    }

    /**
     * Fetches the recommended/latest loader artifact to build a brand-new standalone Fix-Lag Modpack profile.
     */
    suspend fun buildNewModpackGameInfo(
        mcVersion: String,
        loader: ModLoader,
        customVersionName: String
    ): Result<GameDownloadInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanMc = mcVersion.trim()
            val cleanName = customVersionName.trim()
            when (loader) {
                ModLoader.FABRIC -> {
                    val list = FabricVersions.fetchFabricLoaderList(cleanMc)
                        ?: error("Unable to fetch Fabric loader list for $cleanMc")
                    val chosen = list.firstOrNull { it.stable } ?: list.firstOrNull()
                        ?: error("No Fabric loader builds available for Minecraft $cleanMc")
                    GameDownloadInfo(
                        gameVersion = cleanMc,
                        customVersionName = cleanName,
                        fabric = chosen
                    )
                }
                ModLoader.NEOFORGE -> {
                    val list = NeoForgeVersions.fetchNeoForgeList(gameVersion = cleanMc)
                        ?: error("Unable to fetch NeoForge list for $cleanMc")
                    val chosen = list.firstOrNull()
                        ?: error("NeoForge has no builds for Minecraft $cleanMc")
                    GameDownloadInfo(
                        gameVersion = cleanMc,
                        customVersionName = cleanName,
                        neoforge = chosen
                    )
                }
                ModLoader.FORGE -> {
                    val list = ForgeVersions.fetchForgeList(cleanMc)
                        ?: error("Unable to fetch Forge list for $cleanMc")
                    val chosen = list.firstOrNull { it.isRecommended } ?: list.firstOrNull()
                        ?: error("No Forge builds available for Minecraft $cleanMc")
                    GameDownloadInfo(
                        gameVersion = cleanMc,
                        customVersionName = cleanName,
                        forge = chosen
                    )
                }
                ModLoader.QUILT -> {
                    val list = QuiltVersions.fetchQuiltLoaderList(cleanMc)
                        ?: error("Unable to fetch Quilt loader list for $cleanMc")
                    val chosen = list.firstOrNull()
                        ?: error("No Quilt builds available for Minecraft $cleanMc")
                    GameDownloadInfo(
                        gameVersion = cleanMc,
                        customVersionName = cleanName,
                        quilt = chosen
                    )
                }
                else -> error("Unsupported loader for Fix-Lag Modpack: ${loader.displayName}")
            }
        }
    }

    /**
     * Installs all selected Fix-Lag mods into [targetVersion] using the existing dependency download pipeline
     * and applies non-destructive FPS defaults to options.txt if [applyFpsOptions] is true.
     */
    fun installModsIntoVersion(
        context: Context,
        targetVersion: Version,
        selectedMods: List<ResolvedFixLagMod>,
        applyFpsOptions: Boolean,
        submitError: (ErrorViewModel.ThrowableMessage) -> Unit
    ) {
        if (selectedMods.isEmpty()) return
        val requests = selectedMods.map { mod ->
            DependencyRequest(
                platform = Platform.MODRINTH,
                projectId = mod.projectId,
                versionId = mod.version.id,
                classes = PlatformClasses.MOD,
                projectTitle = mod.displayName
            )
        }
        downloadDependenciesForVersions(
            requests = requests,
            versions = listOf(targetVersion),
            submitError = submitError
        )

        // A heavily modded profile needs more heap than the device-wide default;
        // an under-sized heap is a common cause of GL context creation failures
        // ("renderer error") with large mod sets.
        runCatching {
            val modsDir = VersionFolders.MOD.getDir(targetVersion.getGameDir())
            val installedCount = modsDir.listFiles()
                ?.count { it.isFile && it.name.endsWith(".jar", ignoreCase = true) }
                ?: 0
            val currentRam = targetVersion.getRamAllocation(context)
            val recommended = recommendRamForModCount(
                context,
                installedCount + selectedMods.size,
                currentRam
            )
            if (recommended > currentRam) {
                targetVersion.getVersionConfig().ramAllocation = recommended
                targetVersion.getVersionConfig().save()
                Logger.info(TAG, "Raised RAM allocation to ${recommended}MB for ${installedCount + selectedMods.size} mods")
            }
        }.onFailure { Logger.warning(TAG, "Could not adjust RAM allocation", it) }

        if (applyFpsOptions) {
            runCatching { applyOptimizedGameOptions(targetVersion.getGameDir()) }
                .onFailure { Logger.warning(TAG, "Failed to write Fix-Lag options.txt defaults", it) }
        }
    }

    /**
     * Writes safe mobile-friendly FPS defaults to options.txt without wiping existing keybinds.
     */
    fun applyOptimizedGameOptions(gameDir: File) {
        val optionsFile = File(gameDir, "options.txt")
        val defaults = linkedMapOf(
            "enableVsync" to "false",
            "maxFps" to "260",
            "biomeBlendRadius" to "1",
            "entityDistanceScaling" to "0.75",
            "simulationDistance" to "6",
            "particles" to "1",
            "graphicsMode" to "0",
            "ao" to "1",
            "prioritizeChunkUpdates" to "0"
        )
        val existing = linkedMapOf<String, String>()
        if (optionsFile.exists() && optionsFile.isFile) {
            optionsFile.readLines().forEach { line ->
                val idx = line.indexOf(':')
                if (idx > 0) {
                    existing[line.substring(0, idx)] = line.substring(idx + 1)
                }
            }
        }
        // Apply the performance preset for the keys it owns, keep every other
        // option (keybinds, audio, resource packs, ...) untouched.
        for ((k, v) in defaults) {
            existing[k] = v
        }
        optionsFile.parentFile?.mkdirs()
        optionsFile.writeText(existing.entries.joinToString("\n") { "${it.key}:${it.value}" } + "\n")
    }
}
