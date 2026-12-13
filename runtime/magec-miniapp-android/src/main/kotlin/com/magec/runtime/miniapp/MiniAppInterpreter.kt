package com.magec.runtime.miniapp

import com.charleskorn.kaml.Yaml
import com.charleskorn.kaml.YamlConfiguration

/**
 * Interpreter of mini-app screens.
 *
 * Loads and parses `screens/<id>.yaml` files of an installed mini-app
 * into [MiniAppScreen], with an in-memory LRU cache. The Compose rendering
 * happens separately (the interpreter only resolves the data model).
 */
class MiniAppInterpreter(
    /** Installation root directory (the same one [MiniAppManager] uses). */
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
     * Loads a screen of a mini-app.
     *
     * @throws MiniAppException when the screen does not exist or the YAML is invalid.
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

    /** Available screens of a mini-app, sorted. */
    fun listScreens(miniAppId: String): List<String> {
        val dir = screensDir(miniAppId)
        if (!dir.exists()) return emptyList()
        return dir.listFiles()
            ?.filter { it.isFile && it.extension == "yaml" }
            ?.map { it.nameWithoutExtension }
            ?.sorted()
            ?: emptyList()
    }

    /** Invalidates the cache (one mini-app or all). */
    fun clearCache(miniAppId: String? = null) {
        if (miniAppId == null) {
            cache.clear()
        } else {
            cache.keys.removeAll { it.startsWith("$miniAppId/") }
        }
    }

    private fun screenFile(miniAppId: String, screenId: String): java.io.File {
        // screenId arrives from navigation routes/arguments: it is sanitized just
        // like miniAppId so it cannot escape screens/ (path traversal).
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
