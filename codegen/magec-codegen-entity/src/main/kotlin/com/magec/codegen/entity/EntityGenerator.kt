package com.magec.codegen.entity

import com.magec.codegen.core.BaseGenerator
import com.magec.codegen.core.CodegenUtils
import com.magec.codegen.core.CodegenUtils.addEntityImports
import com.magec.codegen.core.CodegenUtils.kotlinTypeForField
import com.magec.codegen.core.CodegenUtils.isNullable
import com.magec.codegen.core.SelHelper
import com.magec.dsl.model.AppSpec
import com.magec.dsl.model.FieldType
import com.squareup.kotlinpoet.AnnotationSpec
import com.squareup.kotlinpoet.ClassName
import com.squareup.kotlinpoet.FileSpec
import com.squareup.kotlinpoet.FunSpec
import com.squareup.kotlinpoet.KModifier
import com.squareup.kotlinpoet.MemberName
import com.squareup.kotlinpoet.ParameterSpec
import com.squareup.kotlinpoet.ParameterizedTypeName.Companion.parameterizedBy
import com.squareup.kotlinpoet.PropertySpec
import com.squareup.kotlinpoet.TypeName
import com.squareup.kotlinpoet.TypeSpec
import java.nio.file.Path

class EntityGenerator : BaseGenerator() {

    override fun generate(spec: AppSpec, outputDir: Path): List<Path> {
        val entities = spec.entities
        val generatedFiles = mutableListOf<Path>()

        for ((name, entity) in entities) {
            generatedFiles.addAll(generateEntity(spec, name, entity, outputDir))
            generatedFiles.addAll(generateDao(spec, name, entity, outputDir))
            generatedFiles.addAll(generateRepository(spec, name, entity, outputDir))
            if (spec.data?.backend == com.magec.dsl.model.Backend.REST) {
                generatedFiles.addAll(generateApi(spec, name, entity, outputDir))
            }
        }

        generatedFiles.addAll(generateConverters(spec, entities, outputDir))
        generatedFiles.addAll(generateAppDatabase(spec, entities, outputDir))

        return generatedFiles
    }

