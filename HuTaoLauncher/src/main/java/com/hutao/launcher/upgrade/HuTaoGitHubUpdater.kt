/*
 * HuTao-launcher
 * Copyright (C) 2025-2026 kaiMC098 & contributors
 * Licensed under GNU GPLv3.
 */

package com.hutao.launcher.upgrade

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import com.hutao.launcher.BuildConfig
import com.hutao.launcher.BuildKeys
import com.hutao.launcher.path.GLOBAL_CLIENT
import com.hutao.launcher.path.GLOBAL_JSON
import com.hutao.launcher.path.URL_GITHUB_RELEASES
import com.hutao.launcher.path.URL_GITHUB_RELEASES_LATEST
import com.hutao.launcher.path.createOkHttpClientBuilder
import com.hutao.launcher.path.createRequestBuilder
import com.hutao.launcher.utils.logging.Logger
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.io.File
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.TimeUnit

private const val TAG = "HuTaoGitHubUpdater"

@Serializable
data class GitHubReleaseDto(
    @SerialName("tag_name")
    val tagName: String,
    @SerialName("name")
    val name: String? = null,
    @SerialName("body")
    val body: String? = null,
    @SerialName("published_at")
    val publishedAt: String? = null,
    @SerialName("html_url")
    val htmlUrl: String? = null,
    @SerialName("draft")
    val draft: Boolean = false,
    @SerialName("prerelease")
    val prerelease: Boolean = false,
    @SerialName("assets")
    val assets: List<GitHubAssetDto> = emptyList()
)

@Serializable
data class GitHubAssetDto(
    @SerialName("name")
    val name: String,
    @SerialName("size")
    val size: Long = 0L,
    @SerialName("browser_download_url")
    val browserDownloadUrl: String,
    @SerialName("content_type")
    val contentType: String? = null,
    /** GitHub-provided digest, e.g. "sha256:abcdef..." */
    @SerialName("digest")
    val digest: String? = null
)

object HuTaoGitHubUpdater {

    private const val BASE_VERSION_CODE = 200090

    sealed interface FetchResult {
        data class Found(val release: GitHubReleaseDto, val remoteData: RemoteData) : FetchResult
        data object NoReleases : FetchResult
    }

    suspend fun fetchLatestRelease(): FetchResult = withContext(Dispatchers.IO) {
        val release: GitHubReleaseDto? = runCatching {
            GLOBAL_CLIENT.get(URL_GITHUB_RELEASES_LATEST) {
                header("Accept", "application/vnd.github+json")
            }.body<GitHubReleaseDto>()
        }.getOrElse { firstErr ->
            Logger.warning(TAG, "/releases/latest unavailable (${firstErr.message}), falling back to /releases")
            val releases = GLOBAL_CLIENT.get(URL_GITHUB_RELEASES) {
                header("Accept", "application/vnd.github+json")
            }.body<List<GitHubReleaseDto>>()
            releases.firstOrNull { !it.draft }
        }

        if (release == null || release.draft) return@withContext FetchResult.NoReleases
        FetchResult.Found(release, mapReleaseToRemoteData(release))
    }

    fun isNewerThanCurrent(release: GitHubReleaseDto, mapped: RemoteData): Boolean {
        val currentTag = BuildKeys.RELEASE_TAG.trim()
        val remoteTag = release.tagName.trim()

        if (currentTag.isNotEmpty() && currentTag != "dev" && currentTag.equals(remoteTag, ignoreCase = true)) {
            return false
        }
        if (mapped.code > BuildConfig.VERSION_CODE) {
            return true
        }
        // Fallback: when CI publishes a release tag that differs from the installed non-dev release tag
        return currentTag.isNotEmpty() && currentTag != "dev" && !currentTag.equals(remoteTag, ignoreCase = true)
    }

    private fun mapReleaseToRemoteData(release: GitHubReleaseDto): RemoteData {
        val parsedCode = computeComparableVersionCode(release.tagName)
        val apkAssets = release.assets
            .filter { it.name.endsWith(".apk", ignoreCase = true) }
            .map { asset ->
                RemoteData.RemoteFile(
                    fileName = asset.name,
                    uri = asset.browserDownloadUrl,
                    arch = detectArchFromAssetName(asset.name),
                    size = asset.size,
                    sha256 = asset.digest
                )
            }

        val releaseTitle = release.name?.takeIf { it.isNotBlank() } ?: release.tagName
        val notes = buildString {
            append("## ").append(releaseTitle).append("\n\n")
            val bodyText = release.body?.trim().orEmpty()
            if (bodyText.isNotEmpty()) {
                append(bodyText)
            } else {
                append("New build published on GitHub Releases (`").append(release.tagName).append("`).")
            }
        }
        val bodyEntry = RemoteData.RemoteBody(
            language = Locale.getDefault().toLanguageTag(),
            markdown = notes
        )

        return RemoteData(
            code = parsedCode,
            version = release.tagName.removePrefix("v"),
            createdAt = release.publishedAt?.takeIf { it.isNotBlank() } ?: java.time.Instant.now().toString(),
            files = apkAssets,
            defaultBody = bodyEntry,
            bodies = listOf(bodyEntry)
        )
    }

