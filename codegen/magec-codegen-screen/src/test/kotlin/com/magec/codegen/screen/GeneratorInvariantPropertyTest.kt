package com.magec.codegen.screen

import com.magec.dsl.model.Action
import com.magec.dsl.model.ActionType
import com.magec.dsl.model.AppInfo
import com.magec.dsl.model.AppSpec
import com.magec.dsl.model.Entity
import com.magec.dsl.model.Field
import com.magec.dsl.model.FieldRef
import com.magec.dsl.model.FieldType
import com.magec.dsl.model.FilterConfig
import com.magec.dsl.model.FilterType
import com.magec.dsl.model.Screen
import com.magec.dsl.model.ScreenType
import com.magec.dsl.model.Widget
import com.magec.dsl.model.WidgetKind
import com.magec.dsl.model.WidgetType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import kotlin.random.Random

/**
 * Property-style invariant test over the generator itself (review M2: "nothing
 * formally verifies the generator, only its templates"). A seeded random
 * generator produces many small specifications; for every one of them the
 * emitted Kotlin must carry the accessibility bindings unconditionally. This is
 * not a soundness proof, but it turns the invariant from "the template contains
 * it" into "the template produces it for inputs nobody wrote a test against".
 *
 * Invariants asserted on the emitted sources:
 *  1. every filled Button, FloatingActionButton and FilterChip binds the verified
 *     palette (MagecDefaults), so no component falls back to the Material 3
 *     tonal container, which is outside the contrast guarantee;
 *  2. no generated screen carries a color literal: every color flows from the
 *     theme, which is what makes the contrast guarantee transferable;
 *  3. every Text() with words goes through string resources.
 */
class GeneratorInvariantPropertyTest {

    @TempDir
    lateinit var tempDir: Path

    private val types = listOf(
        FieldType.TEXT, FieldType.LONG_TEXT, FieldType.INT, FieldType.DECIMAL,
        FieldType.CURRENCY, FieldType.BOOLEAN, FieldType.DATE, FieldType.ENUM,
    )

    private fun randomSpec(seed: Long): AppSpec {
        val rnd = Random(seed)
        val fields = (1..rnd.nextInt(1, 6)).associate { i ->
            val type = types[rnd.nextInt(types.size)]
            "f${i}_${type.name.lowercase()}" to Field(
                type = type,
                required = rnd.nextBoolean(),
                optional = rnd.nextBoolean(),
                values = if (type == FieldType.ENUM) listOf("Alpha", "Beta") else null,
            )
        } + mapOf("status" to Field(type = FieldType.ENUM, values = listOf("New", "Done")))
        val numeric = fields.filterValues {
            it.type in setOf(FieldType.INT, FieldType.DECIMAL, FieldType.CURRENCY)
        }.keys.toList()
        val refs = fields.keys.map { FieldRef.Field(it) }
        return AppSpec(
            app = AppInfo(name = "Prop", id = "com.example.prop", version = "1.0.0", versionCode = 1),
            entities = mapOf("Item" to Entity(label = "Item", fields = fields)),
            screens = mapOf(
                "ItemList" to Screen(
                    type = ScreenType.LIST,
                    entity = "Item",
                    filter = listOf(
                        FilterConfig("status", FilterType.CHIPS),
                        FilterConfig("done", FilterType.TOGGLE),
                    ),
                    actions = listOf(Action(type = ActionType.NAVIGATE, route = "ItemForm", icon = "add")),
                ),
                "ItemDetail" to Screen(
                    type = ScreenType.DETAIL,
                    entity = "Item",
                    fields = refs,
                    actions = listOf(
                        Action(type = ActionType.NAVIGATE, route = "ItemForm", label = "Edit"),
                        Action(type = ActionType.DELETE, label = "Delete", confirm = "Sure?"),
                    ),
                ),
                "ItemForm" to Screen(
                    type = ScreenType.FORM,
                    entity = "Item",
                    fields = refs,
                    onSave = listOf(Action(type = ActionType.SAVE), Action(type = ActionType.BACK)),
                ),
                "ItemWizard" to Screen(
                    type = ScreenType.WIZARD,
                    entity = "Item",
                    fields = refs,
                    steps = mapOf("One" to refs.take(1).map { (it as FieldRef.Field).name },
                        "Two" to refs.drop(1).map { (it as FieldRef.Field).name }),
                    onSave = listOf(Action(type = ActionType.SAVE), Action(type = ActionType.BACK)),
                ),
                "Stats" to Screen(
                    type = ScreenType.DASHBOARD,
                    widgets = listOf(
                        Widget(type = WidgetType.STAT, entity = "Item", label = "Total", expression = "count(items)"),
                        Widget(
                            type = WidgetType.CHART,
                            kind = WidgetKind.PIE,
                            entity = "Item",
                            groupBy = "status",
                            value = numeric.firstOrNull(),
                        ),
                    ),
                ),
            ),
        )
    }

