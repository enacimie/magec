package com.magec.runtime.plugins.http

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Minimal JSONPath extractor (subset): `$.a.b[0].c`, `$.list[*].id` and
 * `$.items[?(@.kind=='song')][0].url`.
 *
 * Pure JVM logic with no Android dependency. Supported selectors:
 * - `.field` — object member.
 * - `[n]` — array index.
 * - `[*]` — every array element, producing an array. Chain `[0]`, `[1]`, …
 *   to pick one (e.g. `$.items[*][0]` = first element). Field selectors do
 *   NOT distribute over a wildcard: `$.items[*].url` yields no result.
 * - `[?(@.field==literal)]` / `[?(@.field!=literal)]` — filtering an array by
 *   member equality. Literals: `'text'`/`"text"`, numbers and `true`/`false`.
 *   The filter yields an array too, so `[?(@.videoOnly==false)][0].url` picks
 *   the first non-video-only stream url.
 *
 * Anything else fails loudly instead of guessing.
 */
object JsonPath {

    sealed class Token {
        data class Field(val name: String) : Token()
        data class Index(val index: Int) : Token()
        object Wildcard : Token()
        data class Filter(val field: String, val op: FilterOp, val value: JsonPrimitive) : Token()
    }

    enum class FilterOp { EQ, NEQ }

    /** Turns "a.b[0].c" (without the leading `$`) into tokens. */
    fun tokenize(path: String): List<Token> {
        val tokens = mutableListOf<Token>()
        val current = StringBuilder()

        fun flushField() {
            if (current.isNotEmpty()) {
                tokens.add(Token.Field(current.toString()))
                current.clear()
            }
        }

        var i = 0
        while (i < path.length) {
            val c = path[i]
            when (c) {
                '.' -> flushField()
                '[' -> {
                    flushField()
                    val end = path.indexOf(']', i)
                    require(end > i) { "JSONPath: missing ']' in '$path'" }
                    tokens.add(parseSelector(path.substring(i + 1, end).trim(), path))
                    i = end
                }
                else -> current.append(c)
            }
            i++
        }
        flushField()
        return tokens
    }

    private fun parseSelector(selector: String, path: String): Token {
        if (selector.isEmpty()) {
            throw IllegalArgumentException("JSONPath: empty selector '[]' in '$path'")
        }
        if (selector == "*") return Token.Wildcard
        selector.toIntOrNull()?.let { return Token.Index(it) }
        if (selector.startsWith("?(") && selector.endsWith(")")) {
            return parseFilter(selector.substring(2, selector.length - 1).trim(), path)
        }
        throw IllegalArgumentException("JSONPath: unsupported selector '[$selector]' in '$path'")
    }

    private fun parseFilter(expression: String, path: String): Token {
        val op = when {
            "==" in expression -> FilterOp.EQ to "=="
            "!=" in expression -> FilterOp.NEQ to "!="
            else -> throw IllegalArgumentException(
                "JSONPath: filter needs == or != in '[$expression]' ('$path')"
            )
        }
        val (filterOp, symbol) = op
        val left = expression.substringBefore(symbol).trim()
        val right = expression.substringAfter(symbol).trim()
        require(left.startsWith("@.")) {
            "JSONPath: filter left side must be '@.field', got '$left' ('$path')"
        }
        val field = left.removePrefix("@.").trim()
        require(field.isNotEmpty()) { "JSONPath: filter field is empty in '$path'" }
        return Token.Filter(field, filterOp, parseLiteral(right, path))
    }

    private fun parseLiteral(raw: String, path: String): JsonPrimitive {
        if (raw.length >= 2 && ((raw.startsWith("'") && raw.endsWith("'")) ||
                (raw.startsWith("\"") && raw.endsWith("\"")))
        ) {
            return JsonPrimitive(raw.substring(1, raw.length - 1))
        }
        return when (raw) {
            "true" -> JsonPrimitive(true)
            "false" -> JsonPrimitive(false)
            else -> raw.toLongOrNull()?.let { JsonPrimitive(it) }
                ?: raw.toDoubleOrNull()?.let { JsonPrimitive(it) }
                ?: throw IllegalArgumentException(
                    "JSONPath: unsupported literal '$raw' in '$path' (quote strings with '…')"
                )
        }
    }

    /**
     * Extracts the node pointed to by [path] (`$` or `$.a[0].b`). Returns null
     * when the path does not exist in [root].
     */
    fun extract(root: JsonElement, path: String): JsonElement? {
        val trimmed = path.trim()
        val body = when {
            trimmed.isEmpty() || trimmed == "$" -> return root
            trimmed.startsWith("$") -> trimmed.removePrefix("$").removePrefix(".")
            else -> throw IllegalArgumentException("JSONPath must start with '$': '$path'")
        }
        if (body.isEmpty()) return root

        var current: JsonElement = root
        for (token in tokenize(body)) {
            current = when (token) {
                is Token.Field -> (current as? JsonObject)?.get(token.name) ?: return null
                is Token.Index -> (current as? JsonArray)?.getOrNull(token.index) ?: return null
                is Token.Wildcard -> current as? JsonArray ?: return null
                is Token.Filter -> (current as? JsonArray)?.let { array ->
                    JsonArray(array.filter { matches(it, token) })
                } ?: return null
            }
        }
        return current
    }

    private fun matches(element: JsonElement, filter: Token.Filter): Boolean {
        val prim = (element as? JsonObject)?.get(filter.field) as? JsonPrimitive ?: return false
        val expected = filter.value
        val equals = if (expected.isString) prim.isString && prim.content == expected.content
        else prim.content == expected.content
        return if (filter.op == FilterOp.EQ) equals else !equals
    }

    /** Parses [body] and extracts the path; readable error if the body is not JSON. */
    fun extractFromText(body: String, path: String): JsonElement? {
        val root = try {
            Json.parseToJsonElement(body)
        } catch (e: Exception) {
            throw IllegalArgumentException("Response is not valid JSON for jsonpath '$path': ${e.message}", e)
        }
        return extract(root, path)
    }

    /** Scalar representation of a node (primitives → content; objects → JSON). */
    fun scalar(element: JsonElement?): String = when (element) {
        null, JsonNull -> ""
        is JsonPrimitive -> element.content
        else -> element.toString()
    }
}