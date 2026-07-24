package com.simploid.dsl.parser

import com.simploid.dsl.model.AppSpec
import com.simploid.dsl.model.DataConfig
import com.simploid.dsl.model.Field
import com.simploid.dsl.model.FieldType

data class ValidationError(
    val message: String,
    val path: String,
    val suggestion: String? = null,
)

class SemanticValidator(private val spec: AppSpec) {

    fun validate(): List<ValidationError> {
        val errors = mutableListOf<ValidationError>()
        validateEntities(errors)
        validateScreens(errors)
        validateNavigation(errors)
        validateRules(errors)
        validateSecrets(errors)
        validateComputedFields(errors)
        validateAppId(errors)
        return errors
    }

    private fun validateAppId(errors: MutableList<ValidationError>) {
        val appId = spec.app.id
        val regex = Regex("^[a-z][a-z0-9_]*(\\.[a-z][a-z0-9_]*)+$")
        if (!regex.matches(appId)) {
            errors.add(
                ValidationError(
                    message = "app.id '$appId' does not match pattern [a-z][a-z0-9_]*(\\.[a-z][a-z0-9_]*)+",
                    path = "app.yaml:app.id",
                    suggestion = "Must be a valid reverse-domain identifier with at least 2 segments (e.g. com.example.app)",
                )
            )
        }
    }

    private fun validateEntities(errors: MutableList<ValidationError>) {
        for ((name, entity) in spec.entities) {
            for ((fieldName, field) in entity.fields) {
                if (field.type == FieldType.ENUM && field.values.isNullOrEmpty()) {
                    errors.add(
                        ValidationError(
                            message = "Enum field '$fieldName' in entity '$name' requires a 'values' array",
                            path = "app.yaml:entities.$name.fields.$fieldName",
                        )
                    )
                }
                if (field.type == FieldType.RELATION || field.type == FieldType.RELATION_LIST) {
                    if (field.relationTo != null && field.relationTo !in spec.entities) {
                        errors.add(
                            ValidationError(
                                message = "Field '$fieldName' references entity '${field.relationTo}' which is not defined",
                                path = "app.yaml:entities.$name.fields.$fieldName",
                                suggestion = spec.entities.keys
                                    .minByOrNull { levenshtein(it, field.relationTo ?: "") }
                                    ?.let { "Did you mean '$it'?" },
                            )
                        )
                    }
                }
            }
        }
    }

    private fun validateScreens(errors: MutableList<ValidationError>) {
        for ((name, screen) in spec.screens) {
            val screenEntity = screen.entity
            if (screenEntity != null && screenEntity !in spec.entities) {
                val suggestion = spec.entities.keys
                    .minByOrNull { levenshtein(it, screenEntity) }
                    ?.let { "Did you mean '$it'?" }
                errors.add(
                    ValidationError(
                        message = "Screen '$name' references entity '$screenEntity' which is not defined",
                        path = "app.yaml:screens.$name",
                        suggestion = suggestion,
                    )
                )
            }
        }
    }

    private fun validateNavigation(errors: MutableList<ValidationError>) {
        val nav = spec.navigation ?: return
        if (nav.start !in spec.screens) {
            errors.add(
                ValidationError(
                    message = "Navigation start '$nav.start' is not a defined screen",
                    path = "app.yaml:navigation.start",
                    suggestion = spec.screens.keys.takeIf { it.isNotEmpty() }
                        ?.let { "Available screens: ${it.joinToString(", ")}" },
                )
            )
        }
        for ((routeName, route) in nav.routes) {
            if (route.screen !in spec.screens) {
                errors.add(
                    ValidationError(
                        message = "Route '$routeName' references screen '${route.screen}' which is not defined",
                        path = "app.yaml:navigation.routes.$routeName",
                    )
                )
            }
        }
    }

    private fun validateRules(errors: MutableList<ValidationError>) {
        for ((name, expression) in spec.rules) {
            if (expression.isBlank()) {
                errors.add(
                    ValidationError(
                        message = "Rule '$name' has an empty expression",
                        path = "app.yaml:rules.$name",
                    )
                )
            }
        }
    }

    private fun validateSecrets(errors: MutableList<ValidationError>) {
        val secretRefs = extractSecretRefs(spec.data)
        for (ref in secretRefs) {
            if (ref !in spec.secrets) {
                errors.add(
                    ValidationError(
                        message = "Secret '$ref' is referenced but not declared in secrets:",
                        path = "app.yaml:data.apiKey",
                        suggestion = "Add '$ref' to the secrets: array",
                    )
                )
            }
        }
    }

    private fun validateComputedFields(errors: MutableList<ValidationError>) {
        for ((entityName, entity) in spec.entities) {
            val computedFields = entity.fields.filter { it.value.computed != null }
            val fieldNames = entity.fields.keys
            for ((fieldName, field) in computedFields) {
                val expression = field.computed ?: continue
                val referencedFields = extractFieldRefs(expression)
                for (ref in referencedFields) {
                    if (ref !in fieldNames) {
                        errors.add(
                            ValidationError(
                                message = "Computed field '$fieldName' references '$ref' which is not a field of '$entityName'",
                                path = "app.yaml:entities.$entityName.fields.$fieldName",
                            )
                        )
                    }
                }
                if (fieldName in referencedFields) {
                    errors.add(
                        ValidationError(
                            message = "Computed field '$fieldName' references itself, creating a cycle",
                            path = "app.yaml:entities.$entityName.fields.$fieldName",
                        )
                    )
                }
            }
        }
    }

    private fun extractSecretRefs(data: DataConfig?): List<String> {
        val apiKey = data?.apiKey ?: return emptyList()
        val regex = Regex("^secret:([A-Z_][A-Z0-9_]*)$")
        val match = regex.find(apiKey) ?: return emptyList()
        return listOf(match.groupValues[1])
    }

    private fun extractFieldRefs(expression: String): List<String> {
        val identifiers = Regex("[a-zA-Z_][a-zA-Z0-9_]*")
            .findAll(expression)
            .map { it.value }
            .filter { !KEYWORDS.contains(it) }
            .toList()
        return identifiers
    }

    companion object {
        private val KEYWORDS = setOf(
            "true", "false", "null", "empty", "and", "or", "not",
            "today", "now", "sum", "count", "avg", "min", "max",
            "where", "orderBy", "asc", "desc", "limit", "settings",
            "item", "state", "isEmpty", "size", "plusDays", "minusDays",
            "upper", "lower", "contains", "startsWith", "endsWith",
            "length", "trim", "abs", "round", "ceil", "floor",
            "toString", "toInt", "toDecimal",
        )

        private fun levenshtein(a: String, b: String): Int {
            val m = a.length
            val n = b.length
            val dp = Array(m + 1) { IntArray(n + 1) }
            for (i in 0..m) dp[i][0] = i
            for (j in 0..n) dp[0][j] = j
            for (i in 1..m) {
                for (j in 1..n) {
                    dp[i][j] = if (a[i - 1] == b[j - 1]) dp[i - 1][j - 1]
                    else 1 + minOf(dp[i - 1][j], dp[i][j - 1], dp[i - 1][j - 1])
                }
            }
            return dp[m][n]
        }
    }
}