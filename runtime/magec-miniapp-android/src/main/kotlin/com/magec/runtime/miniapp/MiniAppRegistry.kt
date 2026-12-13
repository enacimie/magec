package com.magec.runtime.miniapp

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json

/**
 * Persistencia del registro de mini-apps.
 *
 * Minimal and testable abstraction: the production implementation uses
 * [FileMiniAppStorage]; los tests pueden usar [InMemoryMiniAppStorage].
 */
interface MiniAppStorage {
    fun load(): List<MiniApp>
    fun save(miniApps: List<MiniApp>)
}

/**
 * Persistencia JSON sobre un fichero.
 *
 * No depende de `android.content.Context`: recibe el fichero ya resuelto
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
            // Registro corrupto o parcial: se conserva una copia para
            // diagnosis and it is treated as empty. Previously it was overwritten in the
            // siguiente save sin dejar rastro (pérdida silenciosa total).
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
            // Fallback si el rename falla (volumen distinto no aplica aquí,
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
 * Mantiene estado reactivo ([miniApps]) y persiste cada cambio.
 * Las rutas de las mini-apps activas se exponen como [MiniAppRoute]
 * so the NavGraph registers them dynamically.
 */
class MiniAppRegistry(
    private val storage: MiniAppStorage,
) {
    private val _miniApps = MutableStateFlow(storage.load())
    val miniApps: StateFlow<List<MiniApp>> = _miniApps.asStateFlow()

    /** Registra (o reemplaza) una mini-app instalada. */
    fun register(miniApp: MiniApp) {
        val current = _miniApps.value.filterNot { it.id == miniApp.id } + miniApp
        persist(current)
    }

    /** Elimina una mini-app desinstalada. */
    fun unregister(miniAppId: String) {
        persist(_miniApps.value.filterNot { it.id == miniAppId })
    }

    /** Activa/desactiva una mini-app instalada. */
    fun toggle(miniAppId: String) {
        persist(
            _miniApps.value.map { miniApp ->
                if (miniApp.id == miniAppId) miniApp.copy(isEnabled = !miniApp.isEnabled) else miniApp
            }
        )
    }

    /** Obtiene una mini-app por id. */
    fun get(miniAppId: String): MiniApp? = _miniApps.value.find { it.id == miniAppId }

    /** Todas las mini-apps instaladas. */
    fun getAll(): List<MiniApp> = _miniApps.value

    /** Mini-apps activas. */
    fun getActive(): List<MiniApp> = _miniApps.value.filter { it.isEnabled }

    /** Verifica instalación (independientemente de si está activa). */
    fun isInstalled(miniAppId: String): Boolean = get(miniAppId) != null

    /** Verifies installation and activation. */
    fun isActive(miniAppId: String): Boolean = get(miniAppId)?.isEnabled == true

    /**
     * Rutas de las mini-apps activas, ordenadas por mini-app.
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
