package com.simploid.codegen.core

import com.simploid.sel.parser.SelParser
import com.simploid.sel.transpiler.SelTranspiler

object SelHelper {

    fun transpile(
        expression: String,
        entityName: String? = null,
        currencyFields: Set<String> = emptySet(),
        itemVar: String = "it",
    ): String? {
        return try {
            val ast = SelParser(expression).parse()
            val context = SelTranspiler.SelContext(entityName = entityName)
            val transpiler = SelTranspiler(
                currentEntity = entityName,
                context = context,
                currencyFields = currencyFields,
            )
            var result = transpiler.transpile(ast)
            if (itemVar != "it") {
                result = if (itemVar.isEmpty()) result.replace("it.", "") else result.replace("it.", "$itemVar.")
            }
            result
        } catch (e: Exception) {
            null
        }
    }

    fun transpileCondition(
        expression: String,
        entityName: String? = null,
        currencyFields: Set<String> = emptySet(),
        itemVar: String = "item",
    ): String? {
        return transpile(expression, entityName, currencyFields, itemVar)
    }
}
