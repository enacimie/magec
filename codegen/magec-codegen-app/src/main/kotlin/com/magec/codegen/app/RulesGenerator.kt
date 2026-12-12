package com.magec.codegen.app

import com.magec.codegen.core.BaseGenerator
import com.magec.codegen.core.CodegenUtils
import com.magec.codegen.core.SelHelper
import com.magec.dsl.model.AppSpec
import com.magec.dsl.model.FieldType
import com.magec.dsl.model.SettingType
import com.magec.sel.grammar.Expr
import com.magec.sel.grammar.PathSegment
import com.magec.sel.parser.SelParser
import com.squareup.kotlinpoet.ClassName
import com.squareup.kotlinpoet.FunSpec
import com.squareup.kotlinpoet.KModifier
import com.squareup.kotlinpoet.ParameterizedTypeName.Companion.parameterizedBy
import com.squareup.kotlinpoet.PropertySpec
import com.squareup.kotlinpoet.TypeSpec
import java.nio.file.Path

/**
 * Generates a real `Rules` object from the top-level `rules:` section.
 *
 * Every rule becomes a compiled SEL predicate/filter — no stubs:
 * - Boolean rules become functions returning Boolean.
 * - Query rules (`<collection> where ... [orderBy ...] [limit n]`) become
 *   filtering functions returning List<Entity>.
 *
 * References are bound as typed parameters:
 * - Bare fields resolve to the single entity declaring ALL of them, which
 *   then arrives as `item: Entity` (independent of YAML declaration order).
 * - Entity collections arrive as `<alias>: List<Entity>` parameters, where
 *   the alias is how the collection was written in the expression
 *   (`tasks`, `expenses`, or an explicit pluralLabel).
 * - `settings.<leaf>` arrives as a parameter typed per the setting
 *   definition (Boolean/Int/Long/String), matching SettingsScreen mapping.
 *
 * Anything that cannot be classified (unknown identifiers, `state`,
 * chained settings access, ambiguous field sets) fails codegen with an
 * actionable message.
 */
class RulesGenerator : BaseGenerator() {

    override fun generate(spec: AppSpec, outputDir: Path): List<Path> {
        if (spec.rules.isEmpty()) return emptyList()
        if (spec.entities.isEmpty()) error("rules: require at least one entity (no entities declared)")

        val pkg = rulesPackage(spec)
        val objectBuilder = TypeSpec.objectBuilder("Rules")
        var usesLocalDate = false
        var usesInstant = false

        for ((ruleName, expression) in spec.rules) {
            val site = "rule '$ruleName'"
            objectBuilder.addProperty(
                PropertySpec.builder("${ruleName}Expression", String::class)
                    .addModifiers(KModifier.CONST)
                    .initializer("%S", expression)
                    .build()
            )
            val fn = buildRuleFunction(spec, ruleName, expression, site)
            if ("LocalDate.now()" in fn.toString()) usesLocalDate = true
            if ("Instant.now()" in fn.toString()) usesInstant = true
            objectBuilder.addFunction(fn)
        }

        val file = CodegenUtils.buildFileSpec(pkg, "Rules") {
            addType(objectBuilder.build())
            if (usesLocalDate) addImport("java.time", "LocalDate")
            if (usesInstant) addImport("java.time", "Instant")
        }
        file.writeTo(outputDir)
        return listOf(outputPath(outputDir, pkg, "Rules.kt"))
    }

    // ---------------------------------------------------------------- deps

    private data class RuleDeps(
        /** bare root identifiers that matched entity fields */
        val bareFields: LinkedHashSet<String> = LinkedHashSet(),
        /** alias as written in the expression -> entity key */
        val collections: LinkedHashMap<String, String> = LinkedHashMap(),
        /** setting leaf name -> definition key */
        val settingsLeaves: LinkedHashMap<String, String> = LinkedHashMap(),
    )

    /**
     * alias (lowercase) -> entity key. Accepts the entity name itself and
     * its declared pluralLabel, both singular and natural-plural spellings,
     * so `Task`/`task`/`tasks`/`Tasks` all resolve to entity `Task`.
     */
    private fun collectionAliases(spec: AppSpec): Map<String, String> {
        val map = HashMap<String, String>()
        fun put(alias: String?, key: String, site: String) {
            if (alias.isNullOrEmpty()) return
            val norm = alias.lowercase()
            val existing = map[norm]
            if (existing != null && existing != key) {
                error("rules: collection alias '$alias' is ambiguous between '$existing' and '$key' ($site)")
            }
            map[norm] = key
        }
        for ((key, entity) in spec.entities) {
            put(key, key, "entity $key")
            put(key + "s", key, "entity $key")
            put(entity.pluralLabel ?: "${key}s", key, "entity $key")
        }
        return map
    }

