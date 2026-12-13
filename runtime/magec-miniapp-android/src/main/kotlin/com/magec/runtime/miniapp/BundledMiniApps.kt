package com.magec.runtime.miniapp

import android.content.Context

/** Mini-app package bundled inside the APK (assets/miniapps, .zip files). */
class BundledMiniApp(val name: String, val bytes: ByteArray)

/** Result of reading the bundled packages: the readable ones and the failures. */
data class BundledPackages(
    val packages: List<BundledMiniApp> = emptyList(),
    /** Asset names that could not be read, with the reason. */
    val failures: List<String> = emptyList(),
)

/**
 * Mini-apps bundled in the APK by the app author.
 *
 * They are read from assets/miniapps (.zip files; the pipeline copies them from the project).
 * An unreadable asset is reported in [BundledPackages.failures] - it is never
 * ignored silently.
 */
object BundledMiniApps {

    const val DEFAULT_PREFIX = "miniapps"

    fun read(context: Context, prefix: String = DEFAULT_PREFIX): BundledPackages {
        val assets = context.assets
        val names = runCatching { assets.list(prefix)?.toList().orEmpty() }
            .getOrElse { return BundledPackages(failures = listOf("$prefix/: ${it.message}")) }

        val packages = mutableListOf<BundledMiniApp>()
        val failures = mutableListOf<String>()
        names.filter { it.endsWith(".zip", ignoreCase = true) }.sorted().forEach { name ->
            runCatching {
                val bytes = assets.open("$prefix/$name").use { it.readBytes() }
                packages += BundledMiniApp(name, bytes)
            }.onFailure { error ->
                failures += "$name: ${error.message ?: error.javaClass.simpleName}"
            }
        }
        return BundledPackages(packages = packages, failures = failures)
    }
}
