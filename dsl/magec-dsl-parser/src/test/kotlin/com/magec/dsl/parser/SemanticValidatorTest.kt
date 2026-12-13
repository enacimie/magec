package com.magec.dsl.parser

import com.magec.dsl.model.AppInfo
import com.magec.dsl.model.AppSpec
import com.magec.dsl.model.DataConfig
import com.magec.dsl.model.Backend
import com.magec.dsl.model.AuthType
import com.magec.dsl.model.ComponentRef
import com.magec.dsl.model.Entity
import com.magec.dsl.model.Field
import com.magec.dsl.model.FieldRef
import com.magec.dsl.model.FieldType
import com.magec.dsl.model.Navigation
import com.magec.dsl.model.NavigationType
import com.magec.dsl.model.RouteConfig
import com.magec.dsl.model.Screen
import com.magec.dsl.model.ScreenType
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
        plugins: List<com.magec.dsl.model.PluginRef> = emptyList(),
        use: List<String> = emptyList(),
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
        plugins = plugins,
        use = use,
    )

    @Test
    fun `unknown use token is rejected with the known list`() {
        val errors = SemanticValidator(baseSpec(use = listOf("camara"))).validate()
        assertTrue(
            errors.any { it.message.contains("Unknown use token 'camara'") },
            "got: $errors",
        )
        assertTrue(
            errors.any { (it.suggestion ?: "").contains("microphone") },
            "suggestion should list the known tokens, got: $errors",
        )
    }

    @Test
    fun `known use tokens pass`() {
        val errors = SemanticValidator(
            baseSpec(use = listOf("internet", "camera", "microphone"))
        ).validate()
        assertTrue(errors.none { it.message.contains("Unknown use token") }, "got: $errors")
    }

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
    fun `apiKey auth demands apiKeyName and apiKey (T22 gate)`() {
        val spec = baseSpec(
            data = DataConfig(backend = Backend.REST, auth = AuthType.API_KEY),
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(
            errors.any { it.message.contains("requires data.apiKeyName") },
            "auth apiKey without name must fail — got: $errors",
        )
        assertTrue(
            errors.any { it.message.contains("requires data.apiKey") },
            "auth apiKey without value must fail — got: $errors",
        )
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

    @Test
    fun `known plugin id passes validation`() {
        val spec = baseSpec(
            plugins = listOf(com.magec.dsl.model.PluginRef(id = "analytics", version = "1.0.0")),
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.none { it.path.contains("plugins") }, "Expected no plugin errors but got: $errors")
    }

    @Test
    fun `plugin without its required config is a blocking error`() {
        val spec = baseSpec(
            plugins = listOf(com.magec.dsl.model.PluginRef(id = "payments", version = "1.0.0")),
        )
        val errors = SemanticValidator(spec).validate()
        val error = errors.firstOrNull { it.path.contains("plugins") }
        assertTrue(error != null, "payments without checkoutUrl must fail the build")
        assertTrue(error!!.message.contains("checkoutUrl"), "got: ${error.message}")
    }

    @Test
    fun `plugin with required config passes`() {
        val spec = baseSpec(
            plugins = listOf(
                com.magec.dsl.model.PluginRef(
                    id = "payments",
                    version = "1.0.0",
                    config = mapOf("checkoutUrl" to "https://buy.example.com/x"),
                ),
            ),
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(
            errors.none { it.path.contains("plugins") },
            "Expected no plugin errors but got: $errors",
        )
    }

    @Test
    fun `unavailable plugin is a blocking error with the reason`() {
        listOf("push", "social-auth", "chat", "sync").forEach { id ->
            val spec = baseSpec(
                plugins = listOf(com.magec.dsl.model.PluginRef(id = id, version = "1.0.0")),
            )
            val errors = SemanticValidator(spec).validate()
            val error = errors.firstOrNull { it.path.contains("plugins") }
            assertTrue(error != null, "$id must be blocked until a real implementation exists")
            assertTrue(
                error!!.message.contains("not available yet") && error.message.contains(id),
                "got: ${error.message}",
            )
        }
    }

    @Test
    fun `unknown plugin id is blocking and lists known ids`() {
        val spec = baseSpec(
            plugins = listOf(com.magec.dsl.model.PluginRef(id = "stripe-ultimate", version = "1.0.0")),
        )
        val errors = SemanticValidator(spec).validate()
        val pluginError = errors.firstOrNull { it.path.contains("plugins") }
        assertTrue(pluginError != null, "Unknown plugin id must be a blocking error")
        assertTrue(pluginError!!.message.contains("stripe-ultimate"))
        assertTrue(pluginError.suggestion!!.contains("payments"), "Suggestion must list known ids")
    }

    @Test
    fun `duplicate plugin declaration fails`() {
        val spec = baseSpec(
            plugins = listOf(
                com.magec.dsl.model.PluginRef(id = "maps", version = "1.0.0"),
                com.magec.dsl.model.PluginRef(id = "maps", version = "1.0.0"),
            ),
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("more than once") })
    }

    @Test
    fun `unsupported plugin source fails honestly`() {
        val spec = baseSpec(
            plugins = listOf(
                com.magec.dsl.model.PluginRef(
                    id = "maps",
                    version = "1.0.0",
                    source = com.magec.dsl.model.PluginSource.GIT,
                ),
            ),
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("not supported yet") })
    }

    // ─── Pantallas type: plugin (F7) ─────────────────────────────────────

    @Test
    fun `plugin screen is valid when plugin is declared and screen exists`() {
        val spec = baseSpec(
            plugins = listOf(com.magec.dsl.model.PluginRef(id = "sensors", version = "1.0.0")),
            screens = mapOf(
                "Sensores" to Screen(type = ScreenType.PLUGIN, plugin = "sensors", screen = "live"),
            ),
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.none { it.path.contains("screens.Sensores") }, "Expected no errors but got: $errors")
    }

    @Test
    fun `plugin screen requires plugin declared in plugins list`() {
        val spec = baseSpec(
            screens = mapOf(
                "Sensores" to Screen(type = ScreenType.PLUGIN, plugin = "sensors", screen = "live"),
            ),
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("not declared in plugins") }, "got: $errors")
    }

    @Test
    fun `plugin screen rejects unknown screen id and lists available`() {
        val spec = baseSpec(
            plugins = listOf(com.magec.dsl.model.PluginRef(id = "sensors", version = "1.0.0")),
            screens = mapOf(
                "Sensores" to Screen(type = ScreenType.PLUGIN, plugin = "sensors", screen = "nope"),
            ),
        )
        val errors = SemanticValidator(spec).validate()
        val error = errors.firstOrNull { it.message.contains("has no screen") }
        assertTrue(error != null, "got: $errors")
        assertTrue(error!!.suggestion!!.contains("live"), "must list available screens")
    }

    @Test
    fun `plugin screen requires screen id`() {
        val spec = baseSpec(
            plugins = listOf(com.magec.dsl.model.PluginRef(id = "sensors", version = "1.0.0")),
            screens = mapOf(
                "Sensores" to Screen(type = ScreenType.PLUGIN, plugin = "sensors"),
            ),
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("requires 'plugin' and 'screen'") })
    }

    @Test
    fun `plugin fields on non-plugin screen are rejected`() {
        val spec = baseSpec(
            entities = mapOf(
                "Task" to Entity(fields = mapOf("title" to Field(type = FieldType.TEXT, required = true))),
            ),
            screens = mapOf(
                "Home" to Screen(type = ScreenType.LIST, entity = "Task", plugin = "sensors"),
            ),
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("type is not 'plugin'") })
    }

    @Test
    fun `route params on plugin screen are rejected`() {
        val spec = baseSpec(
            plugins = listOf(com.magec.dsl.model.PluginRef(id = "sensors", version = "1.0.0")),
            screens = mapOf(
                "Sensores" to Screen(type = ScreenType.PLUGIN, plugin = "sensors", screen = "live"),
            ),
        ).copy(
            navigation = com.magec.dsl.model.Navigation(
                start = "Sensores",
                type = com.magec.dsl.model.NavigationType.STACK,
                routes = mapOf(
                    "SensorRoute" to com.magec.dsl.model.RouteConfig(
                        screen = "Sensores",
                        params = mapOf("id" to "string"),
                    ),
                ),
            ),
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("params for plugin screen") }, "got: $errors")
    }

    // ─── Rutas de mini-apps empaquetadas (T20) ───────────────────────────

    private fun miniAppNavSpec() = baseSpec(
        entities = mapOf("Task" to Entity(fields = mapOf("title" to Field(type = FieldType.TEXT, required = true)))),
        screens = mapOf(
            "Home" to Screen(
                type = ScreenType.LIST,
                entity = "Task",
                actions = listOf(
                    com.magec.dsl.model.Action(
                        type = com.magec.dsl.model.ActionType.NAVIGATE,
                        route = "com.example.wiz/alta",
                    ),
                ),
            ),
        ),
        plugins = listOf(com.magec.dsl.model.PluginRef(id = "miniapps", version = "1.0.0")),
    ).copy(
        navigation = com.magec.dsl.model.Navigation(
            start = "Home",
            type = com.magec.dsl.model.NavigationType.BOTTOM_TABS,
            tabs = listOf(
                com.magec.dsl.model.TabConfig(label = "Home", icon = "home", route = "Home"),
                com.magec.dsl.model.TabConfig(label = "Wiz", icon = "add", route = "com.example.wiz/alta"),
            ),
        ),
    )

    @Test
    fun `bundled mini-app routes are valid navigate and tab targets when discovered`() {
        val spec = miniAppNavSpec()
        val errors = SemanticValidator(spec, setOf("com.example.wiz/alta")).validate()
        assertTrue(
            errors.none { it.message.contains("not a screen or navigation route") },
            "discovered mini-app route must be accepted — got: $errors",
        )
    }

    @Test
    fun `mini-app route not backed by a bundled zip stays rejected`() {
        val spec = miniAppNavSpec()
        val errors = SemanticValidator(spec, emptySet()).validate()
        assertTrue(
            errors.any { it.message.contains("com.example.wiz/alta") },
            "unknown route must still be rejected when no zip declares it — got: $errors",
        )
    }

    // ─── Acciones type: call (F2) ────────────────────────────────────────

    private fun detailWithCall(
        action: com.magec.dsl.model.Action,
        plugins: List<com.magec.dsl.model.PluginRef> = listOf(
            com.magec.dsl.model.PluginRef(id = "tts", version = "1.0.0"),
        ),
        screenType: ScreenType = ScreenType.DETAIL,
    ): AppSpec = baseSpec(
        plugins = plugins,
        entities = mapOf(
            "Task" to Entity(
                fields = mapOf(
                    "title" to Field(type = FieldType.TEXT, required = true),
                    "response" to Field(type = FieldType.TEXT, optional = true),
                )
            )
        ),
        screens = mapOf(
            "TaskDetail" to Screen(type = screenType, entity = "Task", actions = listOf(action)),
        ),
    )

    @Test
    fun `call action on detail is valid`() {
        val spec = detailWithCall(
            com.magec.dsl.model.Action(
                type = com.magec.dsl.model.ActionType.CALL,
                plugin = "tts",
                action = "speak",
                params = mapOf("text" to "Hola"),
            )
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.isEmpty(), "Expected no errors but got: $errors")
    }

    @Test
    fun `call action with undeclared plugin fails`() {
        val spec = detailWithCall(
            com.magec.dsl.model.Action(
                type = com.magec.dsl.model.ActionType.CALL,
                plugin = "tts",
                action = "speak",
                params = mapOf("text" to "Hola"),
            ),
            plugins = emptyList(),
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("not declared in plugins") }, "got: $errors")
    }

    @Test
    fun `call action with unknown action fails and lists available`() {
        val spec = detailWithCall(
            com.magec.dsl.model.Action(
                type = com.magec.dsl.model.ActionType.CALL,
                plugin = "tts",
                action = "sing",
            )
        )
        val errors = SemanticValidator(spec).validate()
        val error = errors.firstOrNull { it.message.contains("has no action") }
        assertTrue(error != null, "got: $errors")
        assertTrue(error!!.suggestion!!.contains("speak"))
    }

    @Test
    fun `call action on list screen is rejected`() {
        val spec = detailWithCall(
            com.magec.dsl.model.Action(
                type = com.magec.dsl.model.ActionType.CALL,
                plugin = "tts",
                action = "speak",
                params = mapOf("text" to "Hola"),
            ),
            screenType = ScreenType.LIST,
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("not supported on 'list' screens") }, "got: $errors")
    }

    @Test
    fun `result template outside a chain is rejected`() {
        val spec = detailWithCall(
            com.magec.dsl.model.Action(
                type = com.magec.dsl.model.ActionType.CALL,
                plugin = "tts",
                action = "speak",
                params = mapOf("text" to "\${result.text}"),
            )
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("only be used inside onSuccess/onError") }, "got: $errors")
    }

    @Test
    fun `chained set with result template is valid`() {
        val spec = detailWithCall(
            com.magec.dsl.model.Action(
                type = com.magec.dsl.model.ActionType.CALL,
                plugin = "tts",
                action = "speak",
                params = mapOf("text" to "Hola"),
                onSuccess = listOf(
                    com.magec.dsl.model.Action(
                        type = com.magec.dsl.model.ActionType.SET,
                        field = "response",
                        value = "\${result.text}",
                    )
                ),
            )
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.isEmpty(), "Expected no errors but got: $errors")
    }

    @Test
    fun `chained set with unknown field fails`() {
        val spec = detailWithCall(
            com.magec.dsl.model.Action(
                type = com.magec.dsl.model.ActionType.CALL,
                plugin = "tts",
                action = "speak",
                params = mapOf("text" to "Hola"),
                onSuccess = listOf(
                    com.magec.dsl.model.Action(
                        type = com.magec.dsl.model.ActionType.SET,
                        field = "nope",
                        value = "x",
                    )
                ),
            )
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("unknown field 'nope'") }, "got: $errors")
    }

    @Test
    fun `nested call chains are accepted up to the depth limit`() {
        val spec = detailWithCall(nestedCalls(levels = 3))
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.isEmpty(), "Expected no errors but got: $errors")
    }

    @Test
    fun `callbacks on non-call actions are rejected`() {
        val spec = detailWithCall(
            com.magec.dsl.model.Action(
                type = com.magec.dsl.model.ActionType.CALL,
                plugin = "tts",
                action = "speak",
                params = mapOf("text" to "Hola"),
                onSuccess = listOf(
                    com.magec.dsl.model.Action(
                        type = com.magec.dsl.model.ActionType.SET,
                        field = "response",
                        value = "x",
                        onError = listOf(
                            com.magec.dsl.model.Action(type = com.magec.dsl.model.ActionType.BACK)
                        ),
                    )
                ),
            )
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(
            errors.any { it.message.contains("only supported on 'call' actions") },
            "got: $errors"
        )
    }

    @Test
    fun `chains nested deeper than the limit are rejected`() {
        val spec = detailWithCall(nestedCalls(levels = SemanticValidator.MAX_CHAIN_DEPTH + 2))
        val errors = SemanticValidator(spec).validate()
        assertTrue(
            errors.any { it.message.contains("nested deeper than ${SemanticValidator.MAX_CHAIN_DEPTH}") },
            "got: $errors"
        )
    }

    @Test
    fun `if action with a valid operator and branches is accepted`() {
        val spec = detailWithCall(
            callWrappingIf(
                com.magec.dsl.model.Action(
                    type = com.magec.dsl.model.ActionType.IF,
                    left = "\${result.text}",
                    op = "gt",
                    right = "5",
                    thenActions = listOf(
                        com.magec.dsl.model.Action(type = com.magec.dsl.model.ActionType.BACK)
                    ),
                    elseActions = listOf(
                        com.magec.dsl.model.Action(
                            type = com.magec.dsl.model.ActionType.SET,
                            field = "response",
                            value = "bajo",
                        )
                    ),
                )
            )
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.isEmpty(), "Expected no errors but got: $errors")
    }

    @Test
    fun `if action with an unknown operator is rejected`() {
        val spec = detailWithCall(
            callWrappingIf(
                com.magec.dsl.model.Action(
                    type = com.magec.dsl.model.ActionType.IF,
                    left = "x",
                    op = "bogus",
                    right = "1",
                )
            )
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("'if.op' must be one of") }, "got: $errors")
    }

    @Test
    fun `if action without left is rejected`() {
        val spec = detailWithCall(
            callWrappingIf(
                com.magec.dsl.model.Action(
                    type = com.magec.dsl.model.ActionType.IF,
                    op = "eq",
                    right = "1",
                )
            )
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("'if' requires 'left'") }, "got: $errors")
    }

    @Test
    fun `if comparison without right is rejected but unary operators are fine`() {
        val binary = detailWithCall(
            callWrappingIf(
                com.magec.dsl.model.Action(
                    type = com.magec.dsl.model.ActionType.IF,
                    left = "x",
                    op = "gt",
                )
            )
        )
        assertTrue(
            SemanticValidator(binary).validate().any { it.message.contains("requires 'right'") },
            "binary op without right must fail",
        )

        val unary = detailWithCall(
            callWrappingIf(
                com.magec.dsl.model.Action(
                    type = com.magec.dsl.model.ActionType.IF,
                    left = "x",
                    op = "isBlank",
                )
            )
        )
        assertTrue(
            SemanticValidator(unary).validate().isEmpty(),
            "unary op must not require right",
        )
    }

    @Test
    fun `navigate params to a plugin screen are accepted and unknown keys rejected`() {
        fun specWithNav(navAction: com.magec.dsl.model.Action) = baseSpec(
            plugins = listOf(com.magec.dsl.model.PluginRef(id = "webview-plus", version = "1.0.0")),
            entities = mapOf(
                "Juego" to Entity(
                    fields = mapOf("url" to Field(type = FieldType.URL, optional = true))
                )
            ),
            screens = mapOf(
                "JuegoDetail" to Screen(
                    type = ScreenType.DETAIL,
                    entity = "Juego",
                    actions = listOf(navAction),
                ),
                "Navegador" to Screen(
                    type = ScreenType.PLUGIN,
                    plugin = "webview-plus",
                    screen = "browser",
                    params = mapOf("url" to "https://example.com/"),
                ),
            ),
        )

        val ok = specWithNav(
            com.magec.dsl.model.Action(
                type = com.magec.dsl.model.ActionType.NAVIGATE,
                route = "Navegador",
                params = mapOf("url" to "=url"),
            )
        )
        assertTrue(SemanticValidator(ok).validate().isEmpty(), "valid nav params must pass")

        val unknown = specWithNav(
            com.magec.dsl.model.Action(
                type = com.magec.dsl.model.ActionType.NAVIGATE,
                route = "Navegador",
                params = mapOf("nope" to "x"),
            )
        )
        assertTrue(
            SemanticValidator(unknown).validate().any { it.message.contains("Unknown params nope") },
            "unknown param key must fail",
        )

        val notPlugin = baseSpec(
            entities = mapOf("Juego" to Entity(fields = mapOf("url" to Field(type = FieldType.URL, optional = true)))),
            screens = mapOf(
                "JuegoDetail" to Screen(
                    type = ScreenType.DETAIL,
                    entity = "Juego",
                    actions = listOf(
                        com.magec.dsl.model.Action(
                            type = com.magec.dsl.model.ActionType.NAVIGATE,
                            route = "Otro",
                            params = mapOf("url" to "=url"),
                        )
                    ),
                ),
                "Otro" to Screen(type = ScreenType.DETAIL, entity = "Juego"),
            ),
        )
        assertTrue(
            SemanticValidator(notPlugin).validate().any { it.message.contains("only supported for 'type: plugin'") },
            "nav params to a non-plugin screen must fail",
        )
    }

    @Test
    fun `navigate resultField must target a plugin screen and a known field`() {
        fun specWith(resultField: String?) = baseSpec(
            plugins = listOf(com.magec.dsl.model.PluginRef(id = "camera", version = "1.0.0")),
            entities = mapOf(
                "Marca" to Entity(
                    fields = mapOf("imagen" to Field(type = FieldType.IMAGE, optional = true))
                )
            ),
            screens = mapOf(
                "MarcaDetail" to Screen(
                    type = ScreenType.DETAIL,
                    entity = "Marca",
                    actions = listOf(
                        com.magec.dsl.model.Action(
                            type = com.magec.dsl.model.ActionType.NAVIGATE,
                            route = "Foto",
                            resultField = resultField,
                        )
                    ),
                ),
                "Foto" to Screen(
                    type = ScreenType.PLUGIN,
                    plugin = "camera",
                    screen = "capture",
                ),
            ),
        )

        assertTrue(SemanticValidator(specWith("imagen")).validate().isEmpty(), "known field must pass")
        assertTrue(
            SemanticValidator(specWith("nope")).validate().any { it.message.contains("'resultField' targets unknown field 'nope'") },
            "unknown field must fail",
        )
    }

    @Test
    fun `widget slider is accepted on numeric fields and rejected otherwise`() {
        val ok = baseSpec(
            entities = mapOf(
                "Task" to Entity(
                    fields = mapOf(
                        "level" to Field(type = FieldType.INT, min = "1", max = "10", widget = "slider")
                    )
                )
            ),
            screens = mapOf("TaskDetail" to Screen(type = ScreenType.DETAIL, entity = "Task")),
        )
        assertTrue(SemanticValidator(ok).validate().isEmpty(), "slider on int must pass")

        val unknown = baseSpec(
            entities = mapOf(
                "Task" to Entity(fields = mapOf("level" to Field(type = FieldType.INT, widget = "wheel")))
            ),
            screens = mapOf("TaskDetail" to Screen(type = ScreenType.DETAIL, entity = "Task")),
        )
        assertTrue(
            SemanticValidator(unknown).validate().any { it.message.contains("Unknown widget 'wheel'") },
            "unknown widget must fail",
        )

        val onText = baseSpec(
            entities = mapOf(
                "Task" to Entity(fields = mapOf("title" to Field(type = FieldType.TEXT, widget = "slider")))
            ),
            screens = mapOf("TaskDetail" to Screen(type = ScreenType.DETAIL, entity = "Task")),
        )
        assertTrue(
            SemanticValidator(onText).validate().any { it.message.contains("widget 'slider' requires a numeric field") },
            "slider on text must fail",
        )
    }

    @Test
    fun `showChoose requires exactly two options and a message`() {
        fun specWith(action: com.magec.dsl.model.Action) = baseSpec(
            entities = mapOf("Task" to Entity(fields = mapOf("response" to Field(type = FieldType.TEXT, optional = true)))),
            screens = mapOf("TaskDetail" to Screen(type = ScreenType.DETAIL, entity = "Task", actions = listOf(action))),
        )

        val ok = specWith(
            com.magec.dsl.model.Action(
                type = com.magec.dsl.model.ActionType.SHOW_CHOOSE,
                message = "¿Seguro?",
                options = listOf("Sí", "No"),
                thenActions = listOf(
                    com.magec.dsl.model.Action(type = com.magec.dsl.model.ActionType.SET, field = "response", value = "si")
                ),
            )
        )
        assertTrue(SemanticValidator(ok).validate().isEmpty(), "valid showChoose must pass")

        val oneOption = specWith(
            com.magec.dsl.model.Action(
                type = com.magec.dsl.model.ActionType.SHOW_CHOOSE,
                message = "¿Seguro?",
                options = listOf("Sí"),
            )
        )
        assertTrue(
            SemanticValidator(oneOption).validate().any { it.message.contains("exactly two non-empty 'options'") },
            "one option must fail",
        )

        val noMessage = specWith(
            com.magec.dsl.model.Action(
                type = com.magec.dsl.model.ActionType.SHOW_CHOOSE,
                options = listOf("Sí", "No"),
            )
        )
        assertTrue(
            SemanticValidator(noMessage).validate().any { it.message.contains("'showChoose' requires 'message'") },
            "missing message must fail",
        )
    }

    @Test
    fun `showDialog without message is rejected`() {
        val spec = detailWithCall(
            callWrappingIf(
                com.magec.dsl.model.Action(
                    type = com.magec.dsl.model.ActionType.SHOW_DIALOG,
                    title = "Aviso",
                )
            )
        )
        assertTrue(
            SemanticValidator(spec).validate().any { it.message.contains("'showDialog' requires 'message'") },
            "missing message must fail",
        )
    }

    /** Wraps an `if` as the onSuccess of a real `call` (if is chain-only). */
    private fun callWrappingIf(ifAction: com.magec.dsl.model.Action) =
        com.magec.dsl.model.Action(
            type = com.magec.dsl.model.ActionType.CALL,
            plugin = "tts",
            action = "speak",
            params = mapOf("text" to "Hola"),
            onSuccess = listOf(ifAction),
        )

    /** Chain of `levels` nested calls (the last one ends in `back`). */
    private fun nestedCalls(levels: Int): com.magec.dsl.model.Action {
        fun build(level: Int): com.magec.dsl.model.Action = com.magec.dsl.model.Action(
            type = com.magec.dsl.model.ActionType.CALL,
            plugin = "tts",
            action = "speak",
            params = mapOf("text" to "nivel $level"),
            onSuccess = if (level < levels) {
                listOf(build(level + 1))
            } else {
                listOf(com.magec.dsl.model.Action(type = com.magec.dsl.model.ActionType.BACK))
            },
        )
        return build(1)
    }

    // ─── F6: secretos ────────────────────────────────────────────────────

    @Test
    fun `secret reference in plugin config must be declared`() {
        val spec = baseSpec(
            entities = mapOf(
                "Task" to Entity(fields = mapOf("title" to Field(type = FieldType.TEXT))),
            ),
            screens = mapOf("Home" to Screen(type = ScreenType.LIST, entity = "Task")),
        ).copy(
            plugins = listOf(
                com.magec.dsl.model.PluginRef(
                    id = "tts",
                    version = "1.0.0",
                    config = mapOf("apiKey" to "secret.OPENAI_API_KEY"),
                )
            ),
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("Secret 'OPENAI_API_KEY' is referenced") }, "got: $errors")
    }

    @Test
    fun `declared secret reference passes`() {
        val spec = baseSpec(
            entities = mapOf(
                "Task" to Entity(fields = mapOf("title" to Field(type = FieldType.TEXT))),
            ),
            screens = mapOf("Home" to Screen(type = ScreenType.LIST, entity = "Task")),
            secrets = listOf("OPENAI_API_KEY"),
        ).copy(
            plugins = listOf(
                com.magec.dsl.model.PluginRef(
                    id = "tts",
                    version = "1.0.0",
                    config = mapOf("apiKey" to "secret.OPENAI_API_KEY"),
                )
            ),
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.isEmpty(), "Expected no errors but got: $errors")
    }

    @Test
    fun `secret reference in call params must be declared`() {
        val spec = detailWithCall(
            com.magec.dsl.model.Action(
                type = com.magec.dsl.model.ActionType.CALL,
                plugin = "tts",
                action = "speak",
                params = mapOf("text" to "secret.MY_TOKEN"),
            )
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("Secret 'MY_TOKEN' is referenced") }, "got: $errors")
    }

    @Test
    fun `invalid secret name is rejected`() {
        val spec = baseSpec(
            secrets = listOf("BAD"),
        ).copy(
            plugins = listOf(
                com.magec.dsl.model.PluginRef(
                    id = "tts",
                    version = "1.0.0",
                    config = mapOf("apiKey" to "secret.2BAD"),
                )
            ),
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("Invalid secret reference") }, "got: $errors")
    }

    @Test
    fun `data apiKey secret-colon syntax is validated too`() {
        val spec = baseSpec(
            data = DataConfig(
                backend = com.magec.dsl.model.Backend.REST,
                auth = AuthType.API_KEY,
                apiKey = "secret:MY_API_KEY",
                apiKeyName = "X-API-Key",
            ),
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("Secret 'MY_API_KEY' is referenced") }, "got: $errors")
    }

    // ─── Suscripciones a eventos (F3) ────────────────────────────────────

    private fun detailWithEvents(
        events: List<com.magec.dsl.model.EventSubscription>,
        plugins: List<com.magec.dsl.model.PluginRef> = listOf(
            com.magec.dsl.model.PluginRef(id = "sensors", version = "1.0.0"),
            com.magec.dsl.model.PluginRef(id = "tts", version = "1.0.0"),
        ),
        screenType: ScreenType = ScreenType.DETAIL,
    ): AppSpec = baseSpec(
        plugins = plugins,
        entities = mapOf(
            "Task" to Entity(
                fields = mapOf(
                    "title" to Field(type = FieldType.TEXT, required = true),
                    "response" to Field(type = FieldType.TEXT, optional = true),
                )
            )
        ),
        screens = mapOf(
            "TaskDetail" to Screen(type = screenType, entity = "Task", events = events),
        ),
    )

    @Test
    fun `valid motion subscription passes`() {
        val spec = detailWithEvents(
            listOf(
                com.magec.dsl.model.EventSubscription(
                    plugin = "sensors",
                    event = "motion",
                    throttleMs = "2000",
                    onEvent = listOf(
                        com.magec.dsl.model.Action(
                            type = com.magec.dsl.model.ActionType.SET,
                            field = "response",
                            value = "\${event.accelerometerX}",
                        )
                    ),
                )
            )
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.isEmpty(), "got: $errors")
    }

    @Test
    fun `valid tts done subscription with nested call passes`() {
        val spec = detailWithEvents(
            listOf(
                com.magec.dsl.model.EventSubscription(
                    plugin = "tts",
                    event = "done",
                    onEvent = listOf(
                        com.magec.dsl.model.Action(
                            type = com.magec.dsl.model.ActionType.CALL,
                            plugin = "tts",
                            action = "speak",
                            params = mapOf("text" to "Recibido: \${event.text}"),
                            onSuccess = listOf(
                                com.magec.dsl.model.Action(
                                    type = com.magec.dsl.model.ActionType.SET,
                                    field = "response",
                                    value = "\${result.text}",
                                )
                            ),
                        )
                    ),
                )
            )
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.isEmpty(), "got: $errors")
    }

    @Test
    fun `unknown event is blocking and lists available events`() {
        val spec = detailWithEvents(
            listOf(
                com.magec.dsl.model.EventSubscription(
                    plugin = "tts",
                    event = "explosion",
                    onEvent = listOf(
                        com.magec.dsl.model.Action(type = com.magec.dsl.model.ActionType.BACK)
                    ),
                )
            )
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("has no event 'explosion'") }, "got: $errors")
        assertTrue(errors.any { (it.suggestion ?: "").contains("done") }, "must list available events, got: $errors")
    }

    @Test
    fun `event from undeclared plugin is blocking`() {
        val spec = detailWithEvents(
            listOf(
                com.magec.dsl.model.EventSubscription(
                    plugin = "sensors",
                    event = "motion",
                    throttleMs = "2000",
                    onEvent = listOf(
                        com.magec.dsl.model.Action(type = com.magec.dsl.model.ActionType.BACK)
                    ),
                )
            ),
            plugins = listOf(com.magec.dsl.model.PluginRef(id = "tts", version = "1.0.0")),
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("not declared in plugins") }, "got: $errors")
    }

    @Test
    fun `motion without throttle is blocking`() {
        val spec = detailWithEvents(
            listOf(
                com.magec.dsl.model.EventSubscription(
                    plugin = "sensors",
                    event = "motion",
                    onEvent = listOf(
                        com.magec.dsl.model.Action(type = com.magec.dsl.model.ActionType.BACK)
                    ),
                )
            )
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("requires 'throttleMs'") }, "got: $errors")
    }

    @Test
    fun `sound level without throttle is blocking`() {
        val spec = detailWithEvents(
            listOf(
                com.magec.dsl.model.EventSubscription(
                    plugin = "sound",
                    event = "level",
                    onEvent = listOf(
                        com.magec.dsl.model.Action(type = com.magec.dsl.model.ActionType.BACK)
                    ),
                )
            ),
            plugins = listOf(com.magec.dsl.model.PluginRef(id = "sound", version = "1.0.0")),
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("requires 'throttleMs'") }, "got: $errors")
    }

    @Test
    fun `valid sound level subscription passes`() {
        val spec = detailWithEvents(
            listOf(
                com.magec.dsl.model.EventSubscription(
                    plugin = "sound",
                    event = "level",
                    throttleMs = "200",
                    onEvent = listOf(
                        com.magec.dsl.model.Action(
                            type = com.magec.dsl.model.ActionType.SET,
                            field = "response",
                            value = "\${event.db}",
                        )
                    ),
                )
            ),
            plugins = listOf(com.magec.dsl.model.PluginRef(id = "sound", version = "1.0.0")),
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.isEmpty(), "got: $errors")
    }

    @Test
    fun `bad throttle values are blocking`() {
        listOf("pronto", "-5", "99999").forEach { bad ->
            val spec = detailWithEvents(
                listOf(
                    com.magec.dsl.model.EventSubscription(
                        plugin = "tts",
                        event = "done",
                        throttleMs = bad,
                        onEvent = listOf(
                            com.magec.dsl.model.Action(type = com.magec.dsl.model.ActionType.BACK)
                        ),
                    )
                )
            )
            val errors = SemanticValidator(spec).validate()
            assertTrue(errors.any { it.message.contains("throttleMs") }, "throttleMs=$bad, got: $errors")
        }
    }

    @Test
    fun `empty onEvent is blocking`() {
        val spec = detailWithEvents(
            listOf(
                com.magec.dsl.model.EventSubscription(plugin = "tts", event = "done")
            )
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("empty 'onEvent'") }, "got: $errors")
    }

    @Test
    fun `events on list screens are blocking`() {
        val spec = detailWithEvents(
            listOf(
                com.magec.dsl.model.EventSubscription(
                    plugin = "tts",
                    event = "done",
                    onEvent = listOf(
                        com.magec.dsl.model.Action(type = com.magec.dsl.model.ActionType.BACK)
                    ),
                )
            ),
            screenType = ScreenType.LIST,
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("not supported on 'list'") }, "got: $errors")
    }

    @Test
    fun `event template outside onEvent is blocking`() {
        val spec = detailWithCall(
            com.magec.dsl.model.Action(
                type = com.magec.dsl.model.ActionType.CALL,
                plugin = "tts",
                action = "speak",
                params = mapOf("text" to "\${event.text}"),
            )
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("inside onEvent") }, "got: $errors")
    }

    @Test
    fun `result template at onEvent top level is blocking`() {
        val spec = detailWithEvents(
            listOf(
                com.magec.dsl.model.EventSubscription(
                    plugin = "tts",
                    event = "done",
                    onEvent = listOf(
                        com.magec.dsl.model.Action(
                            type = com.magec.dsl.model.ActionType.SET,
                            field = "response",
                            value = "\${result.text}",
                        )
                    ),
                )
            )
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("inside onSuccess/onError") }, "got: $errors")
    }

    // ─── Componentes embebidos (F4) ────────────────────────────────────

    private fun formWithFields(
        fields: List<FieldRef>,
        plugins: List<com.magec.dsl.model.PluginRef> = listOf(
            com.magec.dsl.model.PluginRef(id = "palette", version = "1.0.0"),
        ),
        screenType: ScreenType = ScreenType.FORM,
    ): AppSpec = baseSpec(
        plugins = plugins,
        entities = mapOf(
            "Nota" to Entity(
                fields = mapOf(
                    "title" to Field(type = FieldType.TEXT, required = true),
                    "color" to Field(type = FieldType.TEXT, optional = true),
                )
            )
        ),
        screens = mapOf(
            "NotaForm" to Screen(type = screenType, entity = "Nota", fields = fields),
        ),
    )

    private fun paletteComponent(
        field: String? = "color",
        extraProps: Map<String, String> = emptyMap(),
    ) = FieldRef.Component(
        ComponentRef(
            plugin = "palette",
            component = "swatches",
            props = (if (field == null) emptyMap() else mapOf("field" to field)) + extraProps,
        )
    )

    @Test
    fun `valid embedded component passes`() {
        val spec = formWithFields(
            listOf(FieldRef.Field("title"), paletteComponent())
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.isEmpty(), "got: $errors")
    }

    @Test
    fun `unknown component plugin is blocking`() {
        val spec = formWithFields(
            listOf(
                FieldRef.Component(ComponentRef(plugin = "nope", component = "swatches", props = mapOf("field" to "color")))
            ),
            plugins = emptyList(),
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("unknown plugin 'nope'") }, "got: $errors")
    }

    @Test
    fun `undeclared component plugin is blocking`() {
        val spec = formWithFields(
            listOf(paletteComponent()),
            plugins = emptyList(),
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("not declared in plugins") }, "got: $errors")
    }

    @Test
    fun `unknown component id lists available components`() {
        val spec = formWithFields(
            listOf(
                FieldRef.Component(ComponentRef(plugin = "palette", component = "ruleta", props = mapOf("field" to "color")))
            )
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("has no component 'ruleta'") }, "got: $errors")
        assertTrue(
            errors.any { (it.suggestion ?: "").contains("palette/swatches") },
            "must list available components, got: $errors",
        )
    }

    @Test
    fun `component without field prop is blocking`() {
        val spec = formWithFields(listOf(paletteComponent(field = null)))
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("requires a 'field' prop") }, "got: $errors")
    }

    @Test
    fun `component targeting unknown field is blocking`() {
        val spec = formWithFields(listOf(paletteComponent(field = "inexistente")))
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("targets unknown field 'inexistente'") }, "got: $errors")
    }

    @Test
    fun `unknown component props are blocking with allowed list`() {
        val spec = formWithFields(
            listOf(paletteComponent(extraProps = mapOf("colores" to "rojo")))
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("does not understand props: colores") }, "got: $errors")
        assertTrue(errors.any { (it.suggestion ?: "").contains("columns") }, "got: $errors")
    }

    @Test
    fun `components on list screens are blocking`() {
        val spec = formWithFields(
            listOf(paletteComponent()),
            screenType = ScreenType.LIST,
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("not supported on 'list'") }, "got: $errors")
    }

    @Test
    fun `unknown plain field names are blocking instead of silently dropped`() {
        val spec = formWithFields(listOf(FieldRef.Field("titulo")))
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("unknown field 'titulo'") }, "got: $errors")
    }

    @Test
    fun `plain field names still pass`() {
        val spec = formWithFields(
            listOf(FieldRef.Field("title"), FieldRef.Field("color"))
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.isEmpty(), "got: $errors")
    }

    // ─── Permisos runtime (F5) ─────────────────────────────────────────

    private fun permissionSpec(
        permission: String? = "camera",
        screenType: ScreenType = ScreenType.DETAIL,
        use: List<String> = listOf("camera"),
        plugins: List<com.magec.dsl.model.PluginRef> = emptyList(),
        onSuccess: List<com.magec.dsl.model.Action>? = null,
        onError: List<com.magec.dsl.model.Action>? = null,
        extra: com.magec.dsl.model.Action.() -> com.magec.dsl.model.Action = { this },
    ): AppSpec = baseSpec(
        use = use,
        plugins = plugins,
        entities = mapOf(
            "Nota" to Entity(
                fields = mapOf(
                    "title" to Field(type = FieldType.TEXT, required = true),
                    "estado" to Field(type = FieldType.TEXT, optional = true),
                )
            )
        ),
        screens = mapOf(
            "NotaDetail" to Screen(
                type = screenType,
                entity = "Nota",
                actions = listOf(
                    com.magec.dsl.model.Action(
                        type = com.magec.dsl.model.ActionType.REQUEST_PERMISSION,
                        label = "Permitir cámara",
                        permission = permission,
                        onSuccess = onSuccess,
                        onError = onError,
                    ).extra()
                ),
            ),
        ),
    )

    @Test
    fun `valid permission request passes`() {
        val spec = permissionSpec(
            onSuccess = listOf(
                com.magec.dsl.model.Action(
                    type = com.magec.dsl.model.ActionType.SET,
                    field = "estado",
                    value = "concedido",
                )
            ),
            onError = listOf(
                com.magec.dsl.model.Action(
                    type = com.magec.dsl.model.ActionType.SHOW_SNACKBAR,
                    message = "Sin cámara no hay foto",
                )
            ),
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.isEmpty(), "got: $errors")
    }

    @Test
    fun `permission via declared plugin passes without use token`() {
        val spec = permissionSpec(
            permission = "microphone",
            use = emptyList(),
            plugins = listOf(com.magec.dsl.model.PluginRef(id = "speech", version = "1.0.0")),
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.isEmpty(), "got: $errors")
    }

    @Test
    fun `missing permission is blocking`() {
        val spec = permissionSpec(permission = null)
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("requires 'permission'") }, "got: $errors")
    }

    @Test
    fun `unknown permission suggests short names`() {
        val spec = permissionSpec(permission = "camara")
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("Unknown permission 'camara'") }, "got: $errors")
        assertTrue(errors.any { (it.suggestion ?: "").contains("camera") }, "got: $errors")
    }

    @Test
    fun `install-time permission is blocking with reason`() {
        val spec = permissionSpec(permission = "android.permission.INTERNET")
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("cannot be requested at runtime") }, "got: $errors")
    }

    @Test
    fun `undeclared permission is blocking`() {
        val spec = permissionSpec(use = emptyList())
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("never appear") }, "got: $errors")
        assertTrue(errors.any { (it.suggestion ?: "").contains("use: [camera]") || (it.suggestion ?: "").contains("'camera' to use:") }, "got: $errors")
    }

    @Test
    fun `permission on list screens is blocking`() {
        val spec = permissionSpec(screenType = ScreenType.LIST)
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("not supported on 'list'") }, "got: $errors")
    }

    @Test
    fun `permission on wizard screens is supported now`() {
        val base = permissionSpec(screenType = ScreenType.WIZARD)
        val wizard = base.screens.getValue("NotaDetail")
        val spec = base.copy(
            screens = mapOf(
                "NotaDetail" to wizard.copy(steps = mapOf("Paso 1" to listOf("title")))
            )
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.isEmpty(), "wizard now emits permission buttons — got: $errors")
    }

    @Test
    fun `result templates have no scope in permission branches`() {
        val spec = permissionSpec(
            onSuccess = listOf(
                com.magec.dsl.model.Action(
                    type = com.magec.dsl.model.ActionType.SET,
                    field = "estado",
                    value = "\${result.text}",
                )
            ),
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("\${result.text}") }, "got: $errors")
    }

    @Test
    fun `plugin fields are rejected on permission actions`() {
        val spec = permissionSpec(
            extra = { copy(plugin = "tts", action = "speak") },
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("'plugin'/'action' are only valid") }, "got: $errors")
    }

    // ─── Rutas parametrizadas (B6) ─────────────────────────────────────

    @Test
    fun `detail route with more than one param is rejected`() {
        val spec = baseSpec(
            entities = mapOf(
                "Task" to Entity(fields = mapOf("title" to Field(type = FieldType.TEXT, required = true))),
            ),
            screens = mapOf(
                "TaskDetail" to Screen(type = ScreenType.DETAIL, entity = "Task"),
            ),
        ).copy(
            navigation = com.magec.dsl.model.Navigation(
                start = "TaskDetail",
                type = com.magec.dsl.model.NavigationType.STACK,
                routes = mapOf(
                    "TaskDetail" to com.magec.dsl.model.RouteConfig(
                        screen = "TaskDetail",
                        params = mapOf("id" to "string", "tab" to "string"),
                    ),
                ),
            ),
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("only loads one record id") }, "got: $errors")
    }

    @Test
    fun `detail route with a single non-id param passes`() {
        val spec = baseSpec(
            entities = mapOf(
                "Task" to Entity(fields = mapOf("title" to Field(type = FieldType.TEXT, required = true))),
            ),
            screens = mapOf(
                "TaskDetail" to Screen(type = ScreenType.DETAIL, entity = "Task"),
            ),
        ).copy(
            navigation = com.magec.dsl.model.Navigation(
                start = "TaskDetail",
                type = com.magec.dsl.model.NavigationType.STACK,
                routes = mapOf(
                    "TaskDetail" to com.magec.dsl.model.RouteConfig(
                        screen = "TaskDetail",
                        params = mapOf("slug" to "string"),
                    ),
                ),
            ),
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.isEmpty(), "got: $errors")
    }

    // ─── Iconos (B8) ───────────────────────────────────────────────────

    private fun iconSpec(icon: String): AppSpec = baseSpec(
        entities = mapOf(
            "Task" to Entity(fields = mapOf("title" to Field(type = FieldType.TEXT, required = true))),
        ),
        screens = mapOf(
            "Home" to Screen(
                type = ScreenType.LIST,
                entity = "Task",
                actions = listOf(
                    com.magec.dsl.model.Action(
                        type = com.magec.dsl.model.ActionType.NAVIGATE,
                        icon = icon,
                        route = "Home",
                    )
                ),
            )
        ),
    )

    @Test
    fun `unknown snake_case icon is blocking`() {
        val errors = SemanticValidator(iconSpec("arrow_up")).validate()
        assertTrue(errors.any { it.message.contains("Unknown icon 'arrow_up'") }, "got: $errors")
        assertTrue(errors.any { (it.suggestion ?: "").contains("arrow_back") }, "got: $errors")
    }

    @Test
    fun `non identifier icon is blocking`() {
        val errors = SemanticValidator(iconSpec("arrow up")).validate()
        assertTrue(errors.any { it.message.contains("not a valid identifier") }, "got: $errors")
    }

    @Test
    fun `catalog icon passes`() {
        val errors = SemanticValidator(iconSpec("arrow_back")).validate()
        assertTrue(errors.isEmpty(), "got: $errors")
    }

    @Test
    fun `pascal case extended icon passes as-is`() {
        val errors = SemanticValidator(iconSpec("MyCustomIcon")).validate()
        assertTrue(errors.isEmpty(), "got: $errors")
    }

    @Test
    fun `inbox scaffold icon is in the catalog`() {
        val errors = SemanticValidator(iconSpec("inbox")).validate()
        assertTrue(errors.isEmpty(), "got: $errors")
    }

    // ─── Computed (DSL-1) ──────────────────────────────────────────────

    private fun computedSpec(fields: Map<String, Field>): AppSpec = baseSpec(
        entities = mapOf("Task" to Entity(fields = fields)),
        screens = mapOf(
            "TaskList" to Screen(type = ScreenType.LIST, entity = "Task"),
        ),
    )

    @Test
    fun `computed string literals are not treated as field references`() {
        val spec = computedSpec(
            mapOf(
                "status" to Field(type = FieldType.TEXT, required = true),
                "active" to Field(
                    type = FieldType.INT,
                    computed = "status == \"Active\"",
                ),
            )
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(
            errors.none { it.message.contains("Active") },
            "the literal must not be a reference — got: $errors",
        )
        assertTrue(errors.isEmpty(), "got: $errors")
    }

    @Test
    fun `non numeric computed is blocking`() {
        val spec = computedSpec(
            mapOf(
                "title" to Field(type = FieldType.TEXT, required = true),
                "label" to Field(type = FieldType.TEXT, computed = "title"),
            )
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("must be numeric") }, "got: $errors")
    }

    @Test
    fun `mutual cycle between computed fields is blocking`() {
        val spec = computedSpec(
            mapOf(
                "a" to Field(type = FieldType.INT, computed = "b * 1"),
                "b" to Field(type = FieldType.INT, computed = "a * 1"),
            )
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("form a cycle") }, "got: $errors")
    }

    // ─── Pantallas sin entity (DSL-2) ──────────────────────────────────

    @Test
    fun `list detail and form without entity are blocking`() {
        listOf(ScreenType.LIST, ScreenType.DETAIL, ScreenType.FORM).forEach { type ->
            val spec = baseSpec(
                screens = mapOf("Broken" to Screen(type = type)),
            )
            val errors = SemanticValidator(spec).validate()
            assertTrue(
                errors.any { it.message.contains("requires an 'entity'") },
                "$type must require entity — got: $errors",
            )
        }
    }

    // --- Navigation (DSL-3) ---------------------------------------------

    private fun navSpec(
        actions: List<com.magec.dsl.model.Action>,
        navigation: com.magec.dsl.model.Navigation? = null,
    ): AppSpec = baseSpec(
        entities = mapOf(
            "Task" to Entity(
                fields = mapOf(
                    "title" to Field(type = FieldType.TEXT, required = true),
                    "total" to Field(type = FieldType.INT, computed = "title == \"x\" ? 1 : 0"),
                )
            )
        ),
        screens = mapOf(
            "TaskList" to Screen(
                type = ScreenType.LIST,
                entity = "Task",
                actions = actions,
            ),
        ),
    ).copy(navigation = navigation)

    @Test
    fun `navigate without route is blocking`() {
        val spec = navSpec(listOf(com.magec.dsl.model.Action(type = com.magec.dsl.model.ActionType.NAVIGATE)))
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("'navigate' requires 'route'") }, "got: $errors")
    }

    @Test
    fun `navigate to unknown route is blocking`() {
        val spec = navSpec(
            listOf(
                com.magec.dsl.model.Action(
                    type = com.magec.dsl.model.ActionType.NAVIGATE,
                    route = "Nowhere",
                )
            )
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("targets route 'Nowhere'") }, "got: $errors")
    }

    @Test
    fun `set without field is blocking`() {
        val spec = navSpec(listOf(com.magec.dsl.model.Action(type = com.magec.dsl.model.ActionType.SET)))
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("'set' requires 'field'") }, "got: $errors")
    }

    @Test
    fun `set on computed field is blocking`() {
        val spec = navSpec(
            listOf(
                com.magec.dsl.model.Action(
                    type = com.magec.dsl.model.ActionType.SET,
                    field = "total",
                    value = "1",
                )
            )
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("cannot write computed field 'total'") }, "got: $errors")
    }

    @Test
    fun `drawer navigation is accepted with tabs`() {
        val spec = navSpec(
            actions = emptyList(),
            navigation = com.magec.dsl.model.Navigation(
                start = "TaskList",
                type = com.magec.dsl.model.NavigationType.DRAWER,
                tabs = listOf(
                    com.magec.dsl.model.TabConfig(label = "Tasks", icon = "list", route = "TaskList")
                ),
            ),
        )
        assertTrue(SemanticValidator(spec).validate().isEmpty(), "drawer must be accepted")
    }

    @Test
    fun `rail navigation is valid now that it emits a real NavigationRail`() {
        val spec = navSpec(
            actions = emptyList(),
            navigation = com.magec.dsl.model.Navigation(
                start = "TaskList",
                type = com.magec.dsl.model.NavigationType.RAIL,
                tabs = listOf(
                    com.magec.dsl.model.TabConfig(label = "Tasks", icon = "list", route = "TaskList")
                ),
            ),
        )
        val errors = SemanticValidator(spec).validate()
        // T8: rail now has real UI; only the honest block was left, now gone.
        assertTrue(
            errors.none { it.message.contains("has no UI implementation yet") },
            "rail must no longer be blocked — got: $errors",
        )
    }

    @Test
    fun `tab with unknown route is blocking`() {
        val spec = navSpec(
            actions = emptyList(),
            navigation = com.magec.dsl.model.Navigation(
                start = "TaskList",
                type = com.magec.dsl.model.NavigationType.BOTTOM_TABS,
                tabs = listOf(
                    com.magec.dsl.model.TabConfig(label = "Nope", icon = "list", route = "Nope")
                ),
            ),
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("targets route 'Nope'") }, "got: $errors")
    }

    @Test
    fun `valid navigate and bottom tabs pass`() {
        val spec = navSpec(
            actions = listOf(
                com.magec.dsl.model.Action(
                    type = com.magec.dsl.model.ActionType.NAVIGATE,
                    route = "TaskList",
                )
            ),
            navigation = com.magec.dsl.model.Navigation(
                start = "TaskList",
                type = com.magec.dsl.model.NavigationType.BOTTOM_TABS,
                tabs = listOf(
                    com.magec.dsl.model.TabConfig(label = "Tasks", icon = "list", route = "TaskList")
                ),
            ),
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.isEmpty(), "got: $errors")
    }

    // ─── Config de list y widgets (DSL-4/5/6/7) ────────────────────────

    private fun listSpec(
        sort: String? = null,
        search: List<String> = emptyList(),
        filter: List<com.magec.dsl.model.FilterConfig> = emptyList(),
        items: com.magec.dsl.model.ItemsConfig? = null,
        summary: Map<String, com.magec.dsl.model.SummaryConfig> = emptyMap(),
        actions: List<com.magec.dsl.model.Action> = emptyList(),
    ): AppSpec = baseSpec(
        entities = mapOf(
            "Task" to Entity(
                fields = mapOf(
                    "title" to Field(type = FieldType.TEXT, required = true),
                    "amount" to Field(type = FieldType.INT, optional = true),
                    "done" to Field(type = FieldType.BOOLEAN, optional = true),
                    "status" to Field(type = FieldType.ENUM, optional = true, values = listOf("Open", "Done")),
                )
            )
        ),
        screens = mapOf(
            "TaskList" to Screen(
                type = ScreenType.LIST,
                entity = "Task",
                sort = sort,
                search = search,
                filter = filter,
                items = items,
                summary = summary,
                actions = actions,
            ),
        ),
    )

    @Test
    fun `list rejects unsupported actions and multiple navigates`() {
        val back = SemanticValidator(
            listSpec(actions = listOf(com.magec.dsl.model.Action(type = com.magec.dsl.model.ActionType.BACK)))
        ).validate()
        assertTrue(back.any { it.message.contains("does not support action 'back'") }, "got: $back")

        val twoNav = SemanticValidator(
            listSpec(
                actions = listOf(
                    com.magec.dsl.model.Action(type = com.magec.dsl.model.ActionType.NAVIGATE, route = "TaskList"),
                    com.magec.dsl.model.Action(type = com.magec.dsl.model.ActionType.NAVIGATE, route = "TaskList"),
                )
            )
        ).validate()
        assertTrue(twoNav.any { it.message.contains("only the first becomes the FAB") }, "got: $twoNav")
    }

    @Test
    fun `sort with unknown field or bad direction is blocking`() {
        val errors = SemanticValidator(listSpec(sort = "total desc")).validate()
        assertTrue(errors.any { it.message.contains("Sort field 'total'") }, "got: $errors")

        val badDir = SemanticValidator(listSpec(sort = "title sideways")).validate()
        assertTrue(badDir.any { it.message.contains("must be 'asc' or 'desc'") }, "got: $badDir")
    }

    @Test
    fun `search and items fields must exist`() {
        val errors = SemanticValidator(
            listSpec(
                search = listOf("titulo"),
                items = com.magec.dsl.model.ItemsConfig(title = "titol"),
            )
        ).validate()
        assertTrue(errors.any { it.message.contains("Search field 'titulo'") }, "got: $errors")
        assertTrue(errors.any { it.message.contains("items.title field 'titol'") }, "got: $errors")
    }

    @Test
    fun `search over non text fields is blocking`() {
        val errors = SemanticValidator(listSpec(search = listOf("amount"))).validate()
        assertTrue(errors.any { it.message.contains("only text-like fields can be searched") }, "got: $errors")
    }

    @Test
    fun `filter types demand their field kind (T9 unblocked chips-only)`() {
        // chips/select still need an enum with values...
        val textFilter = SemanticValidator(
            listSpec(
                filter = listOf(
                    com.magec.dsl.model.FilterConfig(field = "title", type = com.magec.dsl.model.FilterType.CHIPS)
                )
            )
        ).validate()
        assertTrue(textFilter.any { it.message.contains("chips/select necesitan enum") }, "got: $textFilter")

        // …toggle exige boolean…
        val toggleOnEnum = SemanticValidator(
            listSpec(
                filter = listOf(
                    com.magec.dsl.model.FilterConfig(field = "status", type = com.magec.dsl.model.FilterType.TOGGLE)
                )
            )
        ).validate()
        assertTrue(toggleOnEnum.any { it.message.contains("toggle") && it.message.contains("needs a boolean") }, "got: $toggleOnEnum")

        // …y dateRange exige date (status es enum).
        val dateRange = SemanticValidator(
            listSpec(
                filter = listOf(
                    com.magec.dsl.model.FilterConfig(field = "status", type = com.magec.dsl.model.FilterType.DATE_RANGE)
                )
            )
        ).validate()
        assertTrue(dateRange.any { it.message.contains("dateRange") && it.message.contains("needs a date") }, "got: $dateRange")

        // Valid cases: toggle on boolean and chips on enum.
        val good = SemanticValidator(
            listSpec(
                filter = listOf(
                    com.magec.dsl.model.FilterConfig(field = "done", type = com.magec.dsl.model.FilterType.TOGGLE),
                    com.magec.dsl.model.FilterConfig(field = "status", type = com.magec.dsl.model.FilterType.CHIPS),
                )
            )
        ).validate()
        assertTrue(good.none { it.message.contains("Filter") }, "valid filters must pass — got: $good")
    }

    @Test
    fun `dashboard stat with sum without value is blocking`() {
        val spec = baseSpec(
            entities = mapOf(
                "Task" to Entity(fields = mapOf("amount" to Field(type = FieldType.INT, optional = true))),
            ),
            screens = mapOf(
                "Stats" to Screen(
                    type = ScreenType.DASHBOARD,
                    widgets = listOf(
                        com.magec.dsl.model.Widget(
                            type = com.magec.dsl.model.WidgetType.STAT,
                            entity = "Task",
                            label = "Suma",
                            expression = "sum(tasks, amount)",
                        ),
                    ),
                ),
            ),
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("requires 'value'") }, "got: $errors")

        val unknownExpr = baseSpec(
            entities = mapOf(
                "Task" to Entity(fields = mapOf("amount" to Field(type = FieldType.INT, optional = true))),
            ),
            screens = mapOf(
                "Stats" to Screen(
                    type = ScreenType.DASHBOARD,
                    widgets = listOf(
                        com.magec.dsl.model.Widget(
                            type = com.magec.dsl.model.WidgetType.STAT,
                            entity = "Task",
                            label = "Raro",
                            expression = "max(tasks, amount)",
                        ),
                    ),
                ),
            ),
        )
        val exprErrors = SemanticValidator(unknownExpr).validate()
        assertTrue(exprErrors.any { it.message.contains("expression 'max(tasks, amount)' is not supported") }, "got: $exprErrors")
    }

    @Test
    fun `summary with numeric field and supported forms passes`() {
        val spec = listSpec(
            summary = mapOf(
                "count" to com.magec.dsl.model.SummaryConfig(expression = "count(tasks)"),
                "total" to com.magec.dsl.model.SummaryConfig(expression = "sum(tasks, amount)"),
                "media" to com.magec.dsl.model.SummaryConfig(expression = "avg(tasks, amount)"),
            )
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.isEmpty(), "got: $errors")
    }

    @Test
    fun `summary where conditions validate referenced fields`() {
        val ok = SemanticValidator(
            listSpec(
                summary = mapOf(
                    "mes" to com.magec.dsl.model.SummaryConfig(expression = "sum(tasks where done == true, amount)"),
                    "activos" to com.magec.dsl.model.SummaryConfig(expression = "count(tasks where done == true)"),
                )
            )
        ).validate()
        assertTrue(ok.isEmpty(), "got: $ok")

        val bad = SemanticValidator(
            listSpec(
                summary = mapOf(
                    "mes" to com.magec.dsl.model.SummaryConfig(expression = "sum(tasks where flag == true, amount)"),
                )
            )
        ).validate()
        assertTrue(bad.any { it.message.contains("condition references 'flag'") }, "got: $bad")
    }

    @Test
    fun `summary with non numeric field or unknown form is blocking`() {
        val bad = SemanticValidator(
            listSpec(summary = mapOf("x" to com.magec.dsl.model.SummaryConfig(expression = "sum(tasks, title)")))
        ).validate()
        assertTrue(bad.any { it.message.contains("needs a numeric field") }, "got: $bad")

        val unsupported = SemanticValidator(
            listSpec(summary = mapOf("x" to com.magec.dsl.model.SummaryConfig(expression = "max(tasks, amount)")))
        ).validate()
        assertTrue(unsupported.any { it.message.contains("is not supported") }, "got: $unsupported")

        val reserved = SemanticValidator(
            listSpec(summary = mapOf("items" to com.magec.dsl.model.SummaryConfig(expression = "count(tasks)")))
        ).validate()
        assertTrue(reserved.any { it.message.contains("collides with a built-in list state") }, "got: $reserved")
    }

    @Test
    fun `dashboard widget entity groupBy value and labels are validated`() {
        val spec = baseSpec(
            entities = mapOf(
                "Task" to Entity(fields = mapOf("amount" to Field(type = FieldType.INT, optional = true))),
            ),
            screens = mapOf(
                "Stats" to Screen(
                    type = ScreenType.DASHBOARD,
                    widgets = listOf(
                        com.magec.dsl.model.Widget(
                            type = com.magec.dsl.model.WidgetType.CHART,
                            entity = "Nope",
                            groupBy = "status",
                            value = "amount",
                            label = "Reparto",
                        ),
                        com.magec.dsl.model.Widget(
                            type = com.magec.dsl.model.WidgetType.STAT,
                            entity = "Task",
                            label = "Reparto",
                        ),
                    ),
                ),
            ),
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("Widget entity 'Nope'") }, "got: $errors")
        assertTrue(errors.any { it.message.contains("Duplicate widget label 'Reparto'") }, "got: $errors")
    }

    @Test
    fun `sort accepts the entity auto fields`() {
        val spec = baseSpec(
            entities = mapOf(
                "Task" to Entity(fields = mapOf("title" to Field(type = FieldType.TEXT, required = true))),
            ),
            screens = mapOf(
                "Home" to Screen(
                    type = ScreenType.LIST,
                    entity = "Task",
                    sort = "createdAt desc",
                ),
                "Stats" to Screen(
                    type = ScreenType.DASHBOARD,
                    widgets = listOf(
                        com.magec.dsl.model.Widget(
                            type = com.magec.dsl.model.WidgetType.LIST,
                            entity = "Task",
                            sort = "updatedAt asc",
                        ),
                    ),
                ),
            ),
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(
            errors.none { "not a field of" in it.message },
            "auto fields must sort like declared ones: $errors",
        )

        val bogus = baseSpec(
            entities = mapOf(
                "Task" to Entity(fields = mapOf("title" to Field(type = FieldType.TEXT, required = true))),
            ),
            screens = mapOf(
                "Home" to Screen(
                    type = ScreenType.LIST,
                    entity = "Task",
                    sort = "madeUp",
                ),
            ),
        )
        val bogusErrors = SemanticValidator(bogus).validate()
        assertTrue(
            bogusErrors.any { "madeUp" in it.message && "createdAt" in it.suggestion.orEmpty() },
            "the sort suggestion must list the automatic fields: $bogusErrors",
        )
    }

    @Test
    fun `chart value must be numeric and omission means count`() {
        val entities = mapOf(
            "Task" to Entity(fields = mapOf(
                "title" to Field(type = FieldType.TEXT, required = true),
                "amount" to Field(type = FieldType.INT, optional = true),
            )),
        )
        val textValue = baseSpec(
            entities = entities,
            screens = mapOf(
                "Stats" to Screen(
                    type = ScreenType.DASHBOARD,
                    widgets = listOf(
                        com.magec.dsl.model.Widget(
                            type = com.magec.dsl.model.WidgetType.CHART,
                            entity = "Task",
                            groupBy = "title",
                            value = "title",
                        ),
                    ),
                ),
            ),
        )
        assertTrue(
            SemanticValidator(textValue).validate()
                .any { "Chart widget value 'title' must be numeric" in it.message },
            "summing a text field would chart silent zeros",
        )

        val numeric = baseSpec(
            entities = entities,
            screens = mapOf(
                "Stats" to Screen(
                    type = ScreenType.DASHBOARD,
                    widgets = listOf(
                        com.magec.dsl.model.Widget(
                            type = com.magec.dsl.model.WidgetType.CHART,
                            entity = "Task",
                            groupBy = "title",
                            value = "amount",
                        ),
                    ),
                ),
            ),
        )
        assertTrue(SemanticValidator(numeric).validate().isEmpty(), "numeric chart value must pass")

        val count = baseSpec(
            entities = entities,
            screens = mapOf(
                "Stats" to Screen(
                    type = ScreenType.DASHBOARD,
                    widgets = listOf(
                        com.magec.dsl.model.Widget(
                            type = com.magec.dsl.model.WidgetType.CHART,
                            entity = "Task",
                            groupBy = "title",
                        ),
                    ),
                ),
            ),
        )
        assertTrue(SemanticValidator(count).validate().isEmpty(), "chart without value counts records")
    }

    @Test
    fun `dashboard widget sort is validated and list-only`() {
        val spec = baseSpec(
            entities = mapOf(
                "Task" to Entity(fields = mapOf("amount" to Field(type = FieldType.INT, optional = true))),
            ),
            screens = mapOf(
                "Stats" to Screen(
                    type = ScreenType.DASHBOARD,
                    widgets = listOf(
                        com.magec.dsl.model.Widget(
                            type = com.magec.dsl.model.WidgetType.LIST,
                            entity = "Task",
                            sort = "amount desc",
                        ),
                        com.magec.dsl.model.Widget(
                            type = com.magec.dsl.model.WidgetType.LIST,
                            entity = "Task",
                            sort = "nope",
                        ),
                        com.magec.dsl.model.Widget(
                            type = com.magec.dsl.model.WidgetType.STAT,
                            entity = "Task",
                            sort = "amount",
                        ),
                    ),
                ),
            ),
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(
            errors.any { it.message.contains("Widget sort field 'nope'") },
            "invalid sort field must fail: $errors",
        )
        assertTrue(
            errors.any { it.message.contains("only supported on 'list' widgets") },
            "sort on a stat widget must fail: $errors",
        )
    }

    @Test
    fun `relation without relationTo is blocking`() {
        val spec = baseSpec(
            entities = mapOf(
                "Task" to Entity(
                    fields = mapOf(
                        "project" to Field(type = FieldType.RELATION, optional = true),
                    )
                ),
            ),
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("requires 'relationTo'") }, "got: $errors")
    }

    @Test
    fun `detail route without params is blocking but form route without is fine`() {
        val spec = baseSpec(
            entities = mapOf(
                "Task" to Entity(
                    fields = mapOf("title" to Field(type = FieldType.TEXT, required = true))
                )
            ),
            screens = mapOf(
                "TaskList" to Screen(type = ScreenType.LIST, entity = "Task"),
                "TaskDetail" to Screen(type = ScreenType.DETAIL, entity = "Task"),
                "TaskForm" to Screen(type = ScreenType.FORM, entity = "Task"),
            ),
        ).copy(
            navigation = Navigation(
                start = "TaskList",
                type = NavigationType.STACK,
                routes = mapOf(
                    "TaskDetail" to RouteConfig(screen = "TaskDetail"),
                    "TaskForm" to RouteConfig(screen = "TaskForm"),
                ),
            )
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("declares no params") }, "got: $errors")
        assertTrue(
            errors.none { it.path.contains("TaskForm") },
            "form without params is create-mode and stays valid — got: $errors",
        )
    }

    @Test
    fun `default on location and relationList is blocking`() {
        val spec = baseSpec(
            entities = mapOf(
                "Place" to Entity(
                    fields = mapOf(
                        "pos" to Field(type = FieldType.LOCATION, optional = true, default = "0,0"),
                        "tags" to Field(
                            type = FieldType.RELATION_LIST,
                            optional = true,
                            relationTo = "Place",
                            default = "[]",
                        ),
                    )
                ),
            ),
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("does not support 'default'") }, "got: $errors")
        assertEquals(2, errors.count { it.message.contains("does not support 'default'") }, "got: $errors")
    }

    @Test
    fun `unparseable temporal defaults are blocking while now and ISO pass`() {
        val spec = baseSpec(
            entities = mapOf(
                "Ev" to Entity(
                    fields = mapOf(
                        "d" to Field(type = FieldType.DATE, optional = true, default = "manana"),
                        "t" to Field(type = FieldType.TIME, optional = true, default = "25:00"),
                        "dt" to Field(type = FieldType.DATETIME, optional = true, default = "ayer"),
                        "ok1" to Field(type = FieldType.DATE, optional = true, default = "now"),
                        "ok2" to Field(type = FieldType.DATE, optional = true, default = "2030-01-01"),
                        "ok3" to Field(type = FieldType.DATETIME, optional = true, default = "2030-01-01T08:00:00Z"),
                        "ok4" to Field(type = FieldType.TIME, optional = true, default = "08:30"),
                    )
                ),
            ),
        )
        val errors = SemanticValidator(spec).validate()
        assertEquals(
            3,
            errors.count { it.message.contains("is not 'now' nor an ISO literal") },
            "only the 3 garbage literals may fail — got: $errors",
        )
    }

    // ─── Settings y login/register (DSL-8/10) ──────────────────────────

    @Test
    fun `login and register screens are rejected as stubs`() {
        listOf(ScreenType.LOGIN, ScreenType.REGISTER).forEach { type ->
            val spec = baseSpec(screens = mapOf("Auth" to Screen(type = type)))
            val errors = SemanticValidator(spec).validate()
            assertTrue(
                errors.any { it.message.contains("not implemented yet") },
                "$type must be rejected — got: $errors",
            )
        }
    }

    @Test
    fun `settings enum without values bad default and non-numeric min max are blocking`() {
        val spec = baseSpec(
            screens = mapOf("Settings" to Screen(type = ScreenType.SETTINGS)),
        ).copy(
            settings = mapOf(
                "mode" to com.magec.dsl.model.Setting(type = com.magec.dsl.model.SettingType.ENUM),
                "size" to com.magec.dsl.model.Setting(
                    type = com.magec.dsl.model.SettingType.TEXT,
                    min = "1",
                ),
                "ratio" to com.magec.dsl.model.Setting(
                    type = com.magec.dsl.model.SettingType.INT,
                    min = "cinco",
                ),
                "span" to com.magec.dsl.model.Setting(
                    type = com.magec.dsl.model.SettingType.INT,
                    min = "5",
                    max = "2",
                ),
                "count" to com.magec.dsl.model.Setting(
                    type = com.magec.dsl.model.SettingType.INT,
                    default = "muchos",
                ),
            )
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("requires a 'values' array") }, "got: $errors")
        // T10: min/max on numerics is now legal (real validation in UI); it is
        // rejects only what cannot work: non-numeric type, non-
        // parseables o min > max.
        assertTrue(errors.any { it.message.contains("but is 'text' (not numeric)") }, "got: $errors")
        assertTrue(errors.any { it.message.contains("min 'cinco' is not a number") }, "got: $errors")
        assertTrue(errors.any { it.message.contains("greater than max") }, "got: $errors")
        assertTrue(errors.any { it.message.contains("not valid for a int setting") }, "got: $errors")
    }

    @Test
    fun `call chains in onSave and onDelete are validated, nested set rejected (T11)`() {
        val call = com.magec.dsl.model.Action(
            type = com.magec.dsl.model.ActionType.CALL,
            plugin = "tts",
            action = "speak",
            params = mapOf("text" to "=title"),
        )
        val ok = baseSpec(
            entities = mapOf("Task" to Entity(fields = mapOf("title" to Field(type = FieldType.TEXT, required = true)))),
            screens = mapOf(
                "TaskForm" to Screen(
                    type = ScreenType.FORM,
                    entity = "Task",
                    onSave = listOf(
                        com.magec.dsl.model.Action(type = com.magec.dsl.model.ActionType.SAVE),
                        call,
                    ),
                )
            ),
            plugins = listOf(com.magec.dsl.model.PluginRef(id = "tts", version = "1.0.0")),
        )
        assertTrue(
            SemanticValidator(ok).validate().none { it.message.contains("onSave") },
            "onSave call chain must be allowed — got: ${SemanticValidator(ok).validate()}",
        )

        val withSet = baseSpec(
            entities = mapOf("Task" to Entity(fields = mapOf("title" to Field(type = FieldType.TEXT, required = true)))),
            screens = mapOf(
                "TaskForm" to Screen(
                    type = ScreenType.FORM,
                    entity = "Task",
                    onSave = listOf(
                        com.magec.dsl.model.Action(
                            type = com.magec.dsl.model.ActionType.CALL,
                            plugin = "tts",
                            action = "speak",
                            params = mapOf("text" to "=title"),
                            onSuccess = listOf(
                                com.magec.dsl.model.Action(type = com.magec.dsl.model.ActionType.SET, field = "title", value = "ok"),
                            ),
                        )
                    ),
                )
            ),
            plugins = listOf(com.magec.dsl.model.PluginRef(id = "tts", version = "1.0.0")),
        )
        assertTrue(
            SemanticValidator(withSet).validate().any { it.message.contains("set inside onSave") || it.message.contains("'set' inside onSave") },
            "nested set in onSave must be rejected — got: ${SemanticValidator(withSet).validate()}",
        )
    }

    @Test
    fun `rail is allowed now but still requires tabs (T8)`() {
        val noTabs = baseSpec(
            entities = mapOf("Task" to Entity(fields = mapOf("title" to Field(type = FieldType.TEXT, required = true)))),
            screens = mapOf("Home" to Screen(type = ScreenType.LIST, entity = "Task")),
        ).copy(
            navigation = Navigation(
                start = "Home",
                type = NavigationType.RAIL,
                tabs = emptyList(),
            ),
        )
        assertTrue(
            SemanticValidator(noTabs).validate().any { it.message.contains("requires 'tabs'") },
            "rail without tabs must be rejected",
        )

        val withTabs = noTabs.copy(
            navigation = Navigation(
                start = "Home",
                type = NavigationType.RAIL,
                tabs = listOf(com.magec.dsl.model.TabConfig(label = "Inicio", icon = "home", route = "Home")),
            ),
        )
        val errors = SemanticValidator(withTabs).validate()
        assertTrue(
            errors.none { it.message.contains("rail") },
            "rail with tabs must be fully valid — got: $errors",
        )
    }

    @Test
    fun `numeric settings with valid min max are allowed (wired since T10)`() {
        val spec = baseSpec(
            screens = mapOf("Settings" to Screen(type = ScreenType.SETTINGS)),
        ).copy(
            settings = mapOf(
                "volume" to com.magec.dsl.model.Setting(
                    type = com.magec.dsl.model.SettingType.INT,
                    min = "0",
                    max = "10",
                    default = "5",
                ),
            )
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.isEmpty(), "valid ranged numeric setting must pass — got: $errors")
    }

    @Test
    fun `settings sections must list real settings and cover them all`() {
        val spec = baseSpec(
            screens = mapOf(
                "Settings" to Screen(
                    type = ScreenType.SETTINGS,
                    sections = listOf(
                        com.magec.dsl.model.SettingsSection(title = "General", fields = listOf("theme", "nope")),
                    ),
                ),
            ),
        ).copy(
            settings = mapOf(
                "theme" to com.magec.dsl.model.Setting(type = com.magec.dsl.model.SettingType.TEXT),
                "sync" to com.magec.dsl.model.Setting(type = com.magec.dsl.model.SettingType.BOOLEAN),
            )
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("'nope' which is not a setting") }, "got: $errors")
        assertTrue(errors.any { it.message.contains("invisible: sync") }, "got: $errors")
    }

    @Test
    fun `known setting in call params passes validation`() {
        val spec = baseSpec(
            entities = mapOf(
                "Nota" to Entity(fields = mapOf("title" to Field(type = FieldType.TEXT, required = true)))
            ),
            screens = mapOf(
                "NotaForm" to Screen(
                    type = ScreenType.FORM,
                    entity = "Nota",
                    fields = listOf(FieldRef.Field("title")),
                    actions = listOf(
                        com.magec.dsl.model.Action(
                            type = com.magec.dsl.model.ActionType.CALL,
                            plugin = "tts",
                            action = "speak",
                            params = mapOf("text" to "=title", "language" to "=settings.idioma"),
                        ),
                    ),
                ),
            ),
            plugins = listOf(com.magec.dsl.model.PluginRef(id = "tts", version = "1.0.0")),
        ).copy(
            settings = mapOf("idioma" to com.magec.dsl.model.Setting(type = com.magec.dsl.model.SettingType.TEXT))
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.none { it.message.contains("setting", ignoreCase = true) }, "got: $errors")
    }

    @Test
    fun `unknown setting in call params is a blocking error`() {
        val spec = baseSpec(
            entities = mapOf(
                "Nota" to Entity(fields = mapOf("title" to Field(type = FieldType.TEXT, required = true)))
            ),
            screens = mapOf(
                "NotaForm" to Screen(
                    type = ScreenType.FORM,
                    entity = "Nota",
                    fields = listOf(FieldRef.Field("title")),
                    actions = listOf(
                        com.magec.dsl.model.Action(
                            type = com.magec.dsl.model.ActionType.CALL,
                            plugin = "tts",
                            action = "speak",
                            params = mapOf("language" to "=settings.otro"),
                        ),
                    ),
                ),
            ),
            plugins = listOf(com.magec.dsl.model.PluginRef(id = "tts", version = "1.0.0")),
        ).copy(
            settings = mapOf("idioma" to com.magec.dsl.model.Setting(type = com.magec.dsl.model.SettingType.TEXT))
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("Unknown setting 'otro'") }, "got: $errors")
        assertTrue(errors.any { it.suggestion?.contains("idioma") == true }, "got: $errors")
    }

    @Test
    fun `settings ref in computed field is blocked`() {
        val spec = baseSpec(
            entities = mapOf(
                "Nota" to Entity(
                    fields = mapOf(
                        "amount" to Field(type = FieldType.INT),
                        "total" to Field(type = FieldType.INT, computed = "amount + settings.amount"),
                    )
                )
            ),
        ).copy(
            settings = mapOf("amount" to com.magec.dsl.model.Setting(type = com.magec.dsl.model.SettingType.INT))
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("not supported in computed fields") }, "got: $errors")
    }

    @Test
    fun `settings ref in summary expression is blocked`() {
        val spec = baseSpec(
            entities = mapOf(
                "Expense" to Entity(fields = mapOf("amount" to Field(type = FieldType.CURRENCY)))
            ),
            screens = mapOf(
                "Home" to Screen(
                    type = ScreenType.LIST,
                    entity = "Expense",
                    summary = mapOf(
                        "big" to com.magec.dsl.model.SummaryConfig(
                            expression = "sum(expenses where amount > settings.amount, amount)"
                        )
                    ),
                ),
            ),
        ).copy(
            settings = mapOf("amount" to com.magec.dsl.model.Setting(type = com.magec.dsl.model.SettingType.CURRENCY))
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("not supported in summary expressions") }, "got: $errors")
    }

    @Test
    fun `settings ref in dashboard widget expression is blocked`() {
        val spec = baseSpec(
            entities = mapOf(
                "Expense" to Entity(fields = mapOf("amount" to Field(type = FieldType.CURRENCY)))
            ),
            screens = mapOf(
                "Stats" to Screen(
                    type = ScreenType.DASHBOARD,
                    widgets = listOf(
                        com.magec.dsl.model.Widget(
                            type = com.magec.dsl.model.WidgetType.STAT,
                            entity = "Expense",
                            label = "Total",
                            expression = "count(expenses where amount > settings.amount)",
                        )
                    ),
                ),
            ),
        ).copy(
            settings = mapOf("amount" to com.magec.dsl.model.Setting(type = com.magec.dsl.model.SettingType.CURRENCY))
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("not supported in dashboard widget expressions") }, "got: $errors")
    }

    @Test
    fun `settings ref in plugin screen params is blocked`() {
        val spec = baseSpec(
            screens = mapOf(
                "Lienzo" to Screen(
                    type = ScreenType.PLUGIN,
                    plugin = "canvas",
                    screen = "draw",
                    params = mapOf("color" to "=settings.color"),
                ),
            ),
            plugins = listOf(com.magec.dsl.model.PluginRef(id = "canvas", version = "1.0.0")),
        ).copy(
            settings = mapOf("color" to com.magec.dsl.model.Setting(type = com.magec.dsl.model.SettingType.TEXT))
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(errors.any { it.message.contains("not supported in plugin screen params") }, "got: $errors")
    }

    @Test
    fun `visibleIf and enabledIf on form and wizard call or permission actions are allowed`() {
        // T6: the honest block fell when the codegen started emitting the
        // predicates; the validator should only require a valid SEL.
        val callWithConditions = com.magec.dsl.model.Action(
            type = com.magec.dsl.model.ActionType.CALL,
            plugin = "tts",
            action = "speak",
            params = mapOf("text" to "=title"),
            visibleIf = "count != empty",
            enabledIf = "count > 3",
        )
        val spec = baseSpec(
            entities = mapOf(
                "Task" to Entity(
                    fields = mapOf(
                        "title" to Field(type = FieldType.TEXT, required = true),
                        "count" to Field(type = FieldType.INT, optional = true),
                    )
                )
            ),
            screens = mapOf(
                "TaskForm" to Screen(type = ScreenType.FORM, entity = "Task", actions = listOf(callWithConditions)),
                "TaskWizard" to Screen(
                    type = ScreenType.WIZARD, entity = "Task",
                    steps = mapOf("p" to listOf("title")),
                    actions = listOf(callWithConditions),
                ),
            ),
            plugins = listOf(com.magec.dsl.model.PluginRef(id = "tts", version = "1.0.0")),
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(
            errors.none { it.message.contains("visibleIf") || it.message.contains("enabledIf") },
            "conditions on form/wizard must not be blocked — got: $errors",
        )
    }

    @Test
    fun `i18n languages must be BCP-47 tags (xml manifest injection)`() {
        val spec = baseSpec(
            entities = mapOf("Task" to Entity(fields = mapOf("title" to Field(type = FieldType.TEXT)))),
            screens = mapOf("Home" to Screen(type = ScreenType.LIST, entity = "Task")),
        ).copy(
            plugins = listOf(
                com.magec.dsl.model.PluginRef(
                    id = "i18n",
                    version = "1.0.0",
                    config = mapOf("languages" to "es, en-US\"><locale android:name=\"evil"),
                )
            ),
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(
            errors.any { it.message.contains("not a BCP-47 language tag") },
            "malformed i18n tag must be blocked — got: $errors",
        )

        val good = baseSpec(
            entities = mapOf("Task" to Entity(fields = mapOf("title" to Field(type = FieldType.TEXT)))),
            screens = mapOf("Home" to Screen(type = ScreenType.LIST, entity = "Task")),
        ).copy(
            plugins = listOf(
                com.magec.dsl.model.PluginRef(
                    id = "i18n",
                    version = "1.0.0",
                    config = mapOf("languages" to "es,en-US,zh-Hans"),
                )
            ),
        )
        assertTrue(
            SemanticValidator(good).validate().none { it.message.contains("BCP-47") },
            "valid tags must pass",
        )
    }

    @Test
    fun `wizard embedded component allowed when its field shows in a step, rejected otherwise`() {
        val component = com.magec.dsl.model.FieldRef.Component(
            com.magec.dsl.model.ComponentRef(
                plugin = "palette",
                component = "swatches",
                props = mapOf("field" to "color"),
            )
        )
        val entities = mapOf(
            "Nota" to Entity(
                fields = mapOf(
                    "title" to Field(type = FieldType.TEXT, required = true),
                    "color" to Field(type = FieldType.TEXT, optional = true),
                )
            )
        )
        val plugins = listOf(com.magec.dsl.model.PluginRef(id = "palette", version = "1.0.0"))

        val shown = baseSpec(entities = entities, plugins = plugins).copy(
            screens = mapOf(
                "W" to Screen(
                    type = ScreenType.WIZARD,
                    entity = "Nota",
                    fields = listOf(
                        com.magec.dsl.model.FieldRef.Field("title"),
                        com.magec.dsl.model.FieldRef.Field("color"),
                        component,
                    ),
                    steps = mapOf("Datos" to listOf("title"), "Color" to listOf("color")),
                )
            ),
        )
        assertTrue(
            SemanticValidator(shown).validate().isEmpty(),
            "wizard with a visible component target must pass — got: ${SemanticValidator(shown).validate()}",
        )

        val hidden = baseSpec(entities = entities, plugins = plugins).copy(
            screens = mapOf(
                "W" to Screen(
                    type = ScreenType.WIZARD,
                    entity = "Nota",
                    fields = listOf(
                        com.magec.dsl.model.FieldRef.Field("title"),
                        component,
                    ),
                    steps = mapOf("Datos" to listOf("title")),
                )
            ),
        )
        assertTrue(
            SemanticValidator(hidden).validate().any { it.message.contains("never shows") },
            "component targeting a field absent from all steps must be rejected",
        )
    }

    @Test
    fun `dashboard stat sum on a non-numeric value field is blocked`() {
        val spec = baseSpec(
            entities = mapOf(
                "Task" to Entity(
                    fields = mapOf(
                        "title" to Field(type = FieldType.TEXT, required = true),
                        "status" to Field(type = FieldType.TEXT, optional = true),
                    )
                )
            ),
            screens = mapOf(
                "Panel" to Screen(
                    type = ScreenType.DASHBOARD,
                    widgets = listOf(
                        com.magec.dsl.model.Widget(
                            type = com.magec.dsl.model.WidgetType.STAT,
                            entity = "Task",
                            label = "Importe",
                            expression = "sum(tasks)",
                            value = "status",
                        )
                    ),
                )
            ),
        )
        val errors = SemanticValidator(spec).validate()
        assertTrue(
            errors.any { it.message.contains("must be numeric") },
            "sum over a text field must fail at validation, not at compile — got: $errors",
        )
    }

    @Test
    fun `confirm is wired on delete but decorative elsewhere is rejected`() {
        // T15: confirm on a detail delete button is wired as a dialog.
        val okDelete = baseSpec(
            entities = mapOf("Task" to Entity(fields = mapOf("title" to Field(type = FieldType.TEXT, required = true)))),
            screens = mapOf(
                "TaskDetail" to Screen(
                    type = ScreenType.DETAIL,
                    entity = "Task",
                    actions = listOf(
                        com.magec.dsl.model.Action(
                            type = com.magec.dsl.model.ActionType.DELETE,
                            confirm = "¿Seguro?",
                        )
                    ),
                )
            ),
        )
        assertTrue(
            SemanticValidator(okDelete).validate().none { it.message.contains("'confirm' is not wired") },
            "confirm on delete must be allowed — got: ${SemanticValidator(okDelete).validate()}",
        )

        // confirm on onSave (save) is NOT wired -> explicit rejection.
        val badSave = baseSpec(
            entities = mapOf("Task" to Entity(fields = mapOf("title" to Field(type = FieldType.TEXT, required = true)))),
            screens = mapOf(
                "TaskForm" to Screen(
                    type = ScreenType.FORM,
                    entity = "Task",
                    onSave = listOf(
                        com.magec.dsl.model.Action(
                            type = com.magec.dsl.model.ActionType.SAVE,
                            confirm = "¿Guardar?",
                        )
                    ),
                )
            ),
        )
        assertTrue(
            SemanticValidator(badSave).validate().any { it.message.contains("'confirm' is not wired") },
            "confirm on save must be rejected (decorative) — got: ${SemanticValidator(badSave).validate()}",
        )
    }
}