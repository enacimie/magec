package com.magec.runtime.plugins.http

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Extractor JSONPath mínimo (subconjunto): `$.a.b[0].c`.
 *
 * Lógica pura y sin dependencias de Android — testeable en JVM. No soporta
 * filtros ni comodines; si se necesita más, se expande aquí con tests.
 */
object JsonPath {

    sealed class Token {
        data class Field(val name: String) : Token()
        data class Index(val index: Int) : Token()
    }

    /** Convierte "a.b[0].c" (sin el `$` inicial) en tokens. */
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
                    val indexText = path.substring(i + 1, end).trim()
                    val index = indexText.toIntOrNull()
                        ?: throw IllegalArgumentException("JSONPath: unsupported selector '[$indexText]' in '$path'")
                    tokens.add(Token.Index(index))
                    i = end
                }
                else -> current.append(c)
            }
            i++
        }
        flushField()
        return tokens
    }

    /**
     * Extrae el nodo apuntado por [path] (`$` o `$.a[0].b`). Devuelve null si
     * el camino no existe en [root].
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
            }
        }
        return current
    }

    /** Parsea [body] y extrae el camino; error legible si el body no es JSON. */
    fun extractFromText(body: String, path: String): JsonElement? {
        val root = try {
            Json.parseToJsonElement(body)
        } catch (e: Exception) {
            throw IllegalArgumentException("Response is not valid JSON for jsonpath '$path': ${e.message}", e)
        }
        return extract(root, path)
    }

    /** Representación escalar de un nodo (primitivos → contenido; objetos → JSON). */
    fun scalar(element: JsonElement?): String = when (element) {
        null, JsonNull -> ""
        is JsonPrimitive -> element.content
        else -> element.toString()
    }
}
