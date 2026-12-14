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
 * A save or delete that navigates back must announce its outcome before the
 * form disappears. TalkBack reads the announcement from the activity view,
 * which outlives the screen; the string resources already existed but were
 * never used (Layer 4 create audit, silent save confirmation, WCAG 4.1.3).
 */
class ScreenGeneratorAnnouncementsTest {

    @TempDir
    lateinit var tempDir: Path

    private fun spec(screens: Map<String, Screen>) = AppSpec(
        app = AppInfo(name = "App", id = "com.example.app", version = "1.0.0", versionCode = 1),
        entities = mapOf(
            "Task" to Entity(fields = mapOf("title" to Field(type = FieldType.TEXT, required = true)))
        ),
        screens = screens,
    )

    private fun screenFile(name: String) =
        tempDir.resolve("com/example/app/generated/screen/$name").toFile().readText()

    @Test
    fun `form save announces before navigating back`() {
        ScreenGenerator().generate(
            spec(
                mapOf(
                    "TaskForm" to Screen(
                        type = ScreenType.FORM,
                        entity = "Task",
                        onSave = listOf(Action(type = ActionType.SAVE, validate = true)),
                    )
                )
            ),
            tempDir,
        )
        val screen = screenFile("TaskFormScreen.kt")

        assertTrue(screen.contains("val a11yView = LocalView.current"), "view handle missing — got:\n$screen")
        val effectAt = screen.indexOf("LaunchedEffect(state.saveSuccess)")
        val announceAt = screen.indexOf("a11y_item_saved", effectAt)
        val backAt = screen.indexOf("onNavigate(\"back\")", effectAt)
        assertTrue(announceAt in effectAt until backAt, "save announcement must precede back — got:\n$screen")
    }

    @Test
    fun `form delete announces before navigating back`() {
        ScreenGenerator().generate(
            spec(
                mapOf(
                    "TaskForm" to Screen(
                        type = ScreenType.FORM,
                        entity = "Task",
                        onDelete = listOf(Action(type = ActionType.DELETE)),
                    )
                )
            ),
            tempDir,
        )
        val screen = screenFile("TaskFormScreen.kt")

        val effectAt = screen.indexOf("LaunchedEffect(state.deleted)")
        val announceAt = screen.indexOf("a11y_item_deleted", effectAt)
        val backAt = screen.indexOf("onNavigate(\"back\")", effectAt)
        assertTrue(announceAt in effectAt until backAt, "delete announcement must precede back — got:\n$screen")
    }

    @Test
    fun `wizard save announces before navigating back`() {
        ScreenGenerator().generate(
            spec(
                mapOf(
                    "TaskWizard" to Screen(
                        type = ScreenType.WIZARD,
                        entity = "Task",
                        steps = mapOf("Details" to listOf("title")),
                        onSave = listOf(Action(type = ActionType.SAVE, validate = true)),
                    )
                )
            ),
            tempDir,
        )
        val screen = screenFile("TaskWizardScreen.kt")

        val effectAt = screen.indexOf("LaunchedEffect(state.saveSuccess)")
        val announceAt = screen.indexOf("a11y_item_saved", effectAt)
        val backAt = screen.indexOf("onNavigate(\"back\")", effectAt)
        assertTrue(announceAt in effectAt until backAt, "wizard save announcement must precede back — got:\n$screen")
    }

    @Test
    fun `detail delete announces before navigating back`() {
        ScreenGenerator().generate(
            spec(
                mapOf(
                    "TaskDetail" to Screen(type = ScreenType.DETAIL, entity = "Task"),
                    "TaskList" to Screen(type = ScreenType.LIST, entity = "Task"),
                )
            ),
            tempDir,
        )
        val screen = screenFile("TaskDetailScreen.kt")

        assertTrue(screen.contains("val a11yView = LocalView.current"), "view handle missing — got:\n$screen")
        val effectAt = screen.indexOf("LaunchedEffect(state.deleted)")
        val announceAt = screen.indexOf("a11y_item_deleted", effectAt)
        val backAt = screen.indexOf("onNavigate(\"back\")", effectAt)
        assertTrue(announceAt in effectAt until backAt, "detail delete announcement must precede back — got:\n$screen")
    }
}
