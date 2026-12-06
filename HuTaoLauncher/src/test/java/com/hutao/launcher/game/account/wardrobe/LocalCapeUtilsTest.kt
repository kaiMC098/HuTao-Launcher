package com.hutao.launcher.game.account.wardrobe

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer

class LocalCapeUtilsTest {

    private fun fakePngHeader(width: Int, height: Int): ByteArray {
        val buf = ByteBuffer.allocate(32)
        buf.put(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A))
        buf.putInt(13) // IHDR chunk len
        buf.put("IHDR".toByteArray())
        buf.putInt(width)
        buf.putInt(height)
        return buf.array()
    }

    @Test
    fun acceptsValidTwoToOneCapeDimensions() {
        assertTrue(isValidCapeDimensions(64, 32))
        assertTrue(isValidCapeDimensions(128, 64))
        assertTrue(isValidCapeDimensions(512, 256))
        assertTrue(isValidCapeDimensions(1024, 512))
    }

    @Test
    fun rejectsInvalidCapeDimensions() {
        assertFalse(isValidCapeDimensions(64, 64)) // skin square, not cape
        assertFalse(isValidCapeDimensions(32, 16)) // too small
        assertFalse(isValidCapeDimensions(4096, 2048)) // too large
        assertFalse(isValidCapeDimensions(100, 60)) // wrong ratio
    }

    @Test
    fun validatesSyntheticAndBundledPresetCapePngs() {
        assertTrue(validatePngCapeBytes(fakePngHeader(64, 32)) is CapeValidationResult.Valid)
        assertTrue(validatePngCapeBytes(fakePngHeader(64, 64)) is CapeValidationResult.Invalid)

        val assetsDir = listOf(
            File("src/main/assets/cape"),
            File("HuTaoLauncher/src/main/assets/cape")
        ).firstOrNull { it.isDirectory }
        if (assetsDir != null) {
            OfflinePresetCape.entries.forEach { preset ->
                val f = File(assetsDir, preset.assetPath.removePrefix("cape/"))
                assertTrue("Missing preset cape asset: ${f.path}", f.isFile)
                assertTrue(
                    "Invalid PNG header for ${f.name}",
                    validatePngCapeBytes(f.readBytes()) is CapeValidationResult.Valid
                )
            }
        }
    }
}
