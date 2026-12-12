package com.magec.codegen.app

import com.magec.dsl.model.AppInfo
import com.magec.dsl.model.AppSpec
import com.magec.dsl.model.Entity
import com.magec.dsl.model.Field
import com.magec.dsl.model.FieldType
import com.magec.dsl.model.Setting
import com.magec.dsl.model.SettingType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Golden tests for the real SEL rules evaluation (roadmap F1/W2): every
 * `rules:` entry must transpile to a typed Kotlin function — no comment
 * stubs — and every untranspilable expression must fail codegen loudly.
 */
class RulesGeneratorTest {

    @TempDir
    lateinit var tmp: Path

    private fun appSpec(
        rules: Map<String, String>,
        entities: Map<String, Entity> = mapOf("Expense" to expenseEntity()),
        settings: Map<String, Setting> = emptyMap(),
    ) = AppSpec(
        app = AppInfo(name = "Test", id = "com.example.test", version = "1.0.0", versionCode = 1),
        entities = entities,
        rules = rules,
        settings = settings,
    )

    private fun expenseEntity() = Entity(
        fields = mapOf(
            "amount" to Field(type = FieldType.CURRENCY, required = true),
            "category" to Field(type = FieldType.TEXT, optional = true),
            "date" to Field(type = FieldType.DATE, required = true),
        ),
    )

    /** Generates and returns Rules.kt with the version header stripped. */
    private fun generateRules(spec: AppSpec): String {
        val written = RulesGenerator().generate(spec, tmp)
        assertEquals(1, written.size, "expected exactly one generated file")
        val content = written.single().toFile().readText()
        return content.lines()
            .dropWhile { it.startsWith("//") || it.isBlank() }
            .joinToString("\n")
            .trim()
    }

    private fun generateFailure(rules: Map<String, String>, spec: AppSpec = appSpec(rules)): Throwable =
        assertThrows(IllegalStateException::class.java) {
            RulesGenerator().generate(spec, tmp)
        }

    @Test
    fun `no rules generates no file`() {
        val written = RulesGenerator().generate(appSpec(emptyMap()), tmp)
        assertTrue(written.isEmpty())
    }

    @Test
    fun `rules without entities fail loudly`() {
        val e = generateFailure(
            mapOf("r" to "amount > 0"),
            appSpec(mapOf("r" to "amount > 0"), entities = emptyMap()),
        )
        assertTrue(e.message!!.contains("require at least one entity"), e.message)
    }

    @Test
    fun `boolean rule on item fields transpiles to a typed predicate`() {
        val out = generateRules(appSpec(mapOf("expenseValid" to "amount > 0 and category != empty and date <= today")))
        assertEquals(
            """
            package com.example.test.generated.rules

            import com.example.test.generated.entity.Expense
            import java.time.LocalDate
            import kotlin.Boolean
            import kotlin.String

            public object Rules {
              public const val expenseValidExpression: String =
                  "amount > 0 and category != empty and date <= today"

              public fun expenseValid(item: Expense): Boolean = (((item.amount > 0) && (!item.category.isNullOrBlank())) && (item.date?.let { it <= LocalDate.now() } == true))
            }
            """.trimIndent(),
            out,
        )
    }

    @Test
    fun `aggregation over collection with settings transpiles with bound parameters`() {
        val out = generateRules(
            appSpec(
                rules = mapOf("overBudget" to "sum(expenses where date.month == today.month, amount) > settings.monthlyBudget"),
                settings = mapOf("monthlyBudget" to Setting(type = SettingType.CURRENCY, default = "1000")),
            ),
        )
        assertEquals(
            """
            package com.example.test.generated.rules

            import com.example.test.generated.entity.Expense
            import java.time.LocalDate
            import kotlin.Boolean
            import kotlin.Long
            import kotlin.String
            import kotlin.collections.List

            public object Rules {
              public const val overBudgetExpression: String =
                  "sum(expenses where date.month == today.month, amount) > settings.monthlyBudget"

              public fun overBudget(expenses: List<Expense>, monthlyBudget: Long): Boolean = (expenses.filter { it -> (it.date != null && (it.date.monthValue == LocalDate.now().monthValue)) }.sumOf { it.amount } > monthlyBudget)
            }
            """.trimIndent(),
            out,
        )
    }