    internal fun computeComparableVersionCode(tagName: String): Int {
        val clean = tagName.trim()
        Regex("""-b(\d+)""").find(clean)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { buildNum ->
            return BASE_VERSION_CODE + buildNum
        }
        val semver = Regex("""^v?(\d+)\.(\d+)(?:\.(\d+))?""").find(clean)
        if (semver != null) {
            val major = semver.groupValues[1].toIntOrNull() ?: 2
            val minor = semver.groupValues[2].toIntOrNull() ?: 9
            val patch = semver.groupValues.getOrNull(3)?.toIntOrNull() ?: 0
            return major * 100000 + minor * 10 + patch
        }
        return BASE_VERSION_CODE
    }

    private fun detectArchFromAssetName(name: String): RemoteData.RemoteFile.Arch {
        val lower = name.lowercase(Locale.ROOT)
        return when {
            lower.contains("arm64-v8a") || lower.contains("arm64") -> RemoteData.RemoteFile.Arch.ARM64
            lower.contains("armeabi-v7a") || lower.contains("armv7") || lower.contains("-arm") -> RemoteData.RemoteFile.Arch.ARM
            lower.contains("x86_64") -> RemoteData.RemoteFile.Arch.X86_64
            lower.contains("x86") -> RemoteData.RemoteFile.Arch.X86
            else -> RemoteData.RemoteFile.Arch.ALL
        }
    }

    suspend fun downloadApkToCache(
        context: Context,
        file: RemoteData.RemoteFile,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        // Asset names come from a remote API: never let them escape the cache dir.
        val safeFileName = file.fileName.substringAfterLast('/').substringAfterLast('\\')
            .ifBlank { "update.apk" }
        val targetFile = File(updatesDir, safeFileName)
        val partFile = File(updatesDir, "$safeFileName.part")
        if (partFile.exists()) partFile.delete()

        val client = createOkHttpClientBuilder { builder ->
            builder.callTimeout(0L, TimeUnit.MILLISECONDS)
            builder.connectTimeout(20L, TimeUnit.SECONDS)
            builder.readTimeout(45L, TimeUnit.SECONDS)
            builder.followRedirects(true)
            builder.followSslRedirects(true)
            builder.retryOnConnectionFailure(true)
        }.build()

        val request = createRequestBuilder(file.uri)
            .header("Accept", "application/octet-stream, application/vnd.android.package-archive, */*")
            .build()

        var downloaded = 0L
        var totalBytes = file.size.coerceAtLeast(0L)
        val expectedSha256 = file.sha256
            ?.trim()
            ?.removePrefix("sha256:")
            ?.lowercase()
            ?.takeIf { it.isNotEmpty() }
        val digest = MessageDigest.getInstance("SHA-256")
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("HTTP ${response.code} ${response.message}")
            }
            val body = response.body ?: throw IllegalStateException("Empty download body")
            val contentLen = body.contentLength()
            if (contentLen > 0L) {
                totalBytes = contentLen
            }
            onProgress(0L, totalBytes)
            body.byteStream().use { input ->
                partFile.outputStream().use { output ->
                    val buffer = ByteArray(32 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        digest.update(buffer, 0, read)
                        downloaded += read
                        onProgress(downloaded, totalBytes)
                    }
                    output.flush()
                }
            }
        }
        check(partFile.exists() && partFile.length() > 0L) { "Downloaded APK file is empty" }
        if (expectedSha256 != null) {
            val actualSha256 = digest.digest().joinToString("") { "%02x".format(it) }
            check(actualSha256 == expectedSha256) {
                "APK checksum mismatch: expected $expectedSha256, got $actualSha256"
            }
        }
        if (targetFile.exists()) targetFile.delete()
        check(partFile.renameTo(targetFile)) { "Failed to finalize APK file" }
        onProgress(targetFile.length(), targetFile.length())
        targetFile
    }

    /**
     * @return true if the package installer activity was launched, false if redirected to unknown-sources permission settings.
     */
    fun installApk(context: Context, apkFile: File): Boolean {
        check(isSignedBySameKey(context, apkFile)) {
            "Refusing to install update: APK signer does not match the installed app"
        }
        if (!context.packageManager.canRequestPackageInstalls()) {
            val permissionIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                "package:${context.packageName}".toUri()
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(permissionIntent)
            return false
        }

        val contentUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.provider",
            apkFile
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(contentUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(installIntent)
        return true
    }

    /**
     * The update replaces the installed app, so Android requires the same
     * signer. Checking it here gives a clear error instead of a failed install.
     */
    @Suppress("DEPRECATION")
    private fun isSignedBySameKey(context: Context, apkFile: File): Boolean {
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            PackageManager.GET_SIGNATURES
        }
        val packageManager = context.packageManager
        val archiveInfo = packageManager.getPackageArchiveInfo(apkFile.absolutePath, flags) ?: return false
        val selfInfo = packageManager.getPackageInfo(context.packageName, flags) ?: return false
        val archiveSigners = signersOf(archiveInfo)
        val selfSigners = signersOf(selfInfo)
        if (archiveSigners.isEmpty() || selfSigners.isEmpty()) return false
        return archiveSigners.any { apkSigner ->
            selfSigners.any { installedSigner -> apkSigner.contentEquals(installedSigner) }
        }
    }

    @Suppress("DEPRECATION")
    private fun signersOf(info: PackageInfo): List<ByteArray> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.signingInfo?.apkContentsSigners?.map { it.toByteArray() }.orEmpty()
        } else {
            info.signatures?.map { it.toByteArray() }.orEmpty()
        }
    }
}
