package com.hutao.launcher.game.version.mod.diagnostics

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.annotations.SerializedName
import com.hutao.launcher.game.addons.modloader.ModLoader
import com.hutao.launcher.game.download.addon.platform.Platform
import com.hutao.launcher.game.download.addon.platform.modrinth.MCIM_MODRINTH_API
import com.hutao.launcher.game.download.addon.platform.modrinth.ModrinthSearcher
import com.hutao.launcher.game.download.addon.platform.modrinth.models.ModrinthVersion
import com.hutao.launcher.game.download.addon.downloadDependenciesForVersions
import com.hutao.launcher.game.download.addon.DependencyRequest
import com.hutao.launcher.game.download.addon.platform.PlatformClasses
import com.hutao.launcher.game.version.installed.Version
import com.hutao.launcher.game.version.installed.VersionFolders
import com.hutao.launcher.game.version.mod.DISABLED_MOD_SUFFIX
import com.hutao.launcher.game.version.mod.RemoteMod
import com.hutao.launcher.rust.HuTaoNativeBridge
import com.hutao.launcher.utils.GSON
import com.hutao.launcher.utils.logging.Logger
import com.hutao.launcher.viewmodel.ErrorViewModel
import com.moandjiezana.toml.Toml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream

private const val TAG = "ModDiagnosticsEngine"

data class ModConstraintDto(
    @SerializedName("mod_id")
    val modId: String,
    @SerializedName("version_range")
    val versionRange: String = "*",
    @SerializedName("mandatory")
    val mandatory: Boolean = true
)

data class InstalledModDescriptorDto(
    @SerializedName("file_name")
    val fileName: String,
    @SerializedName("mod_id")
    val modId: String,
    @SerializedName("name")
    val name: String,
    @SerializedName("version")
    val version: String,
    @SerializedName("enabled")
    val enabled: Boolean,
    @SerializedName("loader")
    val loader: String,
    @SerializedName("depends")
    val depends: List<ModConstraintDto> = emptyList(),
    @SerializedName("conflicts")
    val conflicts: List<ModConstraintDto> = emptyList(),
    @SerializedName("provides")
    val provides: List<String> = emptyList()
)

data class ModDiagnosticsInputDto(
    @SerializedName("minecraft_version")
    val minecraftVersion: String,
    @SerializedName("mod_loader")
    val modLoader: String,
    @SerializedName("mods")
    val mods: List<InstalledModDescriptorDto>
)

enum class DiagnosticIssueKind {
    MISSING_DEPENDENCY,
    DISABLED_DEPENDENCY,
    DUPLICATE_MOD,
    MOD_CONFLICT,
    LOADER_MISMATCH,
    OBSOLETE_PERFORMANCE_MOD
}

enum class DiagnosticSeverity {
    ERROR,
    WARNING,
    INFO
}

data class ModDiagnosticIssueDto(
    @SerializedName("kind")
    val kind: DiagnosticIssueKind,
    @SerializedName("severity")
    val severity: DiagnosticSeverity,
    @SerializedName("source_mod_id")
    val sourceModId: String = "",
    @SerializedName("source_mod_name")
    val sourceModName: String = "",
    @SerializedName("source_file_name")
    val sourceFileName: String = "",
    @SerializedName("target_mod_id")
    val targetModId: String = "",
    @SerializedName("target_file_name")
    val targetFileName: String = "",
    @SerializedName("required_version")
    val requiredVersion: String = "",
    @SerializedName("suggested_modrinth_slug")
    val suggestedModrinthSlug: String = "",
    @SerializedName("suggested_query")
    val suggestedQuery: String = "",
    @SerializedName("detail_code")
    val detailCode: String = ""
)

data class ModDiagnosticsReportDto(
    @SerializedName("total_mods")
    val totalMods: Int = 0,
    @SerializedName("enabled_mods")
    val enabledMods: Int = 0,
    @SerializedName("error_count")
    val errorCount: Int = 0,
    @SerializedName("warning_count")
    val warningCount: Int = 0,
    @SerializedName("issues")
    val issues: List<ModDiagnosticIssueDto> = emptyList(),
    @SerializedName("engine")
    val engine: String = ""
)

object ModDiagnosticsEngine {

