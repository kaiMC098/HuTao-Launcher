package com.hutao.launcher.ui

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import com.hutao.launcher.multirt.MultiRTUtils
import com.hutao.launcher.rust.HuTaoNativeBridge
import com.hutao.launcher.utils.GLInfoUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.Locale

data class SystemDiagnosticsSnapshot(
    val abi: String,
    val socVendor: String,
    val gpuFamily: String,
    val gpuRenderer: String,
    val cpuCores: Int,
    val bigCoreThresholdPct: Int,
    val turnipEnabled: Boolean,
    val totalRamGb: Double,
    val usedRamGb: Double,
    val ramUsagePct: Int,
    val validJreCount: Int,
    val rustBridgeReady: Boolean
)

object SystemDiagnosticsHelper {

    suspend fun collect(context: Context): SystemDiagnosticsSnapshot = withContext(Dispatchers.IO) {
        val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "aarch64"
        val rustReady = HuTaoNativeBridge.isInitialized()

        var socVendor = Build.HARDWARE
        var gpuFamily = "OpenGL ES"
        var thresholdPct = 80
        var turnipEnabled = false

        if (rustReady) {
            try {
                val json = JSONObject(HuTaoNativeBridge.nativeDetectSocProfileJson())
                socVendor = formatVendorName(json.optString("vendor", Build.HARDWARE))
                gpuFamily = formatGpuFamily(json.optString("gpu_family", "unknown"))
                thresholdPct = json.optInt("big_core_freq_threshold_pct", 80)
                turnipEnabled = json.optBoolean("enable_turnip", false)
            } catch (_: Throwable) {
            }
        }

        val gpuRenderer = try {
            GLInfoUtils.getGlInfo()?.renderer ?: "OpenGL ES"
        } catch (_: Throwable) {
            "OpenGL ES"
        }

        var totalGb = 0.0
        var usedGb = 0.0
        var ramPct = 0
        try {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            if (am != null) {
                val mi = ActivityManager.MemoryInfo()
                am.getMemoryInfo(mi)
                totalGb = mi.totalMem / (1024.0 * 1024.0 * 1024.0)
                usedGb = (mi.totalMem - mi.availMem) / (1024.0 * 1024.0 * 1024.0)
                ramPct = ((usedGb / totalGb.coerceAtLeast(0.1)) * 100.0).toInt().coerceIn(5, 100)
            }
        } catch (_: Throwable) {
        }

        val jreCount = try {
            MultiRTUtils.getValidRuntimeCount()
        } catch (_: Throwable) {
            0
        }

        SystemDiagnosticsSnapshot(
            abi = abi,
            socVendor = socVendor,
            gpuFamily = gpuFamily,
            gpuRenderer = gpuRenderer,
            cpuCores = Runtime.getRuntime().availableProcessors(),
            bigCoreThresholdPct = thresholdPct,
            turnipEnabled = turnipEnabled,
            totalRamGb = totalGb,
            usedRamGb = usedGb,
            ramUsagePct = ramPct,
            validJreCount = jreCount,
            rustBridgeReady = rustReady
        )
    }

    private fun formatVendorName(raw: String): String = when (raw.lowercase(Locale.US)) {
        "media_tek_dimensity", "mediatek_dimensity" -> "MediaTek Dimensity"
        "media_tek_helio", "mediatek_helio" -> "MediaTek Helio"
        "qualcomm_snapdragon" -> "Qualcomm Snapdragon"
        "samsung_exynos" -> "Samsung Exynos"
        "google_tensor" -> "Google Tensor"
        "unisoc" -> "Unisoc"
        "x86" -> "x86 / x86_64"
        else -> Build.HARDWARE.ifBlank { "ARM SoC" }
    }

    private fun formatGpuFamily(raw: String): String = when (raw.lowercase(Locale.US)) {
        "arm_mali_immortalis" -> "ARM Mali / Immortalis"
        "qualcomm_adreno" -> "Qualcomm Adreno"
        "samsung_xclipse" -> "Samsung Xclipse"
        "power_vr" -> "PowerVR"
        else -> "OpenGL ES"
    }
}
