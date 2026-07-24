package com.simploid.dsl.parser

import com.simploid.dsl.model.AppInfo
import com.simploid.dsl.model.AppSpec
import com.simploid.dsl.model.DataConfig
import com.simploid.dsl.model.Backend
import com.simploid.dsl.model.AuthType
import com.simploid.dsl.model.Entity
import com.simploid.dsl.model.Field
import com.simploid.dsl.model.FieldType
import com.simploid.dsl.model.Screen
import com.simploid.dsl.model.ScreenType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SemanticValidatorTest {

    private fun baseSpec(
        appId: String = "com.example.test",
        entities: Map<String, Entity> = emptyMap(),
        screens: Map<String, Screen> = emptyMap(),
        secrets: List<String> = emptyList(),
        data: DataConfig? = null,
    ) = AppSpec(
        app = AppInfo(
            name = "Test",
            id = appId,
            version = "1.0.0",
            versionCode = 1,
        ),
        entities = entities,
        screens = screens,
        secrets = secrets,
        data = data,
    )

    @Test
    fun `valid spec produces no errors`() {
        val spec = baseSpec(
            entities = mapOf(
                "Task" to Entity(
                    fields = mapOf(
                        "title" to Field(type = FieldType.TEXT, required = true),
                    )
                )
            ),
            screens = mapOf(
                "Home" to Screen(type = ScreenType.LIST, entity = "Task"),
            ),
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.isEmpty(), "Expected no errors but got: $errors")
    }

    @Test
    fun `detects invalid app id`() {
        val spec = baseSpec(appId = "InvalidId")
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("app.id") })
    }

    @Test
    fun `detects single segment app id`() {
        val spec = baseSpec(appId = "com")
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("app.id") })
    }

    @Test
    fun `detects screen referencing undefined entity`() {
        val spec = baseSpec(
            entities = mapOf("Expense" to Entity(fields = mapOf("amount" to Field(type = FieldType.CURRENCY)))),
            screens = mapOf("Home" to Screen(type = ScreenType.LIST, entity = "Expnese")),
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("Expnese") })
        assertTrue(errors.any { it.suggestion?.contains("Expense") == true })
    }

    @Test
    fun `detects undeclared secret reference`() {
        val spec = baseSpec(
            secrets = emptyList(),
            data = DataConfig(
                backend = Backend.REST,
                auth = AuthType.API_KEY,
                apiKey = "secret:API_KEY",
            ),
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("API_KEY") && it.message.contains("not declared") })
    }

    @Test
    fun `accepts declared secret reference`() {
        val spec = baseSpec(
            secrets = listOf("API_KEY"),
            data = DataConfig(
                backend = Backend.REST,
                auth = AuthType.API_KEY,
                apiKey = "secret:API_KEY",
            ),
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.none { it.message.contains("API_KEY") })
    }

    @Test
    fun `detects enum field without values`() {
        val spec = baseSpec(
            entities = mapOf(
                "Item" to Entity(
                    fields = mapOf("status" to Field(type = FieldType.ENUM))
                )
            ),
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("values") })
    }

    @Test
    fun `detects self-referencing computed field`() {
        val spec = baseSpec(
            entities = mapOf(
                "Item" to Entity(
                    fields = mapOf(
                        "total" to Field(type = FieldType.CURRENCY, computed = "total * 2"),
                    )
                )
            ),
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("cycle") || it.message.contains("itself") })
    }
}