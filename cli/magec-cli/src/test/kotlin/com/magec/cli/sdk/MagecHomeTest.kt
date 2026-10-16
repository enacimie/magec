package com.magec.cli.sdk

import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * `magec.home` must redirect *every* path the CLI manages. The SDK manager
 * used to ignore it while the bundle installer honoured it, so a test (or an
 * isolated run) could install the runtime to a temp dir but still look for the
 * Android SDK in the real `~/.magec`.
 */
class MagecHomeTest {

    @TempDir
    lateinit var home: Path

    private var previousHome: String? = null

    @BeforeEach
    fun redirect() {
        previousHome = System.getProperty("magec.home")
        System.setProperty("magec.home", home.toFile().absolutePath)
    }

    @AfterEach
    fun restore() {
        if (previousHome == null) System.clearProperty("magec.home")
        else System.setProperty("magec.home", previousHome!!)
    }

    @Test
    fun `every managed path lives under magec home`() {
        assertEquals(home.toFile(), MagecHome.dir)
        assertEquals(home.resolve("android-sdk").toFile(), SdkManager.sdkRoot)
        assertEquals(home.resolve("runtime").toFile(), BundleInstaller.runtimeRoot)
        assertEquals(home.resolve("gradle-wrapper.jar").toFile(), BundleInstaller.wrapperJar)
    }
}