    private fun buildRuleFunction(
        spec: AppSpec,
        ruleName: String,
        expression: String,
        site: String,
    ): FunSpec {
        val ast = try {
            SelParser(expression).parse()
        } catch (e: Exception) {
            error("$site: cannot parse SEL \"$expression\" (${e.message})")
        }
        val aliases = collectionAliases(spec)
        val deps = RuleDeps()
        collectDeps(ast, spec, aliases, rootScope = true, deps = deps, site = site, expression = expression)

        // Resolve the item entity: the single entity declaring ALL bare fields.
        val itemEntityKey: String? = when {
            deps.bareFields.isEmpty() -> null
            else -> {
                val candidates = spec.entities.entries
                    .filter { (_, e) ->
                        deps.bareFields.all { f -> f in e.fields.keys || f in AUTO_FIELDS }
                    }
                    .map { it.key }
                when (candidates.size) {
                    1 -> candidates[0]
                    0 -> error(
                        "$site: no entity declares all referenced fields " +
                            "(${deps.bareFields.joinToString(", ")}) — declared entities: " +
                            spec.entities.keys.joinToString(", ")
                    )
                    else -> error(
                        "$site: fields (${deps.bareFields.joinToString(", ")}) exist in several " +
                            "entities (${candidates.joinToString(", ")}) and cannot be resolved " +
                            "unambiguously; qualify them via a collection query instead"
                    )
                }
            }
        }
        if (itemEntityKey != null && itemEntityKey in deps.collections.values) {
            error(
                "$site: expression mixes direct fields of '$itemEntityKey' with a query over the " +
                    "same collection; use one style (expression: \"$expression\")"
            )
        }

        val currencyFields = itemEntityKey
            ?.let { spec.entities.getValue(it).fields.filter { f -> f.value.type == FieldType.CURRENCY }.keys }
            ?: emptySet()

        // Element-scoped fields belong to the queried collection; when the
        // rule has no direct item fields, bind the transpiler's entity
        // context to the first referenced collection so predicate fields
        // qualify as `it.<field>`.
        val contextEntityName = itemEntityKey
            ?: deps.collections.values.firstOrNull()

        val nullableFields = buildSet {
            for (key in listOfNotNull(itemEntityKey) + deps.collections.values) {
                spec.entities.getValue(key).fields
                    .filter { CodegenUtils.isNullable(it.value) }
                    .forEach { add(it.key) }
            }
        }
        val stringFields = buildSet {
            for (key in listOfNotNull(itemEntityKey) + deps.collections.values) {
                addAll(CodegenUtils.stringFieldNames(spec.entities.getValue(key)))
            }
        }
        var kotlinExpr = SelHelper.transpileStrict(
            expression,
            site = site,
            entityName = contextEntityName,
            currencyFields = currencyFields,
            itemVar = "item",
            knownCollections = deps.collections.keys.map { it.lowercase() }.toSet(),
            settingsPlaceholders = true,
            nullableFields = nullableFields,
            stringFields = stringFields,
        )
        for (leaf in deps.settingsLeaves.keys) {
            kotlinExpr = kotlinExpr.replace("__SETTING_${leaf.uppercase()}__", leaf)
        }
        if ("__SETTING_" in kotlinExpr) {
            error("$site: unresolved settings reference after transpilation")
        }

        val builder = FunSpec.builder(ruleName)

        if (itemEntityKey != null) {
            builder.addParameter(
                "item",
                ClassName(entityPackage(spec), CodegenUtils.entityClassName(itemEntityKey)),
            )
        }
        for ((alias, entityKey) in deps.collections) {
            builder.addParameter(
                alias,
                ClassName("kotlin.collections", "List").parameterizedBy(
                    ClassName(entityPackage(spec), CodegenUtils.entityClassName(entityKey)),
                ),
            )
        }
        for ((leaf, defKey) in deps.settingsLeaves) {
            val setting = spec.settings[defKey]
                ?: error("$site: unknown setting '$leaf'")
            builder.addParameter(leaf, settingKotlinType(setting.type))
        }

        if (ast is Expr.Query) {
            val targetKey = ast.rootIdentifier()?.lowercase()
                ?.let { aliases[it] }
                ?: error("$site: query collection must be an entity collection")
            builder.returns(
                ClassName("kotlin.collections", "List").parameterizedBy(
                    ClassName(entityPackage(spec), CodegenUtils.entityClassName(targetKey)),
                ),
            )
        } else {
            builder.returns(Boolean::class)
        }
        builder.addStatement("return %L", kotlinExpr)
        return builder.build()
    }

    private fun settingKotlinType(type: SettingType): ClassName = when (type) {
        SettingType.BOOLEAN -> ClassName("kotlin", "Boolean")
        SettingType.INT -> ClassName("kotlin", "Int")
        SettingType.CURRENCY -> ClassName("kotlin", "Long")
        // Mirrors SettingsScreen mapping: everything else is stored/read as
        // String (text, decimal, date, time, email, phone, url, enum).
        else -> ClassName("kotlin", "String")
    }

    private fun Expr.rootIdentifier(): String? =
        ((this as? Expr.Query)?.collection as? Expr.Path)
            ?.segments?.firstOrNull()?.let { (it as? PathSegment.Property)?.name }

    private companion object {
        val AUTO_FIELDS = setOf("id", "createdAt", "updatedAt")
        val AGGREGATIONS = setOf("sum", "avg", "min", "max")
    }

