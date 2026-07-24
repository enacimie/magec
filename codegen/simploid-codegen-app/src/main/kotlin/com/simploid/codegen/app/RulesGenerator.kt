package com.simploid.codegen.app

import com.simploid.codegen.core.BaseGenerator
import com.simploid.codegen.core.CodegenUtils
import com.simploid.dsl.model.AppSpec
import com.simploid.dsl.model.FieldType
import com.squareup.kotlinpoet.ClassName
import com.squareup.kotlinpoet.FileSpec
import com.squareup.kotlinpoet.FunSpec
import com.squareup.kotlinpoet.KModifier
import com.squareup.kotlinpoet.ParameterizedTypeName.Companion.parameterizedBy
import com.squareup.kotlinpoet.PropertySpec
import com.squareup.kotlinpoet.TypeSpec
import java.nio.file.Path

class RulesGenerator : BaseGenerator() {

    override fun generate(spec: AppSpec, outputDir: Path): List<Path> {
        if (spec.rules.isEmpty()) return emptyList()

        val pkg = rulesPackage(spec)
        val entityPkg = entityPackage(spec)
        val entityName = spec.entities.keys.firstOrNull() ?: "Entity"
        val entityClass = ClassName(entityPkg, entityName)
        val listType = ClassName("kotlin.collections", "List").parameterizedBy(entityClass)

        val classBuilder = TypeSpec.objectBuilder("Rules")

        for ((ruleName, expression) in spec.rules) {
            classBuilder.addProperty(
                PropertySpec.builder("${ruleName}Expression", String::class)
                    .addModifiers(KModifier.CONST)
                    .initializer("%S", expression)
                    .build()
            )
        }

        for ((ruleName, expression) in spec.rules) {
            if (isQueryRule(expression)) {
                classBuilder.addFunction(
                    FunSpec.builder(ruleName)
                        .addParameter("items", listType)
                        .returns(listType)
                        .addStatement("// SEL: $expression")
                        .addStatement("return items")
                        .build()
                )
            } else {
                classBuilder.addFunction(
                    FunSpec.builder(ruleName)
                        .addParameter("item", entityClass)
                        .returns(Boolean::class)
                        .addStatement("// SEL: $expression")
                        .addStatement("return true")
                        .build()
                )
            }
        }

        val file = CodegenUtils.buildFileSpec(pkg, "Rules") {
            addType(classBuilder.build())
        }
        file.writeTo(outputDir)
        return listOf(outputPath(outputDir, pkg, "Rules.kt"))
    }

    private fun isQueryRule(expression: String): Boolean {
        return expression.contains(" where ") || expression.contains(" orderBy ")
    }
}