    private fun sources(): List<Pair<String, String>> =
        java.nio.file.Files.walk(tempDir).use { stream ->
            stream.filter { java.nio.file.Files.isRegularFile(it) && it.toString().endsWith(".kt") }
                .map { tempDir.relativize(it).toString() to java.nio.file.Files.readString(it) }
                .toList()
        }

    private fun clear() {
        java.nio.file.Files.walk(tempDir).use { stream ->
            stream.sorted(Comparator.reverseOrder())
                .forEach { if (it != tempDir) java.nio.file.Files.deleteIfExists(it) }
        }
    }

    @Test
    fun `randomly generated specs keep the palette and label bindings`() {
        var seenButtons = 0
        var seenChips = 0
        for (seed in 1L..40L) {
            clear()
            ScreenGenerator().generate(randomSpec(seed), tempDir)
            val generated = sources()
            assertTrue(generated.isNotEmpty(), "seed $seed emitted no Kotlin")
            for ((path, src) in generated) {
                val buttons = Regex("""\n\s*Button\(""").findAll(src).count()
                seenButtons += buttons
                val bound = Regex("""colors = MagecDefaults\.buttonColors\(\)""").findAll(src).count()
                assertTrue(
                    bound >= buttons,
                    "seed $seed: $buttons filled buttons but $bound palette bindings in $path",
                )

                val fabs = Regex("""FloatingActionButton\(""").findAll(src).count()
                assertEquals(
                    fabs * 2,
                    Regex("""MagecDefaults\.fab(Container|Content)Color\(\)""").findAll(src).count(),
                    "seed $seed: FAB without palette binding in $path",
                )

                val chips = Regex("""FilterChip\(""").findAll(src).count()
                seenChips += chips
                assertEquals(
                    chips,
                    Regex("""colors = MagecDefaults\.filterChipColors\(\)""").findAll(src).count(),
                    "seed $seed: FilterChip without palette binding in $path",
                )

                if (path.contains("/screen/")) {
                    // Every color in a generated screen flows from the theme, so
                    // the contrast guarantee applies to it; a literal here would
                    // bypass the palette entirely.
                    assertFalse(
                        src.contains("Color(0x"),
                        "seed $seed: hardcoded color literal in $path",
                    )
                }

                Regex("""Text\(\s*"([^"]+)"""").findAll(src).forEach { m ->
                    // Interpolations and symbols are data, not UI prose: strip
                    // them and flag only what is left in letters.
                    val prose = m.groupValues[1]
                        .replace(Regex("""\$\{?[A-Za-z_][A-Za-z0-9_]*}?"""), "")
                        .filter { it.isLetter() }
                    assertFalse(
                        prose.isNotEmpty(),
                        "seed $seed: hardcoded UI text in $path: ${m.groupValues[1]}",
                    )
                }
            }
        }
        // the sweep must actually have exercised the bindings it asserts
        assertTrue(seenButtons > 40, "only $seenButtons buttons generated across 40 specs")
        assertTrue(seenChips > 0, "no FilterChip generated: chip binding coverage untested")
    }
}
