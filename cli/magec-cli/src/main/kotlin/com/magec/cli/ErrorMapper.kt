package com.magec.cli

import com.magec.dsl.model.AppSpec
import java.io.File

data class MappedError(
    val yamlLine: Int,
    val message: String,
    val suggestion: String? = null,
)

class ErrorMapper(
    private val projectDir: File,
    private val spec: AppSpec,
) {
    private val yamlLines: List<String> = File(projectDir, "app.yaml").readLines()

    fun mapBuildErrors(buildOutput: String): List<MappedError> {
        val errors = mutableListOf<MappedError>()
        // Windows emite file:///C:/... y separadores '\' — aceptar ambos.
        val errorPattern = Regex("""e: file:///(.+?[\\/]\.kt):(\d+):(\d+)\s+(.+)""")

        for (line in buildOutput.lines()) {
            val match = errorPattern.find(line) ?: continue
            val filePath = match.groupValues[1]
            val message = match.groupValues[4]
            val mapped = mapToYaml(filePath, message)
            if (mapped != null) errors.add(mapped)
        }
        return errors
    }

    private fun mapToYaml(generatedFile: String, message: String): MappedError? {
        val fileName = generatedFile.substringAfterLast("/").substringAfterLast("\\")

        val entityMatch = Regex("""(\w+)Entity\.kt""").find(fileName)
        if (entityMatch != null) {
            val entityName = entityMatch.groupValues[1]
            val line = findYamlLine("  $entityName:") ?: findYamlLine("entities:")
            return MappedError(
                yamlLine = line ?: 1,
                message = "Entity '$entityName': $message",
                suggestion = suggestEntityFix(entityName, message),
            )
        }

        val screenMatch = Regex("""(\w+)Screen\.kt""").find(fileName)
        if (screenMatch != null) {
            val screenName = screenMatch.groupValues[1]
            val line = findYamlLine("  $screenName:") ?: findYamlLine("screens:")
            return MappedError(
                yamlLine = line ?: 1,
                message = "Screen '$screenName': $message",
                suggestion = suggestScreenFix(screenName, message),
            )
        }

        val vmMatch = Regex("""(\w+)ViewModel\.kt""").find(fileName)
        if (vmMatch != null) {
            val screenName = vmMatch.groupValues[1]
            val line = findYamlLine("  $screenName:") ?: findYamlLine("screens:")
            return MappedError(
                yamlLine = line ?: 1,
                message = "Screen '$screenName' (ViewModel): $message",
                suggestion = suggestScreenFix(screenName, message),
            )
        }

        val navMatch = Regex("""NavGraph\.kt|MainActivity\.kt""").find(fileName)
        if (navMatch != null) {
            val line = findYamlLine("navigation:")
            return MappedError(
                yamlLine = line ?: 1,
                message = "Navigation: $message",
                suggestion = "Check navigation.start and routes reference valid screens",
            )
        }

        val diMatch = Regex("""Modules\.kt|DiModules\.kt""").find(fileName)
        if (diMatch != null) {
            val line = findYamlLine("data:") ?: findYamlLine("app:")
            return MappedError(
                yamlLine = line ?: 1,
                message = "Configuration: $message",
                suggestion = "Check data.baseUrl and auth configuration",
            )
        }

        return null
    }

    private fun findYamlLine(prefix: String): Int? {
        val idx = yamlLines.indexOfFirst { it.trimStart().startsWith(prefix.trim()) }
        return if (idx >= 0) idx + 1 else null
    }

    private fun suggestEntityFix(entityName: String, message: String): String? {
        val entity = spec.entities[entityName] ?: return null
        return when {
            message.contains("Unresolved reference") -> {
                val ref = Regex("""Unresolved reference '?(\w+)'?""").find(message)?.groupValues?.get(1)
                if (ref != null && ref !in entity.fields) {
                    "Field '$ref' is not defined in entity '$entityName'. Available: ${entity.fields.keys.joinToString(", ")}"
                } else null
            }
            message.contains("Type mismatch") -> "Check field types in entity '$entityName'"
            else -> null
        }
    }

    private fun suggestScreenFix(screenName: String, message: String): String? {
        val screen = spec.screens[screenName] ?: return null
        return when {
            message.contains("Unresolved reference") -> {
                val ref = Regex("""Unresolved reference '?(\w+)'?""").find(message)?.groupValues?.get(1)
                if (ref != null) {
                    val entity = screen.entity?.let { spec.entities[it] }
                    if (entity != null && ref !in entity.fields) {
                        "Field '$ref' not in entity '${screen.entity}'. Available: ${entity.fields.keys.joinToString(", ")}"
                    } else "Check screen '$screenName' configuration"
                } else null
            }
            message.contains("route") || message.contains("navigate") ->
                "Check actions[].route references valid screens: ${spec.screens.keys.joinToString(", ")}"
            else -> null
        }
    }
}
