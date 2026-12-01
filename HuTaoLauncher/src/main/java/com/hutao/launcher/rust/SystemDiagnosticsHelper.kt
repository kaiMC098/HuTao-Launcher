/*
 * HuTao-launcher
 * Copyright (C) 2025-2026 kaiMC098 & contributors
 * Licensed under GNU GPLv3.
 */

package com.hutao.launcher.rust

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import com.hutao.launcher.utils.device.Architecture
import org.json.JSONObject

data class SystemTelemetry(
    val rustEngineReady: Boolean,
    val socVendor: String,
    val socModel: String,
    val gpuFamily: String,
    val recommendedRenderer: String,
    val turnipRecommended: Boolean,
    val bigCoreThresholdPct: Int,
    val abi: String,
    val cpuCores: Int,
    val ramTotalMb: Long,
    val ramAvailableMb: Long,
    val androidVersion: String,
    val apiLevel: Int
)

object SystemDiagnosticsHelper {

    private data class StaticSocProfile(
        val socVendor: String,
        val socModel: String,
        val gpuFamily: String,
        val recommendedRenderer: String,
        val turnipRecommended: Boolean,
        val bigCoreThresholdPct: Int,
        val abi: String,
        val cpuCores: Int,
        val rustReady: Boolean
    )

    @Volatile
    private var cachedStaticProfile: StaticSocProfile? = null

    private fun resolveStaticProfile(): StaticSocProfile {
        val rustReady = HuTaoNativeBridge.isInitialized()
        cachedStaticProfile?.let { existing ->
            if (existing.rustReady == rustReady) return existing
        }

        var socVendor = "generic_arm"
        var socModel = Build.HARDWARE ?: "unknown"
        var gpuFamily = "unknown"
        var renderer = "opengles2"
        var turnip = false
        var thresholdPct = 80

        if (rustReady) {
            runCatching {
                val rawJson = HuTaoNativeBridge.nativeDetectSocProfileJson()
                if (rawJson.isNotBlank() && rawJson != "{}") {
                    val obj = JSONObject(rawJson)
                    socVendor = obj.optString("vendor", socVendor)
                    socModel = obj.optString("model", "").ifBlank {
                        obj.optString("hardware", socModel)
                    }
                    gpuFamily = obj.optString("gpu_family", gpuFamily)
                    renderer = obj.optString("recommended_renderer", renderer)
                    turnip = obj.optBoolean("enable_turnip", false)
                    thresholdPct = obj.optInt("big_core_freq_threshold_pct", 80)
                }
            }
        }

        val abi = Build.SUPPORTED_ABIS.firstOrNull()
            ?: when (Architecture.getDeviceArchitecture()) {
                Architecture.ARCH_ARM64 -> "arm64-v8a"
                Architecture.ARCH_ARM -> "armeabi-v7a"
                Architecture.ARCH_X86_64 -> "x86_64"
                else -> "x86"
            }

        return StaticSocProfile(
            socVendor = socVendor,
            socModel = socModel,
            gpuFamily = gpuFamily,
            recommendedRenderer = renderer,
            turnipRecommended = turnip,
            bigCoreThresholdPct = thresholdPct,
            abi = abi,
            cpuCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1),
            rustReady = rustReady
        ).also { cachedStaticProfile = it }
    }

    fun collect(context: Context): SystemTelemetry {
        val profile = resolveStaticProfile()

        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)
        val totalMb = (memInfo.totalMem / (1024L * 1024L)).coerceAtLeast(0L)
        val availMb = (memInfo.availMem / (1024L * 1024L)).coerceAtLeast(0L)

        return SystemTelemetry(
            rustEngineReady = profile.rustReady,
            socVendor = profile.socVendor,
            socModel = profile.socModel,
            gpuFamily = profile.gpuFamily,
            recommendedRenderer = profile.recommendedRenderer,
            turnipRecommended = profile.turnipRecommended,
            bigCoreThresholdPct = profile.bigCoreThresholdPct,
            abi = profile.abi,
            cpuCores = profile.cpuCores,
            ramTotalMb = totalMb,
            ramAvailableMb = availMb,
            androidVersion = Build.VERSION.RELEASE ?: "?",
            apiLevel = Build.VERSION.SDK_INT
        )
    }

    fun formatVendorLabel(vendor: String): String = when (vendor) {
        "media_tek_dimensity" -> "MediaTek Dimensity"
        "media_tek_helio" -> "MediaTek Helio"
        "qualcomm_snapdragon" -> "Qualcomm Snapdragon"
        "samsung_exynos" -> "Samsung Exynos"
        "google_tensor" -> "Google Tensor"
        "unisoc" -> "UNISOC"
        "x86" -> "x86 / x86_64"
        else -> "ARM Generic"
    }

    fun formatGpuLabel(gpu: String): String = when (gpu) {
        "arm_mali_immortalis" -> "ARM Mali / Immortalis"
        "qualcomm_adreno" -> "Qualcomm Adreno"
        "samsung_xclipse" -> "Samsung Xclipse"
        "power_vr" -> "PowerVR"
        else -> "OpenGL ES GPU"
    }
}