    private fun generateEntity(spec: AppSpec, name: String, entity: com.magec.dsl.model.Entity, outputDir: Path): List<Path> {
        val pkg = entityPackage(spec)
        val className = CodegenUtils.entityClassName(name)
        val tableName = CodegenUtils.tableName(name)
        val hasBackend = spec.data?.backend == com.magec.dsl.model.Backend.REST

        val classBuilder = TypeSpec.classBuilder(className)
            .addAnnotation(AnnotationSpec.builder(ClassName("androidx.room", "Entity"))
                .addMember("tableName = %S", tableName)
                .build())
            .addModifiers(KModifier.DATA)
        // T19: with a REST backend the entity travels as JSON (Ktor content
        // negotiation): without @Serializable the `api/<entity>` body cannot
        // be deserialized, so the annotation is mandatory there.
        if (hasBackend) {
            classBuilder.addAnnotation(ClassName("kotlinx.serialization", "Serializable"))
        }

        val ctorBuilder = FunSpec.constructorBuilder()

        // Auto primary key. Skip when the user declared their own "id" field,
        // otherwise the data class would get a duplicate constructor parameter.
        if (!entity.fields.containsKey("id")) {
            val idParam = ParameterSpec.builder("id", String::class)
                .addAnnotation(AnnotationSpec.builder(ClassName("androidx.room", "PrimaryKey")).build())
                .addAnnotation(AnnotationSpec.builder(ClassName("androidx.room", "ColumnInfo"))
                    .addMember("name = %S", "id")
                    .build())
                .defaultValue("java.util.UUID.randomUUID().toString()")
                .build()
            ctorBuilder.addParameter(idParam)
            classBuilder.addProperty(PropertySpec.builder("id", String::class).initializer("id").build())
        }

        for ((fieldName, field) in entity.fields) {
            if (field.computed != null) continue
            var typeName: TypeName = typeNameForField(field.type)

            if (isNullable(field)) {
                typeName = typeName.copy(nullable = true)
            }

            val paramBuilder = ParameterSpec.builder(fieldName, typeName)
                .addAnnotation(AnnotationSpec.builder(ClassName("androidx.room", "ColumnInfo"))
                    .addMember("name = %S", fieldName)
                    .build())
            if (hasBackend) {
                isoSerializerFor(field.type)?.let { ser ->
                    paramBuilder.addAnnotation(
                        AnnotationSpec.builder(ClassName("kotlinx.serialization", "Serializable"))
                            .addMember("with = %T::class", ser)
                            .build(),
                    )
                }
            }

            val default = field.default
            if (default != null) {
                val init = when (field.type) {
                    FieldType.DATE -> temporalDefault(default, "java.time.LocalDate") { iso ->
                        runCatching { java.time.LocalDate.parse(iso) }.getOrNull()?.toString()
                    }
                    FieldType.DATETIME -> temporalDefault(default, "java.time.Instant") { iso ->
                        runCatching { java.time.Instant.parse(iso) }.getOrNull()?.toString()
                            ?: runCatching {
                                java.time.LocalDate.parse(iso).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toString()
                            }.getOrNull()
                    }
                    FieldType.TIME -> temporalDefault(default, "java.time.LocalTime") { iso ->
                        runCatching { java.time.LocalTime.parse(iso) }.getOrNull()?.toString()
                    }
                    FieldType.BOOLEAN -> if (default == "true") "true" else "false"
                    FieldType.CURRENCY -> "${default.toLongOrNull() ?: 0L}L"
                    FieldType.INT -> (default.toIntOrNull() ?: 0).toString()
                    FieldType.DECIMAL -> {
                        // A default "3.14" emitted as "3.14" (String) does not
                        // compila asignado a Double.
                        val parsed = default.toDoubleOrNull()
                        if (parsed == null) "0.0" else parsed.toString()
                    }
                    FieldType.LOCATION ->
                        // SemanticValidator rechaza defaults en location (no
                        // there is an honest literal): the library bypass too.
                        if (isNullable(field)) "null" else error("location field '${fieldName}' cannot have a default")
                    FieldType.RELATION_LIST ->
                        if (isNullable(field)) "null" else "emptyList()"
                    else -> kotlinLiteral(default)
                }
                paramBuilder.defaultValue(init)
            } else if (isNullable(field)) {
                paramBuilder.defaultValue("null")
            } else {
                val fallback = when (field.type) {
                    FieldType.TEXT, FieldType.LONG_TEXT, FieldType.EMAIL, FieldType.PHONE,
                    FieldType.URL, FieldType.ENUM, FieldType.IMAGE, FieldType.FILE,
                    FieldType.RELATION, FieldType.JSON, FieldType.PASSWORD -> "\"\""
                    FieldType.INT -> "0"
                    FieldType.DECIMAL -> "0.0"
                    FieldType.CURRENCY -> "0L"
                    FieldType.BOOLEAN -> "false"
                    FieldType.DATE, FieldType.DATETIME, FieldType.TIME ->
                        // Unreachable: without default they are nullable via the
                        // "unanswered" rule of CodegenUtils.isNullable; with
                        // a default they fall into the previous branch. If that changes,
                        // a loud failure is better than reimplementing now() here.
                        error("temporal field '$fieldName' reached the non-nullable fallback")
                    FieldType.RELATION_LIST -> "emptyList()"
                    FieldType.LOCATION ->
                        // Inalcanzable: location sin default es nullable y
                        // location defaults are rejected by the validator.
                        error("location field '$fieldName' reached the neutral-value fallback")
                    // DATE/DATETIME/TIME without default are nullable via
                    // CodegenUtils.isNullable ("unanswered" rule): here
                    // they would only arrive with a declared default -> previous branch.
                }
                paramBuilder.defaultValue(fallback)
            }

            ctorBuilder.addParameter(paramBuilder.build())
            classBuilder.addProperty(PropertySpec.builder(fieldName, typeName).initializer(fieldName).build())
        }

        if (hasBackend) {
            ctorBuilder.addParameter(
                ParameterSpec.builder("serverId", ClassName("kotlin", "String").copy(nullable = true))
                    .addAnnotation(AnnotationSpec.builder(ClassName("androidx.room", "ColumnInfo"))
                        .addMember("name = %S", "server_id")
                        .build())
                    .defaultValue("null")
                    .build()
            )
            classBuilder.addProperty(PropertySpec.builder("serverId", ClassName("kotlin", "String").copy(nullable = true)).initializer("serverId").build())

            ctorBuilder.addParameter(
                ParameterSpec.builder("deletedAt", ClassName("java.time", "Instant").copy(nullable = true))
                    .addAnnotation(isoInstantAnnotation())
                    .addAnnotation(AnnotationSpec.builder(ClassName("androidx.room", "ColumnInfo"))
                        .addMember("name = %S", "deleted_at")
                        .build())
                    .defaultValue("null")
                    .build()
            )
            classBuilder.addProperty(PropertySpec.builder("deletedAt", ClassName("java.time", "Instant").copy(nullable = true)).initializer("deletedAt").build())

            ctorBuilder.addParameter(
                ParameterSpec.builder("version", Long::class)
                    .addAnnotation(AnnotationSpec.builder(ClassName("androidx.room", "ColumnInfo"))
                        .addMember("name = %S", "version")
                        .build())
                    .defaultValue("1L")
                    .build()
            )
            classBuilder.addProperty(PropertySpec.builder("version", Long::class).initializer("version").build())
        }

        if (!entity.fields.containsKey("createdAt")) {
            ctorBuilder.addParameter(
                ParameterSpec.builder("createdAt", ClassName("java.time", "Instant")).apply {
                    if (hasBackend) addAnnotation(isoInstantAnnotation())
                }
                    .addAnnotation(AnnotationSpec.builder(ClassName("androidx.room", "ColumnInfo"))
                        .addMember("name = %S", "createdAt")
                        .build())
                    .defaultValue("%T.now()", ClassName("java.time", "Instant"))
                    .build()
            )
            classBuilder.addProperty(PropertySpec.builder("createdAt", ClassName("java.time", "Instant")).initializer("createdAt").build())
        }

        if (!entity.fields.containsKey("updatedAt")) {
            ctorBuilder.addParameter(
                ParameterSpec.builder("updatedAt", ClassName("java.time", "Instant")).apply {
                    if (hasBackend) addAnnotation(isoInstantAnnotation())
                }
                    .addAnnotation(AnnotationSpec.builder(ClassName("androidx.room", "ColumnInfo"))
                        .addMember("name = %S", "updatedAt")
                        .build())
                    .defaultValue("%T.now()", ClassName("java.time", "Instant"))
                    .build()
            )
            classBuilder.addProperty(PropertySpec.builder("updatedAt", ClassName("java.time", "Instant")).initializer("updatedAt").build())
        }

        classBuilder.primaryConstructor(ctorBuilder.build())

        val currencyFields = entity.fields.filter { it.value.type == FieldType.CURRENCY }.keys
        val nullableFields = entity.fields.filter { CodegenUtils.isNullable(it.value) }.keys
        val nullableNumericFields = entity.fields.filter {
            CodegenUtils.isNullable(it.value) && it.value.type in listOf(FieldType.INT, FieldType.CURRENCY, FieldType.DECIMAL)
        }.keys
        for ((fieldName, field) in entity.fields) {
            val computed = field.computed ?: continue
            val transpiled = SelHelper.transpileStrict(
                computed,
                site = "computed field '$fieldName' of entity '$name'",
                entityName = name,
                currencyFields = currencyFields,
                itemVar = "",
                nullableFields = nullableFields,
                stringFields = CodegenUtils.stringFieldNames(entity),
            )
            var expr = CodegenUtils.qualifySelReferences(transpiled.replace("it.", ""))
                .replace(Regex("com\\.magec\\.runtime\\.data\\.CurrencyMath\\.multiply\\((.+?), (.+?)\\)"), "($1 * $2).toLong()")
                .replace(Regex("com\\.magec\\.runtime\\.data\\.CurrencyMath\\.divide\\((.+?), (.+?)\\)"), "($1 / $2).toLong()")
            for (nf in nullableNumericFields) {
                expr = expr.replace(Regex("\\b$nf\\b"), "($nf ?: 0)")
            }
            if (!expr.endsWith(".toLong()")) {
                expr = "($expr).toLong()"
            }
            classBuilder.addProperty(
                PropertySpec.builder(fieldName, ClassName("kotlin", "Long"))
                    .getter(FunSpec.getterBuilder().addStatement("return $expr").build())
                    .build()
            )
        }

        val file = CodegenUtils.buildFileSpec(pkg, className) {
            addEntityImports()
            addType(classBuilder.build())
        }

        file.writeTo(outputDir)
        return listOf(outputPath(outputDir, pkg, "$className.kt"))
    }