    /**
     * Scan all mod archives inside [modsDir] (including `.jar` and `.jar.disabled`)
     * and analyze dependencies, conflicts, duplicates, and loader mismatches via the
     * Rust native engine (`hutao_core::mod_diagnostics`) with an identical Kotlin fallback.
     */
    suspend fun analyzeVersion(version: Version, mods: List<RemoteMod>? = null): ModDiagnosticsReportDto =
        withContext(Dispatchers.IO) {
            val info = version.getVersionInfo()
            val mcVersion = info?.minecraftVersion.orEmpty()
            val loader = info?.loaderInfos?.firstOrNull { it.loader.isLoader }?.loader?.toDiagnosticLoader()
                ?: "unknown"
            val modsDir = VersionFolders.MOD.getDir(version.getGameDir())

            val descriptorMap = linkedMapOf<String, InstalledModDescriptorDto>()
            val files = modsDir.listFiles()?.filter {
                it.isFile && (it.name.endsWith(".jar", true) || it.name.endsWith(".jar$DISABLED_MOD_SUFFIX", true))
            }.orEmpty()

            for (file in files) {
                val parsed = extractDescriptorFromJar(file)
                if (parsed != null) {
                    descriptorMap[file.name] = parsed
                }
            }

            // Fill any descriptors missing from raw zip scan using already-loaded RemoteMod list
            mods?.forEach { remote ->
                val file = remote.localMod.file
                if (!descriptorMap.containsKey(file.name)) {
                    descriptorMap[file.name] = InstalledModDescriptorDto(
                        fileName = file.name,
                        modId = remote.localMod.id.ifBlank { normalizeFileBaseId(file.name) },
                        name = remote.localMod.name.ifBlank { file.name },
                        version = remote.localMod.version.orEmpty(),
                        enabled = !file.name.endsWith(DISABLED_MOD_SUFFIX, ignoreCase = true),
                        loader = remote.localMod.loader.toDiagnosticLoader()
                    )
                }
            }

            analyzeDescriptors(
                ModDiagnosticsInputDto(
                    minecraftVersion = mcVersion,
                    modLoader = loader,
                    mods = descriptorMap.values.toList()
                )
            )
        }

    fun analyzeDescriptors(input: ModDiagnosticsInputDto): ModDiagnosticsReportDto {
        if (HuTaoNativeBridge.isInitialized()) {
            runCatching {
                val rawJson = HuTaoNativeBridge.nativeAnalyzeModsJson(GSON.toJson(input))
                if (rawJson.isNotBlank() && !rawJson.contains("\"error\":")) {
                    val parsed = GSON.fromJson(rawJson, ModDiagnosticsReportDto::class.java)
                    if (parsed != null) return parsed
                }
            }.onFailure { err ->
                Logger.warning(TAG, "Native mod diagnostics call failed; falling back to Kotlin solver", err)
            }
        }
        return analyzeInKotlin(input)
    }

    /**
     * Resolve compatible Modrinth project IDs/versions for missing dependencies
     * and schedule unified installation via [downloadDependenciesForVersions].
     */
    suspend fun installMissingDependencies(
        version: Version,
        issues: List<ModDiagnosticIssueDto>,
        submitError: (ErrorViewModel.ThrowableMessage) -> Unit
    ): Int {
        val slugs = issues
            .asSequence()
            .filter {
                it.kind == DiagnosticIssueKind.MISSING_DEPENDENCY ||
                    it.kind == DiagnosticIssueKind.OBSOLETE_PERFORMANCE_MOD
            }
            .mapNotNull { it.suggestedModrinthSlug.takeIf { slug -> slug.isNotBlank() } }
            .distinct()
            .toList()
        if (slugs.isEmpty()) return 0

        val info = version.getVersionInfo()
        val mcVersion = info?.minecraftVersion?.takeIf { it.isNotBlank() }
        val primaryLoader = info?.loaderInfos?.firstOrNull { it.loader.isLoader }?.loader?.toDiagnosticLoader()
            ?.takeIf { it != "unknown" }

        val requests = mutableListOf<DependencyRequest>()
        val searchers = listOf(
            ModrinthSearcher(),
            ModrinthSearcher(api = MCIM_MODRINTH_API, source = "MCIM Modrinth")
        )

        withContext(Dispatchers.IO) {
            for (slug in slugs) {
                var matchedVersion: ModrinthVersion? = null
                for (searcher in searchers) {
                    matchedVersion = runCatching {
                        val filtered = searcher.getProjectVersions(
                            projectID = slug,
                            loaders = primaryLoader?.let(::listOf),
                            gameVersions = mcVersion?.let(::listOf),
                            featured = null,
                            includeChangelog = false
                        )
                        filtered.firstOrNull() ?: searcher.getProjectVersions(
                            projectID = slug,
                            loaders = primaryLoader?.let(::listOf),
                            gameVersions = null,
                            includeChangelog = false
                        ).firstOrNull()
                    }.getOrNull()
                    if (matchedVersion != null) break
                }

                val depIssue = issues.firstOrNull { it.suggestedModrinthSlug == slug }
                val title = depIssue?.suggestedQuery?.ifBlank { slug } ?: slug
                requests += DependencyRequest(
                    platform = Platform.MODRINTH,
                    projectId = matchedVersion?.projectId ?: slug,
                    versionId = matchedVersion?.id,
                    classes = PlatformClasses.MOD,
                    projectTitle = title
                )
            }
        }

        if (requests.isNotEmpty()) {
            downloadDependenciesForVersions(
                requests = requests,
                versions = listOf(version),
                submitError = submitError
            )
        }
        return requests.size
    }

