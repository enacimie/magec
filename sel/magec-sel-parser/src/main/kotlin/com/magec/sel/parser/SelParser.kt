package com.magec.sel.parser

import com.magec.sel.grammar.ArithOp
import com.magec.sel.grammar.CompOp
import com.magec.sel.grammar.Expr
import com.magec.sel.grammar.LiteralValue
import com.magec.sel.grammar.LogicalOp
import com.magec.sel.grammar.OrderBy
import com.magec.sel.grammar.PathSegment
import com.magec.sel.grammar.SortDir
import kotlinx.serialization.json.JsonPrimitive

class SelParser(private val input: String) {
    private var pos = 0

    private fun peek(): Char? = if (pos < input.length) input[pos] else null
    private fun consume(): Char = input[pos++]
    private fun skipWhitespace() {
        while (pos < input.length && input[pos].isWhitespace()) pos++
    }

    private fun match(expected: Char): Boolean {
        skipWhitespace()
        return if (peek() == expected) { consume(); true } else false
    }

    private fun expect(expected: Char) {
        if (!match(expected)) {
            throw SelParseException("Expected '$expected' at position $pos, found '${peek()}'")
        }
    }

    fun parse(): Expr {
        skipWhitespace()
        val expr = parseTernary()
        skipWhitespace()
        if (pos < input.length) {
            throw SelParseException("Unexpected character '${input[pos]}' at position $pos")
        }
        return expr
    }

    private fun parseTernary(): Expr {
        val cond = parseNullCoalesce()
        if (match('?')) {
            val trueExpr = parseExpression()
            expect(':')
            val falseExpr = parseExpression()
            return Expr.Ternary(cond, trueExpr, falseExpr)
        }
        return cond
    }

    private fun parseNullCoalesce(): Expr {
        var left = parseImplies()
        while (true) {
            skipWhitespace()
            if (pos + 1 < input.length && input[pos] == '?' && input[pos + 1] == '?') {
                pos += 2
                val right = parseImplies()
                left = Expr.NullCoalesce(left, right)
            } else {
                break
            }
        }
        return left
    }

    /**
     * `a implies b` — lowest-precedence logical operator, right-associative.
     */
    private fun parseImplies(): Expr {
        val left = parseOr()
        skipWhitespace()
        if (peekWord() == "implies") {
            consumeWord("implies")
            val right = parseImplies()
            return Expr.Logical(left, LogicalOp.IMPLIES, right)
        }
        return left
    }

    private fun parseOr(): Expr {
        var left = parseAnd()
        while (peekWord() == "or") {
            consumeWord("or")
            val right = parseAnd()
            left = Expr.Logical(left, LogicalOp.OR, right)
        }
        return left
    }

    private fun parseAnd(): Expr {
        var left = parseNot()
        while (peekWord() == "and") {
            consumeWord("and")
            val right = parseNot()
            left = Expr.Logical(left, LogicalOp.AND, right)
        }
        return left
    }

    private fun parseNot(): Expr {
        skipWhitespace()
        if (peekWord() == "not") {
            consumeWord("not")
            return Expr.Not(parseNot())
        }
        return parseComparison()
    }

    private fun parseComparison(): Expr {
        val left = parseTerm()
        skipWhitespace()
        val op = when {
            pos + 1 < input.length && input[pos] == '=' && input[pos + 1] == '=' -> { pos += 2; CompOp.EQ }
            pos + 1 < input.length && input[pos] == '!' && input[pos + 1] == '=' -> { pos += 2; CompOp.NEQ }
            pos + 1 < input.length && input[pos] == '>' && input[pos + 1] == '=' -> { pos += 2; CompOp.GTE }
            pos + 1 < input.length && input[pos] == '<' && input[pos + 1] == '=' -> { pos += 2; CompOp.LTE }
            pos < input.length && input[pos] == '>' -> { pos++; CompOp.GT }
            pos < input.length && input[pos] == '<' -> { pos++; CompOp.LT }
            else -> return left
        }
        val right = parseTerm()
        return Expr.Comparison(left, op, right)
    }

    private fun parseTerm(): Expr {
        var left = parseFactor()
        while (true) {
            skipWhitespace()
            left = when {
                match('+') -> Expr.Binary(left, ArithOp.ADD, parseFactor())
                match('-') -> Expr.Binary(left, ArithOp.SUB, parseFactor())
                else -> break
            }
        }
        return left
    }

    private fun parseFactor(): Expr {
        var left = parseUnary()
        while (true) {
            skipWhitespace()
            left = when {
                match('*') -> Expr.Binary(left, ArithOp.MUL, parseUnary())
                match('/') -> Expr.Binary(left, ArithOp.DIV, parseUnary())
                match('%') -> Expr.Binary(left, ArithOp.MOD, parseUnary())
                else -> break
            }
        }
        return left
    }

