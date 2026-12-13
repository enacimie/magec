package com.magec.runtime.miniapp

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json

/**
 * Persistence of the mini-app registry.
 *
 * Minimal and testable abstraction: the production implementation uses
 * [FileMiniAppStorage]; tests may use [InMemoryMiniAppStorage].
 */
interface MiniAppStorage {
    fun load(): List<MiniApp>
    fun save(miniApps: List<MiniApp>)
}

/**
 * JSON persistence over a file.
 *
 * It does not depend on `android.content.Context`: it receives the already resolved file
 * (in production, `File(context.filesDir, "miniapps/registry.json")`).
 */
class FileMiniAppStorage(private val file: java.io.File) : MiniAppStorage {
    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
    }

    private val listSerializer = kotlinx.serialization.builtins.ListSerializer(MiniApp.serializer())

    override fun load(): List<MiniApp> {
        if (!file.exists()) return emptyList()
        return try {
            json.decodeFromString(listSerializer, file.readText())
        } catch (_: Exception) {
            // Corrupt or partial registry: a copy is kept for
            // diagnosis and it is treated as empty. Previously it was overwritten in the
            // next save without a trace (complete silent loss).
            runCatching {
                file.copyTo(
                    java.io.File(file.parentFile, "${file.name}.corrupt.${System.currentTimeMillis()}"),
                    overwrite = false,
                )
            }
            emptyList()
        }
    }

    override fun save(miniApps: List<MiniApp>) {
        file.parentFile?.mkdirs()
        // Atomic write: a mid-way crash leaves no truncated JSON that
        // the next load would discard (tmp + rename).
        val tmp = java.io.File(file.parentFile, "${file.name}.tmp")
        tmp.writeText(json.encodeToString(listSerializer, miniApps))
        if (!tmp.renameTo(file)) {
            // Fallback if the rename fails (a different volume does not apply here,
            // but never leave an orphaned tmp).
            file.writeText(tmp.readText())
            tmp.delete()
        }
    }
}

/**
 * Persistencia en memoria (tests).
 */
class InMemoryMiniAppStorage : MiniAppStorage {
    private var miniApps: List<MiniApp> = emptyList()

    override fun load(): List<MiniApp> = miniApps

    override fun save(miniApps: List<MiniApp>) {
        this.miniApps = miniApps.toList()
    }
}

/**
 * Registro de mini-apps instaladas.
 *
 * Keeps reactive state ([miniApps]) and persists each change.
 * Routes of active mini-apps are exposed as [MiniAppRoute]
 * so the NavGraph registers them dynamically.
 */
class MiniAppRegistry(
    private val storage: MiniAppStorage,
) {
    private val _miniApps = MutableStateFlow(storage.load())
    val miniApps: StateFlow<List<MiniApp>> = _miniApps.asStateFlow()

    /** Registers (or replaces) an installed mini-app. */
    fun register(miniApp: MiniApp) {
        val current = _miniApps.value.filterNot { it.id == miniApp.id } + miniApp
        persist(current)
    }

    /** Removes an uninstalled mini-app. */
    fun unregister(miniAppId: String) {
        persist(_miniApps.value.filterNot { it.id == miniAppId })
    }

    /** Enables/disables an installed mini-app. */
    fun toggle(miniAppId: String) {
        persist(
            _miniApps.value.map { miniApp ->
                if (miniApp.id == miniAppId) miniApp.copy(isEnabled = !miniApp.isEnabled) else miniApp
            }
        )
    }

    /** Gets a mini-app by id. */
    fun get(miniAppId: String): MiniApp? = _miniApps.value.find { it.id == miniAppId }

    /** All installed mini-apps. */
    fun getAll(): List<MiniApp> = _miniApps.value

    /** Mini-apps activas. */
    fun getActive(): List<MiniApp> = _miniApps.value.filter { it.isEnabled }

    /** Checks installation (regardless of whether it is active). */
    fun isInstalled(miniAppId: String): Boolean = get(miniAppId) != null

    /** Verifies installation and activation. */
    fun isActive(miniAppId: String): Boolean = get(miniAppId)?.isEnabled == true

    /**
     * Routes of the active mini-apps, ordered per mini-app.
     *
     * La ruta completa es `<miniAppId>/<screenId>`.
     */
    fun getRoutes(): List<MiniAppRoute> =
        getActive().flatMap { miniApp ->
            miniApp.screens.map { screenId ->
                MiniAppRoute(
                    route = "${miniApp.id}/$screenId",
                    label = screenId.replaceFirstChar { it.uppercase() },
                    miniAppId = miniApp.id,
                    screenId = screenId,
                )
            }
        }

    private fun persist(miniApps: List<MiniApp>) {
        _miniApps.value = miniApps
        storage.save(miniApps)
    }
}