    internal fun extractDescriptorFromJar(file: File): InstalledModDescriptorDto? {
        val enabled = !file.name.endsWith(DISABLED_MOD_SUFFIX, ignoreCase = true)
        return runCatching {
            ZipFile(file).use { zip ->
                val embeddedIds = extractEmbeddedJarIds(zip)

                zip.getEntry("fabric.mod.json")?.let { entry ->
                    val text = zip.getInputStream(entry).bufferedReader().use { it.readText() }
                    return@use parseFabricJson(file.name, enabled, text, embeddedIds)
                }

                zip.getEntry("quilt.mod.json")?.let { entry ->
                    val text = zip.getInputStream(entry).bufferedReader().use { it.readText() }
                    return@use parseQuiltJson(file.name, enabled, text, embeddedIds)
                }

                zip.getEntry("META-INF/neoforge.mods.toml")?.let { entry ->
                    val text = zip.getInputStream(entry).bufferedReader().use { it.readText() }
                    return@use parseForgeToml(file.name, enabled, "neoforge", text, embeddedIds)
                }

                zip.getEntry("META-INF/mods.toml")?.let { entry ->
                    val text = zip.getInputStream(entry).bufferedReader().use { it.readText() }
                    return@use parseForgeToml(file.name, enabled, "forge", text, embeddedIds)
                }

                zip.getEntry("mcmod.info")?.let { entry ->
                    val text = zip.getInputStream(entry).bufferedReader().use { it.readText() }
                    return@use parseMcModInfo(file.name, enabled, text)
                }

                // Special filename recognition (e.g., OptiFine non-standard installer jar)
                val lower = file.name.lowercase(Locale.ROOT)
                val inferredId = when {
                    lower.contains("optifine") -> "optifine"
                    else -> normalizeFileBaseId(file.name)
                }
                InstalledModDescriptorDto(
                    fileName = file.name,
                    modId = inferredId,
                    name = if (inferredId == "optifine") "OptiFine" else file.name.removeSuffix(".disabled").removeSuffix(".jar"),
                    version = "",
                    enabled = enabled,
                    loader = if (inferredId == "optifine") "forge" else "unknown",
                    provides = embeddedIds.toList()
                )
            }
        }.getOrElse {
            InstalledModDescriptorDto(
                fileName = file.name,
                modId = normalizeFileBaseId(file.name),
                name = file.name.removeSuffix(DISABLED_MOD_SUFFIX).removeSuffix(".jar"),
                version = "",
                enabled = enabled,
                loader = "unknown"
            )
        }
    }

    private fun extractEmbeddedJarIds(zip: ZipFile): Set<String> {
        val ids = linkedSetOf<String>()
        val entries = zip.entries()
        while (entries.hasMoreElements()) {
            val entry = entries.nextElement()
            if (entry.isDirectory) continue
            val name = entry.name
            if ((name.startsWith("META-INF/jars/") || name.startsWith("META-INF/jarjar/")) &&
                name.endsWith(".jar", ignoreCase = true)
            ) {
                runCatching {
                    ZipInputStream(zip.getInputStream(entry)).use { zis ->
                        var inner = zis.nextEntry
                        while (inner != null) {
                            when (inner.name) {
                                "fabric.mod.json" -> {
                                    val json = JsonParser.parseString(zis.bufferedReader().readText()).asJsonObject
                                    json.get("id")?.asString?.takeIf { it.isNotBlank() }?.let { ids += it.lowercase(Locale.ROOT) }
                                }
                                "quilt.mod.json" -> {
                                    val root = JsonParser.parseString(zis.bufferedReader().readText()).asJsonObject
                                    root.getAsJsonObject("quilt_loader")?.get("id")?.asString
                                        ?.takeIf { it.isNotBlank() }?.let { ids += it.lowercase(Locale.ROOT) }
                                }
                            }
                            inner = zis.nextEntry
                        }
                    }
                }
            }
        }
        return ids
    }

    internal fun parseFabricJson(
        fileName: String,
        enabled: Boolean,
        jsonText: String,
        embeddedIds: Set<String> = emptySet()
    ): InstalledModDescriptorDto {
        val obj = JsonParser.parseString(jsonText).asJsonObject
        val id = obj.getStringOrEmpty("id")
        val name = obj.getStringOrEmpty("name").ifBlank { id }
        val version = obj.getStringOrEmpty("version")
        val provides = linkedSetOf<String>().apply {
            addAll(embeddedIds)
            obj.get("provides")?.takeIf { it.isJsonArray }?.asJsonArray?.forEach { el ->
                if (el.isJsonPrimitive) add(el.asString.lowercase(Locale.ROOT))
            }
        }
        val depends = parseFabricMapConstraints(obj.get("depends"), mandatory = true)
        val conflicts = parseFabricMapConstraints(obj.get("breaks"), mandatory = true) +
            parseFabricMapConstraints(obj.get("conflicts"), mandatory = true)

        return InstalledModDescriptorDto(
            fileName = fileName,
            modId = id,
            name = name,
            version = version,
            enabled = enabled,
            loader = "fabric",
            depends = depends,
            conflicts = conflicts,
            provides = provides.toList()
        )
    }

