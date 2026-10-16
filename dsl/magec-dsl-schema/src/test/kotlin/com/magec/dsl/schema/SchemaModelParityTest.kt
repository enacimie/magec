package com.magec.dsl.schema

import com.magec.dsl.model.Action
import com.magec.dsl.model.ActionType
import com.magec.dsl.model.AppSpec
import com.magec.dsl.model.Entity
import com.magec.dsl.model.Screen
import com.magec.dsl.model.ScreenType
import com.magec.dsl.model.Setting
import com.magec.dsl.model.UseCatalog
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
 * 1. The `action.type` and `screen.type` enums must list exactly the serial
 *    names the model accepts (minus the types the validator intentionally
 *    rejects). A phantom entry makes the Studio accept specs the compiler then
 *    rejects; a missing entry hides a real capability.
 * 2. The Studio copies must stay byte-identical to the canonical schema, so
 *    the editor and the compiler never disagree about the vocabulary.
 */
class SchemaModelParityTest {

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
    fun `schema screen type enum matches ScreenType minus the rejected types`() {
        val root = Json.parseToJsonElement(schemaText).jsonObject
        val enum = root["\$defs"]!!.jsonObject["screen"]!!.jsonObject["properties"]!!
            .jsonObject["type"]!!.jsonObject["enum"]!!.jsonArray
            .map { it.jsonPrimitive.content }.toSet()

        // login/register exist in the model only so the validator can reject
        // them with a friendly message; they must not be authorable.
        val model = ScreenType.serializer().descriptor.elementNames.toSet() - REJECTED_SCREEN_TYPES

        assertEquals(model, enum, "appspec-v1.json screen type enum drifted from ScreenType")
    }

    @Test
    fun `schema object properties match the model serial names`() {
        assertEquals(
            AppSpec.serializer().descriptor.elementNames.toSet(),
            topLevelProperties(),
            "appspec-v1.json top-level properties drifted from AppSpec",
        )
        assertEquals(
            Entity.serializer().descriptor.elementNames.toSet(),
            defProperties("entity"),
            "appspec-v1.json entity properties drifted from Entity",
        )
        assertEquals(
            Screen.serializer().descriptor.elementNames.toSet(),
            defProperties("screen"),
            "appspec-v1.json screen properties drifted from Screen",
        )
        assertEquals(
            Action.serializer().descriptor.elementNames.toSet(),
            defProperties("action"),
            "appspec-v1.json action properties drifted from Action",
        )
        assertEquals(
            Setting.serializer().descriptor.elementNames.toSet(),
            defProperties("setting"),
            "appspec-v1.json setting properties drifted from Setting",
        )
    }

    @Test
    fun `schema use enum matches UseCatalog`() {
        val enum = Json.parseToJsonElement(schemaText).jsonObject["properties"]!!.jsonObject["use"]!!
            .jsonObject["items"]!!.jsonObject["enum"]!!.jsonArray.map { it.jsonPrimitive.content }
        assertEquals(UseCatalog.tokens, enum, "appspec-v1.json use enum drifted from UseCatalog")
    }

    private fun topLevelProperties(): Set<String> =
        Json.parseToJsonElement(schemaText).jsonObject["properties"]!!.jsonObject.keys

    private fun defProperties(name: String): Set<String> =
        Json.parseToJsonElement(schemaText).jsonObject["\$defs"]!!.jsonObject[name]!!
            .jsonObject["properties"]!!.jsonObject.keys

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
        /** Present in the model but rejected by the validator (zero-stubs). */
        val REJECTED_SCREEN_TYPES = setOf("login", "register")

        // `studio/dist` is git-ignored (build output), so only the tracked
        // copies are enforced here.
        val STUDIO_COPIES = listOf(
            "studio/src/schema/appspec-v1.json",
            "studio/public/schema/appspec-v1.json",
        )
    }
}