    // ------------------------------------------------------------ walker

    private fun collectDeps(
        expr: Expr,
        spec: AppSpec,
        aliases: Map<String, String>,
        rootScope: Boolean,
        deps: RuleDeps,
        site: String,
        expression: String,
    ) {
        when (expr) {
            is Expr.Ternary -> {
                collectDeps(expr.condition, spec, aliases, rootScope, deps, site, expression)
                collectDeps(expr.trueExpr, spec, aliases, rootScope, deps, site, expression)
                collectDeps(expr.falseExpr, spec, aliases, rootScope, deps, site, expression)
            }
            is Expr.NullCoalesce -> {
                collectDeps(expr.left, spec, aliases, rootScope, deps, site, expression)
                collectDeps(expr.right, spec, aliases, rootScope, deps, site, expression)
            }
            is Expr.Logical -> {
                collectDeps(expr.left, spec, aliases, rootScope, deps, site, expression)
                collectDeps(expr.right, spec, aliases, rootScope, deps, site, expression)
            }
            is Expr.Not -> collectDeps(expr.expr, spec, aliases, rootScope, deps, site, expression)
            is Expr.Comparison -> {
                collectDeps(expr.left, spec, aliases, rootScope, deps, site, expression)
                collectDeps(expr.right, spec, aliases, rootScope, deps, site, expression)
            }
            is Expr.Binary -> {
                collectDeps(expr.left, spec, aliases, rootScope, deps, site, expression)
                collectDeps(expr.right, spec, aliases, rootScope, deps, site, expression)
            }
            is Expr.Negate -> collectDeps(expr.expr, spec, aliases, rootScope, deps, site, expression)
            is Expr.Literal -> Unit
            is Expr.Group -> collectDeps(expr.expr, spec, aliases, rootScope, deps, site, expression)
            is Expr.Query -> {
                // Collection root is root-scope even when the query nests
                // inside predicates; predicate/orderBy are element-scoped.
                collectDeps(expr.collection, spec, aliases, rootScope, deps, site, expression)
                expr.predicate?.let {
                    collectDeps(it, spec, aliases, rootScope = false, deps = deps, site = site, expression = expression)
                }
            }
            is Expr.FuncCall -> {
                // Aggregation projections (sum/avg/min/max args beyond the
                // first) are element-scoped selectors, like query predicates.
                val projectionFrom = when {
                    expr.name in AGGREGATIONS && expr.args.size >= 2 -> 1
                    else -> expr.args.size
                }
                expr.args.forEachIndexed { i, arg ->
                    collectDeps(
                        arg, spec, aliases,
                        rootScope = i < projectionFrom,
                        deps = deps, site = site, expression = expression,
                    )
                }
            }
            is Expr.Path ->
                collectPathDeps(expr, spec, aliases, rootScope, deps, site, expression)
        }
    }

    private fun collectPathDeps(
        path: Expr.Path,
        spec: AppSpec,
        aliases: Map<String, String>,
        rootScope: Boolean,
        deps: RuleDeps,
        site: String,
        expression: String,
    ) {
        val first = path.segments.firstOrNull() as? PathSegment.Property ?: return
        when (first.name) {
            "today", "now" -> Unit
            "state" -> error(
                "$site: 'state' is not supported in rules — only item fields, " +
                    "entity collections and settings.* (expression: \"$expression\")"
            )
            "settings" -> {
                val leafSeg = path.segments.getOrNull(1) as? PathSegment.Property
                    ?: error("$site: 'settings' used without a setting name (expression: \"$expression\")")
                val defKey = spec.settings.keys.firstOrNull { it.equals(leafSeg.name, ignoreCase = true) }
                    ?: error(
                        "$site: unknown setting '${leafSeg.name}' — declared settings: " +
                            (spec.settings.keys.ifEmpty { listOf("(none)") }).joinToString(", ")
                    )
                if (path.segments.size > 2) {
                    error("$site: chained access beyond 'settings.${leafSeg.name}' is not supported")
                }
                deps.settingsLeaves[leafSeg.name] = defKey
            }
            else -> {
                val aliasKey = aliases[first.name.lowercase()]
                if (rootScope && path.segments.size == 1 && aliasKey != null &&
                    !isFieldNameAnywhere(spec, first.name)
                ) {
                    deps.collections[first.name] = aliasKey
                } else if (!rootScope) {
                    // Element-scoped field of a queried entity (it.*) — nothing to bind.
                } else if (isFieldNameAnywhere(spec, first.name) || first.name in AUTO_FIELDS) {
                    deps.bareFields.add(first.name)
                } else {
                    error(
                        "$site: unknown identifier '${first.name}' — expected a field of any entity, " +
                            "an entity collection (${spec.entities.keys.joinToString(", ")}) " +
                            "or settings.* (expression: \"$expression\")"
                    )
                }
            }
        }
    }

    private fun isFieldNameAnywhere(spec: AppSpec, name: String): Boolean =
        spec.entities.values.any { entity -> name in entity.fields.keys }
}
