package com.magec.runtime.miniapp

import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/**
 * Tests del cliente del store.
 *
 * Inyecta un transporte falso que registra las URLs pedidas y devuelve
 * cuerpos JSON controlados; valida parseo, caché con TTL, búsqueda y
 * errores accionables.
 */
class StoreServiceTest {

    private var fakeNow = 1_000_000L
    private val requestedUrls = mutableListOf<String>()
    private lateinit var service: StoreService

    private fun jsonCatalog() = """
        {"miniapps":[
          {"id":"com.example.notes","name":"Notes","version":"1.0.0","hash":"abc","signature":"sig"},
          {"id":"com.example.tasks","name":"Tasks","version":"2.0.0","hash":"def","signature":"sig2"}
        ],"total":2,"page":1,"pageSize":20}
    """.trimIndent()

    private fun jsonMiniApp(id: String) = """
        {"id":"$id","name":"Notes","version":"1.0.0","hash":"abc","signature":"sig",
         "screens":["home","detail"]}
    """.trimIndent()

    private fun jsonCategories() = """
        [{"id":"productivity","name":"Productivity","count":5}]
    """.trimIndent()

    @BeforeEach
    fun setup() {
        requestedUrls.clear()
        service = StoreService(
            baseUrl = "https://store.example/api/v1",
            fetch = { url ->
                requestedUrls.add(url)
                when {
                    url.contains("/search") -> jsonCatalog()
                    url.contains("/categories") -> jsonCategories()
                    url.matches(Regex(".*/miniapps/[^?]+")) -> jsonMiniApp(url.substringAfterLast("/"))
                    else -> jsonCatalog()
                }
            },
            now = { fakeNow },
        )
    }

    @Test
    fun `getCatalog parses and caches`() = runBlocking {
        val first = service.getCatalog()
        assertEquals(2, first.size)
        assertEquals("com.example.notes", first[0].id)

        val second = service.getCatalog()
        assertEquals(first, second)
        // Only one network request due to cache
        assertEquals(1, requestedUrls.count { it.endsWith("/miniapps") })
    }

    @Test
    fun `catalog cache expires after ttl`() = runBlocking {
        service.getCatalog()
        fakeNow += StoreService.CATALOG_TTL_MS + 1

        service.getCatalog()

        assertEquals(2, requestedUrls.count { it.endsWith("/miniapps") })
    }

    @Test
    fun `getMiniApp parses detail and caches per id`() = runBlocking {
        val notes = service.getMiniApp("com.example.notes")
        assertEquals("Notes", notes.name)
        assertEquals(listOf("home", "detail"), notes.screens)

        service.getMiniApp("com.example.notes")
        service.getMiniApp("com.example.tasks")
        service.getMiniApp("com.example.tasks")

        assertEquals(1, requestedUrls.count { it.endsWith("/miniapps/com.example.notes") })
        assertEquals(1, requestedUrls.count { it.endsWith("/miniapps/com.example.tasks") })
    }

    @Test
    fun `getCategories parses and caches`() = runBlocking {
        val categories = service.getCategories()
        assertEquals(1, categories.size)
        assertEquals("productivity", categories[0].id)

        service.getCategories()
        assertEquals(1, requestedUrls.count { it.endsWith("/categories") })
    }

    @Test
    fun `search encodes query and returns results`() = runBlocking {
        val results = service.search("notas de café")

        assertEquals(2, results.size)
        val searchUrl = requestedUrls.last()
        assertTrue(searchUrl.contains("/search?q="))
        assertTrue(searchUrl.contains("caf%C3%A9"), "query must be URL-encoded: $searchUrl")
    }

    @Test
    fun `blank search skips network`() = runBlocking {
        val results = service.search("   ")

        assertTrue(results.isEmpty())
        assertTrue(requestedUrls.isEmpty())
    }

    @Test
    fun `transport failure produces store exception`() {
        val failing = StoreService(
            baseUrl = "https://store.example",
            fetch = { throw java.io.IOException("connection refused") },
        )

        val error = assertThrows(StoreException::class.java) {
            runBlocking { failing.getCatalog() }
        }
        assertTrue(error.message!!.contains("Request failed"))
    }

    @Test
    fun `invalid json produces store exception`() {
        val broken = StoreService(
            baseUrl = "https://store.example",
            fetch = { "{not json" },
        )

        val error = assertThrows(StoreException::class.java) {
            runBlocking { broken.getCatalog() }
        }
        assertTrue(error.message!!.contains("Invalid response"))
    }

    @Test
    fun `clearCache forces refetch`() = runBlocking {
        service.getCatalog()
        service.clearCache()
        service.getCatalog()

        assertEquals(2, requestedUrls.count { it.endsWith("/miniapps") })
    }

    @Test
    fun `catalog page fetches pagination without caching`() = runBlocking {
        service.getCatalogPage(page = 2, pageSize = 10)
        service.getCatalogPage(page = 2, pageSize = 10)

        assertEquals(2, requestedUrls.count { it.contains("page=2") })
    }
}
