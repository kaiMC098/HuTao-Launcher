/*
 * HuTao-launcher
 * Copyright (C) 2025-2026 kaiMC098 & contributors
 * Licensed under GNU GPLv3.
 */

package com.hutao.launcher.rust

import android.app.ActivityManager
import android.content.Context
import coil3.imageLoader
import com.hutao.launcher.game.path.GamePathManager
import com.hutao.launcher.game.renderer.renderers.GL4ESRenderer
import com.hutao.launcher.game.renderer.renderers.NGGL4ESRenderer
import com.hutao.launcher.game.version.installed.VersionsManager
import com.hutao.launcher.path.PathManager
import com.hutao.launcher.setting.GameSettings
import com.hutao.launcher.setting.LauncherSettings
import com.hutao.launcher.setting.RendererSettings
import com.hutao.launcher.setting.enums.ResolutionRule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

enum class GraphicsPreset(
    val resolutionRatio: Int,
    val renderDistance: Int,
    val simulationDistance: Int,
    val ao: Int,
    val fancyGraphics: Boolean,
    val mipmapLevels: Int,
    val particles: Int,
    val maxFps: Int
) {
    /** Giảm nhẹ độ phân giải & tầm nhìn để đẩy FPS cao hơn cho máy yếu */
    FPS_BOOST(
        resolutionRatio = 75,
        renderDistance = 6,
        simulationDistance = 5,
        ao = 1,
        fancyGraphics = false,
        mipmapLevels = 2,
        particles = 1,
        maxFps = 120
    ),

    /** Cân bằng: Smooth Lighting tối đa, lá cây Fancy & Mipmap chống răng cưa */
    BALANCED(
        resolutionRatio = 100,
        renderDistance = 8,
        simulationDistance = 6,
        ao = 2,
        fancyGraphics = true,
        mipmapLevels = 4,
        particles = 1,
        maxFps = 120
    ),

    /** Đồ họa HD sắc nét, tầm nhìn xa 12 chunk */
    HD_QUALITY(
        resolutionRatio = 100,
        renderDistance = 12,
        simulationDistance = 8,
        ao = 2,
        fancyGraphics = true,
        mipmapLevels = 4,
        particles = 0,
        maxFps = 120
    )
}

data class HardwareRecommendation(
    val socLabel: String,
    val gpuLabel: String,
    val recommendedRenderer: String,
    val recommendedRendererName: String,
    val turnipRecommended: Boolean,
    val ramTotalMb: Long,
    val ramAvailableMb: Long,
    val recommendedRamMb: Int,
    val configuredRamMb: Int
)

data class BoostResult(
    val freedMb: Long,
    val availableAfterMb: Long,
    val totalMb: Long
)

object HuTaoOptimizer {

    fun resolveRendererUniqueId(rendererId: String): String = when (rendererId) {
        "opengles3" -> NGGL4ESRenderer.getUniqueIdentifier()
        "opengles2" -> GL4ESRenderer.getUniqueIdentifier()
        else -> NGGL4ESRenderer.getUniqueIdentifier()
    }

    fun resolveRendererDisplayName(rendererId: String): String = when (rendererId) {
        "opengles3" -> "${NGGL4ESRenderer.getRendererName()} (GLES 3)"
        "opengles2" -> "${GL4ESRenderer.getRendererName()} (GLES 2)"
        else -> rendererId
    }

    fun getRecommendation(context: Context): HardwareRecommendation {
        val telemetry = SystemDiagnosticsHelper.collect(context)
        val recommendedRam = computeRecommendedJvmRamMb(
            ramTotalMb = telemetry.ramTotalMb,
            ramAvailableMb = telemetry.ramAvailableMb
        )
        val configuredRam = runCatching { GameSettings.ramAllocation.getValue() }
            .getOrNull() ?: recommendedRam

        return HardwareRecommendation(
            socLabel = SystemDiagnosticsHelper.formatVendorLabel(telemetry.socVendor),
            gpuLabel = SystemDiagnosticsHelper.formatGpuLabel(telemetry.gpuFamily),
            recommendedRenderer = telemetry.recommendedRenderer,
            recommendedRendererName = resolveRendererDisplayName(telemetry.recommendedRenderer),
            turnipRecommended = telemetry.turnipRecommended,
            ramTotalMb = telemetry.ramTotalMb,
            ramAvailableMb = telemetry.ramAvailableMb,
            recommendedRamMb = recommendedRam,
            configuredRamMb = configuredRam
        )
    }

    fun computeRecommendedJvmRamMb(ramTotalMb: Long, ramAvailableMb: Long): Int {
        val tierCap = when {
            ramTotalMb >= 11_000L -> 4096
            ramTotalMb >= 7_500L -> 3072
            ramTotalMb >= 5_500L -> 2304
            ramTotalMb >= 3_500L -> 1536
            else -> 1024
        }
        val safeAvail = if (ramAvailableMb > 0L) {
            ((ramAvailableMb * 0.62f).toInt() / 128) * 128
        } else {
            tierCap
        }
        return minOf(tierCap, safeAvail.coerceAtLeast(1024))
    }

