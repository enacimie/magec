package com.magec.dsl.schema

import com.magec.dsl.model.Action
import com.magec.dsl.model.ActionType
import com.magec.dsl.model.ApiKeyLocation
import com.magec.dsl.model.AppSpec
import com.magec.dsl.model.AuthType
import com.magec.dsl.model.Backend
import com.magec.dsl.model.DarkMode
import com.magec.dsl.model.DataConfig
import com.magec.dsl.model.Entity
import com.magec.dsl.model.FieldType
import com.magec.dsl.model.FilterType
import com.magec.dsl.model.FormLayout
import com.magec.dsl.model.Navigation
import com.magec.dsl.model.NavigationType
import com.magec.dsl.model.PluginRef
import com.magec.dsl.model.PluginSource
import com.magec.dsl.model.RouteConfig
import com.magec.dsl.model.Rounding
import com.magec.dsl.model.Screen
import com.magec.dsl.model.ScreenType
import com.magec.dsl.model.Setting
import com.magec.dsl.model.SettingType
import com.magec.dsl.model.TabConfig
import com.magec.dsl.model.Theme
import com.magec.dsl.model.UseCatalog
import com.magec.dsl.model.WidgetKind
import com.magec.dsl.model.WidgetType
import kotlinx.serialization.descriptors.elementNames
import kotlinx.serialization.json.JsonObject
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

    @Test
    fun `schema nested objects match the model`() {
        assertEquals(
            Theme.serializer().descriptor.elementNames.toSet(),
            objectProperties("properties", "theme"),
            "theme",
        )
        assertEquals(
            DataConfig.serializer().descriptor.elementNames.toSet(),
            objectProperties("properties", "data"),
            "data",
        )
        assertEquals(
            Navigation.serializer().descriptor.elementNames.toSet(),
            objectProperties("properties", "navigation"),
            "navigation",
        )
        assertEquals(
            PluginRef.serializer().descriptor.elementNames.toSet(),
            objectProperties("properties", "plugins", "items"),
            "plugins.items",
        )
        assertEquals(
            TabConfig.serializer().descriptor.elementNames.toSet(),
            objectProperties("properties", "navigation", "properties", "tabs", "items"),
            "navigation.tabs.items",
        )
        assertEquals(
            RouteConfig.serializer().descriptor.elementNames.toSet(),
            objectProperties("properties", "navigation", "properties", "routes", "additionalProperties"),
            "navigation.routes.*",
        )
    }

    @Test
    fun `schema enums match the model`() {
        assertEnum(DarkMode.serializer().descriptor.elementNames, "properties", "theme", "properties", "darkMode")
        assertEnum(Rounding.serializer().descriptor.elementNames, "properties", "theme", "properties", "rounding")
        assertEnum(Backend.serializer().descriptor.elementNames, "properties", "data", "properties", "backend")
        assertEnum(
            AuthType.serializer().descriptor.elementNames.filter { it !in REJECTED_AUTH_TYPES },
            "properties", "data", "properties", "auth",
        )
        assertEnum(ApiKeyLocation.serializer().descriptor.elementNames, "properties", "data", "properties", "apiKeyIn")
        assertEnum(
            PluginSource.serializer().descriptor.elementNames,
            "properties", "plugins", "items", "properties", "source",
        )
        assertEnum(
            NavigationType.serializer().descriptor.elementNames.filter { it !in REJECTED_NAV_TYPES },
            "properties", "navigation", "properties", "type",
        )
        assertEnum(FieldType.serializer().descriptor.elementNames, "\$defs", "field", "properties", "type")
        assertEnum(SettingType.serializer().descriptor.elementNames, "\$defs", "setting", "properties", "type")
        assertEnum(FormLayout.serializer().descriptor.elementNames, "\$defs", "screen", "properties", "layout")
        assertEnum(
            FilterType.serializer().descriptor.elementNames,
            "\$defs", "screen", "properties", "filter", "items", "properties", "type",
        )
        assertEnum(
            WidgetType.serializer().descriptor.elementNames,
            "\$defs", "screen", "properties", "widgets", "items", "properties", "type",
        )
        assertEnum(
            WidgetKind.serializer().descriptor.elementNames,
            "\$defs", "screen", "properties", "widgets", "items", "properties", "kind",
        )
    }

    private fun node(vararg path: String): JsonObject {
        var current = Json.parseToJsonElement(schemaText).jsonObject
        for (key in path) {
            current = current[key]?.jsonObject
                ?: error("schema path not found: ${path.toList()} (missing '$key')")
        }
        return current
    }

    private fun objectProperties(vararg path: String): Set<String> =
        node(*path)["properties"]!!.jsonObject.keys

    private fun assertEnum(expected: Iterable<String>, vararg path: String) {
        val enum = node(*path)["enum"]!!.jsonArray.map { it.jsonPrimitive.content }
        assertEquals(expected.toList(), enum, "schema enum at ${path.toList()} drifted from the model")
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
        val REJECTED_NAV_TYPES = emptySet<String>()
        val REJECTED_AUTH_TYPES = setOf("bearer")

        // `studio/dist` is git-ignored (build output), so only the tracked
        // copies are enforced here.
        val STUDIO_COPIES = listOf(
            "studio/src/schema/appspec-v1.json",
            "studio/public/schema/appspec-v1.json",
        )
    }
}
