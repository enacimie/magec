package com.magec.runtime.miniapp

import com.charleskorn.kaml.Yaml
import com.charleskorn.kaml.YamlConfiguration

/**
 * Intérprete de pantallas de mini-apps.
 *
 * Carga y parsea archivos `screens/<id>.yaml` de una mini-app instalada
 * a [MiniAppScreen], con caché LRU en memoria. La renderización Compose
 * se realiza aparte (el intérprete solo resuelve el modelo de datos).
 */
class MiniAppInterpreter(
    /** Directorio raíz de instalación (mismo que usa [MiniAppManager]). */
    private val installRoot: java.io.File,
    private val maxCachedScreens: Int = 50,
) {
    private val yaml = Yaml(
        configuration = YamlConfiguration(strictMode = false)
    )

    private val cache = object : LinkedHashMap<String, MiniAppScreen>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, MiniAppScreen>?): Boolean {
            return size > maxCachedScreens
        }
    }

    /**
     * Carga una pantalla de una mini-app.
     *
     * @throws MiniAppException si la pantalla no existe o el YAML es inválido.
     */
    fun load(miniAppId: String, screenId: String): MiniAppScreen {
        val cacheKey = "$miniAppId/$screenId"
        cache[cacheKey]?.let { return it }

        val file = screenFile(miniAppId, screenId)
        if (!file.exists()) {
            throw MiniAppException("Screen not found: $cacheKey")
        }

        val screen = try {
            yaml.decodeFromString(MiniAppScreen.serializer(), file.readText())
        } catch (e: Exception) {
            throw MiniAppException("Invalid screen YAML for $cacheKey: ${e.message}", e)
        }

        cache[cacheKey] = screen
        return screen
    }

    /** Pantallas disponibles de una mini-app, ordenadas. */
    fun listScreens(miniAppId: String): List<String> {
        val dir = screensDir(miniAppId)
        if (!dir.exists()) return emptyList()
        return dir.listFiles()
            ?.filter { it.isFile && it.extension == "yaml" }
            ?.map { it.nameWithoutExtension }
            ?.sorted()
            ?: emptyList()
    }

    /** Invalida la caché (una mini-app o completa). */
    fun clearCache(miniAppId: String? = null) {
        if (miniAppId == null) {
            cache.clear()
        } else {
            cache.keys.removeAll { it.startsWith("$miniAppId/") }
        }
    }

    private fun screenFile(miniAppId: String, screenId: String): java.io.File {
        // screenId llega de rutas/argumentos de navegación: se sanea igual
        // que miniAppId para que no pueda escapar de screens/ (path traversal).
        if (screenId.isBlank() || screenId.contains('/') || screenId.contains('\\') || screenId == "..") {
            throw MiniAppException("Invalid screen id: '$screenId'")
        }
        return java.io.File(screensDir(miniAppId), "$screenId.yaml")
    }

    private fun screensDir(miniAppId: String): java.io.File {
        val segment = miniAppId.lowercase().replace(Regex("[^a-z0-9._-]"), "_")
        return java.io.File(java.io.File(installRoot, segment), "screens")
    }
}
