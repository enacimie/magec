package com.magec.runtime.miniapp

import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.magec.runtime.plugin.ActionResult
import com.magec.runtime.plugin.PluginComponent
import com.magec.runtime.plugin.PluginRegistry
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * UI tests of the mini-app Compose host (Robolectric, JVM).
 *
 * Cover what logic tests cannot: that the screens are
 * actually render, that the form saves what was typed, that the list
 * navigates to the detail and that an embedded component writes into its field.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h640dp-xhdpi")
class MiniAppScreenHostTest {

    @get:Rule
    val composeRule = createComposeRule()

    @get:Rule
    val tempFolder = org.junit.rules.TemporaryFolder()

    private lateinit var interpreter: MiniAppInterpreter
    private lateinit var dataStore: MiniAppDataStore
    private lateinit var controller: MiniAppScreenController
    private lateinit var executor: MiniAppActionExecutor
    private lateinit var registry: PluginRegistry

    private val miniAppId = "com.example.notes"

    @Before
    fun setup() {
        val installRoot = File(tempFolder.root, "installed")
        val screensDir = File(installRoot, "$miniAppId/screens")
        screensDir.mkdirs()
        File(screensDir, "form.yaml").writeText(
            """
            type: form
            entity: notes
            fields: [title]
            """.trimIndent()
        )
        File(screensDir, "form-component.yaml").writeText(
            """
            type: form
            entity: notes
            fields:
              - title
              - component: {plugin: test, component: swatch, props: {field: color}}
            """.trimIndent()
        )
        File(screensDir, "wizard-component.yaml").writeText(
            """
            type: wizard
            entity: notes
            steps:
              Datos: [title]
              Color: [color]
            fields:
              - title
              - component: {plugin: test, component: swatch, props: {field: color}}
            """.trimIndent()
        )
        File(screensDir, "ajustes.yaml").writeText(
            """
            type: settings
            label: Ajustes
            fields: [nombre, idioma]
            """.trimIndent()
        )
        File(screensDir, "home.yaml").writeText(
            """
            type: list
            entity: notes
            label: Notas
            detail: detail
            items: {title: title}
            """.trimIndent()
        )
        File(screensDir, "detail.yaml").writeText(
            """
            type: detail
            entity: notes
            fields: [title]
            """.trimIndent()
        )
        File(screensDir, "plugin.yaml").writeText(
            """
            type: plugin
            plugin: canvas
            screen: draw
            """.trimIndent()
        )
        File(screensDir, "web-bad.yaml").writeText(
            """
            type: web
            url: "file:///etc/passwd"
            """.trimIndent()
        )
        // The interpreter sanitizes the id like the manager: dotted folder.
        interpreter = MiniAppInterpreter(installRoot)
        dataStore = MiniAppDataStore(installRoot)
        controller = MiniAppScreenController(interpreter, dataStore)
        registry = PluginRegistry()
        executor = MiniAppActionExecutor(controller) { _, _ -> ActionResult.Success(emptyMap()) }
        startKoin { modules(module { single { registry } }) }
    }

    @After
    fun tearDown() {
        stopKoin()
    }

