package com.magec.cli.sdk

import java.io.File

/**
 * Carga de secretos de build (F6).
 *
 * Orden de resolución por nombre:
 * 1. `.env.local` junto a `app.yaml` (git-ignored; nunca se versiona).
 * 2. Variable de entorno del proceso de build.
 *
 * El valor nunca se escribe en `app.yaml`; el codegen lo inyecta en una
 * constante generada (`Secrets.kt`). Nota: en una app cliente cualquier key
 * embedded is extractable from the APK - acceptable for prototypes, not for
 * secretos de servidor.
 */
object EnvFile {

    /**
     * Parsea el formato `.env`: `NAME=value` por línea, `#` para comentarios,
     * comillas simples/dobles opcionales alrededor del valor. Una línea sin
     * `=` (and not empty/a comment) is an error with its line number.
     */
    fun parse(text: String): Map<String, String> {
        val values = mutableMapOf<String, String>()
        text.lineSequence().forEachIndexed { index, rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#")) return@forEachIndexed
            val separator = line.indexOf('=')
            require(separator > 0) {
                ".env.local line ${index + 1}: expected NAME=value, got '$line'"
            }
            val name = line.substring(0, separator).trim()
            require(name.matches(Regex("[A-Za-z_][A-Za-z0-9_]*"))) {
                ".env.local line ${index + 1}: invalid variable name '$name'"
            }
            var value = line.substring(separator + 1).trim()
            if (value.length >= 2 &&
                ((value.startsWith("\"") && value.endsWith("\"")) ||
                    (value.startsWith("'") && value.endsWith("'")))
            ) {
                value = value.substring(1, value.length - 1)
            }
            values[name] = value
        }
        return values
    }

    /** Valores de `.env.local` del proyecto (vacío si no existe). */
    fun load(projectDir: File): Map<String, String> {
        val file = File(projectDir, ".env.local")
        if (!file.exists()) return emptyMap()
        return parse(file.readText())
    }

    /**
     * Resuelve [names] con `.env.local` primero y el entorno del build después.
     * Devuelve un error legible con TODOS los nombres que faltan (no solo el
     * primero) — evita builds de prueba y error.
     */
    fun resolve(projectDir: File, names: List<String>): Result<Map<String, String>> {
        val fromFile = runCatching { load(projectDir) }
            .getOrElse { return Result.failure(it) }
        val resolved = mutableMapOf<String, String>()
        val missing = mutableListOf<String>()
        for (name in names.distinct()) {
            val value = fromFile[name] ?: System.getenv(name)
            if (value == null) {
                missing.add(name)
            } else {
                resolved[name] = value
            }
        }
        if (missing.isNotEmpty()) {
            return Result.failure(
                IllegalArgumentException(
                    "Missing secret(s): ${missing.joinToString(", ")}. " +
                        "Add them to .env.local (git-ignored) or export them as environment variables."
                )
            )
        }
        return Result.success(resolved)
    }
}
