package com.magec.sel.parser

import com.magec.sel.grammar.ArithOp
import com.magec.sel.grammar.CompOp
import com.magec.sel.grammar.Expr
import com.magec.sel.grammar.LiteralValue
import com.magec.sel.grammar.LogicalOp
import com.magec.sel.grammar.PathSegment
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SelParserTest {

    private fun parse(input: String): Expr = SelParser(input).parse()

    @Test
    fun `parses simple path`() {
        val expr = parse("amount")
        assertTrue(expr is Expr.Path)
        val path = expr as Expr.Path
        assertEquals(1, path.segments.size)
        assertEquals("amount", (path.segments[0] as PathSegment.Property).name)
    }

    @Test
    fun `parses dotted path`() {
        val expr = parse("date.month")
        assertTrue(expr is Expr.Path)
        val path = expr as Expr.Path
        assertEquals(2, path.segments.size)
    }

    @Test
    fun `parses safe navigation`() {
        val expr = parse("item?.name")
        assertTrue(expr is Expr.Path)
        val path = expr as Expr.Path
        assertEquals(2, path.segments.size)
        assertTrue(path.segments[1] is PathSegment.SafeProperty)
    }

    @Test
    fun `parses comparison`() {
        val expr = parse("amount > 0")
        assertTrue(expr is Expr.Comparison)
        val comp = expr as Expr.Comparison
        assertEquals(CompOp.GT, comp.operator)
    }

    @Test
    fun `parses equality`() {
        val expr = parse("category == \"Food\"")
        assertTrue(expr is Expr.Comparison)
        val comp = expr as Expr.Comparison
        assertEquals(CompOp.EQ, comp.operator)
    }

    @Test
    fun `parses gte operator`() {
        val expr = parse("amount >= 100")
        assertTrue(expr is Expr.Comparison)
        val comp = expr as Expr.Comparison
        assertEquals(CompOp.GTE, comp.operator)
    }

    @Test
    fun `parses logical and`() {
        val expr = parse("amount > 0 and category != empty")
        assertTrue(expr is Expr.Logical)
        val logical = expr as Expr.Logical
        assertEquals(LogicalOp.AND, logical.operator)
    }

    @Test
    fun `parses logical or`() {
        val expr = parse("a == 1 or b == 2")
        assertTrue(expr is Expr.Logical)
        val logical = expr as Expr.Logical
        assertEquals(LogicalOp.OR, logical.operator)
    }

    @Test
    fun `parses arithmetic`() {
        val expr = parse("amount * 1.21")
        assertTrue(expr is Expr.Binary)
        val binary = expr as Expr.Binary
        assertEquals(ArithOp.MUL, binary.operator)
    }

    @Test
    fun `parses date arithmetic`() {
        val expr = parse("today - 7")
        assertTrue(expr is Expr.Binary)
        val binary = expr as Expr.Binary
        assertEquals(ArithOp.SUB, binary.operator)
    }

    @Test
    fun `parses ternary`() {
        val expr = parse("item.id != null ? \"Edit\" : \"New\"")
        assertTrue(expr is Expr.Ternary)
    }

    @Test
    fun `parses null coalesce`() {
        val expr = parse("name ?? \"Unknown\"")
        assertTrue(expr is Expr.NullCoalesce)
    }

    @Test
    fun `parses function call`() {
        val expr = parse("count()")
        assertTrue(expr is Expr.FuncCall)
        val func = expr as Expr.FuncCall
        assertEquals("count", func.name)
        assertTrue(func.args.isEmpty())
    }

    @Test
    fun `parses function with args`() {
        val expr = parse("sum(amount)")
        assertTrue(expr is Expr.FuncCall)
        val func = expr as Expr.FuncCall
        assertEquals("sum", func.name)
        assertEquals(1, func.args.size)
    }

    @Test
    fun `parses query expression`() {
        val expr = parse("expenses where date.month == today.month")
        assertTrue(expr is Expr.Query)
        val query = expr as Expr.Query
        assertTrue(query.collection is Expr.Path)
        assertTrue(query.predicate is Expr.Comparison)
    }

    @Test
    fun `parses query with orderBy and limit`() {
        val expr = parse("expenses where date >= today - 7 orderBy date desc limit 5")
        assertTrue(expr is Expr.Query)
        val query = expr as Expr.Query
        assertEquals("date", query.orderBy?.field)
        assertEquals(5, query.limit)
    }

    @Test
    fun `parses not expression`() {
        val expr = parse("not isEmpty")
        assertTrue(expr is Expr.Not)
    }

    @Test
    fun `parses boolean literals`() {
        val trueExpr = parse("true")
        assertTrue(trueExpr is Expr.Literal)
        assertEquals(LiteralValue.Bool(true), (trueExpr as Expr.Literal).value)

        val falseExpr = parse("false")
        assertTrue(falseExpr is Expr.Literal)
        assertEquals(LiteralValue.Bool(false), (falseExpr as Expr.Literal).value)
    }

    @Test
    fun `parses null literal`() {
        val expr = parse("null")
        assertTrue(expr is Expr.Literal)
        assertEquals(LiteralValue.Null, (expr as Expr.Literal).value)
    }

    @Test
    fun `parses empty literal`() {
        val expr = parse("empty")
        assertTrue(expr is Expr.Literal)
        assertEquals(LiteralValue.Empty, (expr as Expr.Literal).value)
    }

    @Test
    fun `parses string literal`() {
        val expr = parse("\"hello world\"")
        assertTrue(expr is Expr.Literal)
        assertEquals(LiteralValue.Str("hello world"), (expr as Expr.Literal).value)
    }

    @Test
    fun `parses grouped expression`() {
        val expr = parse("(a + b) * c")
        assertTrue(expr is Expr.Binary)
        val binary = expr as Expr.Binary
        assertEquals(ArithOp.MUL, binary.operator)
        assertTrue(binary.left is Expr.Group)
    }

    @Test
    fun `parses complex rule expression`() {
        val expr = parse("amount > 0 and category != empty and date <= today")
        assertTrue(expr is Expr.Logical)
    }

    @Test
    fun `parses aggregation with filter`() {
        val expr = parse("sum(expenses where date.month == today.month, amount)")
        assertTrue(expr is Expr.FuncCall)
        val func = expr as Expr.FuncCall
        assertEquals("sum", func.name)
        assertEquals(2, func.args.size)
        assertTrue(func.args[0] is Expr.Query)
    }

    @Test
    fun `parses implies with lowest precedence`() {
        val expr = parse("a and b implies c or d")
        assertTrue(expr is Expr.Logical)
        assertEquals(LogicalOp.IMPLIES, (expr as Expr.Logical).operator)
        // left side binds tighter: (a and b)
        assertTrue(expr.left is Expr.Logical)
        assertEquals(LogicalOp.AND, (expr.left as Expr.Logical).operator)
        // right side: (c or d), right-associativity allows chains below
        assertTrue(expr.right is Expr.Logical)
        assertEquals(LogicalOp.OR, (expr.right as Expr.Logical).operator)
    }

    @Test
    fun `parses chained implies right-associatively`() {
        val expr = parse("a implies b implies c")
        assertTrue(expr is Expr.Logical)
        val outer = expr as Expr.Logical
        assertEquals(LogicalOp.IMPLIES, outer.operator)
        assertEquals("a", ((outer.left as Expr.Path).segments[0] as PathSegment.Property).name)
        // right side is (b implies c)
        assertEquals(LogicalOp.IMPLIES, (outer.right as Expr.Logical).operator)
    }
}