    /**
     * Vá nội dung `options.txt` theo preset đồ họa được chọn, giữ nguyên toàn bộ cài đặt phím/âm lượng/resource pack của người chơi.
     */
    fun patchOptionsContent(existingText: String, preset: GraphicsPreset): String {
        val updates = linkedMapOf(
            "renderDistance" to preset.renderDistance.toString(),
            "simulationDistance" to preset.simulationDistance.toString(),
            "particles" to preset.particles.toString(),
            "maxFps" to preset.maxFps.toString(),
            "fancyGraphics" to preset.fancyGraphics.toString(),
            "ao" to preset.ao.toString(),
            "mipmapLevels" to preset.mipmapLevels.toString()
        )
        val seenKeys = mutableSetOf<String>()
        val resultLines = mutableListOf<String>()

        existingText.lineSequence().forEach { line ->
            val trimmed = line.trim()
            val colonIdx = trimmed.indexOf(':')
            if (colonIdx > 0) {
                val key = trimmed.substring(0, colonIdx)
                val replacement = updates[key]
                if (replacement != null) {
                    if (seenKeys.add(key)) {
                        resultLines.add("$key:$replacement")
                    }
                    return@forEach
                }
            }
            if (line.isNotEmpty()) {
                resultLines.add(line)
            }
        }

        updates.forEach { (key, value) ->
            if (key !in seenKeys) {
                resultLines.add("$key:$value")
            }
        }

        return resultLines.joinToString("\n", postfix = "\n")
    }

    suspend fun applyGraphicsPreset(context: Context, preset: GraphicsPreset): Int {
        RendererSettings.resolutionRule.save(ResolutionRule.PERCENTAGE)
        RendererSettings.resolutionRatio.save(preset.resolutionRatio)

        return withContext(Dispatchers.IO) {
            val dirs = linkedSetOf<File>()
            runCatching {
                VersionsManager.versions.value.forEach { version ->
                    dirs.add(version.getGameDir())
                }
                val currentPath = GamePathManager.currentPath.value
                if (currentPath.isNotBlank()) {
                    dirs.add(File(currentPath))
                }
            }

            val defaultOptionsTemplate by lazy {
                runCatching {
                    context.assets.open("game/options.txt").bufferedReader().use { it.readText() }
                }.getOrDefault("")
            }

            var updatedCount = 0
            dirs.filter { it.isDirectory }.forEach { gameDir ->
                val optionsFile = File(gameDir, "options.txt")
                if (optionsFile.isFile || gameDir == VersionsManager.currentVersion.value?.getGameDir()) {
                    val baseContent = if (optionsFile.isFile) {
                        runCatching { optionsFile.readText() }.getOrDefault("")
                    } else {
                        defaultOptionsTemplate
                    }
                    val patched = patchOptionsContent(baseContent, preset)
                    runCatching {
                        optionsFile.writeText(patched)
                        updatedCount++
                    }
                }
            }
            updatedCount
        }
    }

    suspend fun boostDeviceMemory(context: Context): BoostResult {
        val beforeMb = readAvailableRamMb(context)
        withContext(Dispatchers.Main.immediate) {
            runCatching { context.imageLoader.memoryCache?.clear() }
        }
        withContext(Dispatchers.IO) {
            trimTempDir(PathManager.DIR_IMAGE_CACHE, maxAgeMs = 60_000L)
            trimTempDir(PathManager.DIR_CACHE_HOME_PAGE, maxAgeMs = 3_600_000L)
            runCatching { System.gc() }
        }
        val (afterMb, totalMb) = readMemoryStats(context)
        val freedMb = (afterMb - beforeMb).coerceAtLeast(0L)
        return BoostResult(
            freedMb = freedMb,
            availableAfterMb = afterMb,
            totalMb = totalMb
        )
    }

    fun quickPreLaunchTrim(context: Context) {
        runCatching { context.imageLoader.memoryCache?.clear() }
        runCatching { System.gc() }
    }

    suspend fun applySmartPreset(context: Context): HardwareRecommendation {
        val rec = getRecommendation(context)
        GameSettings.ramAllocation.save(rec.recommendedRamMb)
        GameSettings.autoPickJavaRuntime.save(true)
        RendererSettings.renderer.save(resolveRendererUniqueId(rec.recommendedRenderer))
        if (!LauncherSettings.launcherPerformanceMode.getValue()) {
            LauncherSettings.launcherPerformanceMode.save(true)
        }
        applyGraphicsPreset(context, GraphicsPreset.BALANCED)
        return getRecommendation(context)
    }

    private fun trimTempDir(dir: File, maxAgeMs: Long) {
        if (!dir.isDirectory) return
        val cutoff = System.currentTimeMillis() - maxAgeMs
        runCatching {
            dir.listFiles()?.forEach { f ->
                if (f.isFile && f.lastModified() < cutoff) {
                    f.delete()
                }
            }
        }
    }

    private fun readAvailableRamMb(context: Context): Long = readMemoryStats(context).first

    private fun readMemoryStats(context: Context): Pair<Long, Long> {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val info = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(info)
        val avail = (info.availMem / (1024L * 1024L)).coerceAtLeast(0L)
        val total = (info.totalMem / (1024L * 1024L)).coerceAtLeast(0L)
        return avail to total
    }
}
