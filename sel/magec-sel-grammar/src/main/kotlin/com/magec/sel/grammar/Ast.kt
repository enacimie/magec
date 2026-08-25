package com.magec.sel.grammar

sealed class Expr {
    data class Ternary(val condition: Expr, val trueExpr: Expr, val falseExpr: Expr) : Expr()
    data class NullCoalesce(val left: Expr, val right: Expr) : Expr()
    data class Logical(val left: Expr, val operator: LogicalOp, val right: Expr) : Expr()
    data class Not(val expr: Expr) : Expr()
    data class Comparison(val left: Expr, val operator: CompOp, val right: Expr) : Expr()
    data class Binary(val left: Expr, val operator: ArithOp, val right: Expr) : Expr()
    data class Negate(val expr: Expr) : Expr()
    data class Path(val segments: List<PathSegment>) : Expr()
    data class FuncCall(val name: String, val args: List<Expr>) : Expr()
    data class Query(val collection: Expr, val predicate: Expr?, val orderBy: OrderBy?, val limit: Int?) : Expr()

    data class Literal(val value: LiteralValue) : Expr()
    data class Group(val expr: Expr) : Expr()
}

sealed class PathSegment {
    data class Property(val name: String) : PathSegment()
    data class SafeProperty(val name: String) : PathSegment()
}

sealed class LiteralValue {
    data class Number(val value: kotlinx.serialization.json.JsonElement) : LiteralValue()
    data class Str(val value: String) : LiteralValue()
    data class Bool(val value: Boolean) : LiteralValue()
    object Null : LiteralValue()
    object Empty : LiteralValue()
}

enum class LogicalOp { AND, OR, IMPLIES }
enum class CompOp { EQ, NEQ, GT, GTE, LT, LTE }
enum class ArithOp { ADD, SUB, MUL, DIV, MOD }

data class OrderBy(val field: String, val direction: SortDir = SortDir.ASC)
enum class SortDir { ASC, DESC }