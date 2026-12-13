package com.magec.cli.sdk

import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path

/**
 * The on-disk runtime cache must correspond to the CLI's bundle: copy mode
 * uses it as the last source and an old version generated apps that
 * compiled against out-of-sync code.
 */
class BundleInstallerTest {

    @TempDir
    lateinit var home: Path

    private var previousHome: String? = null

    @BeforeEach
    fun redirectMagecHome() {
        previousHome = System.getProperty("magec.home")
        System.setProperty("magec.home", home.toFile().absolutePath)
    }

    @AfterEach
    fun restoreMagecHome() {
        if (previousHome == null) {
            System.clearProperty("magec.home")
        } else {
            System.setProperty("magec.home", previousHome!!)
        }
    }

    @Test
    fun `fresh home is neither installed nor up to date`() {
        assertFalse(BundleInstaller.isInstalled)
        assertFalse(BundleInstaller.isUpToDate)
        assertEquals(null, BundleInstaller.installedRuntimeVersion)
    }

    @Test
    fun `installed files without a version marker count as stale`() {
        fakeInstall(marker = null)
        assertTrue(BundleInstaller.isInstalled, "files are there")
        assertFalse(BundleInstaller.isUpToDate, "an unmarked install cannot be trusted")
    }

    @Test
    fun `a marker of another version is stale`() {
        fakeInstall(marker = "0.0.1-antigua")
        assertEquals("0.0.1-antigua", BundleInstaller.installedRuntimeVersion)
        assertFalse(BundleInstaller.isUpToDate)
    }

    @Test
    fun `a marker matching the CLI runtime is up to date`() {
        fakeInstall(marker = BundleInstaller.expectedMarker)
        assertTrue(BundleInstaller.isUpToDate)
    }

    @Test
    fun `same version but different bundle content is stale`() {
        // The platform-development scenario: rebuilding the CLI without
        // bumping PLATFORM_VERSION. With a version-only marker, a runtime
        // stale would pass as good; the bundle digest prevents that.
        fakeInstall(marker = "${BundleInstaller.runtimeVersion}+0000000000000000")
        assertFalse(BundleInstaller.isUpToDate, "a foreign digest must not be trusted")
    }

    @Test
    fun `ensureInstalled refreshes a stale cache and writes the marker`() {
        if (!BundleInstaller.hasBundledRuntime()) {
            // Sin bundle embebido (p. ej. ejecutando desde clases sueltas) no
            // there is nothing to install; the test does not apply.
            return
        }
        fakeInstall(marker = "0.0.1-antigua")
        // Ghost module of an old version: it must disappear on purge.
        val leftover = File(BundleInstaller.runtimeRoot, "plugins/magec-plugin-inexistente/src/main/kotlin/Old.kt")
        leftover.parentFile.mkdirs()
        leftover.writeText("// resto de una instalación antigua")

        assertTrue(BundleInstaller.ensureInstalled())
        assertEquals(BundleInstaller.expectedMarker, BundleInstaller.installedRuntimeVersion)
        assertTrue(BundleInstaller.isUpToDate)
        assertFalse(leftover.exists(), "stale modules must be purged on refresh")
        assertTrue(
            File(BundleInstaller.runtimeRoot, "magec-runtime-android/src/main/kotlin").isDirectory,
            "core sources must be installed"
        )
        assertTrue(
            File(BundleInstaller.runtimeRoot, "plugins/magec-plugin-openai/src/main/kotlin").isDirectory,
            "plugin modules must be installed"
        )
    }

    @Test
    fun `extracting an unknown module reports failure instead of copying nothing`() {
        if (!BundleInstaller.hasBundledRuntime()) return
        val target = File(home.toFile(), "target").apply { mkdirs() }
        assertFalse(
            BundleInstaller.extractBundledModule("plugins/magec-plugin-inexistente", target),
            "a module missing from the bundle must return false so the caller can fall back"
        )
        assertTrue(
            BundleInstaller.extractBundledModule("magec-runtime-android", target),
            "the core module is always in the bundle"
        )
        assertNotNull(target.walkTopDown().firstOrNull { it.name.endsWith(".kt") })
    }

    /** Simulates a prior installation: core + wrapper (+ optional marker). */
    private fun fakeInstall(marker: String?) {
        val coreDir = File(BundleInstaller.runtimeRoot, "magec-runtime-android/src/main/kotlin/com/magec/runtime")
        coreDir.mkdirs()
        File(coreDir, "Anything.kt").writeText("package com.magec.runtime\n")
        BundleInstaller.wrapperJar.parentFile.mkdirs()
        BundleInstaller.wrapperJar.writeBytes(byteArrayOf(1, 2, 3))
        if (marker != null) {
            File(BundleInstaller.runtimeRoot, ".runtime-version").writeText(marker)
        }
    }
}
