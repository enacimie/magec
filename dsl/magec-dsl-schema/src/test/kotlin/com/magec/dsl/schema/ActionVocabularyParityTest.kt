package com.magec.dsl.schema

import com.magec.dsl.model.ActionType
import kotlinx.serialization.descriptors.elementNames
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.nio.file.Files
import java.nio.file.Path

/**
 * Guards the published JSON schema against drift:
 *
 * 1. The `action.type` enum must list exactly the serial names the model
 *    accepts. A phantom entry (e.g. a removed action) makes the Studio accept
 *    specs the compiler then rejects; a missing entry hides a real action.
 * 2. The Studio copies must stay byte-identical to the canonical schema, so
 *    the editor and the compiler never disagree about the vocabulary.
 */
class ActionVocabularyParityTest {

    private val schemaText: String =
        javaClass.getResourceAsStream("/schemas/appspec-v1.json")!!
            .bufferedReader().use { it.readText() }

    @Test
    fun `schema action enum matches the model ActionType`() {
        val root = Json.parseToJsonElement(schemaText).jsonObject
        val enum = root["\$defs"]!!.jsonObject["action"]!!.jsonObject["properties"]!!
            .jsonObject["type"]!!.jsonObject["enum"]!!.jsonArray
            .map { it.jsonPrimitive.content }.toSet()

        val model = ActionType.serializer().descriptor.elementNames.toSet()

        assertEquals(model, enum, "appspec-v1.json action enum drifted from ActionType")
    }

    @Test
    fun `studio schema copies stay byte-identical to the canonical schema`() {
        val root = repoRoot()
        val canonical = root.resolve("dsl/magec-dsl-schema/src/main/resources/schemas/appspec-v1.json")
        assertEquals(
            Files.readString(canonical),
            schemaText,
            "the canonical schema resource differs from the file on disk",
        )
        for (copy in STUDIO_COPIES) {
            assertEquals(
                schemaText,
                Files.readString(root.resolve(copy)),
                "schema copy '$copy' drifted from the canonical schema",
            )
        }
    }

    private fun repoRoot(): Path {
        var dir: Path? = Path.of("").toAbsolutePath()
        while (dir != null) {
            if (Files.exists(dir.resolve("settings.gradle.kts"))) return dir
            dir = dir.parent
        }
        throw IllegalStateException("settings.gradle.kts not found from ${Path.of("").toAbsolutePath()}")
    }

    private companion object {
        // `studio/dist` is git-ignored (build output), so only the tracked
        // copies are enforced here.
        val STUDIO_COPIES = listOf(
            "studio/src/schema/appspec-v1.json",
            "studio/public/schema/appspec-v1.json",
        )
    }
}