    @Test
    fun `form renders fields and saves what the user typed`() {
        composeRule.setContent {
            MiniAppScreenHost(miniAppId, "form", controller, executor)
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Title").performTextInput("Hola")
        composeRule.onNodeWithText("Save").performClick()
        composeRule.waitForIdle()

        val records = dataStore.list(miniAppId, "notes")
        assertEquals(1, records.size)
        assertTrue(
            "saved record must contain the typed title — got: ${records[0]}",
            records[0].toString().contains("Hola"),
        )
    }

    @Test
    fun `list shows records and navigates to the detail`() {
        dataStore.save(
            miniAppId,
            "notes",
            buildJsonObject {
                put("title", "Primera nota")
            },
        )
        var navigated: String? = null
        composeRule.setContent {
            MiniAppScreenHost(
                miniAppId = miniAppId,
                screenId = "home",
                controller = controller,
                executor = executor,
                onNavigate = { route -> navigated = route },
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Primera nota").performClick()
        composeRule.waitForIdle()

        assertTrue(
            "list must navigate to the detail with the record id — got: $navigated",
            navigated?.startsWith("$miniAppId/detail?recordId=") == true,
        )
    }

    @Test
    fun `embedded component writes its value into the form field`() {
        registry.registerComponent("test/swatch", TestSwatch)
        composeRule.setContent {
            MiniAppScreenHost(miniAppId, "form-component", controller, executor)
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Rojo").performClick()
        composeRule.onNodeWithText("Save").performClick()
        composeRule.waitForIdle()

        val records = dataStore.list(miniAppId, "notes")
        assertEquals(1, records.size)
        assertTrue(
            "component selection must reach the saved record — got: ${records[0]}",
            records[0].toString().contains("#FF0000"),
        )
    }

    @Test
    fun `wizard renders the embedded component after its field and saves it`() {
        registry.registerComponent("test/swatch", TestSwatch)
        composeRule.setContent {
            MiniAppScreenHost(miniAppId, "wizard-component", controller, executor)
        }
        composeRule.waitForIdle()

        // T7/T20: the wizard paginates. The component lives in the "Color" step
        // (2nd), so you must advance and it appears there; its selection is saved.
        composeRule.onNodeWithText("Next").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Rojo").performClick()
        composeRule.onNodeWithText("Finish").performClick()
        composeRule.waitForIdle()

        val records = dataStore.list(miniAppId, "notes")
        assertEquals(1, records.size)
        assertTrue(
            "wizard component selection must reach the saved record — got: ${records[0]}",
            records[0].toString().contains("#FF0000"),
        )
    }

    @Test
    fun `wizard paginates by step and keeps values across steps (T20)`() {
        composeRule.setContent {
            MiniAppScreenHost(miniAppId, "wizard-component", controller, executor)
        }
        composeRule.waitForIdle()

        // Step 1: single field (title), no Finish until the last step.
        composeRule.onNodeWithContentDescription("Paso 1 de 2").assertExists()
        composeRule.onNodeWithText("Finish").assertDoesNotExist()
        composeRule.onNodeWithText("Back").assertDoesNotExist()
        composeRule.onNode(hasSetTextAction()).performTextInput("primer")

        // Advance: the announcement progresses, Back appears and Finish replaces Next.
        composeRule.onNodeWithText("Next").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Paso 2 de 2").assertExists()
        composeRule.onNodeWithText("Next").assertDoesNotExist()
        composeRule.onNodeWithText("Finish").assertExists()

        // Going back to step 1 does not lose what was typed (per-step shared model).
        composeRule.onNodeWithText("Back").performClick()
        composeRule.waitForIdle()
        composeRule.onNode(hasSetTextAction()).assertExists()

        // Going back to the end and saving: the step-1 value reaches the record.
        composeRule.onNodeWithText("Next").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Finish").performClick()
        composeRule.waitForIdle()
        val records = dataStore.list(miniAppId, "notes")
        assertEquals("wizard must save once on Finish", 1, records.size)
        assertTrue(
            "step-1 value must survive pagination and persist — got: ${records[0]}",
            records[0].toString().contains("primer"),
        )
    }

    @Test
    fun `missing screen shows an honest error`() {
        composeRule.setContent {
            MiniAppScreenHost(miniAppId, "nope", controller, executor)
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Screen not found: $miniAppId/nope", substring = true).assertExists()
    }

    @Test
    fun `plugin screen without nav controller explains what is missing`() {
        composeRule.setContent {
            MiniAppScreenHost(miniAppId, "plugin", controller, executor, navController = null)
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("NavController", substring = true).assertExists()
    }

    @Test
    fun `event subscription writes through to the record`() {
        val saved = dataStore.save(
            miniAppId,
            "notes",
            buildJsonObject {
                put("title", "Con evento")
                put("response", "")
            },
        )
        val recordId = (saved["id"] as kotlinx.serialization.json.JsonPrimitive).content
        File(tempFolder.root, "installed/$miniAppId/screens/detail-events.yaml").writeText(
            """
            type: detail
            entity: notes
            fields: [title, response]
            events:
              - plugin: sensors
                event: motion
                onEvent:
                  - {type: set, field: response, value: "${'$'}{event.light}"}
            """.trimIndent()
        )
        val flow = kotlinx.coroutines.flow.MutableSharedFlow<Map<String, Any?>>(extraBufferCapacity = 4)
        registry.registerEvent("sensors.motion", flow)

        composeRule.setContent {
            MiniAppScreenHost(miniAppId, "detail-events", controller, executor, recordId = recordId)
        }
        composeRule.waitForIdle()

        flow.tryEmit(mapOf("light" to 42))
        composeRule.waitUntil(timeoutMillis = 5_000) {
            dataStore.get(miniAppId, "notes", recordId)?.toString()?.contains("42") == true
        }

        val updated = dataStore.get(miniAppId, "notes", recordId)
        assertTrue(
            "event set must reach the record — got: $updated",
            updated?.toString()?.contains("42") == true,
        )
    }

    @Test
    fun `web screen with a non-http url shows an honest error`() {
        composeRule.setContent {
            MiniAppScreenHost(miniAppId, "web-bad", controller, executor)
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("solo admite http(s)", substring = true).assertExists()
    }

    @Test
    fun `event plugin work runs off the main thread`() {        val saved = dataStore.save(
            miniAppId,
            "notes",
            buildJsonObject {
                put("title", "Hilo")
            },
        )
        val recordId = (saved["id"] as kotlinx.serialization.json.JsonPrimitive).content
        File(tempFolder.root, "installed/$miniAppId/screens/detail-events-thread.yaml").writeText(
            """
            type: detail
            entity: notes
            fields: [title]
            events:
              - plugin: sensors
                event: motion
                onEvent:
                  - {type: call, plugin: test, action: probe}
            """.trimIndent()
        )
        val flow = kotlinx.coroutines.flow.MutableSharedFlow<Map<String, Any?>>(extraBufferCapacity = 4)
        registry.registerEvent("sensors.motion", flow)
        var pluginThread: Thread? = null
        val probing = MiniAppActionExecutor(controller) { _, _ ->
            pluginThread = Thread.currentThread()
            ActionResult.Success(emptyMap())
        }

        composeRule.setContent {
            MiniAppScreenHost(miniAppId, "detail-events-thread", controller, probing, recordId = recordId)
        }
        composeRule.waitForIdle()

        flow.tryEmit(mapOf("light" to 1))
        composeRule.waitUntil(timeoutMillis = 5_000) { pluginThread != null }

        val mainThread = android.os.Looper.getMainLooper().thread
        assertTrue(
            "plugin work must run off Main — ran on: ${pluginThread?.name}",
            pluginThread != null && pluginThread != mainThread,
        )
    }

    @Test
    fun `settings screen renders inputs and persists them (P8)`() {
        composeRule.setContent {
            MiniAppScreenHost(miniAppId, "ajustes", controller, executor)
        }
        composeRule.waitForIdle()

        // P8: previously static text without inputs or persistence.
        composeRule.onNodeWithText("Nombre").performTextInput("Ana")
        composeRule.onNodeWithText("Idioma").performTextInput("es")
        composeRule.onNodeWithText("Save").performClick()
        composeRule.waitForIdle()

        val persisted = controller.settingsValues(miniAppId)
        assertEquals("Ana", persisted["nombre"])
        assertEquals("es", persisted["idioma"])
    }
}

/** Test component: a button that emits `select` with a color. */
private object TestSwatch : PluginComponent {
    override val id = "test/swatch"
    override val propKeys = listOf("field", "selected")

    @Composable
    override fun render(props: Map<String, String>, onEvent: (event: String, value: String) -> Unit) {
        Button(onClick = { onEvent("select", "#FF0000") }) {
            Text("Rojo")
        }
    }
}
