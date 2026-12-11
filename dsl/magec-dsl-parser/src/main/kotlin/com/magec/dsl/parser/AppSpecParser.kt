package com.magec.dsl.parser

import com.charleskorn.kaml.Yaml
import com.magec.dsl.model.AppSpec
import kotlinx.serialization.SerializationException
import java.io.File

class AppSpecParser {

    fun parse(yamlContent: String): Result<AppSpec> {
        return try {
            val spec = Yaml.default.decodeFromString(AppSpec.serializer(), yamlContent)
            Result.success(spec)
        } catch (e: SerializationException) {
            Result.failure(ParseException("YAML parse error: ${e.message}", e))
        } catch (e: IllegalArgumentException) {
            Result.failure(ParseException("Invalid YAML: ${e.message}", e))
        }
    }

    fun parseFile(file: File): Result<AppSpec> {
        val content = try {
            file.readText()
        } catch (e: Exception) {
            return Result.failure(ParseException("Cannot read ${file.path}: ${e.message}", e))
        }
        return parse(content)
    }

    fun parseAndValidate(
        yamlContent: String,
        miniAppRoutes: Set<String> = emptySet(),
    ): Result<Pair<AppSpec, List<ValidationError>>> {
        return parse(yamlContent).map { spec ->
            val validator = SemanticValidator(spec, miniAppRoutes)
            spec to validator.validate()
        }
    }
}

class ParseException(message: String, cause: Throwable? = null) : Exception(message, cause)