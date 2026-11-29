package com.hutao.launcher.updater

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.hutao.launcher.BuildConfig
import com.hutao.launcher.LauncherActivity
import com.hutao.launcher.R
import com.hutao.launcher.utils.NotificationUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

data class GitHubReleaseInfo(
    val tagName: String,
    val releaseName: String,
    val body: String,
    val htmlUrl: String,
    val publishedAtMs: Long,
    val apkAssetUrl: String?,
    val apkAssetName: String?,
    val apkSizeBytes: Long
)

sealed class UpdateCheckResult {
    data class UpdateAvailable(val release: GitHubReleaseInfo) : UpdateCheckResult()
    data class UpToDate(val currentVersion: String, val latestTag: String?) : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

object GitHubUpdateManager {
    private const val TAG = "HuTaoUpdater"
    private const val PREF_NAME = "hutao_updater_prefs"
    private const val KEY_LAST_CHECK_MS = "last_check_ms"
    private const val KEY_NOTIFIED_TAG = "last_notified_tag"
    private const val KEY_SKIPPED_TAG = "skipped_tag"
    private const val AUTO_CHECK_INTERVAL_MS = 30L * 60L * 1000L

    const val EXTRA_OPEN_UPDATE_DIALOG = "hutao_open_update_dialog"

    @Volatile
    var cachedAvailableRelease: GitHubReleaseInfo? = null
        private set

    fun getRepoSlug(): String = BuildConfig.GITHUB_REPO.ifBlank { "kaiMC098/HuTao-launcher" }

    fun getCurrentDisplayVersion(): String {
        val tag = BuildConfig.RELEASE_TAG
        if (tag.isNotBlank()) return tag
        return BuildConfig.VERSION_NAME
    }

    fun shouldAutoCheck(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val last = prefs.getLong(KEY_LAST_CHECK_MS, 0L)
        return (System.currentTimeMillis() - last) >= AUTO_CHECK_INTERVAL_MS
    }