    internal fun parseQuiltJson(
        fileName: String,
        enabled: Boolean,
        jsonText: String,
        embeddedIds: Set<String> = emptySet()
    ): InstalledModDescriptorDto {
        val root = JsonParser.parseString(jsonText).asJsonObject
        val loaderObj = root.getAsJsonObject("quilt_loader")
        val id = loaderObj?.getStringOrEmpty("id").orEmpty()
        val version = loaderObj?.getStringOrEmpty("version").orEmpty()
        val meta = loaderObj?.getAsJsonObject("metadata")
        val name = meta?.getStringOrEmpty("name").orEmpty().ifBlank { id }

        val depends = mutableListOf<ModConstraintDto>()
        loaderObj?.get("depends")?.takeIf { it.isJsonArray }?.asJsonArray?.forEach { el ->
            when {
                el.isJsonPrimitive -> depends += ModConstraintDto(el.asString, "*", true)
                el.isJsonObject -> {
                    val o = el.asJsonObject
                    val optional = o.get("optional")?.takeIf { it.isJsonPrimitive }?.asBoolean == true
                    val depId = o.getStringOrEmpty("id")
                    if (depId.isNotBlank() && !optional) {
                        val range = o.get("versions")?.let(::extractConstraintString) ?: "*"
                        depends += ModConstraintDto(depId, range, true)
                    }
                }
            }
        }

        val conflicts = mutableListOf<ModConstraintDto>()
        loaderObj?.get("breaks")?.takeIf { it.isJsonArray }?.asJsonArray?.forEach { el ->
            when {
                el.isJsonPrimitive -> conflicts += ModConstraintDto(el.asString, "*", true)
                el.isJsonObject -> {
                    val o = el.asJsonObject
                    val cId = o.getStringOrEmpty("id")
                    if (cId.isNotBlank()) {
                        conflicts += ModConstraintDto(cId, "*", true)
                    }
                }
            }
        }

        val provides = linkedSetOf<String>().apply { addAll(embeddedIds) }
        loaderObj?.get("provides")?.takeIf { it.isJsonArray }?.asJsonArray?.forEach { el ->
            when {
                el.isJsonPrimitive -> provides += el.asString.lowercase(Locale.ROOT)
                el.isJsonObject -> el.asJsonObject.getStringOrEmpty("id")
                    .takeIf { it.isNotBlank() }?.let { provides += it.lowercase(Locale.ROOT) }
            }
        }

        return InstalledModDescriptorDto(
            fileName = fileName,
            modId = id,
            name = name,
            version = version,
            enabled = enabled,
            loader = "quilt",
            depends = depends,
            conflicts = conflicts,
            provides = provides.toList()
        )
    }

    internal fun parseForgeToml(
        fileName: String,
        enabled: Boolean,
        defaultLoader: String,
        tomlText: String,
        embeddedIds: Set<String> = emptySet()
    ): InstalledModDescriptorDto {
        val toml = Toml().read(tomlText)
        val modsList = runCatching { toml.getTables("mods") }.getOrNull().orEmpty()
        val firstMod = modsList.firstOrNull()
        val modId = firstMod?.getString("modId").orEmpty()
        val displayName = firstMod?.getString("displayName").orEmpty().ifBlank { modId }
        val version = firstMod?.getString("version").orEmpty()

        val depsTable = runCatching { toml.getTable("dependencies") }.getOrNull()
        val depEntries = depsTable?.let { table ->
            runCatching { table.getTables(modId) }.getOrNull()
                ?: modsList.firstOrNull()?.getString("modId")?.let { id -> runCatching { table.getTables(id) }.getOrNull() }
        }.orEmpty()

        val depends = mutableListOf<ModConstraintDto>()
        val conflicts = mutableListOf<ModConstraintDto>()
        for (dep in depEntries) {
            val depId = dep.getString("modId").orEmpty()
            if (depId.isBlank()) continue
            val type = dep.getString("type").orEmpty().lowercase(Locale.ROOT)
            val mandatory = dep.getBoolean("mandatory") ?: (type == "required")
            val versionRange = dep.getString("versionRange").orEmpty().ifBlank { "*" }

            if (type == "incompatible") {
                conflicts += ModConstraintDto(depId, versionRange, true)
            } else if (mandatory || type == "required") {
                depends += ModConstraintDto(depId, versionRange, true)
            }
        }

        return InstalledModDescriptorDto(
            fileName = fileName,
            modId = modId,
            name = displayName,
            version = version,
            enabled = enabled,
            loader = defaultLoader,
            depends = depends,
            conflicts = conflicts,
            provides = embeddedIds.toList()
        )
    }