    private fun generateDao(spec: AppSpec, name: String, entity: com.magec.dsl.model.Entity, outputDir: Path): List<Path> {
        val pkg = entityPackage(spec)
        val className = CodegenUtils.daoClassName(name)
        val entityClass = CodegenUtils.entityClassName(name)
        val tableName = CodegenUtils.tableName(name)
        val hasBackend = spec.data?.backend == com.magec.dsl.model.Backend.REST

        val whereClause = if (hasBackend) " WHERE deleted_at IS NULL" else ""

        val interfaceBuilder = TypeSpec.interfaceBuilder(className)
            .addAnnotation(ClassName("androidx.room", "Dao"))

        interfaceBuilder.addFunction(
            FunSpec.builder("getAll")
                .addAnnotation(AnnotationSpec.builder(ClassName("androidx.room", "Query"))
                    .addMember("%S", "SELECT * FROM $tableName$whereClause ORDER BY createdAt DESC")
                    .build())
                .returns(ClassName("kotlinx.coroutines.flow", "Flow").parameterizedBy(ClassName("kotlin.collections", "List").parameterizedBy(ClassName(pkg, entityClass))))
                .addModifiers(KModifier.ABSTRACT)
                .build()
        )

        interfaceBuilder.addFunction(
            FunSpec.builder("getById")
                .addParameter("id", String::class)
                .addAnnotation(AnnotationSpec.builder(ClassName("androidx.room", "Query"))
                    .addMember("%S", "SELECT * FROM $tableName WHERE id = :id")
                    .build())
                .addModifiers(KModifier.ABSTRACT, KModifier.SUSPEND)
                .returns(ClassName(pkg, entityClass).copy(nullable = true))
                .build()
        )

        interfaceBuilder.addFunction(
            FunSpec.builder("insert")
                .addParameter("entity", ClassName(pkg, entityClass))
                .addAnnotation(AnnotationSpec.builder(ClassName("androidx.room", "Insert"))
                    .addMember("onConflict = %T.REPLACE", ClassName("androidx.room", "OnConflictStrategy"))
                    .build())
                .addModifiers(KModifier.ABSTRACT, KModifier.SUSPEND)
                .build()
        )

        interfaceBuilder.addFunction(
            FunSpec.builder("update")
                .addParameter("entity", ClassName(pkg, entityClass))
                .addAnnotation(ClassName("androidx.room", "Update"))
                .addModifiers(KModifier.ABSTRACT, KModifier.SUSPEND)
                .build()
        )

        interfaceBuilder.addFunction(
            FunSpec.builder("delete")
                .addParameter("entity", ClassName(pkg, entityClass))
                .addAnnotation(ClassName("androidx.room", "Delete"))
                .addModifiers(KModifier.ABSTRACT, KModifier.SUSPEND)
                .build()
        )

        interfaceBuilder.addFunction(
            FunSpec.builder("upsertAll")
                .addParameter("entities", ClassName("kotlin.collections", "List").parameterizedBy(ClassName(pkg, entityClass)))
                .addAnnotation(ClassName("androidx.room", "Upsert"))
                .addModifiers(KModifier.ABSTRACT, KModifier.SUSPEND)
                .build()
        )

        val file = CodegenUtils.buildFileSpec(pkg, className) {
            addType(interfaceBuilder.build())
        }
        file.writeTo(outputDir)
        return listOf(outputPath(outputDir, pkg, "$className.kt"))
    }

