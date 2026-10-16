package com.magec.runtime.miniapp

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class MiniAppCapabilitiesTest {

    private fun pluginScreen(plugin: String) = MiniAppScreen(
        type = MiniAppScreenType.PLUGIN,
        plugin = plugin,
        screen = "chat",
    )

    @Test
    fun `referenced plugins come from plugin screens only`() {
        val screens = mapOf(
            "home" to MiniAppScreen(type = MiniAppScreenType.LIST),
            "chat" to pluginScreen("openai"),
            "draw" to pluginScreen("canvas"),
        )
        assertEquals(setOf("openai", "canvas"), MiniAppCapabilities.referencedPlugins(screens))
        assertEquals(emptySet<String>(), MiniAppCapabilities.referencedPlugins(emptyMap()))
    }

    @Test
    fun `referenced plugins include call actions and event subscriptions`() {
        val screens = mapOf(
            "detail" to MiniAppScreen(
                type = MiniAppScreenType.DETAIL,
                actions = listOf(
                    MiniAppAction(
                        type = MiniAppActionType.CALL,
                        plugin = "speech",
                        action = "listen",
                        onSuccess = listOf(
                            MiniAppAction(
                                type = MiniAppActionType.CALL,
                                plugin = "openai",
                                action = "converse",
                            )
                        ),
                    )
                ),
                events = listOf(
                    MiniAppEvent(plugin = "sensors", event = "motion", throttleMs = "2000"),
                    MiniAppEvent(plugin = "tts", event = "done"),
                ),
            ),
        )
        assertEquals(
            setOf("speech", "openai", "sensors", "tts"),
            MiniAppCapabilities.referencedPlugins(screens),
        )
    }

    @Test
    fun `verifyEvents accepts known events with valid throttle`() {
        val setX = MiniAppAction(type = MiniAppActionType.SET, field = "x", value = "1")
        val screens = mapOf(
            "detail" to MiniAppScreen(
                type = MiniAppScreenType.DETAIL,
                events = listOf(
                    MiniAppEvent(
                        plugin = "sensors",
                        event = "motion",
                        throttleMs = "2000",
                        onEvent = listOf(setX),
                    ),
                    MiniAppEvent(
                        plugin = "tts",
                        event = "done",
                        onEvent = listOf(setX),
                    ),
                ),
            ),
        )
        val verdict = MiniAppCapabilities.verifyEvents(
            screens,
            setOf("sensors.motion", "tts.done", "media.completed"),
        )
        assertTrue(verdict.isSuccess)
    }

    @Test
    fun `verifyEvents rejects unknown events`() {
        val screens = mapOf(
            "detail" to MiniAppScreen(
                type = MiniAppScreenType.DETAIL,
                events = listOf(MiniAppEvent(plugin = "tts", event = "explosion")),
            ),
        )
        val verdict = MiniAppCapabilities.verifyEvents(screens, setOf("tts.done"))
        assertTrue(verdict.isFailure)
        assertTrue(verdict.exceptionOrNull()!!.message!!.contains("tts.explosion"), "got: ${verdict.exceptionOrNull()!!.message}")
    }

    @Test
    fun `verifyEvents rejects motion without sampling and bad throttles`() {
        val noThrottle = mapOf(
            "detail" to MiniAppScreen(
                type = MiniAppScreenType.DETAIL,
                events = listOf(MiniAppEvent(plugin = "sensors", event = "motion")),
            ),
        )
        assertTrue(MiniAppCapabilities.verifyEvents(noThrottle, setOf("sensors.motion")).isFailure)

        val badThrottle = mapOf(
            "detail" to MiniAppScreen(
                type = MiniAppScreenType.DETAIL,
                events = listOf(MiniAppEvent(plugin = "tts", event = "done", throttleMs = "pronto")),
            ),
        )
        val verdict = MiniAppCapabilities.verifyEvents(badThrottle, setOf("tts.done"))
        assertTrue(verdict.isFailure)
        assertTrue(verdict.exceptionOrNull()!!.message!!.contains("throttleMs"), "got: ${verdict.exceptionOrNull()!!.message}")
    }

    @Test
    fun `verifyEvents rejects empty onEvent and events on list screens`() {
        val empty = mapOf(
            "detail" to MiniAppScreen(
                type = MiniAppScreenType.DETAIL,
                events = listOf(MiniAppEvent(plugin = "tts", event = "done")),
            ),
        )
        assertTrue(MiniAppCapabilities.verifyEvents(empty, setOf("tts.done")).isFailure)

        val wrongScreen = mapOf(
            "home" to MiniAppScreen(
                type = MiniAppScreenType.LIST,
                events = listOf(
                    MiniAppEvent(
                        plugin = "tts",
                        event = "done",
                        onEvent = listOf(MiniAppAction(type = MiniAppActionType.BACK)),
                    )
                ),
            ),
        )
        val verdict = MiniAppCapabilities.verifyEvents(wrongScreen, setOf("tts.done"))
        assertTrue(verdict.isFailure)
        assertTrue(verdict.exceptionOrNull()!!.message!!.contains("detail/form/wizard"), "got: ${verdict.exceptionOrNull()!!.message}")
    }

    @Test
    fun `verify accepts declared capabilities present in the host`() {
        val verdict = MiniAppCapabilities.verify(
            uses = listOf("openai", "canvas"),
            referenced = setOf("openai"),
            available = setOf("openai", "canvas", "speech"),
        )
        assertTrue(verdict.isSuccess)
        assertEquals(setOf("openai", "canvas"), verdict.getOrThrow())
    }

    @Test
    fun `verify rejects capabilities the host does not include`() {
        val verdict = MiniAppCapabilities.verify(
            uses = listOf("openai", "sensors"),
            referenced = emptySet(),
            available = setOf("openai"),
        )
        assertTrue(verdict.isFailure)
        val message = verdict.exceptionOrNull()!!.message!!
        assertTrue(message.contains("sensors"), "got: $message")
        assertTrue(message.contains("plugins:"), "the message must tell how to fix it: $message")
    }

    @Test
    fun `verify rejects screens using plugins that uses does not declare`() {
        val verdict = MiniAppCapabilities.verify(
            uses = listOf("openai"),
            referenced = setOf("canvas"),
            available = setOf("openai", "canvas"),
        )
        assertTrue(verdict.isFailure)
        val message = verdict.exceptionOrNull()!!.message!!
        assertTrue(message.contains("canvas"), "got: $message")
        assertTrue(message.contains("uses"), "got: $message")
    }

    @Test
    fun `verify reports every problem at once`() {
        val verdict = MiniAppCapabilities.verify(
            uses = listOf("missing-host"),
            referenced = setOf("undeclared"),
            available = emptySet(),
        )
        val message = verdict.exceptionOrNull()!!.message!!
        assertTrue(message.contains("undeclared"), "got: $message")
        assertTrue(message.contains("missing-host"), "got: $message")
    }

    // ─── Componentes embebidos (F4) ────────────────────────────────────

    private val paletteProps = mapOf("palette/swatches" to listOf("field", "colors", "columns", "selected"))

    private fun componentScreen() = MiniAppScreen(
        type = MiniAppScreenType.FORM,
        fields = listOf(
            MiniAppField.Field("title"),
            MiniAppField.Component(
                MiniAppComponentRef(
                    plugin = "palette",
                    component = "swatches",
                    props = mapOf("field" to "color"),
                )
            ),
        ),
    )

    @Test
    fun `referenced plugins include embedded components`() {
        val screens = mapOf("form" to componentScreen())
        assertEquals(setOf("palette"), MiniAppCapabilities.referencedPlugins(screens))
    }

    @Test
    fun `verifyComponents accepts a known component with field`() {
        val verdict = MiniAppCapabilities.verifyComponents(
            mapOf("form" to componentScreen()),
            paletteProps,
        )
        assertTrue(verdict.isSuccess)
    }

    @Test
    fun `verifyComponents rejects unknown components`() {
        val screens = mapOf("form" to componentScreen())
        val verdict = MiniAppCapabilities.verifyComponents(screens, emptyMap())
        assertTrue(verdict.isFailure)
        assertTrue(
            verdict.exceptionOrNull()!!.message!!.contains("palette/swatches"),
            "got: ${verdict.exceptionOrNull()!!.message}",
        )
    }

    @Test
    fun `verifyComponents rejects missing field prop and unknown props`() {
        val noField = MiniAppScreen(
            type = MiniAppScreenType.FORM,
            fields = listOf(
                MiniAppField.Component(MiniAppComponentRef(plugin = "palette", component = "swatches"))
            ),
        )
        val missing = MiniAppCapabilities.verifyComponents(mapOf("form" to noField), paletteProps)
        assertTrue(missing.isFailure)
        assertTrue(missing.exceptionOrNull()!!.message!!.contains("'field'"), "got: ${missing.exceptionOrNull()!!.message}")

        val badProp = MiniAppScreen(
            type = MiniAppScreenType.FORM,
            fields = listOf(
                MiniAppField.Component(
                    MiniAppComponentRef(
                        plugin = "palette",
                        component = "swatches",
                        props = mapOf("field" to "color", "colores" to "rojo"),
                    )
                )
            ),
        )
        val unknown = MiniAppCapabilities.verifyComponents(mapOf("form" to badProp), paletteProps)
        assertTrue(unknown.isFailure)
        assertTrue(unknown.exceptionOrNull()!!.message!!.contains("colores"), "got: ${unknown.exceptionOrNull()!!.message}")
    }

    @Test
    fun `verifyComponents rejects components on list screens`() {
        val screens = mapOf(
            "home" to MiniAppScreen(
                type = MiniAppScreenType.LIST,
                fields = listOf(
                    MiniAppField.Component(
                        MiniAppComponentRef(plugin = "palette", component = "swatches", props = mapOf("field" to "color"))
                    )
                ),
            )
        )
        val verdict = MiniAppCapabilities.verifyComponents(screens, paletteProps)
        assertTrue(verdict.isFailure)
        assertTrue(verdict.exceptionOrNull()!!.message!!.contains("detail/form"), "got: ${verdict.exceptionOrNull()!!.message}")
    }

    // ─── Permisos runtime (F5) ──────────────────────────────────────────

    private val cameraHost = setOf("android.permission.CAMERA")

    private fun permissionScreen(
        type: MiniAppScreenType = MiniAppScreenType.DETAIL,
        permission: String? = "camera",
        onSuccess: List<MiniAppAction> = emptyList(),
        onError: List<MiniAppAction> = emptyList(),
    ) = MiniAppScreen(
        type = type,
        actions = listOf(
            MiniAppAction(
                type = MiniAppActionType.REQUEST_PERMISSION,
                label = "Permitir cámara",
                permission = permission,
                onSuccess = onSuccess,
                onError = onError,
            )
        ),
    )

    @Test
    fun `verifyPermissions accepts a declared permission`() {
        val verdict = MiniAppCapabilities.verifyPermissions(
            mapOf("detail" to permissionScreen()),
            cameraHost,
        )
        assertTrue(verdict.isSuccess)
    }

    @Test
    fun `verifyPermissions rejects unknown permissions`() {
        val verdict = MiniAppCapabilities.verifyPermissions(
            mapOf("detail" to permissionScreen(permission = "camara")),
            cameraHost,
        )
        assertTrue(verdict.isFailure)
        assertTrue(
            verdict.exceptionOrNull()!!.message!!.contains("camara"),
            "got: ${verdict.exceptionOrNull()!!.message}",
        )
    }

    @Test
    fun `verifyPermissions rejects permissions the host does not declare`() {
        val verdict = MiniAppCapabilities.verifyPermissions(
            mapOf("detail" to permissionScreen()),
            emptySet(),
        )
        assertTrue(verdict.isFailure)
        assertTrue(
            verdict.exceptionOrNull()!!.message!!.contains("android.permission.CAMERA"),
            "got: ${verdict.exceptionOrNull()!!.message}",
        )
    }

    @Test
    fun `verifyPermissions rejects nested requests inside chains`() {
        val nested = permissionScreen(
            onSuccess = listOf(
                MiniAppAction(
                    type = MiniAppActionType.REQUEST_PERMISSION,
                    permission = "camera",
                )
            ),
        )
        val verdict = MiniAppCapabilities.verifyPermissions(
            mapOf("detail" to nested),
            cameraHost,
        )
        assertTrue(verdict.isFailure)
        assertTrue(
            verdict.exceptionOrNull()!!.message!!.contains("anidar"),
            "got: ${verdict.exceptionOrNull()!!.message}",
        )
    }

    @Test
    fun `verifyPermissions rejects unsupported screen types`() {
        val verdict = MiniAppCapabilities.verifyPermissions(
            mapOf("home" to permissionScreen(type = MiniAppScreenType.SETTINGS)),
            cameraHost,
        )
        assertTrue(verdict.isFailure)
        assertTrue(
            verdict.exceptionOrNull()!!.message!!.contains("list/detail/form/wizard"),
            "got: ${verdict.exceptionOrNull()!!.message}",
        )
    }

    private fun chooseScreen(
        type: MiniAppScreenType = MiniAppScreenType.DETAIL,
        message: String? = "¿Seguro?",
        options: List<String> = listOf("Sí", "No"),
        thenActions: List<MiniAppAction> = emptyList(),
        elseActions: List<MiniAppAction> = emptyList(),
    ) = MiniAppScreen(
        type = type,
        actions = listOf(
            MiniAppAction(
                type = MiniAppActionType.SHOW_CHOOSE,
                label = "Elegir",
                message = message,
                options = options,
                thenActions = thenActions,
                elseActions = elseActions,
            )
        ),
    )

    @Test
    fun `verifyChoose accepts a message with two options`() {
        val verdict = MiniAppCapabilities.verifyChoose(mapOf("detail" to chooseScreen()))
        assertTrue(verdict.isSuccess)
    }

    @Test
    fun `verifyChoose rejects a missing message`() {
        val verdict = MiniAppCapabilities.verifyChoose(
            mapOf("detail" to chooseScreen(message = null)),
        )
        assertTrue(verdict.isFailure)
        assertTrue(
            verdict.exceptionOrNull()!!.message!!.contains("necesita 'message'"),
            "got: ${verdict.exceptionOrNull()!!.message}",
        )
    }

    @Test
    fun `verifyChoose rejects options that are not exactly two`() {
        val verdict = MiniAppCapabilities.verifyChoose(
            mapOf("detail" to chooseScreen(options = listOf("Sí", "No", "Quizá"))),
        )
        assertTrue(verdict.isFailure)
        assertTrue(
            verdict.exceptionOrNull()!!.message!!.contains("exactamente dos"),
            "got: ${verdict.exceptionOrNull()!!.message}",
        )
    }

    @Test
    fun `verifyChoose rejects choices nested inside chains`() {
        val nested = chooseScreen(
            thenActions = listOf(
                MiniAppAction(type = MiniAppActionType.SHOW_CHOOSE, message = "x", options = listOf("a", "b"))
            ),
        )
        val verdict = MiniAppCapabilities.verifyChoose(mapOf("detail" to nested))
        assertTrue(verdict.isFailure)
        assertTrue(
            verdict.exceptionOrNull()!!.message!!.contains("anidar"),
            "got: ${verdict.exceptionOrNull()!!.message}",
        )
    }

    @Test
    fun `verifyChoose rejects unsupported screen types`() {
        val verdict = MiniAppCapabilities.verifyChoose(
            mapOf("home" to chooseScreen(type = MiniAppScreenType.SETTINGS)),
        )
        assertTrue(verdict.isFailure)
        assertTrue(
            verdict.exceptionOrNull()!!.message!!.contains("list/detail/form/wizard"),
            "got: ${verdict.exceptionOrNull()!!.message}",
        )
    }
}