    private fun parseMcModInfo(
        fileName: String,
        enabled: Boolean,
        jsonText: String
    ): InstalledModDescriptorDto {
        val root = JsonParser.parseString(jsonText)
        val firstObj = when {
            root.isJsonArray && root.asJsonArray.size() > 0 -> root.asJsonArray[0].asJsonObject
            root.isJsonObject -> root.asJsonObject.getAsJsonArray("modList")?.firstOrNull()?.asJsonObject
            else -> null
        } ?: return InstalledModDescriptorDto(fileName, normalizeFileBaseId(fileName), fileName, "", enabled, "forge")

        val modId = firstObj.getStringOrEmpty("modid")
        val name = firstObj.getStringOrEmpty("name").ifBlank { modId }
        val version = firstObj.getStringOrEmpty("version")
        val depends = mutableListOf<ModConstraintDto>()
        firstObj.get("requiredMods")?.takeIf { it.isJsonArray }?.asJsonArray?.forEach { el ->
            if (el.isJsonPrimitive) {
                val raw = el.asString.substringBefore('@').trim()
                if (raw.isNotBlank()) depends += ModConstraintDto(raw, "*", true)
            }
        }

        return InstalledModDescriptorDto(
            fileName = fileName,
            modId = modId,
            name = name,
            version = version,
            enabled = enabled,
            loader = "forge",
            depends = depends
        )
    }

    private fun parseFabricMapConstraints(el: JsonElement?, mandatory: Boolean): List<ModConstraintDto> {
        if (el == null || !el.isJsonObject) return emptyList()
        val obj = el.asJsonObject
        return obj.entrySet().mapNotNull { (key, value) ->
            if (key.isBlank()) return@mapNotNull null
            ModConstraintDto(
                modId = key,
                versionRange = extractConstraintString(value),
                mandatory = mandatory
            )
        }
    }

    private fun extractConstraintString(el: JsonElement): String {
        return when {
            el.isJsonPrimitive -> el.asString
            el.isJsonArray -> el.asJsonArray.joinToString(" || ") { if (it.isJsonPrimitive) it.asString else it.toString() }
            else -> "*"
        }
    }

    private fun JsonObject.getStringOrEmpty(key: String): String =
        get(key)?.takeIf { it.isJsonPrimitive }?.asString?.trim().orEmpty()

    private fun normalizeFileBaseId(fileName: String): String =
        fileName.removeSuffix(DISABLED_MOD_SUFFIX).removeSuffix(".jar").substringBefore('-').lowercase(Locale.ROOT)

    private fun ModLoader.toDiagnosticLoader(): String = when (this) {
        ModLoader.FABRIC, ModLoader.LEGACY_FABRIC, ModLoader.BABRIC -> "fabric"
        ModLoader.QUILT -> "quilt"
        ModLoader.FORGE -> "forge"
        ModLoader.NEOFORGE -> "neoforge"
        else -> "unknown"
    }