    private fun generateRepository(spec: AppSpec, name: String, entity: com.magec.dsl.model.Entity, outputDir: Path): List<Path> {
        val pkg = entityPackage(spec)
        val className = CodegenUtils.repositoryClassName(name)
        val entityClass = CodegenUtils.entityClassName(name)
        val daoClass = CodegenUtils.daoClassName(name)
        val hasBackend = spec.data?.backend == com.magec.dsl.model.Backend.REST

        val classBuilder = TypeSpec.classBuilder(className)

        val daoParam = ClassName(pkg, daoClass)
        classBuilder.primaryConstructor(
            FunSpec.constructorBuilder()
                .addParameter("dao", daoParam)
                .build()
        )
        classBuilder.addProperty(
            PropertySpec.builder("dao", daoParam)
                .initializer("dao")
                .addModifiers(KModifier.PRIVATE)
                .build()
        )

        if (hasBackend) {
            val apiClass = CodegenUtils.apiClassName(name)
            val apiParam = ClassName(pkg, apiClass)
            classBuilder.primaryConstructor(
                FunSpec.constructorBuilder()
                    .addParameter("dao", daoParam)
                    .addParameter("api", apiParam)
                    .build()
            )
            classBuilder.addProperty(
                PropertySpec.builder("api", apiParam)
                    .initializer("api")
                    .addModifiers(KModifier.PRIVATE)
                    .build()
            )

            classBuilder.addFunction(
                FunSpec.builder("getAll")
                    .returns(ClassName("com.magec.runtime.data", "NetworkBoundResource")
                        .parameterizedBy(ClassName("kotlin.collections", "List").parameterizedBy(ClassName(pkg, entityClass))))
                    .addStatement("return %T(\nquery = { dao.getAll() },\nfetch = { api.getAll() },\nsaveFetchResult = { dao.upsertAll(it) },\n)", ClassName("com.magec.runtime.data", "NetworkBoundResource"))
                    .build()
            )
        } else {
            classBuilder.addFunction(
                FunSpec.builder("getAll")
                    .returns(ClassName("kotlinx.coroutines.flow", "Flow")
                        .parameterizedBy(ClassName("kotlin.collections", "List").parameterizedBy(ClassName(pkg, entityClass))))
                    .addStatement("return dao.getAll()")
                    .build()
            )
        }

        classBuilder.addFunction(
            FunSpec.builder("getById")
                .addParameter("id", String::class)
                .addModifiers(KModifier.SUSPEND)
                .returns(ClassName(pkg, entityClass).copy(nullable = true))
                .addStatement("return dao.getById(id)")
                .build()
        )

        classBuilder.addFunction(
            FunSpec.builder("save")
                .addParameter("entity", ClassName(pkg, entityClass))
                .addModifiers(KModifier.SUSPEND)
                .addStatement("dao.insert(entity)")
                .build()
        )

        classBuilder.addFunction(
            FunSpec.builder("delete")
                .addParameter("entity", ClassName(pkg, entityClass))
                .addModifiers(KModifier.SUSPEND)
                .addStatement("dao.delete(entity)")
                .build()
        )

        val file = CodegenUtils.buildFileSpec(pkg, className) {
            addType(classBuilder.build())
        }
        file.writeTo(outputDir)
        return listOf(outputPath(outputDir, pkg, "$className.kt"))
    }

