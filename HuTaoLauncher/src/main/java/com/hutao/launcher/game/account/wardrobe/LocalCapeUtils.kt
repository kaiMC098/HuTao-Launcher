package com.hutao.launcher.game.account.wardrobe

import android.content.Context
import android.graphics.BitmapFactory
import androidx.annotation.StringRes
import com.hutao.launcher.R
import com.hutao.launcher.game.account.Account
import com.hutao.launcher.game.account.AccountsManager
import com.hutao.launcher.utils.file.ensureParentDirectory
import com.hutao.launcher.utils.logging.Logger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.apache.commons.io.FileUtils
import java.io.ByteArrayInputStream
import java.io.File

private const val TAG = "LocalCapeUtils"

enum class OfflinePresetCape(
    val assetPath: String,
    @StringRes val titleRes: Int
) {
    HUTAO_PYRO("cape/hutao_pyro.png", R.string.account_cape_preset_hutao_pyro),
    WALNUT_BLOSSOM("cape/walnut_blossom.png", R.string.account_cape_preset_walnut_blossom),
    CRIMSON_LANTERN("cape/crimson_lantern.png", R.string.account_cape_preset_crimson_lantern),
    OBSIDIAN_FLAME("cape/obsidian_flame.png", R.string.account_cape_preset_obsidian_flame),
    MIGRATOR_CLASSIC("cape/migrator_classic.png", R.string.account_cape_preset_migrator_classic);
}

sealed interface CapeValidationResult {
    data object Valid : CapeValidationResult
    data class Invalid(val reason: CapeInvalidReason) : CapeValidationResult
}

enum class CapeInvalidReason {
    EMPTY_OR_UNDECODABLE,
    INVALID_DIMENSIONS
}

/**
 * Pure dimension check so JVM unit tests and Android BitmapFactory validation share the exact rule:
 * Minecraft cape textures use a 2:1 aspect ratio with minimum size 64x32 and max 2048x1024
 * (e.g., 64x32, 128x64, 256x128, 512x256, 1024x512).
 */
fun isValidCapeDimensions(width: Int, height: Int): Boolean {
    if (width < 64 || height < 32) return false
    if (width > 2048 || height > 1024) return false
    return width == height * 2
}

/**
 * Check PNG IHDR header directly from bytes (useful both on Android and host JVM unit tests).
 */
fun validatePngCapeBytes(bytes: ByteArray): CapeValidationResult {
    if (bytes.size < 24) return CapeValidationResult.Invalid(CapeInvalidReason.EMPTY_OR_UNDECODABLE)
    val pngSig = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
    for (i in pngSig.indices) {
        if (bytes[i] != pngSig[i]) {
            // Fall through if BitmapFactory can decode non-PNG images on Android, otherwise invalid on JVM
            return CapeValidationResult.Invalid(CapeInvalidReason.EMPTY_OR_UNDECODABLE)
        }
    }
    val width = ((bytes[16].toInt() and 0xFF) shl 24) or
        ((bytes[17].toInt() and 0xFF) shl 16) or
        ((bytes[18].toInt() and 0xFF) shl 8) or
        (bytes[19].toInt() and 0xFF)
    val height = ((bytes[20].toInt() and 0xFF) shl 24) or
        ((bytes[21].toInt() and 0xFF) shl 16) or
        ((bytes[22].toInt() and 0xFF) shl 8) or
        (bytes[23].toInt() and 0xFF)
    return if (isValidCapeDimensions(width, height)) {
        CapeValidationResult.Valid
    } else {
        CapeValidationResult.Invalid(CapeInvalidReason.INVALID_DIMENSIONS)
    }
}

fun validateCapeFile(file: File): CapeValidationResult {
    if (!file.exists() || !file.isFile || file.length() <= 0L) {
        return CapeValidationResult.Invalid(CapeInvalidReason.EMPTY_OR_UNDECODABLE)
    }
    val opts = BitmapFactory.Options().apply {
        inJustDecodeBounds = true
    }
    BitmapFactory.decodeFile(file.absolutePath, opts)
    if (opts.outWidth <= 0 || opts.outHeight <= 0) {
        // Fallback to direct PNG header parse if BitmapFactory returns <= 0 in headless tests
        return runCatching { validatePngCapeBytes(file.readBytes()) }
            .getOrElse { CapeValidationResult.Invalid(CapeInvalidReason.EMPTY_OR_UNDECODABLE) }
    }
    return if (isValidCapeDimensions(opts.outWidth, opts.outHeight)) {
        CapeValidationResult.Valid
    } else {
        CapeValidationResult.Invalid(CapeInvalidReason.INVALID_DIMENSIONS)
    }
}

fun validateCapeBytes(bytes: ByteArray): CapeValidationResult {
    if (bytes.isEmpty()) return CapeValidationResult.Invalid(CapeInvalidReason.EMPTY_OR_UNDECODABLE)
    val opts = BitmapFactory.Options().apply {
        inJustDecodeBounds = true
    }
    BitmapFactory.decodeStream(ByteArrayInputStream(bytes), null, opts)
    if (opts.outWidth > 0 && opts.outHeight > 0) {
        return if (isValidCapeDimensions(opts.outWidth, opts.outHeight)) {
            CapeValidationResult.Valid
        } else {
            CapeValidationResult.Invalid(CapeInvalidReason.INVALID_DIMENSIONS)
        }
    }
    return validatePngCapeBytes(bytes)
}

fun loadPresetCapeBytes(context: Context, preset: OfflinePresetCape): ByteArray? = runCatching {
    context.assets.open(preset.assetPath).use { it.readBytes() }
}.onFailure {
    Logger.warning(TAG, "Failed to load preset cape ${preset.assetPath}", it)
}.getOrNull()

suspend fun saveOfflineCapeBytes(account: Account, bytes: ByteArray?): Boolean = withContext(Dispatchers.IO) {
    val targetFile = account.getCapeFile()
    if (bytes == null) {
        FileUtils.deleteQuietly(targetFile)
        AccountsManager.refreshWardrobe()
        return@withContext true
    }
    if (validateCapeBytes(bytes) !is CapeValidationResult.Valid) {
        return@withContext false
    }
    targetFile.ensureParentDirectory()
    targetFile.writeBytes(bytes)
    AccountsManager.refreshWardrobe()
    true
}