    fun markReleaseSkipped(context: Context, tagName: String) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SKIPPED_TAG, tagName)
            .apply()
    }

    fun isReleaseSkipped(context: Context, tagName: String): Boolean {
        val skipped = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SKIPPED_TAG, null)
        return skipped != null && skipped.equals(tagName, ignoreCase = true)
    }

    suspend fun checkForUpdates(context: Context, force: Boolean = false): UpdateCheckResult =
        withContext(Dispatchers.IO) {
            val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            if (!force && cachedAvailableRelease != null && !shouldAutoCheck(context)) {
                return@withContext UpdateCheckResult.UpdateAvailable(cachedAvailableRelease!!)
            }

            try {
                val repo = getRepoSlug()
                var releaseJson = fetchJsonObject("https://api.github.com/repos/$repo/releases/latest")
                if (releaseJson == null) {
                    val arr = fetchJsonArray("https://api.github.com/repos/$repo/releases?per_page=1")
                    if (arr != null && arr.length() > 0) {
                        releaseJson = arr.optJSONObject(0)
                    }
                }

                prefs.edit().putLong(KEY_LAST_CHECK_MS, System.currentTimeMillis()).apply()

                if (releaseJson == null) {
                    return@withContext UpdateCheckResult.UpToDate(getCurrentDisplayVersion(), null)
                }

                val release = parseRelease(releaseJson)
                if (release.tagName.isBlank()) {
                    return@withContext UpdateCheckResult.UpToDate(getCurrentDisplayVersion(), null)
                }

                if (isNewerRelease(release)) {
                    cachedAvailableRelease = release
                    UpdateCheckResult.UpdateAvailable(release)
                } else {
                    cachedAvailableRelease = null
                    UpdateCheckResult.UpToDate(getCurrentDisplayVersion(), release.tagName)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Update check failed: ${e.message}")
                UpdateCheckResult.Error(e.message ?: "Không thể kết nối tới GitHub")
            }
        }

    fun postUpdateNotificationIfNew(context: Context, release: GitHubReleaseInfo) {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val alreadyNotified = prefs.getString(KEY_NOTIFIED_TAG, null)
        if (alreadyNotified != null && alreadyNotified.equals(release.tagName, ignoreCase = true)) {
            return
        }
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val intent = Intent(context, LauncherActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_UPDATE_DIALOG, true)
        }
        val piFlags = PendingIntent.FLAG_UPDATE_CURRENT or
            if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0
        val pendingIntent = PendingIntent.getActivity(
            context,
            NotificationUtils.PENDINGINTENT_CODE_APP_UPDATE,
            intent,
            piFlags
        )

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val notif = NotificationCompat.Builder(context, NotificationUtils.UPDATE_CHANNEL_ID)
            .setSmallIcon(R.drawable.notif_icon)
            .setContentTitle(context.getString(R.string.update_notif_title, release.tagName))
            .setContentText(context.getString(R.string.update_notif_desc))
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(context.getString(R.string.update_notif_desc))
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        nm.notify(NotificationUtils.NOTIFICATION_ID_APP_UPDATE, notif)
        prefs.edit().putString(KEY_NOTIFIED_TAG, release.tagName).apply()
    }

    suspend fun downloadApk(
        context: Context,
        downloadUrl: String,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        val targetFile = File(updatesDir, "HuTao-launcher-update.apk")
        if (targetFile.exists()) targetFile.delete()

        val conn = openConnectionWithRedirects(downloadUrl, accept = "application/octet-stream")
        try {
            val total = conn.contentLength.toLong()
            conn.inputStream.use { input ->
                FileOutputStream(targetFile).use { output ->
                    val buffer = ByteArray(32 * 1024)
                    var downloaded = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        onProgress(downloaded, total)
                    }
                    output.flush()
                }
            }
        } finally {
            conn.disconnect()
        }
        targetFile
    }

    fun installApk(activity: Activity, apkFile: File) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !activity.packageManager.canRequestPackageInstalls()
        ) {
            Toast.makeText(
                activity,
                activity.getString(R.string.update_install_permission_prompt),
                Toast.LENGTH_LONG
            ).show()
            val settingsIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${activity.packageName}")
            )
            activity.startActivity(settingsIntent)
            return
        }

        val apkUri = FileProvider.getUriForFile(
            activity,
            "${BuildConfig.APPLICATION_ID}.fileprovider",
            apkFile
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        activity.startActivity(installIntent)
    }

    private fun parseRelease(obj: JSONObject): GitHubReleaseInfo {
        val tagName = obj.optString("tag_name", "").trim()
        val releaseName = obj.optString("name", tagName).ifBlank { tagName }
        val body = obj.optString("body", "").trim()
        val htmlUrl = obj.optString("html_url", "https://github.com/${getRepoSlug()}/releases")
        val publishedAtMs = parseIsoDate(obj.optString("published_at", ""))

        val assets = obj.optJSONArray("assets")
        val (assetUrl, assetName, assetSize) = pickBestApkAsset(assets)

        return GitHubReleaseInfo(
            tagName = tagName,
            releaseName = releaseName,
            body = body,
            htmlUrl = htmlUrl,
            publishedAtMs = publishedAtMs,
            apkAssetUrl = assetUrl,
            apkAssetName = assetName,
            apkSizeBytes = assetSize
        )
    }

    private fun pickBestApkAsset(assets: JSONArray?): Triple<String?, String?, Long> {
        if (assets == null || assets.length() == 0) return Triple(null, null, 0L)
        val primaryAbi = Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a"
        var bestUrl: String? = null
        var bestName: String? = null
        var bestSize = 0L
        var bestScore = -1

        for (i in 0 until assets.length()) {
            val asset = assets.optJSONObject(i) ?: continue
            val name = asset.optString("name", "")
            if (!name.endsWith(".apk", ignoreCase = true)) continue
            val url = asset.optString("browser_download_url", "")
            val size = asset.optLong("size", 0L)
            val score = when {
                name.contains(primaryAbi, ignoreCase = true) -> 100
                name.contains("-all.apk", ignoreCase = true) -> 70
                else -> 30
            }
            if (score > bestScore) {
                bestScore = score
                bestUrl = url
                bestName = name
                bestSize = size
            }
        }
        return Triple(bestUrl, bestName, assetSizeOrZero(bestSize))
    }

    private fun assetSizeOrZero(size: Long): Long = if (size > 0) size else 0L

    internal fun isNewerRelease(release: GitHubReleaseInfo): Boolean {
        val currentTag = BuildConfig.RELEASE_TAG.trim()
        if (currentTag.isNotEmpty()) {
            if (normalizeTag(currentTag) == normalizeTag(release.tagName)) {
                return false
            }
            val cmp = compareVersionTuples(
                extractVersionNumbers(release.tagName),
                extractVersionNumbers(currentTag)
            )
            if (cmp != 0) return cmp > 0
            return release.publishedAtMs > (BuildConfig.BUILD_TIMESTAMP_MS + 120_000L)
        }

        // Local or branch build without explicit release tag: compare numeric version if tag-like,
        // otherwise rely on release publish timestamp > build timestamp (+2m grace)
        val currentVer = BuildConfig.VERSION_NAME
        if (normalizeTag(currentVer) == normalizeTag(release.tagName)) {
            return false
        }
        if (release.publishedAtMs > 0L && BuildConfig.BUILD_TIMESTAMP_MS > 0L) {
            return release.publishedAtMs > (BuildConfig.BUILD_TIMESTAMP_MS + 120_000L)
        }
        return compareVersionTuples(
            extractVersionNumbers(release.tagName),
            extractVersionNumbers(currentVer)
        ) > 0
    }

    private fun normalizeTag(tag: String): String =
        tag.trim().lowercase(Locale.US).removePrefix("v")

    private fun extractVersionNumbers(tag: String): List<Int> =
        Regex("\\d+").findAll(tag).mapNotNull { it.value.toIntOrNull() }.toList()

    private fun compareVersionTuples(a: List<Int>, b: List<Int>): Int {
        if (a.isEmpty() || b.isEmpty()) return 0
        val maxLen = maxOf(a.size, b.size)
        for (i in 0 until maxLen) {
            val va = a.getOrElse(i) { 0 }
            val vb = b.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }

    private fun parseIsoDate(iso: String): Long {
        if (iso.isBlank()) return 0L
        return try {
            val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
            fmt.timeZone = TimeZone.getTimeZone("UTC")
            fmt.parse(iso)?.time ?: 0L
        } catch (_: Exception) {
            0L
        }
    }

    private fun fetchJsonObject(url: String): JSONObject? {
        val body = fetchString(url) ?: return null
        return JSONObject(body)
    }

    private fun fetchJsonArray(url: String): JSONArray? {
        val body = fetchString(url) ?: return null
        return JSONArray(body)
    }

    private fun fetchString(url: String): String? {
        val conn = openConnectionWithRedirects(url, accept = "application/vnd.github+json")
        return try {
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun openConnectionWithRedirects(urlStr: String, accept: String): HttpURLConnection {
        var current = urlStr
        repeat(6) {
            val conn = (URL(current).openConnection() as HttpURLConnection).apply {
                setRequestProperty("User-Agent", "HuTao-launcher/${BuildConfig.VERSION_NAME}")
                setRequestProperty("Accept", accept)
                connectTimeout = 12_000
                readTimeout = 20_000
                instanceFollowRedirects = false
            }
            val code = conn.responseCode
            if (code == HttpURLConnection.HTTP_MOVED_PERM ||
                code == HttpURLConnection.HTTP_MOVED_TEMP ||
                code == HttpURLConnection.HTTP_SEE_OTHER ||
                code == 307 || code == 308
            ) {
                val loc = conn.getHeaderField("Location")
                conn.disconnect()
                if (loc.isNullOrBlank()) throw IllegalStateException("Redirect without Location")
                current = URL(URL(current), loc).toExternalForm()
                return@repeat
            }
            if (code == HttpURLConnection.HTTP_NOT_FOUND) {
                conn.disconnect()
                throw IllegalStateException("HTTP 404")
            }
            if (code !in 200..299) {
                val msg = conn.responseMessage
                conn.disconnect()
                throw IllegalStateException("HTTP $code: $msg")
            }
            return conn
        }
        throw IllegalStateException("Too many redirects")
    }
}