    // Pure-Kotlin mirror of hutao_core::mod_diagnostics so JVM unit tests & non-NDK hosts get identical results
    internal fun analyzeInKotlin(input: ModDiagnosticsInputDto): ModDiagnosticsReportDto {
        val targetLoader = input.modLoader.trim().lowercase(Locale.ROOT)
        val enabledMods = input.mods.filter { it.enabled }
        val disabledMods = input.mods.filter { !it.enabled }

        val enabledById = hashMapOf<String, MutableList<InstalledModDescriptorDto>>()
        val disabledById = hashMapOf<String, MutableList<InstalledModDescriptorDto>>()

        fun indexMod(target: MutableMap<String, MutableList<InstalledModDescriptorDto>>, m: InstalledModDescriptorDto) {
            val mid = m.modId.trim().lowercase(Locale.ROOT)
            if (mid.isNotEmpty()) target.getOrPut(mid) { mutableListOf() }.add(m)
            for (p in m.provides) {
                val pid = p.trim().lowercase(Locale.ROOT)
                if (pid.isNotEmpty()) target.getOrPut(pid) { mutableListOf() }.add(m)
            }
        }

        enabledMods.forEach { indexMod(enabledById, it) }
        disabledMods.forEach { indexMod(disabledById, it) }

        val hasFabricApi = enabledById.containsKey("fabric-api") ||
            enabledById.containsKey("fabric") ||
            enabledById.containsKey("quilted_fabric_api") ||
            enabledById.containsKey("qsl")
        val hasSinytra = enabledById.containsKey("connector") ||
            enabledById.containsKey("connectormod") ||
            enabledById.containsKey("sinytra_connector")

        val issues = mutableListOf<ModDiagnosticIssueDto>()
        val seenKeys = hashSetOf<String>()

        // 1. Duplicate primary IDs
        enabledMods.groupBy { it.modId.trim().lowercase(Locale.ROOT) }
            .filterKeys { it.isNotEmpty() && it != "unknown" }
            .forEach { (mid, list) ->
                if (list.size > 1 && seenKeys.add("DUP|$mid")) {
                    issues += ModDiagnosticIssueDto(
                        kind = DiagnosticIssueKind.DUPLICATE_MOD,
                        severity = DiagnosticSeverity.ERROR,
                        sourceModId = mid,
                        sourceModName = list[0].name,
                        sourceFileName = list[0].fileName,
                        targetModId = mid,
                        targetFileName = list[1].fileName,
                        requiredVersion = list[0].version,
                        detailCode = "DUPLICATE_MOD_JAR"
                    )
                }
            }

        // 2. Loader compatibility
        if (targetLoader.isNotEmpty() && targetLoader != "unknown") {
            for (m in enabledMods) {
                val modLoader = m.loader.trim().lowercase(Locale.ROOT)
                if (modLoader.isEmpty() || modLoader == "unknown") continue
                val compatible = when (targetLoader) {
                    "fabric" -> modLoader == "fabric"
                    "quilt" -> modLoader == "quilt" || modLoader == "fabric"
                    "forge" -> modLoader == "forge"
                    "neoforge" -> modLoader == "neoforge" || modLoader == "forge" || (hasSinytra && modLoader == "fabric")
                    else -> true
                }
                if (!compatible && seenKeys.add("LOADER|${m.fileName}")) {
                    issues += ModDiagnosticIssueDto(
                        kind = DiagnosticIssueKind.LOADER_MISMATCH,
                        severity = DiagnosticSeverity.ERROR,
                        sourceModId = m.modId.lowercase(Locale.ROOT),
                        sourceModName = m.name,
                        sourceFileName = m.fileName,
                        targetModId = targetLoader,
                        targetFileName = m.fileName,
                        requiredVersion = modLoader,
                        detailCode = "WRONG_MOD_LOADER"
                    )
                }
            }
        }

        // 3. Missing / disabled required dependencies
        for (m in enabledMods) {
            for (dep in m.depends) {
                if (!dep.mandatory) continue
                val depRaw = dep.modId.trim().lowercase(Locale.ROOT)
                if (isVirtualDependency(depRaw)) continue
                val (canonicalId, slug, query) = canonicalDependencyAlias(depRaw, targetLoader)
                if (canonicalId == "fabric-api" && hasFabricApi) continue
                if (canonicalId == "qsl" && (enabledById.containsKey("qsl") || enabledById.containsKey("quilted_fabric_api"))) continue

                val present = enabledById.containsKey(depRaw) ||
                    enabledById.containsKey(canonicalId) ||
                    (canonicalId == "embeddium" && enabledById.containsKey("sodium")) ||
                    (canonicalId == "sodium" && enabledById.containsKey("embeddium"))
                if (present) continue

                val disabledMatch = (disabledById[depRaw] ?: disabledById[canonicalId])?.firstOrNull()
                if (disabledMatch != null) {
                    if (seenKeys.add("DIS|${m.modId}|$canonicalId")) {
                        issues += ModDiagnosticIssueDto(
                            kind = DiagnosticIssueKind.DISABLED_DEPENDENCY,
                            severity = DiagnosticSeverity.ERROR,
                            sourceModId = m.modId.lowercase(Locale.ROOT),
                            sourceModName = m.name,
                            sourceFileName = m.fileName,
                            targetModId = canonicalId,
                            targetFileName = disabledMatch.fileName,
                            requiredVersion = dep.versionRange,
                            detailCode = "DEPENDENCY_DISABLED"
                        )
                    }
                } else if (seenKeys.add("MISS|${m.modId.lowercase(Locale.ROOT)}|$canonicalId")) {
                    issues += ModDiagnosticIssueDto(
                        kind = DiagnosticIssueKind.MISSING_DEPENDENCY,
                        severity = DiagnosticSeverity.ERROR,
                        sourceModId = m.modId.lowercase(Locale.ROOT),
                        sourceModName = m.name,
                        sourceFileName = m.fileName,
                        targetModId = canonicalId,
                        requiredVersion = dep.versionRange,
                        suggestedModrinthSlug = slug,
                        suggestedQuery = query,
                        detailCode = "MISSING_REQUIRED_DEPENDENCY"
                    )
                }
            }
        }

        // 4. Declared conflicts
        for (m in enabledMods) {
            val srcId = m.modId.trim().lowercase(Locale.ROOT)
            for (c in m.conflicts) {
                val cid = c.modId.trim().lowercase(Locale.ROOT)
                if (cid.isEmpty() || cid == srcId) continue
                val targetMod = enabledById[cid]?.firstOrNull() ?: continue
                val (a, b) = if (srcId <= cid) m to targetMod else targetMod to m
                if (seenKeys.add("CONF|${a.modId.lowercase(Locale.ROOT)}|${b.modId.lowercase(Locale.ROOT)}")) {
                    issues += ModDiagnosticIssueDto(
                        kind = DiagnosticIssueKind.MOD_CONFLICT,
                        severity = DiagnosticSeverity.ERROR,
                        sourceModId = a.modId.lowercase(Locale.ROOT),
                        sourceModName = a.name,
                        sourceFileName = a.fileName,
                        targetModId = b.modId.lowercase(Locale.ROOT),
                        targetFileName = b.fileName,
                        requiredVersion = c.versionRange,
                        suggestedQuery = b.name,
                        detailCode = "DECLARED_INCOMPATIBILITY"
                    )
                }
            }
        }

        // 5. Curated performance & renderer conflicts
        val curatedConflicts = listOf(
            Triple("optifine", "sodium", "OPTIFINE_SODIUM_CONFLICT"),
            Triple("optifabric", "sodium", "OPTIFINE_SODIUM_CONFLICT"),
            Triple("optifine", "embeddium", "OPTIFINE_EMBEDDIUM_CONFLICT"),
            Triple("optifine", "rubidium", "OPTIFINE_RUBIDIUM_CONFLICT"),
            Triple("optifine", "iris", "OPTIFINE_IRIS_CONFLICT"),
            Triple("optifine", "oculus", "OPTIFINE_OCULUS_CONFLICT"),
            Triple("optifine", "immediatelyfast", "OPTIFINE_IMMEDIATELYFAST_CONFLICT"),
            Triple("optifabric", "iris", "OPTIFINE_IRIS_CONFLICT"),
            Triple("sodium", "embeddium", "DUPLICATE_RENDERER_CONFLICT"),
            Triple("sodium", "rubidium", "DUPLICATE_RENDERER_CONFLICT"),
            Triple("embeddium", "rubidium", "DUPLICATE_RENDERER_CONFLICT"),
            Triple("iris", "oculus", "DUPLICATE_SHADER_LOADER_CONFLICT"),
            Triple("lithium", "radium", "DUPLICATE_TICK_ENGINE_CONFLICT"),
            Triple("lithium", "canary", "DUPLICATE_TICK_ENGINE_CONFLICT"),
            Triple("radium", "canary", "DUPLICATE_TICK_ENGINE_CONFLICT"),
            Triple("starlight", "phosphor", "DUPLICATE_LIGHTING_ENGINE_CONFLICT"),
            Triple("starlight", "scalablelux", "DUPLICATE_LIGHTING_ENGINE_CONFLICT"),
            Triple("phosphor", "scalablelux", "DUPLICATE_LIGHTING_ENGINE_CONFLICT")
        )
        for ((aId, bId, code) in curatedConflicts) {
            val ma = enabledById[aId]?.firstOrNull() ?: continue
            val mb = enabledById[bId]?.firstOrNull() ?: continue
            val lo = minOf(aId, bId)
            val hi = maxOf(aId, bId)
            if (seenKeys.add("CONF|$lo|$hi")) {
                issues += ModDiagnosticIssueDto(
                    kind = DiagnosticIssueKind.MOD_CONFLICT,
                    severity = DiagnosticSeverity.ERROR,
                    sourceModId = aId,
                    sourceModName = ma.name,
                    sourceFileName = ma.fileName,
                    targetModId = bId,
                    targetFileName = mb.fileName,
                    suggestedQuery = mb.name,
                    detailCode = code
                )
            }
        }

        // 6. Obsolete lighting mods on 1.20+ / 1.20.5+
        parseMcMinor(input.minecraftVersion)?.let { (minor, patch) ->
            if (minor > 20 || (minor == 20 && patch >= 5)) {
                for (outdated in listOf("starlight", "phosphor")) {
                    val m = enabledById[outdated]?.firstOrNull() ?: continue
                    if (seenKeys.add("OBS|$outdated")) {
                        issues += ModDiagnosticIssueDto(
                            kind = DiagnosticIssueKind.OBSOLETE_PERFORMANCE_MOD,
                            severity = DiagnosticSeverity.WARNING,
                            sourceModId = outdated,
                            sourceModName = m.name,
                            sourceFileName = m.fileName,
                            targetModId = "scalablelux",
                            requiredVersion = input.minecraftVersion,
                            suggestedModrinthSlug = "scalablelux",
                            suggestedQuery = "ScalableLux",
                            detailCode = "OBSOLETE_LIGHTING_MOD_1_20_5_PLUS"
                        )
                    }
                }
            } else if (minor == 20) {
                enabledById["phosphor"]?.firstOrNull()?.let { m ->
                    if (seenKeys.add("OBS|phosphor")) {
                        issues += ModDiagnosticIssueDto(
                            kind = DiagnosticIssueKind.OBSOLETE_PERFORMANCE_MOD,
                            severity = DiagnosticSeverity.WARNING,
                            sourceModId = "phosphor",
                            sourceModName = m.name,
                            sourceFileName = m.fileName,
                            requiredVersion = input.minecraftVersion,
                            detailCode = "PHOSPHOR_REDUNDANT_1_20"
                        )
                    }
                }
            }
        }

        return ModDiagnosticsReportDto(
            totalMods = input.mods.size,
            enabledMods = enabledMods.size,
            errorCount = issues.count { it.severity == DiagnosticSeverity.ERROR },
            warningCount = issues.count { it.severity == DiagnosticSeverity.WARNING },
            issues = issues,
            engine = "Kotlin Fallback Solver"
        )
    }

