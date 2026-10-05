package com.magec.runtime.miniapp

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Mini-app tal como la publica el catálogo del store.
 *
 * Incluye hash y firma: el cliente los pasa a [MiniAppManager.install]
 * para la verificación antes de instalar.
 */
@Serializable
data class StoreMiniApp(
    val id: String,
    val name: String,
    val version: String,
    val description: String = "",
    val icon: String? = null,
    val author: String? = null,
    val category: String? = null,
    val tags: List<String> = emptyList(),
    val rating: Float = 0f,
    val downloads: Long = 0L,
    val size: Long = 0L,
    val hash: String,
    val signature: String,
    val minAppVersion: String = "1.0.0",
    val targetAppVersion: String = "1.0.0",
    val screens: List<String> = emptyList(),
)

/** Categoría del catálogo. */
@Serializable
data class StoreCategory(
    val id: String,
    val name: String,
    val count: Int = 0,
)

/** Respuesta paginada del catálogo. */
@Serializable
data class StoreCatalogPage(
    val miniapps: List<StoreMiniApp> = emptyList(),
    val total: Int = 0,
    val page: Int = 1,
    val pageSize: Int = 20,
)

/** Error del cliente del store. */
class StoreException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Cliente del store interno.
 *
 * El transporte se inyecta (`fetch: suspend (url) -> String`), de modo
 * que el servicio es testeable sin red y agnóstico del cliente HTTP
 * (Ktor en producción).
 *
 * Caché en memoria con TTL:
 * - catálogo: 1 hora
 * - detalle de mini-app: 24 horas
 * - categorías: 1 hora
 * - búsquedas: sin caché (query arbitrario)
 */
class StoreService(
    private val baseUrl: String,
    private val fetch: suspend (url: String) -> String,
    private val now: () -> Long = { System.currentTimeMillis() },
) {
    private val json = Json { ignoreUnknownKeys = true }

    private data class CacheEntry<T>(val value: T, val expiresAt: Long)

    private var catalogCache: CacheEntry<List<StoreMiniApp>>? = null
    private var categoriesCache: CacheEntry<List<StoreCategory>>? = null
    private val detailCache = mutableMapOf<String, CacheEntry<StoreMiniApp>>()

    companion object {
        const val CATALOG_TTL_MS = 60 * 60 * 1000L
        const val DETAIL_TTL_MS = 24 * 60 * 60 * 1000L
    }

    /** Catálogo completo (con caché). */
    suspend fun getCatalog(): List<StoreMiniApp> {
        catalogCache?.let { if (it.expiresAt > now()) return it.value }
        val page = fetchPage("$baseUrl/miniapps")
        catalogCache = CacheEntry(page.miniapps, now() + CATALOG_TTL_MS)
        return page.miniapps
    }

    /** Catálogo paginado (sin caché, para scroll infinito). */
    suspend fun getCatalogPage(page: Int, pageSize: Int = 20): StoreCatalogPage =
        fetchPage("$baseUrl/miniapps?page=$page&pageSize=$pageSize")

    /** Detalle de una mini-app (con caché). */
    suspend fun getMiniApp(miniAppId: String): StoreMiniApp {
        detailCache[miniAppId]?.let { if (it.expiresAt > now()) return it.value }
        val miniApp = fetchJson<StoreMiniApp>("$baseUrl/miniapps/$miniAppId")
        detailCache[miniAppId] = CacheEntry(miniApp, now() + DETAIL_TTL_MS)
        return miniApp
    }

    /** Categorías (con caché). */
    suspend fun getCategories(): List<StoreCategory> {
        categoriesCache?.let { if (it.expiresAt > now()) return it.value }
        val categories = fetchJson<List<StoreCategory>>("$baseUrl/categories")
        categoriesCache = CacheEntry(categories, now() + CATALOG_TTL_MS)
        return categories
    }

    /** Búsqueda (sin caché). */
    suspend fun search(query: String): List<StoreMiniApp> {
        if (query.isBlank()) return emptyList()
        val encoded = java.net.URLEncoder.encode(query, "UTF-8")
        return fetchPage("$baseUrl/search?q=$encoded").miniapps
    }

    /** Invalida toda la caché. */
    fun clearCache() {
        catalogCache = null
        categoriesCache = null
        detailCache.clear()
    }

    private suspend fun fetchPage(url: String): StoreCatalogPage =
        fetchJson(url)

    private suspend inline fun <reified T> fetchJson(url: String): T {
        val body = try {
            fetch(url)
        } catch (e: Exception) {
            throw StoreException("Request failed: $url — ${e.message}", e)
        }
        return try {
            json.decodeFromString<T>(body)
        } catch (e: Exception) {
            throw StoreException("Invalid response from $url: ${e.message}", e)
        }
    }
}
