package com.magec.codegen.screen

import com.magec.dsl.model.AppInfo
import com.magec.dsl.model.AppSpec
import com.magec.dsl.model.Entity
import com.magec.dsl.model.Field
import com.magec.dsl.model.FieldRef
import com.magec.dsl.model.FieldType
import com.magec.dsl.model.Screen
import com.magec.dsl.model.ScreenType
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Detail: refreshes itself when returning from editing (Room Flow) and shows the
 * etiquetas de relation/relationList en vez de ids (toolcheck, 2026-12-12).
 */
class ScreenGeneratorDetailRelationsTest {

    @TempDir
    lateinit var tempDir: Path

    private fun spec(): AppSpec = AppSpec(
        app = AppInfo(name = "App", id = "com.example.app", version = "1.0.0", versionCode = 1),
        entities = mapOf(
            "Project" to Entity(fields = mapOf("name" to Field(type = FieldType.TEXT, required = true))),
            "Task" to Entity(
                fields = mapOf(
                    "title" to Field(type = FieldType.TEXT, required = true),
                    "project" to Field(type = FieldType.RELATION, relationTo = "Project", optional = true),
                    "tags" to Field(type = FieldType.RELATION_LIST, relationTo = "Project", required = true),
                )
            ),
        ),
        screens = mapOf(
            "TaskDetail" to Screen(
                type = ScreenType.DETAIL,
                entity = "Task",
                label = "title",
                fields = listOf(FieldRef.Field("title"), FieldRef.Field("project"), FieldRef.Field("tags")),
            ),
        ),
    )

    private fun file(name: String) =
        tempDir.resolve("com/example/app/generated/screen/$name").toFile().readText()

    @Test
    fun `detail label renders the field value in the app bar`() {
        ScreenGenerator().generate(spec(), tempDir)
        val screen = file("TaskDetailScreen.kt")

        assertTrue(
            screen.contains("val detailTitle = when (val current = state.item) {"),
            "detail title must be computed from the record — got:\n$screen",
        )
        assertTrue(
            screen.contains(
                "is AsyncValue.Success -> current.data.title?.toString()?.takeIf { it.isNotBlank() } ?: " +
                    "stringResource(R.string.screen_task_detail_title)",
            ),
            "detail title must use the label field value — got:\n$screen",
        )
        assertTrue(screen.contains("Text(detailTitle)"), "app bar must render the computed title — got:\n$screen")
    }

    @Test
    fun `detail loads the record as a live collection`() {
        ScreenGenerator().generate(spec(), tempDir)
        val viewModel = file("TaskDetailViewModel.kt")

        assertTrue(
            viewModel.contains("repository.getAll().collect { items ->"),
            "detail must observe Room, not a one-shot getById — got:\n$viewModel",
        )
        assertTrue(
            viewModel.contains("val item = items.firstOrNull { it.id == id }"),
            "detail must pick its record from the observed list — got:\n$viewModel",
        )
        assertFalse(viewModel.contains("repository.getById(id)"), "one-shot load must be gone — got:\n$viewModel")
    }

    @Test
    fun `detail resolves relation labels and loads their options`() {
        ScreenGenerator().generate(spec(), tempDir)
        val viewModel = file("TaskDetailViewModel.kt")
        val uiState = file("TaskDetailUiState.kt")
        val screen = file("TaskDetailScreen.kt")

        assertTrue(
            viewModel.contains("projectRepo: ProjectRepository"),
            "single relation repo missing — got:\n$viewModel",
        )
        assertTrue(
            viewModel.contains("tagsRepo: ProjectRepository"),
            "relationList repo missing — got:\n$viewModel",
        )
        assertTrue(viewModel.contains("loadRelationOptions()"), "loadItem must start option loading — got:\n$viewModel")
        assertTrue(
            uiState.contains("relationOptions_project: List<RelationOption> = emptyList()"),
            "project options missing from the UiState — got:\n$uiState",
        )
        assertTrue(
            uiState.contains("relationOptions_tags: List<RelationOption> = emptyList()"),
            "tags options missing from the UiState — got:\n$uiState",
        )
        assertTrue(
            screen.contains("state.relationOptions_project.firstOrNull { it.id == id }?.label ?: id"),
            "single relation must render its label — got:\n$screen",
        )
        assertTrue(
            screen.contains("state.relationOptions_tags.firstOrNull { it.id == id }?.label ?: id"),
            "relationList must render labels — got:\n$screen",
        )
    }
}
