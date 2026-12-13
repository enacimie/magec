package com.magec.codegen.core

import com.magec.sel.parser.SelParser
import com.magec.sel.transpiler.SelTranspiler

class SelTranspileException(message: String, cause: Throwable) : Exception(message, cause)

object SelHelper {

    fun transpile(
        expression: String,
        entityName: String? = null,
        currencyFields: Set<String> = emptySet(),
        itemVar: String = "it",
        knownCollections: Set<String> = emptySet(),
        settingsPlaceholders: Boolean = false,
        nullableFields: Set<String> = emptySet(),
        stringFields: Set<String> = emptySet(),
    ): String? {
        return try {
            transpileInternal(
                expression, entityName, currencyFields, itemVar,
                knownCollections, settingsPlaceholders, nullableFields, stringFields,
            )
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Transpiles [expression] or throws [SelTranspileException] carrying
     * [site] (a human-readable location such as "computed field 'total'").
     * Codegen must fail loudly on invalid SEL instead of silently dropping
     * the condition.
     */
    fun transpileStrict(
        expression: String,
        site: String,
        entityName: String? = null,
        currencyFields: Set<String> = emptySet(),
        itemVar: String = "item",
        knownCollections: Set<String> = emptySet(),
        settingsPlaceholders: Boolean = false,
        nullableFields: Set<String> = emptySet(),
        stringFields: Set<String> = emptySet(),
    ): String {
        return try {
            transpileInternal(
                expression, entityName, currencyFields, itemVar,
                knownCollections, settingsPlaceholders, nullableFields, stringFields,
            )
        } catch (e: Exception) {
            throw SelTranspileException(
                "SEL error in $site: \"$expression\" (${e.message})",
                e,
            )
        }
    }

    private fun transpileInternal(
        expression: String,
        entityName: String?,
        currencyFields: Set<String>,
        itemVar: String,
        knownCollections: Set<String>,
        settingsPlaceholders: Boolean,
        nullableFields: Set<String> = emptySet(),
        stringFields: Set<String> = emptySet(),
    ): String {
        val ast = SelParser(expression).parse()
        val context = SelTranspiler.SelContext(
            entityName = entityName,
            knownCollections = knownCollections,
            settingsPlaceholders = settingsPlaceholders,
        )
        val transpiler = SelTranspiler(
            currentEntity = entityName,
            context = context,
            currencyFields = currencyFields,
            itemVar = itemVar,
            nullableFields = nullableFields,
            stringFields = stringFields,
        )
        // Qualify temporal helpers here, once, for every call site: the
        // transpiled snippet lands inside files whose imports depend on the
        // entity's field types, so a bare `LocalDate.now()` only compiled by
        // accident (an entity with a date field happened to import it).
        return CodegenUtils.qualifySelReferences(transpiler.transpile(ast))
    }

    fun transpileCondition(
        expression: String,
        entityName: String? = null,
        currencyFields: Set<String> = emptySet(),
        itemVar: String = "item",
        knownCollections: Set<String> = emptySet(),
        settingsPlaceholders: Boolean = false,
        nullableFields: Set<String> = emptySet(),
        stringFields: Set<String> = emptySet(),
    ): String? {
        return transpile(
            expression, entityName, currencyFields, itemVar,
            knownCollections, settingsPlaceholders, nullableFields, stringFields,
        )
    }

    fun transpileConditionStrict(
        expression: String,
        site: String,
        entityName: String? = null,
        currencyFields: Set<String> = emptySet(),
        itemVar: String = "item",
        knownCollections: Set<String> = emptySet(),
        settingsPlaceholders: Boolean = false,
        nullableFields: Set<String> = emptySet(),
        stringFields: Set<String> = emptySet(),
    ): String {
        return transpileStrict(
            expression, site, entityName, currencyFields, itemVar,
            knownCollections, settingsPlaceholders, nullableFields, stringFields,
        )
    }
}