    private fun parseUnary(): Expr {
        skipWhitespace()
        if (match('-')) {
            return Expr.Negate(parseUnary())
        }
        return parsePrimary()
    }

    private fun parsePrimary(): Expr {
        skipWhitespace()
        val c = peek() ?: throw SelParseException("Unexpected end of input at position $pos")

        return when {
            c == '(' -> {
                consume()
                val expr = parseExpression()
                skipWhitespace()
                expect(')')
                Expr.Group(expr)
            }
            c == '"' || c == '\'' -> parseString()
            c.isDigit() -> parseNumber()
            c == 't' && peekWord() == "true" -> {
                consumeWord("true")
                Expr.Literal(LiteralValue.Bool(true))
            }
            c == 'f' && peekWord() == "false" -> {
                consumeWord("false")
                Expr.Literal(LiteralValue.Bool(false))
            }
            c == 'n' && peekWord() == "null" -> {
                consumeWord("null")
                Expr.Literal(LiteralValue.Null)
            }
            c == 'e' && peekWord() == "empty" -> {
                consumeWord("empty")
                Expr.Literal(LiteralValue.Empty)
            }
            c.isLetter() || c == '_' -> {
                val ident = parseIdentifier()
                skipWhitespace()
                if (peek() == '(') {
                    parseFunctionCall(ident)
                } else {
                    parsePath(ident)
                }
            }
            else -> throw SelParseException("Unexpected character '$c' at position $pos")
        }
    }

    private fun parseExpression(): Expr = parseTernary()

    private fun parseString(): Expr {
        val quote = consume()
        val sb = StringBuilder()
        while (pos < input.length && peek() != quote) {
            if (peek() == '\\') { consume(); sb.append(consume()) }
            else sb.append(consume())
        }
        expect(quote)
        return Expr.Literal(LiteralValue.Str(sb.toString()))
    }

    private fun parseNumber(): Expr {
        val start = pos
        while (pos < input.length && (input[pos].isDigit() || input[pos] == '.')) pos++
        val numStr = input.substring(start, pos)
        val numValue = if ('.' in numStr) JsonPrimitive(numStr.toDouble()) else JsonPrimitive(numStr.toLong())
        return Expr.Literal(LiteralValue.Number(numValue))
    }

    private fun parseIdentifier(): String {
        val start = pos
        while (pos < input.length && (input[pos].isLetterOrDigit() || input[pos] == '_')) pos++
        return input.substring(start, pos)
    }

    private fun parseFunctionCall(name: String): Expr {
        expect('(')
        skipWhitespace()
        val args = mutableListOf<Expr>()
        if (peek() != ')') {
            args.add(parseExpression())
            while (match(',')) {
                args.add(parseExpression())
            }
        }
        expect(')')
        return Expr.FuncCall(name, args)
    }

    private fun parsePath(ident: String): Expr {
        val segments = mutableListOf<PathSegment>(PathSegment.Property(ident))
        while (true) {
            skipWhitespace()
            when {
                pos + 1 < input.length && input[pos] == '?' && input[pos + 1] == '.' -> {
                    pos += 2
                    val next = parseIdentifier()
                    segments.add(PathSegment.SafeProperty(next))
                }
                match('.') -> {
                    val next = parseIdentifier()
                    segments.add(PathSegment.Property(next))
                }
                else -> break
            }
        }
        val path = Expr.Path(segments)

        skipWhitespace()
        if (peekWord() == "where") {
            return parseQueryExpression(path)
        }
        return path
    }

    private fun parseQueryExpression(collection: Expr): Expr {
        consumeWord("where")
        skipWhitespace()
        val predicate = parseExpression()
        skipWhitespace()
        var orderBy: OrderBy? = null
        var limit: Int? = null
        if (peekWord() == "orderBy") {
            consumeWord("orderBy")
            skipWhitespace()
            val field = parseIdentifier()
            val dir = when {
                peekWord() == "asc" -> { consumeWord("asc"); SortDir.ASC }
                peekWord() == "desc" -> { consumeWord("desc"); SortDir.DESC }
                else -> SortDir.ASC
            }
            orderBy = OrderBy(field, dir)
        }
        if (peekWord() == "limit") {
            consumeWord("limit")
            skipWhitespace()
            limit = parseNumber().let { (it as Expr.Literal).value as LiteralValue.Number }.value.toString().toDouble().toInt()
        }
        return Expr.Query(collection, predicate, orderBy, limit)
    }

    private fun peekWord(): String? {
        skipWhitespace()
        val start = pos
        while (pos < input.length && (input[pos].isLetter() || input[pos] == '_')) pos++
        val word = input.substring(start, pos)
        pos = start
        return word.ifEmpty { null }
    }

    private fun consumeWord(expected: String) {
        skipWhitespace()
        val word = parseIdentifier()
        if (word != expected) {
            throw SelParseException("Expected '$expected' but found '$word' at position $pos")
        }
    }
}

class SelParseException(message: String) : Exception(message)