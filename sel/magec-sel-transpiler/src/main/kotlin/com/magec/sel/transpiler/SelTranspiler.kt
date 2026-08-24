package com.magec.sel.transpiler

import com.magec.sel.grammar.ArithOp
import com.magec.sel.grammar.CompOp
import com.magec.sel.grammar.Expr
import com.magec.sel.grammar.LiteralValue
import com.magec.sel.grammar.LogicalOp
import com.magec.sel.grammar.PathSegment
import com.magec.sel.grammar.SortDir

class SelTranspiler(
    private val currentEntity: String? = null,
    private val context: SelContext = SelContext(),
    private val currencyFields: Set<String> = emptySet(),
    /**
     * Name used for element-scoped field access outside queries
     * (e.g. "item" -> `item.title`). Inside query predicates the lambda
     * parameter is always Kotlin's implicit/explicit `it`, so nested
     * expressions keep their own scope.
     */
    private val itemVar: String = "it",
    /** Field names that are nullable in generated entities; comparisons
     *  referencing them get an explicit non-null guard so Kotlin can
     *  smart-cast inside the operation. */
    private val nullableFields: Set<String> = emptySet(),
) {
    private var queryDepth = 0

    /** Root names proven non-null by an enclosing guard (`x != empty implies ...`). */
    private var nonNullScopes: Set<String> = emptySet()

    data class SelContext(
        val entityName: String? = null,
        val collections: Map<String, String> = emptyMap(),
        val isScreenSummary: Boolean = false,
        /**
         * Entity collection names (lowercase, e.g. "tasks") that must transpile
         * to a bare identifier instead of an `it.<name>` field access. Rules
         * bind these to function parameters.
         */
        val knownCollections: Set<String> = emptySet(),
        /**
         * When true, `settings.<leaf>` transpiles to a `__SETTING_LEAF__`
         * placeholder instead of `settings.<leaf>`, for callers that hoist
         * settings into parameters.
         */
        val settingsPlaceholders: Boolean = false,
    )

    fun transpile(expr: Expr): String = when (expr) {
        is Expr.Ternary -> "(${transpile(expr.condition)} ? ${transpile(expr.trueExpr)} : ${transpile(expr.falseExpr)})"
        is Expr.NullCoalesce -> "(${transpile(expr.left)} ?: ${transpile(expr.right)})"
        is Expr.Logical -> {
            val op = when (expr.operator) {
                LogicalOp.AND -> "&&"
                LogicalOp.OR -> "||"
                LogicalOp.IMPLIES -> "||" // material implication, left is negated below
            }
            if (expr.operator == LogicalOp.IMPLIES) {
                // Guard pattern `x != empty implies P(x)`: emit as
                // `(x == null) || P(x)` so Kotlin's data-flow narrows x to
                // non-null in the right operand (smart cast). A literal
                // `!(x != null) || P(x)` would defeat it.
                val guard = expr.left as? Expr.Comparison
                if (guard != null && guard.operator == CompOp.NEQ &&
                    guard.right == Expr.Literal(LiteralValue.Empty)
                ) {
                    val subject = transpile(guard.left)
                    val saved = nonNullScopes
                    nonNullScopes = saved + rootNames(guard.left)
                    try {
                        return "($subject == null || ${transpile(expr.right)})"
                    } finally {
                        nonNullScopes = saved
                    }
                }
                "(!${transpile(expr.left)} || ${transpile(expr.right)})"
            } else {
                "(${transpile(expr.left)} $op ${transpile(expr.right)})"
            }
        }
        is Expr.Not -> "!${transpile(expr.expr)}"
        is Expr.Comparison -> {
            val guarded = guardNullableComparison(expr)
            if (guarded != null) return guarded
            val op = when (expr.operator) {
                CompOp.EQ -> "=="
                CompOp.NEQ -> "!="
                CompOp.GT -> ">"
                CompOp.GTE -> ">="
                CompOp.LT -> "<"
                CompOp.LTE -> "<="
            }
            "(${transpile(expr.left)} $op ${transpile(expr.right)})"
        }
        is Expr.Binary -> transpileBinary(expr)
        is Expr.Negate -> "(-${transpile(expr.expr)})"
        is Expr.Literal -> transpileLiteral(expr.value)
        is Expr.Path -> transpilePath(expr.segments)
        is Expr.FuncCall -> transpileFuncCall(expr)
        is Expr.Query -> transpileQuery(expr)
        is Expr.Group -> "(${transpile(expr.expr)})"
    }

    /**
     * `x > today` where x is nullable becomes `((x != null) && (x > today))`
     * — same value semantics (null fails every ordering comparison) while
     * letting Kotlin narrow x for the operator call.
     */
    private fun guardNullableComparison(expr: Expr.Comparison): String? {
        val leftText = if (expr.left.hasNullableRef()) transpile(expr.left) else null
        val rightText = if (expr.right.hasNullableRef()) transpile(expr.right) else null
        val guardText = leftText ?: rightText ?: return null
        val inner = "(${transpile(expr.left)} ${opSymbol(expr.operator)} ${transpile(expr.right)})"
        return "($guardText != null && $inner)"
    }

    /** First-segment property names of a path expression (unwrap groups). */
    private fun rootNames(e: Expr): Set<String> {
        var cur = e
        while (cur is Expr.Group) cur = cur.expr
        return if (cur is Expr.Path) {
            setOfNotNull((cur.segments.firstOrNull() as? PathSegment.Property)?.name)
        } else emptySet()
    }

    private fun opSymbol(op: CompOp): String = when (op) {
        CompOp.EQ -> "=="; CompOp.NEQ -> "!="; CompOp.GT -> ">"
        CompOp.GTE -> ">="; CompOp.LT -> "<"; CompOp.LTE -> "<="
    }

    private fun Expr.hasNullableRef(): Boolean = when (this) {
        is Expr.Path -> (segments.firstOrNull() as? PathSegment.Property)?.name?.let { it in nullableFields && it !in nonNullScopes } == true
        is Expr.Group -> expr.hasNullableRef()
        is Expr.Logical -> left.hasNullableRef() || right.hasNullableRef()
        is Expr.Comparison -> left.hasNullableRef() || right.hasNullableRef()
        is Expr.Binary -> left.hasNullableRef() || right.hasNullableRef()
        is Expr.Ternary -> condition.hasNullableRef() || trueExpr.hasNullableRef() || falseExpr.hasNullableRef()
        is Expr.NullCoalesce -> left.hasNullableRef() || right.hasNullableRef()
        is Expr.Not -> expr.hasNullableRef()
        is Expr.Negate -> expr.hasNullableRef()
        is Expr.FuncCall -> args.any { it.hasNullableRef() }
        is Expr.Query -> collection.hasNullableRef() || predicate?.hasNullableRef() == true
        else -> false
    }

    private fun transpileBinary(expr: Expr.Binary): String {
        val isCurrencyMul = expr.operator == ArithOp.MUL &&
            isCurrencyRef(expr.left) && isNumericLiteral(expr.right)
        val isCurrencyDiv = expr.operator == ArithOp.DIV &&
            isCurrencyRef(expr.left) && isNumericLiteral(expr.right)
        val isDateShift = (expr.operator == ArithOp.SUB || expr.operator == ArithOp.ADD) &&
            isLocalDateExpr(expr.left) && isNumericLiteral(expr.right)

        return when {
            isCurrencyMul -> "CurrencyMath.multiply(${transpile(expr.left)}, ${transpile(expr.right)})"
            isCurrencyDiv -> "CurrencyMath.divide(${transpile(expr.left)}, ${transpile(expr.right)})"
            isDateShift -> {
                val method = if (expr.operator == ArithOp.SUB) "minusDays" else "plusDays"
                "${transpile(expr.left)}.$method(${transpile(expr.right)})"
            }
            else -> {
                val op = when (expr.operator) {
                    ArithOp.ADD -> "+"
                    ArithOp.SUB -> "-"
                    ArithOp.MUL -> "*"
                    ArithOp.DIV -> "/"
                    ArithOp.MOD -> "%"
                }
                "(${transpile(expr.left)} $op ${transpile(expr.right)})"
            }
        }
    }

    /**
     * True for expressions that evaluate to `java.time.LocalDate` in
     * generated code: `today`, and plusDays/minusDays calls on them.
     * (`now` yields Instant and intentionally does not support day arithmetic.)
     */
    private fun isLocalDateExpr(expr: Expr): Boolean = when (expr) {
        is Expr.Group -> isLocalDateExpr(expr.expr)
        is Expr.Path -> expr.segments.size == 1 &&
            (expr.segments.first() as? PathSegment.Property)?.name == "today"
        is Expr.FuncCall -> expr.name == "plusDays" || expr.name == "minusDays"
        else -> false
    }

    private fun isCurrencyRef(expr: Expr): Boolean {
        if (expr !is Expr.Path) return false
        val lastSegment = expr.segments.lastOrNull() ?: return false
        val name = when (lastSegment) {
            is PathSegment.Property -> lastSegment.name
            is PathSegment.SafeProperty -> lastSegment.name
        }
        return name in currencyFields
    }

    private fun isNumericLiteral(expr: Expr): Boolean {
        return expr is Expr.Literal && expr.value is LiteralValue.Number
    }

    private fun transpileLiteral(value: LiteralValue): String = when (value) {
        is LiteralValue.Number -> value.value.toString()
        is LiteralValue.Str -> "\"${value.value}\""
        is LiteralValue.Bool -> value.value.toString()
        is LiteralValue.Null -> "null"
        is LiteralValue.Empty -> "null"
    }

    private fun transpilePath(segments: List<PathSegment>): String {
        if (segments.isEmpty()) return ""

        val first = segments.first()
        val firstPart = when (first) {
            is PathSegment.Property -> {
                when {
                    first.name == "today" -> "LocalDate.now()"
                    first.name == "now" -> "Instant.now()"
                    first.name == "settings" -> {
                        if (context.settingsPlaceholders) {
                            val leaf = segments.getOrNull(1) as? PathSegment.Property
                                ?: throw IllegalStateException(
                                    "SEL: 'settings' used without a setting name"
                                )
                            // Placeholder mode: deeper chains are not supported.
                            return settingsPlaceholder(leaf.name)
                        }
                        "settings"
                    }
                    first.name == "state" -> "state"
                    first.name.lowercase() in context.knownCollections -> first.name
                    else -> {
                        val entityName = context.entityName ?: currentEntity
                        if (entityName != null) {
                            val scope = if (queryDepth > 0) "it" else itemVar
                            if (scope.isEmpty()) first.name else "$scope.${first.name}"
                        } else {
                            first.name
                        }
                    }
                }
            }
            is PathSegment.SafeProperty -> first.name
        }

        val rest = segments.drop(1).joinToString("") { segment ->
            when (segment) {
                is PathSegment.Property -> {
                    when (segment.name) {
                        "year" -> ".year"
                        "month" -> ".monthValue"
                        "day" -> ".dayOfMonth"
                        "dayOfWeek" -> ".dayOfWeek.value"
                        else -> ".${segment.name}"
                    }
                }
                is PathSegment.SafeProperty -> "?.${segment.name}"
            }
        }

        return firstPart + rest
    }


    /**
     * Placeholder token for a settings leaf, or an error marker when the
     * expression accesses `settings` without a leaf. Callers that enable
     * placeholder mode must replace every emitted token.
     */
    private fun settingsPlaceholder(leaf: String?): String =
        leaf?.let { "__SETTING_${it.uppercase()}__" }
            ?: throw IllegalStateException("SEL: 'settings' used without a setting name")

    private fun transpileFuncCall(func: Expr.FuncCall): String = when (func.name) {
        "sum" -> {
            if (func.args.size == 1) {
                if (func.args[0] is Expr.Query) {
                    val query = func.args[0] as Expr.Query
                    val collection = transpile(query.collection)
                    val predicate = query.predicate?.let { transpile(it) }
                    val valueExpr = "it"
                    val filterPart = predicate?.let { ".filter { $it }" } ?: ""
                    "$collection$filterPart.sumOf { $valueExpr }"
                } else {
                    val expr = transpile(func.args[0])
                    "$expr.sumOf { it }"
                }
            } else if (func.args.size == 2) {
                val collection = transpile(func.args[0])
                val valueExpr = run {
                    queryDepth++
                    try { transpile(func.args[1]) } finally { queryDepth-- }
                }
                "$collection.sumOf { $valueExpr }"
            } else {
                "0"
            }
        }
        "count" -> {
            if (func.args.isEmpty()) {
                val entityName = context.entityName ?: currentEntity ?: "items"
                "${entityName.lowercase()}s.size"
            } else {
                val expr = transpile(func.args[0])
                "$expr.count()"
            }
        }
        "avg" -> {
            val expr = transpile(func.args[0])
            "$expr.average()"
        }
        "min" -> {
            val expr = transpile(func.args[0])
            "$expr.minOrNull()"
        }
        "max" -> {
            val expr = transpile(func.args[0])
            "$expr.maxOrNull()"
        }
        "isEmpty" -> "${transpile(func.args[0])}.isEmpty()"
        "size" -> "${transpile(func.args[0])}.size"
        "plusDays" -> "${transpile(func.args[0])}.plusDays(${transpile(func.args[1])})"
        "minusDays" -> "${transpile(func.args[0])}.minusDays(${transpile(func.args[1])})"
        "upper" -> "${transpile(func.args[0])}.uppercase()"
        "lower" -> "${transpile(func.args[0])}.lowercase()"
        "contains" -> "${transpile(func.args[0])}.contains(${transpile(func.args[1])})"
        "startsWith" -> "${transpile(func.args[0])}.startsWith(${transpile(func.args[1])})"
        "endsWith" -> "${transpile(func.args[0])}.endsWith(${transpile(func.args[1])})"
        "length" -> "${transpile(func.args[0])}.length"
        "trim" -> "${transpile(func.args[0])}.trim()"
        "abs" -> "kotlin.math.abs(${transpile(func.args[0])})"
        "round" -> "kotlin.math.round(${transpile(func.args[0])})"
        "ceil" -> "kotlin.math.ceil(${transpile(func.args[0])})"
        "floor" -> "kotlin.math.floor(${transpile(func.args[0])})"
        "toString" -> "${transpile(func.args[0])}.toString()"
        "toInt" -> "${transpile(func.args[0])}.toInt()"
        "toDecimal" -> "${transpile(func.args[0])}.toDouble()"
        else -> "${func.name}(${func.args.joinToString(", ") { transpile(it) }})"
    }

    private fun transpileQuery(query: Expr.Query): String {
        val collection = transpile(query.collection)
        val predicate = query.predicate?.let {
            queryDepth++
            try { transpile(it) } finally { queryDepth-- }
        }
        val filterPart = predicate?.let { ".filter { it -> $it }" } ?: ""
        val orderPart = query.orderBy?.let {
            val dir = when (it.direction) { SortDir.ASC -> ""; SortDir.DESC -> "Descending" }
            ".sortedBy$dir { it.${it.field} }"
        } ?: ""
        val limitPart = query.limit?.let { ".take($it)" } ?: ""
        return "$collection$filterPart$orderPart$limitPart"
    }
}