    private fun generateApi(spec: AppSpec, name: String, entity: com.magec.dsl.model.Entity, outputDir: Path): List<Path> {
        val pkg = entityPackage(spec)
        val className = CodegenUtils.apiClassName(name)
        val entityClass = CodegenUtils.entityClassName(name)

        // T19: concrete class with real Ktor. Previously an interface with
        // `@GET` annotations (Retrofit style that Ktor does not process) was emitted and the DI
        // tried to build the interface: the REST backend NEVER compiled.
        val classBuilder = TypeSpec.classBuilder(className)
            .primaryConstructor(
                FunSpec.constructorBuilder()
                    .addParameter("client", ClassName("io.ktor.client", "HttpClient"))
                    .build(),
            )
            .addProperty(
                PropertySpec.builder("client", ClassName("io.ktor.client", "HttpClient"))
                    .initializer("client")
                    .addModifiers(KModifier.PRIVATE)
                    .build(),
            )
            .addFunction(
                FunSpec.builder("getAll")
                    .addModifiers(KModifier.SUSPEND)
                    .returns(ClassName("kotlin.collections", "List").parameterizedBy(ClassName(pkg, entityClass)))
                    .addStatement(
                        "return client.%M(%S).%M()",
                        MemberName("io.ktor.client.request", "get"),
                        "api/${name.lowercase()}",
                        MemberName("io.ktor.client.call", "body"),
                    )
                    .build(),
            )
            .addFunction(
                FunSpec.builder("getById")
                    .addParameter("id", String::class)
                    .addModifiers(KModifier.SUSPEND)
                    .returns(ClassName(pkg, entityClass))
                    .addStatement(
                        "return client.%M(%S + id).%M()",
                        MemberName("io.ktor.client.request", "get"),
                        "api/${name.lowercase()}/",
                        MemberName("io.ktor.client.call", "body"),
                    )
                    .build(),
            )

        val file = CodegenUtils.buildFileSpec(pkg, className) {
            addType(classBuilder.build())
        }
        file.writeTo(outputDir)
        return listOf(outputPath(outputDir, pkg, "$className.kt"))
    }

