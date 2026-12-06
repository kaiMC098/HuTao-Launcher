package com.hutao.launcher.game.version.mod.diagnostics

import com.hutao.launcher.game.version.mod.DISABLED_MOD_SUFFIX
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ModDiagnosticsEngineTest {

    private fun createJar(dir: File, name: String, entries: Map<String, ByteArray>): File {
        val file = File(dir, name)
        ZipOutputStream(file.outputStream()).use { zos ->
            entries.forEach { (path, content) ->
                zos.putNextEntry(ZipEntry(path))
                zos.write(content)
                zos.closeEntry()
            }
        }
        return file
    }

    @Test
    fun extractsFabricMetadataAndEmbeddedJars() {
        val tempDir = Files.createTempDirectory("moddiag_fabric").toFile()
        try {
            val nestedJarBytes = Files.createTempFile("inner", ".jar").toFile().let { inner ->
                ZipOutputStream(inner.outputStream()).use { zos ->
                    zos.putNextEntry(ZipEntry("fabric.mod.json"))
                    zos.write("""{"schemaVersion":1,"id":"embedded-lib","version":"1.0"}""".toByteArray())
                    zos.closeEntry()
                }
                inner.readBytes().also { inner.delete() }
            }

            val jar = createJar(
                tempDir,
                "sodium-fabric.jar",
                mapOf(
                    "fabric.mod.json" to """
                        {
                          "schemaVersion": 1,
                          "id": "sodium",
                          "name": "Sodium",
                          "version": "0.6.5",
                          "depends": {
                            "minecraft": ">=1.21",
                            "fabric-lifecycle-events-v1": "*",
                            "embedded-lib": "*"
                          },
                          "breaks": {
                            "optifabric": "*"
                          }
                        }
                    """.trimIndent().toByteArray(),
                    "META-INF/jars/embedded-lib-1.0.jar" to nestedJarBytes
                )
            )

            val desc = ModDiagnosticsEngine.extractDescriptorFromJar(jar)
            assertNotNull(desc)
            assertEquals("sodium", desc!!.modId)
            assertTrue(desc.enabled)
            assertTrue(desc.provides.contains("embedded-lib"))
            assertTrue(desc.depends.any { it.modId == "fabric-lifecycle-events-v1" })
            assertTrue(desc.conflicts.any { it.modId == "optifabric" })

            // Evaluating descriptors alone should flag missing fabric-api, NOT embedded-lib
            val report = ModDiagnosticsEngine.analyzeInKotlin(
                ModDiagnosticsInputDto(
                    minecraftVersion = "1.21.1",
                    modLoader = "fabric",
                    mods = listOf(desc)
                )
            )
            assertTrue(report.issues.any { it.kind == DiagnosticIssueKind.MISSING_DEPENDENCY && it.suggestedModrinthSlug == "fabric-api" })
            assertFalse(report.issues.any { it.targetModId == "embedded-lib" })
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun detectsDisabledDepConflictsAndWrongLoader() {
        val tempDir = Files.createTempDirectory("moddiag_mixed").toFile()
        try {
            val mainJar = createJar(
                tempDir,
                "mymod-neoforge.jar",
                mapOf(
                    "META-INF/neoforge.mods.toml" to """
                        modLoader="javafml"
                        [[mods]]
                        modId="mymod"
                        version="1.0.0"
                        displayName="My Mod"
                        [[dependencies.mymod]]
                        modId="cloth-config"
                        type="required"
                        versionRange="[15.0,)"
                    """.trimIndent().toByteArray()
                )
            )
            val disabledDepJar = createJar(
                tempDir,
                "cloth-config.jar$DISABLED_MOD_SUFFIX",
                mapOf(
                    "META-INF/neoforge.mods.toml" to """
                        modLoader="javafml"
                        [[mods]]
                        modId="cloth-config"
                        version="15.0.140"
                        displayName="Cloth Config"
                    """.trimIndent().toByteArray()
                )
            )
            val wrongLoaderJar = createJar(
                tempDir,
                "fabric-only.jar",
                mapOf(
                    "fabric.mod.json" to """{"id":"iris","name":"Iris","version":"1.8.0"}""".toByteArray()
                )
            )

            val mods = listOfNotNull(
                ModDiagnosticsEngine.extractDescriptorFromJar(mainJar),
                ModDiagnosticsEngine.extractDescriptorFromJar(disabledDepJar),
                ModDiagnosticsEngine.extractDescriptorFromJar(wrongLoaderJar)
            )

            val report = ModDiagnosticsEngine.analyzeInKotlin(
                ModDiagnosticsInputDto(
                    minecraftVersion = "1.21.1",
                    modLoader = "neoforge",
                    mods = mods
                )
            )

            assertTrue(report.issues.any { it.kind == DiagnosticIssueKind.DISABLED_DEPENDENCY && it.targetModId == "cloth-config" })
            assertTrue(report.issues.any { it.kind == DiagnosticIssueKind.LOADER_MISMATCH && it.sourceModId == "iris" })
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun detectsCuratedConflictsAndObsoleteStarlight() {
        val report = ModDiagnosticsEngine.analyzeInKotlin(
            ModDiagnosticsInputDto(
                minecraftVersion = "1.20.6",
                modLoader = "fabric",
                mods = listOf(
                    InstalledModDescriptorDto("sodium.jar", "sodium", "Sodium", "0.5.8", true, "fabric"),
                    InstalledModDescriptorDto("OptiFine_1.20.6.jar", "optifine", "OptiFine", "", true, "forge"),
                    InstalledModDescriptorDto("starlight-1.1.3.jar", "starlight", "Starlight", "1.1.3", true, "fabric")
                )
            )
        )
        assertTrue(report.issues.any { it.kind == DiagnosticIssueKind.MOD_CONFLICT && it.detailCode == "OPTIFINE_SODIUM_CONFLICT" })
        assertTrue(report.issues.any { it.kind == DiagnosticIssueKind.OBSOLETE_PERFORMANCE_MOD && it.suggestedModrinthSlug == "scalablelux" })
    }
}
