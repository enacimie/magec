package com.magec.codegen.screen

import com.magec.dsl.model.Action
import com.magec.dsl.model.ActionType
import com.magec.dsl.model.AppInfo
import com.magec.dsl.model.AppSpec
import com.magec.dsl.model.Entity
import com.magec.dsl.model.Field
import com.magec.dsl.model.FieldType
import com.magec.dsl.model.Screen
import com.magec.dsl.model.ScreenType
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * `requestPermission` buttons (F5): real system dialog with
 * granted/denied branches, in detail and form, with the matching setter.
 */
class ScreenGeneratorPermissionTest {

    @TempDir
    lateinit var tempDir: Path

    private fun spec(screens: Map<String, Screen>) = AppSpec(
        app = AppInfo(name = "App", id = "com.example.app", version = "1.0.0", versionCode = 1),
        use = listOf("camera", "microphone"),
        entities = mapOf(
            "Nota" to Entity(
                fields = mapOf(
                    "title" to Field(type = FieldType.TEXT, required = true),
                    "estado" to Field(type = FieldType.TEXT, optional = true),
                )
            )
        ),
        screens = screens,
    )

    private fun permissionAction(
        permission: String = "camera",
        onSuccess: List<Action>? = listOf(
            Action(type = ActionType.SET, field = "estado", value = "concedido")
        ),
        onError: List<Action>? = listOf(
            Action(type = ActionType.SHOW_SNACKBAR, message = "Sin cámara no hay foto")
        ),
    ) = Action(
        type = ActionType.REQUEST_PERMISSION,
        label = "Permitir cámara",
        permission = permission,
        onSuccess = onSuccess,
        onError = onError,
    )

    private fun screenFile(name: String) =
        tempDir.resolve("com/example/app/generated/screen/$name").toFile().readText()

    @Test
    fun `detail emits launcher with granted and denied branches`() {
        val spec = spec(
            mapOf(
                "NotaDetail" to Screen(
                    type = ScreenType.DETAIL,
                    entity = "Nota",
                    actions = listOf(permissionAction()),
                )
            )
        )
        ScreenGenerator().generate(spec, tempDir)
        val screen = screenFile("NotaDetailScreen.kt")

        assertTrue(
            screen.contains("checkSelfPermission(context, \"android.permission.CAMERA\")"),
            "initial grant state missing — got:\n$screen",
        )
        assertTrue(
            screen.contains("ActivityResultContracts.RequestPermission()"),
            "system dialog launcher missing — got:\n$screen",
        )
        assertTrue(
            screen.contains("permissionLauncher0.launch(\"android.permission.CAMERA\")"),
            "launch call missing — got:\n$screen",
        )
        assertTrue(
            screen.contains("viewModel.setField(\"estado\", \"concedido\")"),
            "granted branch must write the field — got:\n$screen",
        )
        assertTrue(
            screen.contains("snackbarHostState.showSnackbar((\"Sin cámara no hay foto\")"),
            "denied branch must inform — got:\n$screen",
        )
        assertTrue(
            screen.contains("_action_permitir_cmara)"),
            "custom label missing — got:\n$screen",
        )
    }

    @Test
    fun `detail launcher chains resolve through the state not the conditional item`() {
        // The launcher is hoisted to the unconditional region (M12), where
        // the `item` binding of the success branch does not exist: chains
        // must read the loaded record through permissionItem (state-based).
        val spec = spec(
            mapOf(
                "NotaDetail" to Screen(
                    type = ScreenType.DETAIL,
                    entity = "Nota",
                    actions = listOf(
                        permissionAction(
                            onSuccess = listOf(
                                Action(type = ActionType.SET, field = "estado", value = "=title"),
                            ),
                        ),
                    ),
                )
            )
        )
        ScreenGenerator().generate(spec, tempDir)
        val screen = screenFile("NotaDetailScreen.kt")

        assertTrue(
            screen.contains("val permissionItem = state.item.dataOrNull()"),
            "state-based record binding missing - got:\n$screen",
        )
        assertTrue(
            screen.contains("permissionItem?.title"),
            "SEL in the hoisted chain must target permissionItem - got:\n$screen",
        )
        val launcherAt = screen.indexOf("val permissionLauncher0")
        val badRef = screen.indexOf("item.data.", 0)
        assertTrue(
            badRef == -1 || badRef > launcherAt,
            "the hoisted launcher region must not reference the conditional item binding - got:\n$screen",
        )
    }

    @Test
    fun `detail without onError informs denial by snackbar`() {
        val spec = spec(
            mapOf(
                "NotaDetail" to Screen(
                    type = ScreenType.DETAIL,
                    entity = "Nota",
                    actions = listOf(permissionAction(onSuccess = null, onError = null)),
                )
            )
        )
        ScreenGenerator().generate(spec, tempDir)
        val screen = screenFile("NotaDetailScreen.kt")

        assertTrue(
            screen.contains("Permission denied: camera"),
            "default denial snackbar missing — got:\n$screen",
        )
    }

    @Test
    fun `form writes through setFromResult`() {
        val spec = spec(
            mapOf(
                "NotaForm" to Screen(
                    type = ScreenType.FORM,
                    entity = "Nota",
                    actions = listOf(permissionAction()),
                )
            )
        )
        ScreenGenerator().generate(spec, tempDir)
        val screen = screenFile("NotaFormScreen.kt")

        assertTrue(
            screen.contains("ActivityResultContracts.RequestPermission()"),
            "launcher missing in form — got:\n$screen",
        )
        assertTrue(
            screen.contains("viewModel.setFromResult(\"estado\", \"concedido\")"),
            "granted branch must write the form field — got:\n$screen",
        )
    }

    @Test
    fun `notifications guards pre-33 devices as granted`() {
        val spec = spec(
            mapOf(
                "NotaDetail" to Screen(
                    type = ScreenType.DETAIL,
                    entity = "Nota",
                    actions = listOf(permissionAction(permission = "notifications")),
                )
            )
        )
        ScreenGenerator().generate(spec, tempDir)
        val screen = screenFile("NotaDetailScreen.kt")

        assertTrue(
            screen.contains("VERSION.SDK_INT < 33"),
            "pre-33 guard missing — got:\n$screen",
        )
    }

    @Test
    fun `default label derives from the permission`() {
        val spec = spec(
            mapOf(
                "NotaDetail" to Screen(
                    type = ScreenType.DETAIL,
                    entity = "Nota",
                    actions = listOf(
                        Action(
                            type = ActionType.REQUEST_PERMISSION,
                            permission = "microphone",
                        )
                    ),
                )
            )
        )
        ScreenGenerator().generate(spec, tempDir)
        val screen = screenFile("NotaDetailScreen.kt")

        assertTrue(
            screen.contains("_action_allow_microphone)"),
            "default label missing — got:\n$screen",
        )
    }
}
