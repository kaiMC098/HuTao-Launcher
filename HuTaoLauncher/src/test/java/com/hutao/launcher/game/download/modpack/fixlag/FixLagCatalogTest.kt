package com.hutao.launcher.game.download.modpack.fixlag

import com.hutao.launcher.game.addons.modloader.ModLoader
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FixLagCatalogTest {

    @Test
    fun versionComparisonHandlesMajorMinorPatch() {
        assertTrue(FixLagCatalog.compareMcVersion("1.21.5", "1.20.4") > 0)
        assertTrue(FixLagCatalog.compareMcVersion("1.20.4", "1.20.5") < 0)
        assertTrue(FixLagCatalog.compareMcVersion("1.20.1", "1.20.1") == 0)
        assertTrue(FixLagCatalog.compareMcVersion("1.12.2", "1.7.10") > 0)
    }

    @Test
    fun fabric121UltraFpsSelectsScalableLuxAndSodiumWithoutShaders() {
        val specs = FixLagCatalog.filterSpecs("1.21.4", ModLoader.FABRIC, FixLagPresetProfile.ULTRA_FPS)
        val slugs = specs.map { it.modrinthSlug }.toSet()
        assertTrue("sodium" in slugs)
        assertTrue("lithium" in slugs)
        assertTrue("ferrite-core" in slugs)
        assertTrue("scalablelux" in slugs)
        assertTrue("fabric-api" in slugs)
        assertFalse("starlight" in slugs)
        assertFalse("iris" in slugs)
        assertFalse("embeddium" in slugs)
    }

    @Test
    fun balancedShadersIncludesIrisOrOculusPerLoader() {
        val fabricShaders = FixLagCatalog.filterSpecs("1.21.1", ModLoader.FABRIC, FixLagPresetProfile.BALANCED_SHADERS)
        assertTrue(fabricShaders.any { it.modrinthSlug == "iris" })
        assertFalse(fabricShaders.any { it.modrinthSlug == "oculus" })

        val forgeShaders = FixLagCatalog.filterSpecs("1.20.1", ModLoader.FORGE, FixLagPresetProfile.BALANCED_SHADERS)
        assertTrue(forgeShaders.any { it.modrinthSlug == "embeddium" })
        assertTrue(forgeShaders.any { it.modrinthSlug == "oculus" })
        assertFalse(forgeShaders.any { it.modrinthSlug == "sodium" })
    }

    @Test
    fun legacyForge112SelectsVintageFixAndNothirium() {
        val legacy = FixLagCatalog.filterSpecs("1.12.2", ModLoader.FORGE, FixLagPresetProfile.ULTRA_FPS)
        val slugs = legacy.map { it.modrinthSlug }.toSet()
        assertTrue("vintagefix" in slugs)
        assertTrue("nothirium" in slugs)
        assertTrue("alfheim-lighting-engine" in slugs)
    }
}
