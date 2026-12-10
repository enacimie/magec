package com.magec.codegen.entity

import com.magec.dsl.model.AppInfo
import com.magec.dsl.model.AppSpec
import com.magec.dsl.model.Entity
import com.magec.dsl.model.Field
import com.magec.dsl.model.FieldType
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Converters de `relationList` (T3): existían pero estaban muertos —
 * referenciaban un `kotlinx.serialization.builtins.StringSerializer` que no
 * existe y ningún E2E llegaba a compilarlos. Se serializa con los
 * serializers de compilación de `Json`.
 */
class EntityGeneratorConvertersTest {

    @TempDir
    lateinit var tempDir: Path

    private val spec = AppSpec(
        app = AppInfo(name = "Rel", id = "com.example.rel", version = "1.0.0", versionCode = 1),
        entities = mapOf(
            "Tarea" to Entity(
                fields = mapOf(
                    "tags" to Field(type = FieldType.RELATION_LIST, relationTo = "Proyecto", required = true),
                )
            ),
            "Proyecto" to Entity(fields = mapOf("name" to Field(type = FieldType.TEXT, required = true))),
        ),
    )

    @Test
    fun `relationList converters compile against real kotlinx-serialization API`() {
        EntityGenerator().generate(spec, tempDir)
        val converters = tempDir.resolve("com/example/rel/generated/entity/Converters.kt").toFile().readText()

        assertTrue(converters.contains("fromStringList"), "list converter missing — got:\n$converters")
        assertTrue(converters.contains("toStringList"), "list converter missing — got:\n$converters")
        assertFalse(
            converters.contains("StringSerializer"),
            "StringSerializer does not exist in kotlinx-serialization — got:\n$converters",
        )
        assertTrue(
            converters.contains("Json.encodeToString<List<String>>(it)"),
            "encode must use the reified extension with explicit type — got:\n$converters",
        )
        assertTrue(
            converters.contains("Json.decodeFromString<List<String>>(it)"),
            "decode must carry the explicit type argument — got:\n$converters",
        )
    }
}
