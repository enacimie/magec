package com.magec.sel.transpiler

import com.magec.sel.parser.SelParser
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class SelTranspilerTest {

    private fun transpile(input: String, entityName: String? = null, currencyFields: Set<String> = emptySet()): String {
        val expr = SelParser(input).parse()
        val context = SelTranspiler.SelContext(entityName = entityName)
        return SelTranspiler(currentEntity = entityName, context = context, currencyFields = currencyFields).transpile(expr)
    }

    @Test
    fun `transpiles simple comparison`() {
        val result = transpile("amount > 0", "Expense")
        assertEquals("(it.amount > 0)", result)
    }

    @Test
    fun `transpiles equality with string`() {
        val result = transpile("category == \"Food\"", "Expense")
        assertEquals("(it.category == \"Food\")", result)
    }

    @Test
    fun `transpiles logical and`() {
        val result = transpile("amount > 0 and category != empty", "Expense")
        assertEquals("((it.amount > 0) && (it.category != null))", result)
    }

    @Test
    fun `transpiles arithmetic multiplication`() {
        val result = transpile("amount * 1.21", "Expense")
        assertEquals("(it.amount * 1.21)", result)
    }

    @Test
    fun `transpiles currency multiplication with CurrencyMath`() {
        val result = transpile("amount * 1.21", "Expense", currencyFields = setOf("amount"))
        assertEquals("CurrencyMath.multiply(it.amount, 1.21)", result)
    }

    @Test
    fun `transpiles currency division with CurrencyMath`() {
        val result = transpile("amount / 2.0", "Expense", currencyFields = setOf("amount"))
        assertEquals("CurrencyMath.divide(it.amount, 2.0)", result)
    }

    @Test
    fun `transpiles non-currency multiplication normally`() {
        val result = transpile("quantity * 2.0", "Expense", currencyFields = setOf("amount"))
        assertEquals("(it.quantity * 2.0)", result)
    }

    @Test
    fun `transpiles date subtraction`() {
        val result = transpile("today - 7")
        assertEquals("LocalDate.now().minusDays(7)", result)
    }

    @Test
    fun `transpiles date property access`() {
        val result = transpile("date.month", "Expense")
        assertEquals("it.date.monthValue", result)
    }

    @Test
    fun `transpiles today builtin`() {
        val result = transpile("today")
        assertEquals("LocalDate.now()", result)
    }

    @Test
    fun `transpiles now builtin`() {
        val result = transpile("now")
        assertEquals("Instant.now()", result)
    }

    @Test
    fun `transpiles ternary`() {
        val result = transpile("item.id != null ? \"Edit\" : \"New\"", "Expense")
        assertEquals("(if ((it.id != null)) \"Edit\" else \"New\")", result)
    }

    @Test
    fun `transpiles null coalesce`() {
        val result = transpile("name ?? \"Unknown\"", "Expense")
        assertEquals("(it.name ?: \"Unknown\")", result)
    }

    @Test
    fun `transpiles count without args`() {
        val result = transpile("count()", "Expense")
        assertEquals("expenses.size", result)
    }

    @Test
    fun `transpiles sum with collection`() {
        val result = transpile("sum(amount)", "Expense")
        assertEquals("it.amount.sumOf { it }", result)
    }

    @Test
    fun `transpiles query with filter`() {
        val result = transpile("expenses where category == \"Food\"", "Expense")
        assertEquals("it.expenses.filter { it -> (it.category == \"Food\") }", result)
    }

    @Test
    fun `transpiles query with orderBy desc`() {
        val result = transpile("expenses where date >= today - 7 orderBy date desc limit 5", "Expense")
        assertEquals(
            "it.expenses.filter { it -> (it.date >= LocalDate.now().minusDays(7)) }.sortedByDescending { it.date }.take(5)",
            result
        )
    }

    @Test
    fun `transpiles implies as material implication`() {
        val result = transpile("deadline != empty implies deadline >= today", "Project")
        assertEquals(
            "(it.deadline == null || (it.deadline >= LocalDate.now()))",
            result
        )
    }

    @Test
    fun `date shift widens field offsets to Long`() {
        // Round-2 authoring trial: `today + interval` (Int field) fell into
        // the generic + branch and emitted LocalDate + Int, which does not
        // compile; explicit plusDays(today, interval) missed the widening
        // too. LocalDate.plusDays takes a Long and Kotlin widens only
        // numeric literals.
        assertEquals(
            "LocalDate.now().plusDays((it.interval).toLong())",
            transpile("today + interval", "Expense"),
        )
        assertEquals(
            "LocalDate.now().minusDays((it.interval).toLong())",
            transpile("today - interval", "Expense"),
        )
        assertEquals(
            "it.date.plusDays((it.interval).toLong())",
            transpile("plusDays(date, interval)", "Expense"),
        )
        // literals keep their clean form (the expected type widens them)
        assertEquals("LocalDate.now().plusDays(7)", transpile("today + 7", "Expense"))
    }

    @Test
    fun `guarded ordering binds the unwrapped value to a named parameter`() {
        // Round-2 E2E fixture: `due < today + intervalo` put a field
        // reference on the right of a nullable-guarded comparison. If the
        // guard reused `it`, `it.intervalo` would resolve to the LocalDate
        // and not to the element, so the guard must use a named parameter.
        assertEquals(
            "(item.due?.let { lv -> lv < LocalDate.now().plusDays((item.intervalo).toLong()) } == true)",
            transpileNullable("due < today + intervalo", setOf("due")),
        )
    }

    @Test
    fun `date shift supports plus and minus`() {
        assertEquals(
            "LocalDate.now().plusDays(7)",
            transpile("today + 7", "Expense")
        )
        assertEquals(
            "LocalDate.now().minusDays(1)",
            transpile("today - 1", "Expense")
        )
    }

    @Test
    fun `known collections transpile to bare identifiers`() {
        val expr = SelParser("tasks where project == empty").parse()
        val context = SelTranspiler.SelContext(
            entityName = "Task",
            knownCollections = setOf("tasks"),
        )
        val result = SelTranspiler(currentEntity = "Task", context = context).transpile(expr)
        assertEquals("tasks.filter { it -> (it.project == null) }", result)
    }

    @Test
    fun `query predicates keep it scope with custom itemVar`() {
        val expr = SelParser("count(tasks where project == empty) == 0").parse()
        val context = SelTranspiler.SelContext(
            entityName = "Task",
            knownCollections = setOf("tasks"),
        )
        val result = SelTranspiler(currentEntity = "Task", context = context, itemVar = "item").transpile(expr)
        assertEquals("(tasks.filter { it -> (it.project == null) }.count() == 0)", result)
    }

    @Test
    fun `settings placeholders replace leaves`() {
        val expr = SelParser("settings.monthlyBudget > 0").parse()
        val context = SelTranspiler.SelContext(entityName = "Expense", settingsPlaceholders = true)
        val result = SelTranspiler(currentEntity = "Expense", context = context, itemVar = "item").transpile(expr)
        assertEquals("(__SETTING_MONTHLYBUDGET__ > 0)", result)
    }

    @Test
    fun `transpiles not expression`() {
        val result = transpile("not isEmpty", "Expense")
        assertEquals("!it.isEmpty", result)
    }

    @Test
    fun `transpiles settings access`() {
        val result = transpile("settings.monthlyBudget")
        assertEquals("settings.monthlyBudget", result)
    }

    @Test
    fun `transpiles safe navigation`() {
        val result = transpile("item?.name", "Expense")
        assertEquals("it?.name", result)
    }

    @Test
    fun `transpiles grouped expression`() {
        val result = transpile("(amount + tax) * rate", "Expense")
        assertEquals("(((it.amount + it.tax)) * it.rate)", result)
    }

    // ---------------------------------------------------- nullable guards

    private fun transpileNullable(input: String, nullableFields: Set<String>): String {
        val expr = SelParser(input).parse()
        val context = SelTranspiler.SelContext(
            entityName = "Task",
            knownCollections = setOf("tasks"),
        )
        return SelTranspiler(
            currentEntity = "Task",
            context = context,
            itemVar = "item",
            nullableFields = nullableFields,
        ).transpile(expr)
    }

    private fun transpileStrings(
        input: String,
        stringFields: Set<String>,
        nullableFields: Set<String> = emptySet(),
    ): String {
        val expr = SelParser(input).parse()
        val context = SelTranspiler.SelContext(entityName = "Task")
        return SelTranspiler(
            currentEntity = "Task",
            context = context,
            itemVar = "item",
            nullableFields = nullableFields,
            stringFields = stringFields,
        ).transpile(expr)
    }

    @Test
    fun `empty on non-null string means blank, not null`() {
        // A non-null String is never null; the old null check made
        // `title != empty` always true (forms always said "Edit Task").
        assertEquals(
            "(item.title.isNotBlank())",
            transpileStrings("title != empty", setOf("title")),
        )
        assertEquals(
            "(item.title.isBlank())",
            transpileStrings("title == empty", setOf("title")),
        )
    }

    @Test
    fun `empty on nullable string checks null or blank`() {
        assertEquals(
            "(!item.title.isNullOrBlank())",
            transpileStrings("title != empty", setOf("title"), setOf("title")),
        )
        assertEquals(
            "(item.title.isNullOrBlank())",
            transpileStrings("title == empty", setOf("title"), setOf("title")),
        )
    }

    @Test
    fun `ordering on nullable field gets non-null guard`() {
        assertEquals(
            "(item.dueDate?.let { lv -> lv < LocalDate.now() } == true)",
            transpileNullable("dueDate < today", setOf("dueDate")),
        )
    }

    @Test
    fun `equality against empty is never guarded`() {
        // Regression: `x != null && (x == null)` made count(where x == empty)
        // rules vacuously true.
        assertEquals(
            "(item.project == null)",
            transpileNullable("project == empty", setOf("project")),
        )
        assertEquals(
            "(item.project != null)",
            transpileNullable("project != empty", setOf("project")),
        )
    }

    @Test
    fun `bare equality on nullable field needs no guard`() {
        assertEquals(
            "(item.status != \"Done\")",
            transpileNullable("status != \"Done\"", setOf("status")),
        )
    }

    @Test
    fun `member deref of nullable field guards equality too`() {
        assertEquals(
            "(item.dueDate != null && (item.dueDate.monthValue == 6))",
            transpileNullable("dueDate.month == 6", setOf("dueDate")),
        )
    }

    @Test
    fun `count over query with nullable predicate is not guarded`() {
        // Regression: guard text was extracted from the aggregate operand,
        // emitting `filter{}.count() != null` (Int, never null).
        assertEquals(
            "(tasks.filter { it -> (it.project == null) }.count() == 0)",
            transpileNullable("count(tasks where project == empty) == 0", setOf("project")),
        )
        assertEquals(
            "(tasks.filter { it -> (it.dueDate?.let { lv -> lv < LocalDate.now() } == true) }.count() > 0)",
            transpileNullable("count(tasks where dueDate < today) > 0", setOf("dueDate")),
        )
    }

    @Test
    fun `arithmetic on nullable field guards ordering`() {
        assertEquals(
            "(item.hours != null && ((item.hours + 1) > 3))",
            transpileNullable("hours + 1 > 3", setOf("hours")),
        )
    }

    @Test
    fun `explicit item root resolves to the bound scope`() {
        assertEquals(
            "(item.id != null)",
            transpileWithItemVar("item.id != null", "Task", "item"),
        )
        assertEquals(
            "(state.form?.entity.title != null)",
            transpileWithItemVar("item.title != null", "Task", "state.form?.entity"),
        )
    }

    @Test
    fun `bare item keeps field access`() {
        // An entity may literally have a field called "item".
        assertEquals("(it.item != null)", transpile("item != null", "Task"))
    }

    private fun transpileWithItemVar(input: String, entityName: String?, itemVar: String): String {
        val expr = SelParser(input).parse()
        val context = SelTranspiler.SelContext(entityName = entityName)
        return SelTranspiler(currentEntity = entityName, context = context, itemVar = itemVar).transpile(expr)
    }
}