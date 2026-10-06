package com.magec.runtime.miniapp

import android.content.Context

/** Paquete de mini-app empaquetado dentro del APK (assets/miniapps, ficheros .zip). */
class BundledMiniApp(val name: String, val bytes: ByteArray)

/** Resultado de leer los paquetes empaquetados: los legibles y los fallos. */
data class BundledPackages(
    val packages: List<BundledMiniApp> = emptyList(),
    /** Nombres de asset que no se pudieron leer, con el motivo. */
    val failures: List<String> = emptyList(),
)

/**
 * Mini-apps empaquetadas en el APK por el autor de la app.
 *
 * Se leen de assets/miniapps (ficheros .zip; el pipeline los copia del proyecto).
 * Un asset ilegible se informa en [BundledPackages.failures] — nunca se
 * ignora en silencio.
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
