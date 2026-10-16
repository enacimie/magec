package com.magec.cli.sdk

import java.io.File

/**
 * Base directory the CLI manages (`~/.magec` by default): the installed
 * runtime bundle, the Android SDK, the Gradle wrapper…
 *
 * Overridable with the `magec.home` system property so tests and isolated
 * environments never touch the real home. Single source of truth: the bundle
 * installer, the SDK manager and `adb` resolution all read it, so a test that
 * redirects `magec.home` redirects every path consistently.
 */
object MagecHome {
    val dir: File
        get() = System.getProperty("magec.home")?.let { File(it) }
            ?: File(System.getProperty("user.home"), ".magec")
}