    private fun generateConverters(spec: AppSpec, entities: Map<String, com.magec.dsl.model.Entity>, outputDir: Path): List<Path> {
        val pkg = entityPackage(spec)

        val hasLocation = entities.values.any { entity ->
            entity.fields.values.any { it.type == FieldType.LOCATION }
        }
        val hasRelationList = entities.values.any { entity ->
            entity.fields.values.any { it.type == FieldType.RELATION_LIST }
        }

        val classBuilder = TypeSpec.classBuilder("Converters")
            .addAnnotation(ClassName("androidx.room", "TypeConverters"))

        classBuilder.addFunction(
            FunSpec.builder("fromLocalDate")
                .addParameter("value", ClassName("java.time", "LocalDate").copy(nullable = true))
                .returns(ClassName("kotlin", "Long").copy(nullable = true))
                .addAnnotation(ClassName("androidx.room", "TypeConverter"))
                .addStatement("return value?.toEpochDay()")
                .build()
        )
        classBuilder.addFunction(
            FunSpec.builder("toLocalDate")
                .addParameter("value", ClassName("kotlin", "Long").copy(nullable = true))
                .returns(ClassName("java.time", "LocalDate").copy(nullable = true))
                .addAnnotation(ClassName("androidx.room", "TypeConverter"))
                .addStatement("return value?.let { java.time.LocalDate.ofEpochDay(it) }")
                .build()
        )

        classBuilder.addFunction(
            FunSpec.builder("fromInstant")
                .addParameter("value", ClassName("java.time", "Instant").copy(nullable = true))
                .returns(ClassName("kotlin", "Long").copy(nullable = true))
                .addAnnotation(ClassName("androidx.room", "TypeConverter"))
                .addStatement("return value?.toEpochMilli()")
                .build()
        )
        classBuilder.addFunction(
            FunSpec.builder("toInstant")
                .addParameter("value", ClassName("kotlin", "Long").copy(nullable = true))
                .returns(ClassName("java.time", "Instant").copy(nullable = true))
                .addAnnotation(ClassName("androidx.room", "TypeConverter"))
                .addStatement("return value?.let { java.time.Instant.ofEpochMilli(it) }")
                .build()
        )

        classBuilder.addFunction(
            FunSpec.builder("fromLocalTime")
                .addParameter("value", ClassName("java.time", "LocalTime").copy(nullable = true))
                .returns(ClassName("kotlin", "Long").copy(nullable = true))
                .addAnnotation(ClassName("androidx.room", "TypeConverter"))
                .addStatement("return value?.toNanoOfDay()")
                .build()
        )
        classBuilder.addFunction(
            FunSpec.builder("toLocalTime")
                .addParameter("value", ClassName("kotlin", "Long").copy(nullable = true))
                .returns(ClassName("java.time", "LocalTime").copy(nullable = true))
                .addAnnotation(ClassName("androidx.room", "TypeConverter"))
                .addStatement("return value?.let { java.time.LocalTime.ofNanoOfDay(it) }")
                .build()
        )


        if (hasRelationList) {
            classBuilder.addFunction(
                FunSpec.builder("fromStringList")
                    .addParameter("value", ClassName("kotlin.collections", "List").parameterizedBy(ClassName("kotlin", "String")).copy(nullable = true))
                    .returns(ClassName("kotlin", "String").copy(nullable = true))
                    .addAnnotation(ClassName("androidx.room", "TypeConverter"))
                    .addStatement(
                        "return value?.let { %T.encodeToString<List<String>>(it) }",
                        ClassName("kotlinx.serialization.json", "Json"),
                    )
                    .build()
            )
            classBuilder.addFunction(
                FunSpec.builder("toStringList")
                    .addParameter("value", ClassName("kotlin", "String").copy(nullable = true))
                    .returns(ClassName("kotlin.collections", "List").parameterizedBy(ClassName("kotlin", "String")).copy(nullable = true))
                    .addAnnotation(ClassName("androidx.room", "TypeConverter"))
                    .addStatement(
                        "return value?.let { %T.decodeFromString<List<String>>(it) }",
                        ClassName("kotlinx.serialization.json", "Json"),
                    )
                    .build()
            )
        }

        if (hasLocation) {
            classBuilder.addFunction(
                FunSpec.builder("fromLocation")
                    .addParameter("value", ClassName("com.magec.runtime.model", "Location").copy(nullable = true))
                    .returns(ClassName("kotlin", "String").copy(nullable = true))
                    .addAnnotation(ClassName("androidx.room", "TypeConverter"))
                    .addStatement(
                        "return value?.let { %T.encodeToString(%T.serializer(), it) }",
                        ClassName("kotlinx.serialization.json", "Json"),
                        ClassName("com.magec.runtime.model", "Location"),
                    )
                    .build()
            )
            classBuilder.addFunction(
                FunSpec.builder("toLocation")
                    .addParameter("value", ClassName("kotlin", "String").copy(nullable = true))
                    .returns(ClassName("com.magec.runtime.model", "Location").copy(nullable = true))
                    .addAnnotation(ClassName("androidx.room", "TypeConverter"))
                    .addStatement(
                        "return value?.let { %T.decodeFromString(%T.serializer(), it) }",
                        ClassName("kotlinx.serialization.json", "Json"),
                        ClassName("com.magec.runtime.model", "Location"),
                    )
                    .build()
            )
        }

        val file = CodegenUtils.buildFileSpec(pkg, "Converters") {
            if (hasRelationList) {
                // The reified `encodeToString` is an extension of
                // kotlinx.serialization: without the import it resolves to the member
                // that requires an explicit serializer (and the E2E did not compile).
                addImport("kotlinx.serialization", "encodeToString")
            }
            addType(classBuilder.build())
        }
        file.writeTo(outputDir)
        return listOf(outputPath(outputDir, pkg, "Converters.kt"))
    }

