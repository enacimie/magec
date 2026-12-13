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
 * Honest temporal defaults (audited on device 2026-12-12): a
 * required `date`/`time`/`datetime` without a default was non-nullable and it
 * was filled with now(), leaving `required` decorative. Now the "unanswered"
 * to answer" is expressible (nullable) and an explicit default is honored:
 * `now` → now(), literal ISO → parse normalizado.
 */
class EntityGeneratorTemporalDefaultsTest {

    @TempDir
    lateinit var tempDir: Path

    private fun spec(fields: Map<String, Field>) = AppSpec(
        app = AppInfo(name = "Tem", id = "com.example.tem", version = "1.0.0", versionCode = 1),
        entities = mapOf("Ev" to Entity(fields = fields)),
    )

    private fun entityFile() =
        tempDir.resolve("com/example/tem/generated/entity/Ev.kt").toFile().readText()

    @Test
    fun `required temporals without default are nullable`() {
        EntityGenerator().generate(
            spec(
                mapOf(
                    "fecha" to Field(type = FieldType.DATE, required = true),
                    "hora" to Field(type = FieldType.TIME, required = true),
                    "inicio" to Field(type = FieldType.DATETIME, required = true),
                )
            ),
            tempDir,
        )
        val f = entityFile()

        assertTrue(f.contains("val fecha: LocalDate? = null"), "fecha — got:\n$f")
        assertTrue(f.contains("val hora: LocalTime? = null"), "hora — got:\n$f")
        assertTrue(f.contains("val inicio: Instant? = null"), "inicio — got:\n$f")
    }

    @Test
    fun `explicit temporal defaults are honored not replaced by now`() {
        EntityGenerator().generate(
            spec(
                mapOf(
                    "hoy" to Field(type = FieldType.DATE, required = true, default = "now"),
                    "vence" to Field(type = FieldType.DATE, required = true, default = "2030-01-05"),
                    "sello" to Field(type = FieldType.DATETIME, required = true, default = "2030-01-05"),
                    "tardo" to Field(type = FieldType.TIME, required = true, default = "08:30"),
                )
            ),
            tempDir,
        )
        val f = entityFile()

        assertTrue(f.contains("val hoy: LocalDate = java.time.LocalDate.now()"), "hoy — got:\n$f")
        assertTrue(
            f.contains("val vence: LocalDate = java.time.LocalDate.parse(\"2030-01-05\")"),
            "vence — got:\n$f",
        )
        // A date-only ISO instant is interpreted as midnight UTC.
        assertTrue(
            f.contains("val sello: Instant = java.time.Instant.parse(\"2030-01-05T00:00:00Z\")"),
            "sello — got:\n$f",
        )
        assertTrue(
            f.contains("val tardo: LocalTime = java.time.LocalTime.parse(\"08:30\")"),
            "tardo — got:\n$f",
        )
    }
}
