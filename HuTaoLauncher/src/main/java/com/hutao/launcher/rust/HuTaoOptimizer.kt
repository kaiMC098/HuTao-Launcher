/*
 * HuTao-launcher
 * Copyright (C) 2025-2026 kaiMC098 & contributors
 * Licensed under GNU GPLv3.
 */

package com.hutao.launcher.rust

import android.app.ActivityManager
import android.content.Context
import coil3.imageLoader
import com.hutao.launcher.path.PathManager
import com.hutao.launcher.setting.GameSettings
import com.hutao.launcher.setting.LauncherSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class HardwareRecommendation(
    val socLabel: String,
    val gpuLabel: String,
    val recommendedRenderer: String,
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

    fun applySmartPreset(context: Context): HardwareRecommendation {
        val rec = getRecommendation(context)
        GameSettings.ramAllocation.save(rec.recommendedRamMb)
        GameSettings.autoPickJavaRuntime.save(true)
        if (!LauncherSettings.launcherPerformanceMode.getValue()) {
            LauncherSettings.launcherPerformanceMode.save(true)
        }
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