    /** ISO serializer for the temporal types of REST entities (T19). */
    /**
     * Initializer for temporal defaults: `now` -> `Type.now()`; an
     * ISO literal is normalized with its own parser and emitted as
     * `Type.parse("...")`. An unparseable literal breaks the build with the reason
     * explicit (SemanticValidator rejects it earlier, but the generator
     * must never emit a blind parse that could blow up at runtime).
     */
    private fun temporalDefault(default: String, fqn: String, normalize: (String) -> String?): String {
        if (default.equals("now", ignoreCase = true)) return "$fqn.now()"
        val iso = normalize(default)
            ?: error("default '$default' for $fqn is neither 'now' nor an ISO literal")
        return "$fqn.parse(\"$iso\")"
    }

    private fun isoSerializerFor(type: FieldType): ClassName? = when (type) {
        FieldType.DATE -> ClassName("com.magec.runtime.data", "IsoLocalDateSerializer")
        FieldType.TIME -> ClassName("com.magec.runtime.data", "IsoLocalTimeSerializer")
        FieldType.DATETIME -> ClassName("com.magec.runtime.data", "IsoInstantSerializer")
        else -> null
    }

    private fun isoInstantAnnotation(): AnnotationSpec =
        AnnotationSpec.builder(ClassName("kotlinx.serialization", "Serializable"))
            .addMember("with = %T::class", ClassName("com.magec.runtime.data", "IsoInstantSerializer"))
            .build()

