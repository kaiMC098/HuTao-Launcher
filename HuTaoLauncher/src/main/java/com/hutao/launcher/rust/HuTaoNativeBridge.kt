package com.hutao.launcher.rust

import androidx.annotation.Keep

@Keep
object HuTaoNativeBridge {
    @Volatile
    private var sInitialized = false

    init {
        try {
            System.loadLibrary("hutao_engine")
            sInitialized = true
        } catch (t: Throwable) {
            t.printStackTrace()
        }
    }

    @JvmStatic
    fun init() {
        if (sInitialized) {
            try {
                // Warm up SoC profile lookup without pinning launcher UI thread affinity
                nativeDetectSocProfileJson()
            } catch (_: Throwable) {
            }
        }
    }

    @JvmStatic
    fun isInitialized(): Boolean = sInitialized

    @JvmStatic
    external fun nativeGetUiSnapshotJson(): String

    @JvmStatic
    external fun nativeLoginOffline(username: String): String

    @JvmStatic
    external fun nativeSearchModrinth(query: String, limit: Int): String

    @JvmStatic
    external fun nativeMapAndroidKeyToGlfw(androidKeycode: Int): Int

    @JvmStatic
    external fun nativeDetectSocProfileJson(): String

    @JvmStatic
    external fun nativeApplySocOptimizations(): String

    @JvmStatic
    external fun nativeAnalyzeModsJson(modsJson: String): String
}