    private fun isVirtualDependency(id: String): Boolean = id in setOf(
        "", "minecraft", "java", "fabricloader", "fabric-loader",
        "quilt_loader", "quilt-loader", "forge", "neoforge",
        "fml", "lowcodefml", "javafml", "mixinextras",
        "com_llamalad7_mixinextras", "jankson"
    )

    private fun canonicalDependencyAlias(depId: String, loader: String): Triple<String, String, String> {
        val lower = depId.trim().lowercase(Locale.ROOT)
        if (lower == "fabric" || lower == "fabric-api" || (lower.startsWith("fabric-") && lower != "fabric-language-kotlin")) {
            return Triple("fabric-api", "fabric-api", "Fabric API")
        }
        if (lower == "quilted_fabric_api" || lower == "qsl" || lower.startsWith("qsl_")) {
            return Triple("qsl", "qsl", "Quilted Fabric API (QSL)")
        }
        return when (lower) {
            "fabric-language-kotlin" -> Triple(lower, "fabric-language-kotlin", "Fabric Language Kotlin")
            "kotlinforforge", "thedarkcolour.kotlinforforge" -> Triple("kotlinforforge", "kotlin-for-forge", "Kotlin for Forge")
            "cloth-config", "cloth-config2", "cloth_config" -> Triple("cloth-config", "cloth-config", "Cloth Config API")
            "architectury", "architectury-api" -> Triple("architectury", "architectury-api", "Architectury API")
            "yet_another_config_lib_v3", "yet-another-config-lib", "yacl" -> Triple("yacl", "yacl", "YetAnotherConfigLib")
            "owo", "owo-lib" -> Triple("owo-lib", "owo-lib", "oωo (owo-lib)")
            "geckolib", "geckolib3" -> Triple("geckolib", "geckolib", "GeckoLib")
            "curios" -> Triple("curios", "curios", "Curios API")
            "trinkets" -> Triple("trinkets", "trinkets", "Trinkets")
            "collective" -> Triple("collective", "collective", "Collective")
            "balm" -> Triple("balm", "balm", "Balm")
            "puzzleslib" -> Triple("puzzleslib", "puzzles-lib", "Puzzles Lib")
            "iceberg" -> Triple("iceberg", "iceberg", "Iceberg")
            "moonlight" -> Triple("moonlight", "moonlight", "Moonlight Lib")
            "ferritecore", "ferrite-core" -> Triple("ferritecore", "ferrite-core", "FerriteCore")
            "sodium" -> if (loader.contains("forge") && !loader.contains("neo")) {
                Triple("sodium", "embeddium", "Embeddium")
            } else {
                Triple("sodium", "sodium", "Sodium")
            }
            "embeddium" -> Triple("embeddium", "embeddium", "Embeddium")
            "iris" -> Triple("iris", "iris", "Iris Shaders")
            "oculus" -> Triple("oculus", "oculus", "Oculus")
            "indium" -> Triple("indium", "indium", "Indium")
            "malilib" -> Triple("malilib", "malilib", "MaLiLib")
            "cicada" -> Triple("cicada", "cicada", "CICADA")
            "fzzy_config" -> Triple("fzzy_config", "fzzy-config", "Fzzy Config")
            else -> Triple(lower, lower, depId)
        }
    }

    private fun parseMcMinor(mcVersion: String): Pair<Int, Int>? {
        val parts = mcVersion.trim().split('.')
        val major = parts.getOrNull(0)?.toIntOrNull() ?: return null
        val minor = parts.getOrNull(1)?.takeWhile { it.isDigit() }?.toIntOrNull() ?: 0
        if (major != 1) return major to minor
        val patch = parts.getOrNull(2)?.takeWhile { it.isDigit() }?.toIntOrNull() ?: 0
        return minor to patch
    }
}
