package com.magec.codegen.entity

import com.magec.dsl.model.AppInfo
import com.magec.dsl.model.AppSpec
import com.magec.dsl.model.Backend
import com.magec.dsl.model.DataConfig
import com.magec.dsl.model.Entity
import com.magec.dsl.model.Field
import com.magec.dsl.model.FieldType
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Entities with a REST backend (T19): serializable with an ISO wire and a Ktor API
 * real. Previously it emitted an interface with `@GET` (Retrofit) that nothing processed:
 * the REST sync never compiled - these tests pin the correct contract.
 */
class EntityGeneratorRestTest {

    @TempDir
    lateinit var tempDir: Path

    private val spec = AppSpec(
        app = AppInfo(name = "Rest", id = "com.example.rest", version = "1.0.0", versionCode = 1),
        data = DataConfig(backend = Backend.REST, baseUrl = "https://api.example.com"),
        entities = mapOf(
            "Item" to Entity(
                fields = mapOf(
                    "name" to Field(type = FieldType.TEXT, required = true),
                    "dia" to Field(type = FieldType.DATE, optional = true),
                    "hora" to Field(type = FieldType.TIME, optional = true),
                    "momento" to Field(type = FieldType.DATETIME, optional = true),
                )
            )
        ),
    )

    private fun file(name: String) =
        tempDir.resolve("com/example/rest/generated/entity/$name").toFile().readText()

    @Test
    fun `rest entities are serializable with ISO serializers on temporal fields`() {
        EntityGenerator().generate(spec, tempDir)
        val entity = file("Item.kt")

        assertTrue(entity.contains("@Serializable"), "class must be @Serializable — got:\n$entity")
        assertTrue(entity.contains("with = IsoLocalDateSerializer::class"), "date serializer missing — got:\n$entity")
        assertTrue(entity.contains("with = IsoLocalTimeSerializer::class"), "time serializer missing — got:\n$entity")
        assertTrue(entity.contains("with = IsoInstantSerializer::class"), "datetime serializer missing — got:\n$entity")
        // Automatic Instants also travel through JSON.
        assertTrue(entity.contains("createdAt"), "auto createdAt missing — got:\n$entity")
        val createdAtAnnotated = Regex("""createdAt[^\n]*\n(?:[^\n]*\n){0,6}?IsoInstantSerializer""")
            .containsMatchIn(entity) ||
            Regex("""IsoInstantSerializer[^\n]*\)[\s\S]{0,240}?createdAt""").containsMatchIn(entity)
        assertTrue(createdAtAnnotated, "createdAt must carry the ISO instant serializer — got:\n$entity")
    }

    @Test
    fun `rest api is a concrete Ktor client class, not an annotation-only interface`() {
        EntityGenerator().generate(spec, tempDir)
        val api = file("ItemApi.kt")

        assertTrue(api.contains("class ItemApi("), "concrete API class missing — got:\n$api")
        assertTrue(api.contains("client: HttpClient"), "client injection missing — got:\n$api")
        assertTrue(
            api.contains("client.get(\"api/item\")") || api.contains("client.`get`(\"api/item\")"),
            "getAll GET missing — got:\n$api",
        )
        assertTrue(api.contains(".body()"), "Ktor body deserialization missing — got:\n$api")
        assertFalse(api.contains("@GET"), "retrofit-style annotations must be gone — got:\n$api")
        assertFalse(api.contains("interface ItemApi"), "dead interface must be gone — got:\n$api")
    }

    @Test
    fun `sync write-back machinery is gone (pull-only honest surface)`() {
        EntityGenerator().generate(spec, tempDir)
        assertFalse(file("ItemDao.kt").contains("getPendingSync"), "dead pending-sync DAO emitted")
        assertFalse(file("Item.kt").contains("sync_state"), "dead sync_state column emitted")
        // The columns that pull DOES use are kept:
        assertTrue(file("Item.kt").contains("server_id"), "serverId mapping missing — needed for pull identity")
        assertTrue(file("Item.kt").contains("deleted_at"), "deletedAt tombstone missing — getAll filters on it")
        assertTrue(file("ItemDao.kt").contains("deleted_at IS NULL"), "soft-delete filter missing")
    }
}
