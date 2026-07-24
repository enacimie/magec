package com.simploid.sel.transpiler

import com.simploid.sel.grammar.ArithOp
import com.simploid.sel.grammar.CompOp
import com.simploid.sel.grammar.Expr
import com.simploid.sel.grammar.LiteralValue
import com.simploid.sel.grammar.LogicalOp
import com.simploid.sel.grammar.PathSegment
import com.simploid.sel.grammar.SortDir

class SelTranspiler(
    private val currentEntity: String? = null,
    private val context: SelContext = SelContext(),
    private val currencyFields: Set<String> = emptySet(),
) {

    data class SelContext(
        val entityName: String? = null,
        val collections: Map<String, String> = emptyMap(),
        val isScreenSummary: Boolean = false,
    )

    fun transpile(expr: Expr): String = when (expr) {
        is Expr.Ternary -> "(${transpile(expr.condition)} ? ${transpile(expr.trueExpr)} : ${transpile(expr.falseExpr)})"
        is Expr.NullCoalesce -> "(${transpile(expr.left)} ?: ${transpile(expr.right)})"
        is Expr.Logical -> {
            val op = when (expr.operator) {
                LogicalOp.AND -> "&&"
                LogicalOp.OR -> "||"
            }
            "(${transpile(expr.left)} $op ${transpile(expr.right)})"
        }
        is Expr.Not -> "!${transpile(expr.expr)}"
        is Expr.Comparison -> {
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

    private fun transpileBinary(expr: Expr.Binary): String {
        val isCurrencyMul = expr.operator == ArithOp.MUL &&
            isCurrencyRef(expr.left) && isNumericLiteral(expr.right)
        val isCurrencyDiv = expr.operator == ArithOp.DIV &&
            isCurrencyRef(expr.left) && isNumericLiteral(expr.right)

        return when {
            isCurrencyMul -> "CurrencyMath.multiply(${transpile(expr.left)}, ${transpile(expr.right)})"
            isCurrencyDiv -> "CurrencyMath.divide(${transpile(expr.left)}, ${transpile(expr.right)})"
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
                when (first.name) {
                    "today" -> "LocalDate.now()"
                    "now" -> "Instant.now()"
                    "settings" -> "settings"
                    "state" -> "state"
                    else -> {
                        val entityName = context.entityName ?: currentEntity
                        if (entityName != null) {
                            "it.${first.name}"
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
                val valueExpr = transpile(func.args[1])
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
        val predicate = query.predicate?.let { transpile(it) }
        val filterPart = predicate?.let { ".filter { it -> $it }" } ?: ""
        val orderPart = query.orderBy?.let {
            val dir = when (it.direction) { SortDir.ASC -> ""; SortDir.DESC -> "Descending" }
            ".sortedBy$dir { it.${it.field} }"
        } ?: ""
        val limitPart = query.limit?.let { ".take($it)" } ?: ""
        return "$collection$filterPart$orderPart$limitPart"
    }
}