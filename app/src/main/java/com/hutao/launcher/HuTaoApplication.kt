package com.hutao.launcher

import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.util.Log
import androidx.core.app.ActivityCompat
import com.hutao.launcher.lifecycle.ContextExecutor
import com.hutao.launcher.prefs.LauncherPreferences
import com.hutao.launcher.rust.HuTaoNativeBridge
import com.hutao.launcher.tasks.AsyncAssetManager
import com.hutao.launcher.utils.FileUtils
import com.hutao.launcher.utils.LocaleUtils
import java.io.File
import java.io.PrintStream
import java.text.DateFormat
import java.util.Date
import java.util.concurrent.ExecutorService
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

class HuTaoApplication : Application() {

    companion object {
        const val CRASH_REPORT_TAG = "HuTaoCrashReport"

        @JvmField
        val sExecutorService: ExecutorService = ThreadPoolExecutor(
            4, 4, 500, TimeUnit.MILLISECONDS, LinkedBlockingQueue()
        )
    }

    override fun onCreate() {
        ContextExecutor.setApplication(this)
        HuTaoNativeBridge.init()
        Thread.setDefaultUncaughtExceptionHandler { _, th ->
            val storagePermAllowed = (Build.VERSION.SDK_INT < 23 || Build.VERSION.SDK_INT >= 29 ||
                ActivityCompat.checkSelfPermission(
                    this,
                    android.Manifest.permission.WRITE_EXTERNAL_STORAGE
                ) == PackageManager.PERMISSION_GRANTED) && Tools.checkStorageRoot(this)
            val rootDir = if (storagePermAllowed && Tools.DIR_GAME_HOME != null) {
                Tools.DIR_GAME_HOME
            } else {
                Tools.DIR_DATA ?: filesDir.parent ?: filesDir.absolutePath
            }
            val crashFile = File(rootDir, "latestcrash.txt")
            try {
                FileUtils.ensureParentDirectory(crashFile)
                PrintStream(crashFile).use { crashStream ->
                    crashStream.append("HuTao-launcher crash report\n")
                    crashStream.append(" - Time: ").append(DateFormat.getDateTimeInstance().format(Date())).append("\n")
                    crashStream.append(" - Device: ").append(Build.PRODUCT).append(" ").append(Build.MODEL).append("\n")
                    crashStream.append(" - Android version: ").append(Build.VERSION.RELEASE).append("\n")
                    crashStream.append(" - Launcher version: ").append(BuildConfig.VERSION_NAME).append("\n")
                    crashStream.append(" - Crash stack trace:\n")
                    crashStream.append(Log.getStackTraceString(th))
                }
            } catch (throwable: Throwable) {
                Log.e(CRASH_REPORT_TAG, "Exception attempting to save crash stack trace:", throwable)
                Log.e(CRASH_REPORT_TAG, "The crash stack trace was:", th)
            }

            FatalErrorActivity.showError(this, crashFile.absolutePath, storagePermAllowed, th)
            Tools.fullyExit()
        }

        try {
            super.onCreate()
            if (Tools.checkStorageRoot(this)) {
                LauncherPreferences.loadPreferences(this)
            } else {
                Tools.initEarlyConstants(this)
            }
            Tools.buildNotificationChannel(this)
            Tools.DEVICE_ARCHITECTURE = Architecture.getDeviceArchitecture()
            if (Architecture.isx86Device() && Architecture.is32BitsDevice()) {
                val originalJniDir = applicationInfo.nativeLibraryDir
                val idx = originalJniDir.lastIndexOf('/')
                if (idx > 0) {
                    applicationInfo.nativeLibraryDir = originalJniDir.substring(0, idx) + "/x86"
                }
            }
            AsyncAssetManager.unpackRuntime(assets)
        } catch (throwable: Throwable) {
            val ferrorIntent = Intent(this, FatalErrorActivity::class.java).apply {
                putExtra("throwable", throwable)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            startActivity(ferrorIntent)
        }
    }

    override fun onTerminate() {
        super.onTerminate()
        ContextExecutor.clearApplication()
    }

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(LocaleUtils.setLocale(base))
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        LocaleUtils.setLocale(this)
    }
}
