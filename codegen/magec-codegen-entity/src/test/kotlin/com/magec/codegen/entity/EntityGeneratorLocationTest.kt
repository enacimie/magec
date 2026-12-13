package com.magec.codegen.entity

import com.magec.dsl.model.AppInfo
import com.magec.dsl.model.AppSpec
import com.magec.dsl.model.Entity
import com.magec.dsl.model.Field
import com.magec.dsl.model.FieldType
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * `location` sin default no tiene "valor neutro" honesto: `Location(0,0)` es
 * una coordenada inventada (isla Null). Igual que los temporales, el campo
 * required without default must be able to express "not answered yet" (null).
 */
class EntityGeneratorLocationTest {

    @TempDir
    lateinit var tempDir: Path

    @Test
    fun `required location without default is nullable`() {
        val spec = AppSpec(
            app = AppInfo(name = "Loc", id = "com.example.loc", version = "1.0.0", versionCode = 1),
            entities = mapOf(
                "Site" to Entity(
                    fields = mapOf(
                        "here" to Field(type = FieldType.LOCATION, required = true),
                    )
                ),
            ),
        )
        EntityGenerator().generate(spec, tempDir)
        val entity = tempDir.resolve("com/example/loc/generated/entity/Site.kt").toFile().readText()

        assertTrue(
            entity.contains("val here: Location? = null"),
            "required location without default must start unanswered — got:\n$entity",
        )
    }
}