    private fun generateAppDatabase(spec: AppSpec, entities: Map<String, com.magec.dsl.model.Entity>, outputDir: Path): List<Path> {
        // App without entities (e.g. only settings/plugins): @Database requires at
        // at least one entity; without them there is no database to generate.
        if (entities.isEmpty()) return emptyList()
        val pkg = entityPackage(spec)
        val entityPkg = pkg

        val classBuilder = TypeSpec.classBuilder("AppDatabase").addModifiers(KModifier.ABSTRACT)
            .addAnnotation(AnnotationSpec.builder(ClassName("androidx.room", "Database"))
                .addMember("entities = [%L]", entities.keys.joinToString(", ") { "$entityPkg.${CodegenUtils.entityClassName(it)}::class" })
                .addMember("version = %L", 1)
                .addMember("exportSchema = %L", true)
                .build())
            .addAnnotation(AnnotationSpec.builder(ClassName("androidx.room", "TypeConverters"))
                .addMember("Converters::class")
                .build())
            .superclass(ClassName("androidx.room", "RoomDatabase"))

        for (name in entities.keys) {
            classBuilder.addFunction(
                FunSpec.builder("${name.lowercase()}Dao")
                    .addModifiers(KModifier.ABSTRACT)
                    .returns(ClassName(pkg, CodegenUtils.daoClassName(name)))
                    .build()
            )
        }

        val file = CodegenUtils.buildFileSpec(pkg, "AppDatabase") {
            addType(classBuilder.build())
        }
        file.writeTo(outputDir)
        return listOf(outputPath(outputDir, pkg, "AppDatabase.kt"))
    }

    private fun typeNameForField(fieldType: FieldType): TypeName {
        return when (fieldType) {
            FieldType.TEXT, FieldType.LONG_TEXT, FieldType.EMAIL, FieldType.PHONE,
            FieldType.URL, FieldType.ENUM, FieldType.IMAGE, FieldType.FILE,
            FieldType.RELATION, FieldType.JSON, FieldType.PASSWORD -> ClassName("kotlin", "String")
            FieldType.INT -> ClassName("kotlin", "Int")
            FieldType.DECIMAL -> ClassName("kotlin", "Double")
            FieldType.CURRENCY -> ClassName("kotlin", "Long")
            FieldType.BOOLEAN -> ClassName("kotlin", "Boolean")
            FieldType.DATE -> ClassName("java.time", "LocalDate")
            FieldType.DATETIME -> ClassName("java.time", "Instant")
            FieldType.TIME -> ClassName("java.time", "LocalTime")
            FieldType.RELATION_LIST -> ClassName("kotlin.collections", "List").parameterizedBy(ClassName("kotlin", "String"))
            FieldType.LOCATION -> ClassName("com.magec.runtime.model", "Location")
        }
    }

    /**
     * Escapes an arbitrary spec value as a safe Kotlin double-quoted literal,
     * so user-provided defaults cannot break or inject into generated code.
     */
    private fun kotlinLiteral(value: Any?): String = "\"" + value.toString()
        .replace("\\", "\\\\")
        .replace("\"", "\\\"")
        .replace("$", "\\$")
        .replace("\n", "\\n")
        .replace("\r", "\\r")
        .replace("\t", "\\t") + "\""
}