    @Test
    fun `query rule returns a filtered list`() {
        val out = generateRules(appSpec(mapOf("recentExpenses" to "expenses where date >= today - 7 orderBy date desc limit 5")))
        assertEquals(
            """
            package com.example.test.generated.rules

            import com.example.test.generated.entity.Expense
            import java.time.LocalDate
            import kotlin.String
            import kotlin.collections.List

            public object Rules {
              public const val recentExpensesExpression: String =
                  "expenses where date >= today - 7 orderBy date desc limit 5"

              public fun recentExpenses(expenses: List<Expense>): List<Expense> = expenses.filter { it -> (it.date?.let { it >= LocalDate.now().minusDays(7) } == true) }.sortedByDescending { it.date }.take(5)
            }
            """.trimIndent(),
            out,
        )
    }

    @Test
    fun `count rule over collection returns boolean`() {
        // Regression goldens: `category == empty` inside the predicate must
        // stay a plain null check (a `!= null` guard would contradict it into
        // constant false), and `count() == 0` must not be null-guarded (Int).
        val out = generateRules(
            appSpec(
                rules = mapOf("noOrphanExpenses" to "count(expenses where category == empty) == 0"),
            ),
        )
        assertEquals(
            """
            package com.example.test.generated.rules

            import com.example.test.generated.entity.Expense
            import kotlin.Boolean
            import kotlin.String
            import kotlin.collections.List

            public object Rules {
              public const val noOrphanExpensesExpression: String =
                  "count(expenses where category == empty) == 0"

              public fun noOrphanExpenses(expenses: List<Expense>): Boolean = (expenses.filter { it -> (it.category.isNullOrBlank()) }.count() == 0)
            }
            """.trimIndent(),
            out,
        )
    }

    @Test
    fun `unknown identifier fails with actionable message`() {
        val e = generateFailure(mapOf("r" to "nonExistentField > 0"))
        assertTrue(e.message!!.contains("unknown identifier 'nonExistentField'"), e.message)
        assertTrue(e.message!!.contains("expected a field of any entity"), e.message)
    }

    @Test
    fun `state reference is rejected`() {
        val e = generateFailure(mapOf("r" to "state.isLoggedIn"))
        assertTrue(e.message!!.contains("'state' is not supported in rules"), e.message)
    }

    @Test
    fun `unknown setting is rejected with declared list`() {
        val e = generateFailure(
            mapOf("r" to "amount > settings.budget"),
            appSpec(
                rules = mapOf("r" to "amount > settings.budget"),
                settings = mapOf("monthlyBudget" to Setting(type = SettingType.CURRENCY)),
            ),
        )
        assertTrue(e.message!!.contains("unknown setting 'budget'"), e.message)
        assertTrue(e.message!!.contains("monthlyBudget"), e.message)
    }

    @Test
    fun `settings without leaf name is rejected`() {
        val e = generateFailure(
            mapOf("r" to "amount > 0"),
            appSpec(mapOf("r" to "settings > 0")),
        )
        assertTrue(e.message!!.contains("'settings' used without a setting name"), e.message)
    }

    @Test
    fun `ambiguous bare fields across entities are rejected`() {
        val entities = mapOf(
            "Expense" to expenseEntity(),
            "Invoice" to Entity(fields = mapOf("amount" to Field(type = FieldType.CURRENCY, required = true))),
        )
        val e = generateFailure(
            mapOf("r" to "amount > 0"),
            appSpec(mapOf("r" to "amount > 0"), entities = entities),
        )
        assertTrue(e.message!!.contains("cannot be resolved unambiguously"), e.message)
    }

    @Test
    fun `unparseable SEL expression fails with site and expression`() {
        val e = generateFailure(mapOf("bad" to "amount >"))
        assertTrue(e.message!!.contains("rule 'bad'"), e.message)
        assertTrue(e.message!!.contains("cannot parse SEL"), e.message)
    }
}
