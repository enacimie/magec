package com.magec.codegen.screen

import com.magec.codegen.core.BaseGenerator
import com.magec.codegen.core.CodegenUtils
import com.magec.codegen.core.CodegenUtils.addComposeImports
import com.magec.codegen.core.CodegenUtils.addViewModelImports
import com.magec.codegen.core.SelHelper
import com.magec.dsl.model.Action
import com.magec.dsl.model.buttonLabel
import com.magec.dsl.model.ActionType
import com.magec.dsl.model.AppSpec
import com.magec.dsl.model.Backend
import com.magec.dsl.model.Entity
import com.magec.dsl.model.Field
import com.magec.dsl.model.FieldRef
import com.magec.dsl.model.FieldType
import com.magec.dsl.model.FilterType
import com.magec.dsl.model.KnownPermissions
import com.magec.dsl.model.fieldComponents
import com.magec.dsl.model.fieldNames
import com.magec.dsl.model.Screen
import com.magec.dsl.model.ScreenType
import com.magec.dsl.model.SettingType
import com.magec.dsl.model.WidgetKind
import com.magec.dsl.model.WidgetType
import com.squareup.kotlinpoet.AnnotationSpec
import com.squareup.kotlinpoet.ClassName
import com.squareup.kotlinpoet.CodeBlock
import com.squareup.kotlinpoet.FileSpec
import com.squareup.kotlinpoet.FunSpec
import com.squareup.kotlinpoet.KModifier
import com.squareup.kotlinpoet.LONG
import com.squareup.kotlinpoet.MemberName
import com.squareup.kotlinpoet.ParameterSpec
import com.squareup.kotlinpoet.ParameterizedTypeName.Companion.parameterizedBy
import com.squareup.kotlinpoet.PropertySpec
import com.squareup.kotlinpoet.STRING
import com.squareup.kotlinpoet.TypeName
import com.squareup.kotlinpoet.TypeSpec
import com.squareup.kotlinpoet.UNIT
import java.nio.file.Path

class ScreenGenerator : BaseGenerator() {

    /**
     * Sequence of result variables inside an action tree
     * (B1). It resets at the start of each tree (button, permission branch or
     * event subscription) and increments with each emitted `call`, so that
     * two sibling `call`s in the same `onSuccess`/`onEvent` do not
     * redeclare `pluginResultN` in the same block.
     */
    private var resultSeq = 0

    // References for `%T`/`%M`: KotlinPoet manages the imports (previously
    // qualified names were written inside the generated strings).
    private val koinType = ClassName("org.koin.java", "KoinJavaComponent")
    private val pluginRegistryType = ClassName("com.magec.runtime.plugin", "PluginRegistry")
    private val pluginResultsType = ClassName("com.magec.runtime.plugin", "PluginResults")
    private val actionResultType = ClassName("com.magec.runtime.plugin", "ActionResult")
    private val contextCompatType = ClassName("androidx.core.content", "ContextCompat")
    private val packageManagerType = ClassName("android.content.pm", "PackageManager")
    private val materialThemeType = ClassName("androidx.compose.material3", "MaterialTheme")
    private val textOverflowType = ClassName("androidx.compose.ui.text.style", "TextOverflow")
    private val activityResultContractsType =
        ClassName("androidx.activity.result.contract", "ActivityResultContracts")
    private val sliderMember = MemberName("androidx.compose.material3", "Slider")
    private val alertDialogMember = MemberName("androidx.compose.material3", "AlertDialog")
    private val textButtonMember = MemberName("androidx.compose.material3", "TextButton")
    private val textMember = MemberName("androidx.compose.material3", "Text")
    private val rememberMember = MemberName("androidx.compose.runtime", "remember")
    private val mutableStateOfMember = MemberName("androidx.compose.runtime", "mutableStateOf")
    private val rememberLauncherMember =
        MemberName("androidx.activity.compose", "rememberLauncherForActivityResult")

    override fun generate(spec: AppSpec, outputDir: Path): List<Path> {
        val generated = mutableListOf<Path>()
        for ((name, screen) in spec.screens) {
            // Plugin screens (type: plugin) are rendered by the plugin
            // via PluginScreenRoute in the NavGraph: they have no UiState/ViewModel
            // ni composable generados.
            if (screen.type == ScreenType.PLUGIN) continue
            generated.addAll(generateUiState(spec, name, screen, outputDir))
            generated.addAll(generateViewModel(spec, name, screen, outputDir))
            generated.addAll(generateScreenComposable(spec, name, screen, outputDir))
        }
        return generated
    }

    private fun generateUiState(spec: AppSpec, name: String, screen: Screen, outputDir: Path): List<Path> {
        val pkg = screenPackage(spec)
        val className = CodegenUtils.uiStateClassName(name)
        val entityPkg = entityPackage(spec)

        val classBuilder = TypeSpec.classBuilder(className)
            .addModifiers(KModifier.DATA)

        val ctorBuilder = FunSpec.constructorBuilder()
        val props = mutableListOf<Pair<String, Pair<TypeName, String>>>()

        when (screen.type) {
            ScreenType.LIST -> {
                val entityClass = ClassName(entityPkg, screen.entity ?: "Entity")
                val listType = ClassName("kotlin.collections", "List").parameterizedBy(entityClass)
                val asyncType = ClassName("com.magec.runtime.data", "AsyncValue").parameterizedBy(listType)

                props.add("items" to (asyncType to "%T.Loading"))
                props.add("searchQuery" to (ClassName("kotlin", "String") to "\"\""))
                if (screen.filter.isNotEmpty()) {
                    props.add("activeFilters" to (ClassName("kotlin.collections", "Map").parameterizedBy(STRING, STRING) to "emptyMap()"))
                }
                for ((summaryName, _) in screen.summary) {
                    props.add(summaryName to (ClassName("kotlin", "Long") to "0L"))
                }
                if (!screen.summary.containsKey("count")) {
                    props.add("count" to (ClassName("kotlin", "Long") to "0L"))
                }
            }
            ScreenType.FORM, ScreenType.WIZARD -> {
                val entityClass = ClassName(entityPkg, screen.entity ?: "Entity")
                val formStateType = ClassName("com.magec.runtime.form", "FormState").parameterizedBy(entityClass)
                props.add("form" to (formStateType.copy(nullable = true) to "null"))
                props.add("isSaving" to (ClassName("kotlin", "Boolean") to "false"))
                props.add("saveSuccess" to (ClassName("kotlin", "Boolean") to "false"))
                // T11: deletion with its own signal: the onDelete chain
                // runs before the back and must not be confused with saving.
                props.add("deleted" to (ClassName("kotlin", "Boolean") to "false"))
                props.add("validationMessage" to (ClassName("kotlin", "String").copy(nullable = true) to "null"))
                for ((fieldName, field) in relationFields(spec.entities[screen.entity])) {
                    val optionList = ClassName("kotlin.collections", "List")
                        .parameterizedBy(ClassName("com.magec.runtime.form", "RelationOption"))
                    props.add(relationPropName(fieldName) to (optionList to "emptyList()"))
                    props.add(relationLoadedPropName(fieldName) to (ClassName("kotlin", "Boolean") to "false"))
                }
            }
            ScreenType.DETAIL -> {
                val entityClass = ClassName(entityPkg, screen.entity ?: "Entity")
                val asyncType = ClassName("com.magec.runtime.data", "AsyncValue").parameterizedBy(entityClass)
                props.add("item" to (asyncType to "%T.Loading"))
                props.add("deleted" to (ClassName("kotlin", "Boolean") to "false"))
                // Relation labels shown in the detail (not their ids).
                for ((fieldName, _) in relationFields(spec.entities[screen.entity])
                    .filter { it.first in screen.fieldNames }) {
                    val optionList = ClassName("kotlin.collections", "List")
                        .parameterizedBy(ClassName("com.magec.runtime.form", "RelationOption"))
                    props.add(relationPropName(fieldName) to (optionList to "emptyList()"))
                    props.add(relationLoadedPropName(fieldName) to (ClassName("kotlin", "Boolean") to "false"))
                }
            }
            ScreenType.DASHBOARD -> {
                props.add("isLoading" to (ClassName("kotlin", "Boolean") to "true"))
                for ((i, widget) in screen.widgets.withIndex()) {
                    val propName = widgetPropertyName(widget, i)
                    when (widget.type) {
                        WidgetType.STAT -> props.add(propName to (ClassName("kotlin", "Long") to "0L"))
                        WidgetType.LIST -> {
                            val entityClass = ClassName(entityPkg, widget.entity ?: "Entity")
                            val listType = ClassName("kotlin.collections", "List").parameterizedBy(entityClass)
                            props.add(propName to (listType to "emptyList()"))
                        }
                        WidgetType.CHART -> {
                            val mapType = ClassName("kotlin.collections", "Map").parameterizedBy(STRING, LONG)
                            props.add(propName to (mapType to "emptyMap()"))
                        }
                    }
                }
            }
            ScreenType.SETTINGS -> {
                for ((settingName, setting) in spec.settings) {
                    val type = when (setting.type) {
                        SettingType.BOOLEAN -> ClassName("kotlin", "Boolean")
                        SettingType.INT -> ClassName("kotlin", "Int")
                        SettingType.CURRENCY -> ClassName("kotlin", "Long")
                        else -> ClassName("kotlin", "String")
                    }
                    val default = when (setting.type) {
                        SettingType.BOOLEAN -> (setting.default?.toBooleanStrictOrNull() ?: false).toString()
                        SettingType.INT -> (setting.default?.toIntOrNull() ?: 0).toString()
                        SettingType.CURRENCY -> "${setting.default?.toLongOrNull() ?: 0L}L"
                        else -> kotlinStringLiteral(setting.default ?: "")
                    }
                    props.add(settingName to (type to default))
                }
            }
            else -> {
                props.add("isLoading" to (ClassName("kotlin", "Boolean") to "true"))
            }
        }

        for ((propName, pair) in props) {
            val (typeName, defaultExpr) = pair
            val paramBuilder = ParameterSpec.builder(propName, typeName)
            if (defaultExpr.contains("%T")) {
                paramBuilder.defaultValue(defaultExpr, ClassName("com.magec.runtime.data", "AsyncValue"))
            } else {
                paramBuilder.defaultValue(defaultExpr)
            }
            ctorBuilder.addParameter(paramBuilder.build())
            classBuilder.addProperty(PropertySpec.builder(propName, typeName).initializer(propName).build())
        }

        classBuilder.primaryConstructor(ctorBuilder.build())

        val file = CodegenUtils.buildFileSpec(pkg, className) {
            addType(classBuilder.build())
        }
        file.writeTo(outputDir)
        return listOf(outputPath(outputDir, pkg, "$className.kt"))
    }

    private fun generateViewModel(spec: AppSpec, name: String, screen: Screen, outputDir: Path): List<Path> {
        val pkg = screenPackage(spec)
        val className = CodegenUtils.viewModelClassName(name)
        val uiStateClass = CodegenUtils.uiStateClassName(name)
        val entityPkg = entityPackage(spec)
        val hasBackend = spec.data?.backend == Backend.REST

        val classBuilder = TypeSpec.classBuilder(className)
            .superclass(ClassName("androidx.lifecycle", "ViewModel"))

        val stateFlowType = ClassName("kotlinx.coroutines.flow", "StateFlow")
            .parameterizedBy(ClassName(pkg, uiStateClass))
        val mutableStateFlowType = ClassName("kotlinx.coroutines.flow", "MutableStateFlow")
            .parameterizedBy(ClassName(pkg, uiStateClass))

        classBuilder.addProperty(
            PropertySpec.builder("_state", mutableStateFlowType)
                .addModifiers(KModifier.PRIVATE)
                .initializer("%T(%T())", ClassName("kotlinx.coroutines.flow", "MutableStateFlow"), ClassName(pkg, uiStateClass))
                .build()
        )
        classBuilder.addProperty(
            PropertySpec.builder("state", stateFlowType)
                .initializer("_state.asStateFlow()")
                .build()
        )

        when (screen.type) {
            ScreenType.LIST -> generateListViewModel(spec, screen, classBuilder, entityPkg, pkg, uiStateClass, hasBackend)
            ScreenType.FORM -> generateFormViewModel(spec, screen, classBuilder, entityPkg, pkg, uiStateClass)
            ScreenType.WIZARD -> generateFormViewModel(spec, screen, classBuilder, entityPkg, pkg, uiStateClass)
            ScreenType.DETAIL -> generateDetailViewModel(spec, screen, classBuilder, entityPkg, pkg, uiStateClass)
            ScreenType.DASHBOARD -> generateDashboardViewModel(spec, screen, classBuilder, entityPkg, pkg, uiStateClass)
            ScreenType.SETTINGS -> generateSettingsViewModel(spec, classBuilder, pkg, uiStateClass)
            ScreenType.PLUGIN -> error("PLUGIN screens have no generated ViewModel: see PluginScreenRoute")
            else -> {
                classBuilder.primaryConstructor(FunSpec.constructorBuilder().build())
            }
        }

        val file = CodegenUtils.buildFileSpec(pkg, className) {
            addViewModelImports()
            addType(classBuilder.build())
        }
        file.writeTo(outputDir)
        return listOf(outputPath(outputDir, pkg, "$className.kt"))
    }

    private fun generateListViewModel(
        spec: AppSpec, screen: Screen, classBuilder: TypeSpec.Builder,
        entityPkg: String, pkg: String, uiStateClass: String, hasBackend: Boolean,
    ) {
        val entityName = screen.entity ?: "Entity"
        val repoClass = CodegenUtils.repositoryClassName(entityName)
        val entityClass = ClassName(entityPkg, entityName)
        val entity = spec.entities[entityName]

        classBuilder.primaryConstructor(
            FunSpec.constructorBuilder()
                .addParameter("repository", ClassName(entityPkg, repoClass))
                .build()
        )
        classBuilder.addProperty(
            PropertySpec.builder("repository", ClassName(entityPkg, repoClass))
                .addModifiers(KModifier.PRIVATE)
                .initializer("repository")
                .build()
        )

        classBuilder.addProperty(
            PropertySpec.builder("allItems", ClassName("kotlin.collections", "List").parameterizedBy(entityClass))
                .addModifiers(KModifier.PRIVATE)
                .mutable()
                .initializer("emptyList()")
                .build()
        )

        classBuilder.addInitializerBlock(
            CodeBlock.builder().addStatement("loadData()").build()
        )

        val loadDataFun = FunSpec.builder("loadData")
        loadDataFun.addStatement("viewModelScope.launch {")

        if (hasBackend) {
            loadDataFun.addStatement("    val resource = repository.getAll()")
            loadDataFun.addStatement("    resource.data.collect { items ->")
            loadDataFun.addStatement("        allItems = items")
            loadDataFun.addStatement("        applyFilters()")
            loadDataFun.addStatement("    }")
        } else {
            loadDataFun.addStatement("    repository.getAll().collect { items ->")
            loadDataFun.addStatement("        allItems = items")
            loadDataFun.addStatement("        applyFilters()")
            loadDataFun.addStatement("    }")
        }
        loadDataFun.addStatement("}")
        classBuilder.addFunction(loadDataFun.build())

        val filterFun = FunSpec.builder("applyFilters")
            .addModifiers(KModifier.PRIVATE)
        filterFun.addStatement("val query = _state.value.searchQuery.lowercase()")
        if (screen.filter.isNotEmpty()) {
            filterFun.addStatement("val filters = _state.value.activeFilters")
        }
        filterFun.addStatement("var result = allItems")

        if (screen.search.isNotEmpty() && entity != null) {
            filterFun.addStatement("if (query.isNotBlank()) {")
            filterFun.addStatement("    result = result.filter { item ->")
            val conditions = screen.search.mapNotNull { field ->
                val f = entity.fields[field]
                if (f != null && (f.type == FieldType.TEXT || f.type == FieldType.LONG_TEXT ||
                        f.type == FieldType.EMAIL || f.type == FieldType.PHONE ||
                        f.type == FieldType.URL || f.type == FieldType.ENUM)
                ) {
                    "item.$field?.lowercase()?.contains(query) == true"
                } else {
                    null
                }
            }
            if (conditions.isNotEmpty()) {
                filterFun.addStatement("        ${conditions.joinToString(" || ")}")
            } else {
                filterFun.addStatement("        true")
            }
            filterFun.addStatement("    }")
            filterFun.addStatement("}")
        }

        if (screen.filter.isNotEmpty() && entity != null) {
            for (filter in screen.filter) {
                val f = entity.fields[filter.field]
                if (f != null) {
                    when {
                        f.type == FieldType.BOOLEAN && filter.type == FilterType.TOGGLE -> {
                            // T9: two-state chip; "true" only lets through
                            // items with the flag active.
                            filterFun.addStatement("filters[%S]?.let { filterValue ->", filter.field)
                            filterFun.addStatement("    if (filterValue == \"true\") result = result.filter { it.${filter.field} == true }")
                            filterFun.addStatement("}")
                        }
                        f.type == FieldType.DATE && filter.type == FilterType.DATE_RANGE -> {
                            // T9: inclusive range via ISO yyyy-MM-dd; a
                            // empty or invalid bound does not filter (never everything hidden).
                            filterFun.addStatement("filters[\"${filter.field}.from\"]?.let { raw ->")
                            filterFun.addStatement("    val from = runCatching { java.time.LocalDate.parse(raw) }.getOrNull()")
                            filterFun.addStatement("    if (from != null) result = result.filter { it.${filter.field}?.let { d -> d >= from } == true }")
                            filterFun.addStatement("}")
                            filterFun.addStatement("filters[\"${filter.field}.to\"]?.let { raw ->")
                            filterFun.addStatement("    val to = runCatching { java.time.LocalDate.parse(raw) }.getOrNull()")
                            filterFun.addStatement("    if (to != null) result = result.filter { it.${filter.field}?.let { d -> d <= to } == true }")
                            filterFun.addStatement("}")
                        }
                        f.type == FieldType.ENUM || f.type == FieldType.TEXT -> {
                            filterFun.addStatement("filters[%S]?.let { filterValue ->", filter.field)
                            filterFun.addStatement("    result = result.filter { it.${filter.field} == filterValue }")
                            filterFun.addStatement("}")
                        }
                    }
                }
            }
        }

        // T9: the dateRange filter bounds travel through activeFilters with
        // keys "<field>.from" / "<field>.to"; empty == no bound.
        if (screen.filter.any { it.type == FilterType.DATE_RANGE }) {
            classBuilder.addFunction(
                FunSpec.builder("setDateBound")
                    .addParameter("key", String::class)
                    .addParameter("value", String::class)
                    .addStatement("_state.update { s ->")
                    .addStatement("    val map = when {")
                    .addStatement("        value.isBlank() -> s.activeFilters - key")
                    .addStatement("        s.activeFilters[key] == value -> s.activeFilters")
                    .addStatement("        else -> s.activeFilters + (key to value)")
                    .addStatement("    }")
                    .addStatement("    s.copy(activeFilters = map)")
                    .addStatement("}")
                    .build()
            )
        }

        val sort = screen.sort
        if (sort != null) {
            val parts = sort.split(" ")
            val sortField = parts[0]
            val sortDir = parts.getOrNull(1) ?: "asc"
            if (sortDir == "desc") {
                filterFun.addStatement("result = result.sortedWith(compareByDescending(nullsLast()) { it.$sortField })")
            } else {
                filterFun.addStatement("result = result.sortedWith(compareBy(nullsLast()) { it.$sortField })")
            }
        }

        filterFun.addStatement("val items = result")
        filterFun.addStatement("_state.update { it.copy(items = %T.Success(items), count = items.size.toLong()) }", ClassName("com.magec.runtime.data", "AsyncValue"))
        // Real summaries: count/sum/avg over the filtered items (previously
        // only `count` updated and the rest showed 0 forever).
        val summaryCurrencyFields = entity?.fields
            ?.filter { it.value.type == FieldType.CURRENCY }
            ?.keys ?: emptySet()
        for ((summaryName, summaryConfig) in screen.summary) {
            if (summaryName == "count") continue
            val update = summaryUpdateExpression(
                name = summaryName,
                expression = summaryConfig.expression,
                entity = entity,
                entityName = entityName,
                currencyFields = summaryCurrencyFields,
                site = "summary '$summaryName' of list screen '${screen.label ?: entityName}'",
            )
            if (update != null) {
                filterFun.addStatement("_state.update { it.copy($update) }")
            }
        }
        classBuilder.addFunction(filterFun.build())

        if (screen.search.isNotEmpty()) {
            classBuilder.addFunction(
                FunSpec.builder("onSearchQueryChanged")
                    .addParameter("query", String::class)
                    .addStatement("_state.update { it.copy(searchQuery = query) }")
                    .addStatement("applyFilters()")
                    .build()
            )
        }

        if (screen.filter.isNotEmpty()) {
            classBuilder.addFunction(
                FunSpec.builder("onFilterChanged")
                    .addParameter("field", String::class)
                    .addParameter("value", String::class)
                    .addStatement("_state.update {")
                    .addStatement("    val current = it.activeFilters[field]")
                    .addStatement("    val newFilters = if (current == value) it.activeFilters - field else it.activeFilters + (field to value)")
                    .addStatement("    it.copy(activeFilters = newFilters)")
                    .addStatement("}")
                    .addStatement("applyFilters()")
                    .build()
            )
        }
    }

    private fun generateFormViewModel(
        spec: AppSpec, screen: Screen, classBuilder: TypeSpec.Builder,
        entityPkg: String, pkg: String, uiStateClass: String,
    ) {
        val entityName = screen.entity ?: "Entity"
        val repoClass = CodegenUtils.repositoryClassName(entityName)
        val entityClass = ClassName(entityPkg, entityName)
        val entity = spec.entities[entityName]
        val relations = relationFields(entity)

        val ctor = FunSpec.constructorBuilder()
            .addParameter("repository", ClassName(entityPkg, repoClass))
        for ((fieldName, field) in relations) {
            val depEntity = field.relationTo ?: continue
            ctor.addParameter(
                "${CodegenUtils.snakeCase(fieldName)}Repo",
                ClassName(entityPkg, CodegenUtils.repositoryClassName(depEntity)),
            )
        }
        classBuilder.primaryConstructor(ctor.build())

        classBuilder.addProperty(
            PropertySpec.builder("repository", ClassName(entityPkg, repoClass))
                .addModifiers(KModifier.PRIVATE)
                .initializer("repository")
                .build()
        )
        for ((fieldName, field) in relations) {
            val depEntity = field.relationTo ?: continue
            val paramName = "${CodegenUtils.snakeCase(fieldName)}Repo"
            classBuilder.addProperty(
                PropertySpec.builder(paramName, ClassName(entityPkg, CodegenUtils.repositoryClassName(depEntity)))
                    .addModifiers(KModifier.PRIVATE)
                    .initializer(paramName)
                    .build()
            )
        }

        addRelationOptionsLoader(classBuilder, relations, spec)
        if (relations.isNotEmpty()) {
            // Without this the relation options never loaded (empty
            // dropdown): the collect stays alive in viewModelScope and is cancelled
            // with the ViewModel.
            classBuilder.addFunction(
                FunSpec.builder("init")
                    .addStatement("loadRelationOptions()")
                    .build()
            )
        }

        classBuilder.addFunction(
            FunSpec.builder("loadForEdit")
                .addParameter("id", String::class)
                .addStatement("viewModelScope.launch {")
                .addStatement("    val item = repository.getById(id) ?: return@launch")
                .addStatement("    _state.update { it.copy(form = %T(entity = item, original = item, isDirty = false)) }", ClassName("com.magec.runtime.form", "FormState"))
                .addStatement("}")
                .build()
        )

        classBuilder.addFunction(
            FunSpec.builder("initNew")
                .addStatement("val new = %T()", entityClass)
                .addStatement("_state.update { it.copy(form = %T(entity = new, original = new, isDirty = false)) }", ClassName("com.magec.runtime.form", "FormState"))
                .build()
        )

        if (entity != null) {
            for ((fieldName, field) in entity.fields) {
                if (field.computed != null) continue
                val paramType = formFieldParamType(field)
                val copyExpr = formFieldCopyExpr(fieldName, field)
                classBuilder.addFunction(
                    FunSpec.builder("update${fieldName.replaceFirstChar { it.uppercase() }}")
                        .addParameter("value", paramType)
                        .addStatement("val form = _state.value.form ?: return")
                        .addStatement("_state.update { it.copy(form = form.copy(entity = form.entity.copy($copyExpr), isDirty = true)) }")
                        .build()
                )
            }
        }

        if (entity != null && (screenHasCallActions(screen) || screenHasPermissionActions(screen) || screenHasEvents(screen) || screen.fieldComponents.isNotEmpty())) {
            val setFun = FunSpec.builder("setFromResult")
                .addParameter("field", String::class)
                .addParameter("value", ClassName("kotlin", "Any").copy(nullable = true))
                .addStatement("val form = _state.value.form ?: return")
                .addStatement("val text = value?.toString() ?: \"\"")
                .addStatement("val updated = when (field) {")
            for ((fieldName, field) in entity.fields) {
                if (field.computed != null) continue
                setFun.addStatement(
                    "    %S -> form.entity.copy($fieldName = %L)",
                    fieldName,
                    fieldFromStringExpr(fieldName, field, "form.entity.$fieldName"),
                )
            }
            setFun.addStatement("    else -> form.entity")
            setFun.addStatement("}")
            setFun.addStatement("_state.update { it.copy(form = form.copy(entity = updated, isDirty = true)) }")
            classBuilder.addFunction(setFun.build())
        }

        val saveFun = FunSpec.builder("save")
                .addStatement("viewModelScope.launch {")
                .addStatement("    val form = _state.value.form ?: return@launch")
                .addStatement("    _state.update { it.copy(validationMessage = null) }")
            // `onSave`'s `save` action can opt out of validation
            // (`validate: false`); by default it validates.
            val validateOnSave = screen.onSave
                ?.firstOrNull { it.type == ActionType.SAVE }
                ?.validate != false
            // Real validation: required + min/max (previously the form saved
            // anything and `min`/`max` had no effect).
            val validations = mutableListOf<String>()
            for ((fieldName, field) in spec.entities[screen.entity]?.fields.orEmpty()) {
                if (!validateOnSave) break
                if (field.computed != null) continue
                val label = field.label ?: fieldName.replaceFirstChar { it.uppercase() }
                val nullable = CodegenUtils.isNullable(field)
                if (field.required == true) {
                    when (field.type) {
                        FieldType.TEXT, FieldType.LONG_TEXT, FieldType.EMAIL,
                        FieldType.PHONE, FieldType.URL, FieldType.PASSWORD,
                        FieldType.ENUM, FieldType.IMAGE, FieldType.FILE,
                        FieldType.JSON, FieldType.RELATION,
                        -> {
                            val check = if (nullable) {
                                "form.entity.$fieldName.isNullOrBlank()"
                            } else {
                                "form.entity.$fieldName.isBlank()"
                            }
                            validations += "$check -> ${kotlinStringLiteral("$label is required")}"
                        }
                        FieldType.RELATION_LIST -> {
                            // An empty list is not "answered": previously a
                            // required `tags` passed with emptyList() (2026-12-12).
                            val check = if (nullable) {
                                "form.entity.$fieldName.isNullOrEmpty()"
                            } else {
                                "form.entity.$fieldName.isEmpty()"
                            }
                            validations += "$check -> ${kotlinStringLiteral("$label is required")}"
                        }
                        else -> {
                            if (nullable) {
                                validations += "form.entity.$fieldName == null -> ${kotlinStringLiteral("$label is required")}"
                            }
                        }
                    }
                }
                if (field.type == FieldType.INT || field.type == FieldType.DECIMAL || field.type == FieldType.CURRENCY) {
                    val suffix = if (field.type == FieldType.CURRENCY) "L" else if (field.type == FieldType.DECIMAL) ".0" else ""
                    val access = if (nullable) "form.entity.$fieldName ?: 0$suffix" else "form.entity.$fieldName"
                    field.min?.let { min ->
                        val bound = when (field.type) {
                            FieldType.CURRENCY -> (min.toLongOrNull() ?: 0L).toString() + "L"
                            FieldType.DECIMAL -> (min.toDoubleOrNull() ?: 0.0).toString()
                            else -> (min.toIntOrNull() ?: 0).toString()
                        }
                        validations += "$access < $bound -> ${kotlinStringLiteral("$label must be at least $min")}"
                    }
                    field.max?.let { max ->
                        val bound = when (field.type) {
                            FieldType.CURRENCY -> (max.toLongOrNull() ?: 0L).toString() + "L"
                            FieldType.DECIMAL -> (max.toDoubleOrNull() ?: 0.0).toString()
                            else -> (max.toIntOrNull() ?: 0).toString()
                        }
                        validations += "$access > $bound -> ${kotlinStringLiteral("$label must be at most $max")}"
                    }
                }
            }
            if (validations.isEmpty()) {
                saveFun.addStatement("    val validationError: String? = null")
            } else {
                saveFun.addStatement("    val validationError = when {")
                for (v in validations) {
                    saveFun.addStatement("        $v")
                }
                saveFun.addStatement("        else -> null")
                saveFun.addStatement("    }")
            }
            saveFun.addStatement("    if (validationError != null) {")
            saveFun.addStatement("        _state.update { it.copy(validationMessage = validationError) }")
            saveFun.addStatement("        return@launch")
            saveFun.addStatement("    }")
            saveFun.addStatement("    _state.update { it.copy(isSaving = true) }")
            saveFun.addStatement("    try {")
            saveFun.addStatement("        repository.save(form.entity.copy(updatedAt = java.time.Instant.now()))")
            saveFun.addStatement("        _state.update { it.copy(isSaving = false, saveSuccess = true) }")
            saveFun.addStatement("    } catch (e: Exception) {")
            saveFun.addStatement("        _state.update { it.copy(isSaving = false) }")
            saveFun.addStatement("    }")
            saveFun.addStatement("}")
            classBuilder.addFunction(saveFun.build())

        classBuilder.addFunction(
            FunSpec.builder("delete")
                .addStatement("viewModelScope.launch {")
                .addStatement("    val form = _state.value.form ?: return@launch")
                .addStatement("    repository.delete(form.original)")
                .addStatement("    _state.update { it.copy(deleted = true) }")
                .addStatement("}")
                .build()
        )
    }

    private fun formFieldParamType(field: Field): TypeName {
        val base = when (field.type) {
            FieldType.TEXT, FieldType.LONG_TEXT, FieldType.EMAIL, FieldType.PHONE,
            FieldType.URL, FieldType.ENUM, FieldType.IMAGE, FieldType.FILE,
            FieldType.JSON, FieldType.PASSWORD, FieldType.RELATION -> ClassName("kotlin", "String")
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
        return if (CodegenUtils.isNullable(field)) base.copy(nullable = true) else base
    }

    private fun formFieldCopyExpr(fieldName: String, field: Field): String {
        return "$fieldName = value"
    }

    private fun generateDetailViewModel(
        spec: AppSpec, screen: Screen, classBuilder: TypeSpec.Builder,
        entityPkg: String, pkg: String, uiStateClass: String,
    ) {
        val entityName = screen.entity ?: "Entity"
        val repoClass = CodegenUtils.repositoryClassName(entityName)
        val relations = relationFields(spec.entities[entityName])
            .filter { it.first in screen.fieldNames }

        val ctor = FunSpec.constructorBuilder()
            .addParameter("repository", ClassName(entityPkg, repoClass))
        for ((fieldName, field) in relations) {
            val depEntity = field.relationTo ?: continue
            ctor.addParameter(
                "${CodegenUtils.snakeCase(fieldName)}Repo",
                ClassName(entityPkg, CodegenUtils.repositoryClassName(depEntity)),
            )
        }
        classBuilder.primaryConstructor(ctor.build())
        classBuilder.addProperty(
            PropertySpec.builder("repository", ClassName(entityPkg, repoClass))
                .addModifiers(KModifier.PRIVATE)
                .initializer("repository")
                .build()
        )
        for ((fieldName, field) in relations) {
            val depEntity = field.relationTo ?: continue
            val paramName = "${CodegenUtils.snakeCase(fieldName)}Repo"
            classBuilder.addProperty(
                PropertySpec.builder(paramName, ClassName(entityPkg, CodegenUtils.repositoryClassName(depEntity)))
                    .addModifiers(KModifier.PRIVATE)
                    .initializer(paramName)
                    .build()
            )
        }
        addRelationOptionsLoader(classBuilder, relations, spec)

        classBuilder.addFunction(
            FunSpec.builder("loadItem")
                .addParameter("id", String::class)
                .apply {
                    if (relations.isNotEmpty()) addStatement("loadRelationOptions()")
                }
                // Reactive collection: when returning from editing (or after a set/delete)
                // Room re-emits and the detail shows no stale data.
                .addStatement("viewModelScope.launch {")
                .addStatement("    repository.getAll().collect { items ->")
                .addStatement("        val item = items.firstOrNull { it.id == id }")
                .addStatement("        if (item != null) {")
                .addStatement("            _state.update { it.copy(item = %T.Success(item)) }", ClassName("com.magec.runtime.data", "AsyncValue"))
                .addStatement("        } else {")
                .addStatement("            _state.update { it.copy(item = %T.Empty) }", ClassName("com.magec.runtime.data", "AsyncValue"))
                .addStatement("        }")
                .addStatement("    }")
                .addStatement("}")
                .build()
        )

        classBuilder.addFunction(
            FunSpec.builder("delete")
                .addStatement("viewModelScope.launch {")
                .addStatement("    val item = (_state.value.item as? %T.Success)?.data ?: return@launch", ClassName("com.magec.runtime.data", "AsyncValue"))
                .addStatement("    repository.delete(item)")
                .addStatement("    _state.update { it.copy(deleted = true) }")
                .addStatement("}")
                .build()
        )

        val setActions = screen.actions.filter { it.type == ActionType.SET }
        if (setActions.isNotEmpty() || screenHasCallActions(screen) || screenHasPermissionActions(screen) || screenHasEvents(screen) || screen.fieldComponents.isNotEmpty()) {
            val setFun = FunSpec.builder("setField")
                .addParameter("field", String::class)
                .addParameter("value", ClassName("kotlin", "Any").copy(nullable = true))
                .addStatement("viewModelScope.launch {")
                .addStatement("    val item = (_state.value.item as? %T.Success)?.data ?: return@launch", ClassName("com.magec.runtime.data", "AsyncValue"))
                .addStatement("    val text = value?.toString() ?: \"\"")
                .addStatement("    val updated = when (field) {")
            val entity = spec.entities[entityName]
            for ((fname, field) in entity?.fields.orEmpty()) {
                if (field.computed != null) continue
                setFun.addStatement("        %S -> item.copy($fname = %L)", fname, fieldFromStringExpr(fname, field, "item.$fname"))
            }
            setFun.addStatement("        else -> item")
            setFun.addStatement("    }")
            setFun.addStatement("    repository.save(updated)")
            setFun.addStatement("    _state.update { it.copy(item = %T.Success(updated)) }", ClassName("com.magec.runtime.data", "AsyncValue"))
            setFun.addStatement("}")
            classBuilder.addFunction(setFun.build())
        }
    }

    private fun generateDashboardViewModel(
        spec: AppSpec, screen: Screen, classBuilder: TypeSpec.Builder,
        entityPkg: String, pkg: String, uiStateClass: String,
    ) {
        val defaultEntity = spec.entities.keys.firstOrNull() ?: "Entity"
        val entities = screen.widgets.map { it.entity ?: defaultEntity }.distinct()
        val repos = entities.map { CodegenUtils.repositoryClassName(it) to it }

        val ctorBuilder = FunSpec.constructorBuilder()
        for ((repoClass, entityName) in repos) {
            ctorBuilder.addParameter(entityName.lowercase() + "Repo", ClassName(entityPkg, repoClass))
        }
        classBuilder.primaryConstructor(ctorBuilder.build())

        for ((repoClass, entityName) in repos) {
            classBuilder.addProperty(
                PropertySpec.builder(entityName.lowercase() + "Repo", ClassName(entityPkg, repoClass))
                    .addModifiers(KModifier.PRIVATE)
                    .initializer(entityName.lowercase() + "Repo")
                    .build()
            )
        }

        classBuilder.addInitializerBlock(
            CodeBlock.builder().addStatement("loadData()").build()
        )

        val loadDataFun = FunSpec.builder("loadData")
        loadDataFun.addStatement("_state.update { it.copy(isLoading = true) }")

        for ((i, widget) in screen.widgets.withIndex()) {
            val propName = widgetPropertyName(widget, i)
            val repoName = (widget.entity ?: defaultEntity).lowercase() + "Repo"

            loadDataFun.addStatement("viewModelScope.launch {")
            when (widget.type) {
                WidgetType.STAT -> {
                    val expr = widget.expression ?: ""
                    val valueField = widget.value ?: "amount"
                    // T26: the where is no longer ignored. The same
                    // parser as the list summaries is reused (it supports
                    // `count(e where c)`, `sum(e, field)` and `sum(e where c, field)`);
                    // when the inline field is missing it is synthesized from `value`.
                    val statEntityKey = widget.entity ?: defaultEntity
                    val statEntity = spec.entities[statEntityKey]
                    val statCurrency = statEntity?.fields
                        ?.filter { it.value.type == FieldType.CURRENCY }?.keys ?: emptySet()
                    val isAggregate = expr.startsWith("sum(") || expr.startsWith("avg(")
                    val hasInlineField = isAggregate &&
                        Regex("^[a-zA-Z]+\\([^,()]+,[^()]*\\)$").matches(expr)
                    val effective = if (!hasInlineField && (expr.startsWith("sum(") || expr.startsWith("avg("))) {
                        expr.trim().removeSuffix(")").trimEnd() + ", $valueField)"
                    } else {
                        expr
                    }
                    val assignment = summaryUpdateExpression(
                        propName, effective, statEntity, statEntityKey, statCurrency,
                        site = "dashboard stat widget '${widget.label ?: statEntityKey}'",
                    ) ?: "$propName = items.size.toLong()"
                    loadDataFun.addStatement("    $repoName.getAll().collect { items ->")
                    loadDataFun.addStatement("        _state.update { it.copy($assignment) }")
                    loadDataFun.addStatement("        _state.update { it.copy(isLoading = false) }")
                    loadDataFun.addStatement("    }")
                }
                WidgetType.LIST -> {
                    loadDataFun.addStatement("    $repoName.getAll().collect { items ->")
                    val sort = widget.sort?.trim()?.takeIf { it.isNotEmpty() }
                    if (sort != null) {
                        val parts = sort.split(Regex("\\s+"))
                        val sortField = parts[0]
                        val descending = parts.getOrNull(1)?.equals("desc", ignoreCase = true) == true
                        val comparator = if (descending) "compareByDescending(nullsLast())" else "compareBy(nullsLast())"
                        loadDataFun.addStatement("        val ordered = items.sortedWith($comparator { it.$sortField })")
                        loadDataFun.addStatement("        _state.update { it.copy($propName = ordered.take(${widget.limit ?: 10}), isLoading = false) }")
                    } else {
                        loadDataFun.addStatement("        _state.update { it.copy($propName = items.take(${widget.limit ?: 10}), isLoading = false) }")
                    }
                    loadDataFun.addStatement("    }")
                }
                WidgetType.CHART -> {
                    val groupByField = widget.groupBy ?: "id"
                    loadDataFun.addStatement("    $repoName.getAll().collect { items ->")
                    loadDataFun.addStatement("        val grouped = items.groupBy { it.$groupByField.toString().ifEmpty { \"Unknown\" } }")
                    if (widget.value == null) {
                        // No `value:` means record count per group: the old
                        // silent `amount` fallback emitted unresolved Kotlin
                        // (caught by autonomous-authoring trials, both arms).
                        loadDataFun.addStatement("            .mapValues { (_, group) -> group.size.toLong() }")
                    } else {
                        val valueField = widget.value!!
                        loadDataFun.addStatement("            .mapValues { (_, group) -> group.sumOf { (it.$valueField as? Number)?.toLong() ?: 0L } }")
                    }
                    loadDataFun.addStatement("        _state.update { it.copy($propName = grouped, isLoading = false) }")
                    loadDataFun.addStatement("    }")
                }
            }
            loadDataFun.addStatement("}")
        }
        // isLoading turns off inside each collect (with real data): previously
        // it turned off right after launching them and the UI left loading while empty.
        classBuilder.addFunction(loadDataFun.build())
    }

    private fun generateSettingsViewModel(
        spec: AppSpec, classBuilder: TypeSpec.Builder, pkg: String, uiStateClass: String,
    ) {
        classBuilder.primaryConstructor(
            FunSpec.constructorBuilder()
                .addParameter("settingsDataStore", ClassName("com.magec.runtime.data", "SettingsDataStore"))
                .build()
        )
        classBuilder.addProperty(
            PropertySpec.builder("settingsDataStore", ClassName("com.magec.runtime.data", "SettingsDataStore"))
                .addModifiers(KModifier.PRIVATE)
                .initializer("settingsDataStore")
                .build()
        )

        classBuilder.addInitializerBlock(
            CodeBlock.builder().addStatement("loadSettings()").build()
        )

        val loadFun = FunSpec.builder("loadSettings")
        loadFun.addStatement("viewModelScope.launch {")
        for ((settingName, setting) in spec.settings) {
            val getter = when (setting.type) {
                SettingType.BOOLEAN -> "getBoolean"
                SettingType.INT -> "getInt"
                SettingType.CURRENCY -> "getLong"
                else -> "getString"
            }
            // The YAML default reaches the DataStore (previously it was ignored and
            // the setting started at ""/false/0).
            val defaultArg = when (setting.type) {
                SettingType.BOOLEAN -> ", ${setting.default?.toBooleanStrictOrNull() ?: false}"
                SettingType.INT -> ", ${setting.default?.toIntOrNull() ?: 0}"
                SettingType.CURRENCY -> ", ${setting.default?.toLongOrNull() ?: 0L}L"
                else -> ", ${kotlinStringLiteral(setting.default ?: "")}"
            }
            loadFun.addStatement("    launch {")
            loadFun.addStatement("        settingsDataStore.$getter(%S$defaultArg).collect { value ->", settingName)
            loadFun.addStatement("            _state.update { it.copy($settingName = value) }")
            loadFun.addStatement("        }")
            loadFun.addStatement("    }")
        }
        loadFun.addStatement("}")
        classBuilder.addFunction(loadFun.build())

        for ((settingName, setting) in spec.settings) {
            val paramType = when (setting.type) {
                SettingType.BOOLEAN -> Boolean::class
                SettingType.INT -> Int::class
                SettingType.CURRENCY -> Long::class
                else -> String::class
            }
            val setter = when (setting.type) {
                SettingType.BOOLEAN -> "putBoolean"
                SettingType.INT -> "putInt"
                SettingType.CURRENCY -> "putLong"
                else -> "putString"
            }
            classBuilder.addFunction(
                FunSpec.builder("set${settingName.replaceFirstChar { it.uppercase() }}")
                    .addParameter("value", paramType)
                    .addStatement("viewModelScope.launch {")
                    .addStatement("    settingsDataStore.$setter(%S, value)", settingName)
                    .addStatement("    _state.update { it.copy($settingName = value) }")
                    .addStatement("}")
                    .build()
            )
        }
    }

    private fun generateScreenComposable(spec: AppSpec, name: String, screen: Screen, outputDir: Path): List<Path> {
        val pkg = screenPackage(spec)
        val className = CodegenUtils.screenClassName(name)
        val viewModelClass = CodegenUtils.viewModelClassName(name)
        val uiStateClass = CodegenUtils.uiStateClassName(name)
        val entityPkg = entityPackage(spec)

        val fileBuilder = FileSpec.builder(pkg, className)
            .addFileComment(CodegenUtils.fileHeader())
        fileBuilder.addComposeImports()
        fileBuilder.addImport(spec.app.id, "R")
        val usedIcons = mutableSetOf<String>()
        screen.actions.forEach { a -> a.icon?.let { usedIcons.add(CodegenUtils.iconClassName(it)) } }
        screen.empty?.icon?.let { usedIcons.add(CodegenUtils.iconClassName(it)) }
        if (usedIcons.isNotEmpty()) {
            fileBuilder.addImport("androidx.compose.material.icons.filled", *usedIcons.toTypedArray())
        }
        if (screen.type == ScreenType.WEB) {
            fileBuilder.addImport("androidx.compose.ui.viewinterop", "AndroidView")
            fileBuilder.addImport("android.webkit", "WebView", "WebViewClient", "WebSettings")
            fileBuilder.addImport("org.json", "JSONArray")
            fileBuilder.addImport("androidx.compose.material.icons.filled", "KeyboardArrowUp")
            fileBuilder.addImport("androidx.compose.material.icons.filled", "KeyboardArrowDown")
        }
        if (screen.type == ScreenType.WIZARD) {
            fileBuilder.addImport("androidx.compose.material3", "LinearProgressIndicator")
        }
        if (screenHasCallActions(screen) || screenHasPermissionActions(screen) ||
            mediaFieldNames(spec, screen).isNotEmpty() || locationFieldNames(spec, screen).isNotEmpty() ||
            screenHasPostCommitCalls(screen) || detailFileFieldNames(spec, screen).isNotEmpty()
        ) {
            fileBuilder.addImport("androidx.compose.material3", "SnackbarHost", "SnackbarHostState")
            fileBuilder.addImport("androidx.compose.runtime", "rememberCoroutineScope")
            fileBuilder.addImport("kotlinx.coroutines", "launch")
        }
        if (mediaFieldNames(spec, screen).isNotEmpty()) {
            fileBuilder.addImport("android.net", "Uri")
        }
        if (screenHasEvents(screen)) {
            fileBuilder.addImport("androidx.compose.material3", "SnackbarHost", "SnackbarHostState")
            if (screen.events.any { (it.throttleMs?.trim()?.toLongOrNull() ?: 0L) > 0L }) {
                fileBuilder.addImport("kotlinx.coroutines.flow", "sample")
            }
        }
        if (spec.entities.values.any { e -> e.fields.values.any { it.type == FieldType.IMAGE } }) {
            fileBuilder.addImport("coil.compose", "AsyncImage")
        }
        // T16: real charts (bar/line/pie) in dashboards.
        if (spec.screens.values.any { s ->
                s.type == ScreenType.DASHBOARD && s.widgets.any { it.type == WidgetType.CHART }
            }
        ) {
            fileBuilder.addImport("androidx.compose.foundation", "Canvas", "background")
            fileBuilder.addImport("androidx.compose.foundation.layout", "fillMaxHeight")
        }
        // T2: real date/time pickers in form/wizard.
        if (spec.entities.values.any { e ->
                e.fields.values.any { it.type == FieldType.DATE || it.type == FieldType.DATETIME || it.type == FieldType.TIME }
            } ||
            // T17: also when a setting is date/time.
            spec.settings.values.any {
                it.type == SettingType.DATE || it.type == SettingType.TIME
            }
        ) {
            fileBuilder.addImport(
                "androidx.compose.material3",
                "DatePicker",
                "DatePickerDialog",
                "rememberDatePickerState",
                "TimePicker",
                "rememberTimePickerState",
            )
        }

        val composableAnnotation = AnnotationSpec.builder(ClassName("androidx.compose.runtime", "Composable")).build()
        val optInAnnotation = AnnotationSpec.builder(ClassName("kotlin", "OptIn"))
            .addMember("%T::class", ClassName("androidx.compose.material3", "ExperimentalMaterial3Api"))
            .build()

        val funBuilder = FunSpec.builder(className)
            .addAnnotation(composableAnnotation)
            .addAnnotation(optInAnnotation)
            .addParameter("viewModel", ClassName(pkg, viewModelClass))
            .addParameter(
                "onNavigate",
                ClassName("kotlin", "Function1").parameterizedBy(STRING, UNIT),
            )

        funBuilder.addStatement("val state by viewModel.state.collectAsStateWithLifecycle()")
        funBuilder.addStatement("val context = LocalContext.current")
        if (screen.type == ScreenType.FORM || screen.type == ScreenType.WIZARD || screen.type == ScreenType.DETAIL) {
            // The announcement is sent from the activity view, which survives
            // the navigation back; a live region inside the form would be
            // destroyed before TalkBack reads it (Layer 4, save confirmation).
            funBuilder.addStatement("val a11yView = LocalView.current")
        }
        // Reactive snapshots of the settings used by the screen's SELs
        // (`settings.<leaf>` -> `setting_<leaf>`).
        emitSettingsSnapshots(spec, screen, funBuilder)

        when (screen.type) {
            ScreenType.LIST -> generateListScreen(spec, name, screen, funBuilder, entityPkg)
            ScreenType.FORM -> generateFormScreen(spec, name, screen, funBuilder, entityPkg)
            ScreenType.DETAIL -> generateDetailScreen(spec, name, screen, funBuilder, entityPkg)
            ScreenType.DASHBOARD -> generateDashboardScreen(spec, name, screen, funBuilder, entityPkg)
            ScreenType.SETTINGS -> generateSettingsScreen(spec, name, screen, funBuilder)
            // T18: without real auth (backend out of scope) these screens
            // are rejected by the validator; here the dead cosmetic code
            // that showed a never-authenticating spinner is also cut.
            ScreenType.LOGIN, ScreenType.REGISTER ->
                error("LOGIN/REGISTER screens have no real implementation and are blocked by the validator")
            ScreenType.WEB -> generateWebScreen(spec, name, screen, funBuilder)
            ScreenType.WIZARD -> generateWizardScreen(spec, name, screen, funBuilder, entityPkg)
            ScreenType.PLUGIN -> error("PLUGIN screens are rendered by PluginScreenRoute in the NavGraph")
        }

        fileBuilder.addFunction(funBuilder.build())

        val file = fileBuilder.build()
        file.writeTo(outputDir)
        return listOf(outputPath(outputDir, pkg, "$className.kt"))
    }

    private fun generateListScreen(spec: AppSpec, name: String, screen: Screen, funBuilder: FunSpec.Builder, entityPkg: String) {
        val entity = spec.entities[screen.entity ?: ""]
        val items = screen.items
        val screenKey = CodegenUtils.snakeCase(name)

        funBuilder.addStatement("Scaffold(")
        funBuilder.addStatement("    topBar = {")
        funBuilder.addStatement("        TopAppBar(title = { Text(stringResource(R.string.screen_${screenKey}_title)) })")
        funBuilder.addStatement("    },")

        val navigateAction = screen.actions.firstOrNull { it.type == ActionType.NAVIGATE }
        if (navigateAction != null) {
            val fabIcon = CodegenUtils.iconRef(navigateAction.icon ?: "add")
            funBuilder.addStatement("    floatingActionButton = {")
            funBuilder.addStatement("        FloatingActionButton(")
            funBuilder.addStatement("            containerColor = MagecDefaults.fabContainerColor(),")
            funBuilder.addStatement("            contentColor = MagecDefaults.fabContentColor(),")
            funBuilder.addStatement("            onClick = { onNavigate(%S) },", navigateAction.route ?: "")
            funBuilder.addStatement("            modifier = Modifier.semantics { contentDescription = context.getString(R.string.a11y_add_item) },")
            funBuilder.addStatement("        ) {")
            funBuilder.addStatement("            Icon($fabIcon, contentDescription = null)")
            funBuilder.addStatement("        }")
            funBuilder.addStatement("    },")
        }

        funBuilder.addStatement(") { padding ->")
        funBuilder.addStatement("    Column(modifier = Modifier.padding(padding)) {")

        if (screen.search.isNotEmpty()) {
            funBuilder.addStatement("        MagecOutlinedTextField(")
            funBuilder.addStatement("            value = state.searchQuery,")
            funBuilder.addStatement("            onValueChange = { viewModel.onSearchQueryChanged(it) },")
            funBuilder.addStatement("            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).semantics { contentDescription = context.getString(R.string.a11y_search_field) },")
            funBuilder.addStatement("            placeholder = { Text(stringResource(R.string.common_search)) },")
            funBuilder.addStatement("            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },")
            funBuilder.addStatement("            singleLine = true,")
            funBuilder.addStatement("        )")
        }

        if (screen.filter.isNotEmpty()) {
            funBuilder.addStatement("        Row(")
            funBuilder.addStatement("            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),")
            funBuilder.addStatement("            horizontalArrangement = Arrangement.spacedBy(8.dp),")
            funBuilder.addStatement("        ) {")
                for (filter in screen.filter) {
                    val field = entity?.fields?.get(filter.field)
                    val values = field?.values
                    val filterLabelRes = "stringResource(R.string.entity_${CodegenUtils.snakeCase(screen.entity ?: "item")}_field_${CodegenUtils.snakeCase(filter.field)}_label)"
                    if (filter.type == FilterType.TOGGLE && field?.type == FieldType.BOOLEAN) {
                        // T9: two-state chip for booleans (active = only true).
                        funBuilder.addStatement("            FilterChip(")
                        funBuilder.addStatement("                colors = MagecDefaults.filterChipColors(),")
                        funBuilder.addStatement("                selected = state.activeFilters[%S] == \"true\",", filter.field)
                        funBuilder.addStatement("                onClick = { viewModel.onFilterChanged(%S, \"true\") },", filter.field)
                        funBuilder.addStatement("                label = { Text($filterLabelRes) },")
                        funBuilder.addStatement("                modifier = Modifier.semantics { stateDescription = if (state.activeFilters[%S] == \"true\") \"selected\" else \"not selected\" },", filter.field)
                        funBuilder.addStatement("            )")
                    } else if (filter.type == FilterType.DATE_RANGE && field?.type == FieldType.DATE) {
                        // T9: inclusive range with two ISO fields; an empty bound = open.
                        for (bound in listOf("from" to "common_filter_from", "to" to "common_filter_to")) {
                            val (boundKey, boundRes) = bound
                            funBuilder.addStatement("            MagecOutlinedTextField(")
                            funBuilder.addStatement("                value = state.activeFilters[%S] ?: \"\",", "${filter.field}.$boundKey")
                            funBuilder.addStatement("                onValueChange = { viewModel.setDateBound(%S, it) },", "${filter.field}.$boundKey")
                            funBuilder.addStatement("                label = { Text($filterLabelRes + \" \u00b7 \" + stringResource(R.string.$boundRes)) },")
                            funBuilder.addStatement("                placeholder = { Text(stringResource(R.string.hint_date_iso)) },")
                            funBuilder.addStatement("                singleLine = true,")
                            funBuilder.addStatement("                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),")
                            funBuilder.addStatement("                modifier = Modifier.weight(1f).semantics { contentDescription = context.getString(R.string.a11y_form_field, %S) },", (field.label ?: filter.field.replaceFirstChar { c -> c.uppercase() }) + " " + boundKey)
                            funBuilder.addStatement("            )")
                        }
                    } else if (values != null) {
                    val valuesLiteral = values.joinToString(", ") { kotlinStringLiteral(it) }
                    funBuilder.addStatement("            FilterChip(")
                    funBuilder.addStatement("                colors = MagecDefaults.filterChipColors(),")
                    funBuilder.addStatement("                selected = state.activeFilters[%S] != null,", filter.field)
                    funBuilder.addStatement(
                        "                onClick = {",
                    )
                    funBuilder.addStatement("                    val options = listOf($valuesLiteral)")
                    funBuilder.addStatement("                    val current = state.activeFilters[%S]", filter.field)
                    funBuilder.addStatement("                    val index = options.indexOf(current)")
                    funBuilder.addStatement(
                        "                    val next = if (index == -1) options.first() else if (index == options.size - 1) options.last() else options[index + 1]",
                    )
                    funBuilder.addStatement("                    viewModel.onFilterChanged(%S, next)", filter.field)
                    funBuilder.addStatement("                },")
                    funBuilder.addStatement(
                        "                label = { Text(stringResource(R.string.entity_${CodegenUtils.snakeCase(screen.entity ?: "item")}_field_${CodegenUtils.snakeCase(filter.field)}_label) + (state.activeFilters[%S]?.let { \": \" + it } ?: \"\")) },",
                        filter.field,
                    )
                    funBuilder.addStatement("                modifier = Modifier.semantics { stateDescription = if (state.activeFilters[%S] != null) \"selected\" else \"not selected\" },", filter.field)
                    funBuilder.addStatement("            )")
                }
            }
            funBuilder.addStatement("        }")
        }

        if (screen.summary.isNotEmpty()) {
            funBuilder.addStatement("        Row(")
            funBuilder.addStatement("            modifier = Modifier.fillMaxWidth().padding(16.dp).semantics { liveRegion = LiveRegionMode.Polite },")
            funBuilder.addStatement("            horizontalArrangement = Arrangement.SpaceEvenly,")
            funBuilder.addStatement("        ) {")
            for ((summaryName, summaryConfig) in screen.summary) {
                funBuilder.addStatement("            Column(")
                funBuilder.addStatement("                horizontalAlignment = Alignment.CenterHorizontally,")
                funBuilder.addStatement("                modifier = Modifier.clearAndSetSemantics { contentDescription = context.getString(R.string.a11y_stat_value, %S, state.$summaryName.toString()) },", summaryConfig.label ?: summaryName)
                funBuilder.addStatement("            ) {")
                funBuilder.addStatement("                Text(")
                funBuilder.addStatement("                    text = state.$summaryName.toString(),")
                funBuilder.addStatement("                    style = MaterialTheme.typography.headlineSmall,")
                funBuilder.addStatement("                )")
                funBuilder.addStatement("                Text(")
                funBuilder.addStatement("                    text = %S,", summaryConfig.label ?: summaryName)
                funBuilder.addStatement("                    style = MaterialTheme.typography.bodySmall,")
                funBuilder.addStatement("                )")
                funBuilder.addStatement("            }")
            }
            funBuilder.addStatement("        }")
        }

        funBuilder.addStatement("        when (val items = state.items) {")
        funBuilder.addStatement("            is AsyncValue.Loading -> LoadingScreen()")
        funBuilder.addStatement("            is AsyncValue.Error -> ErrorScreen(")
        funBuilder.addStatement("                message = items.throwable.message ?: stringResource(R.string.common_error),")
        funBuilder.addStatement("                onRetry = { viewModel.loadData() },")
        funBuilder.addStatement("            )")
        funBuilder.addStatement("            is AsyncValue.Empty -> EmptyScreen(")
        val emptyIcon = CodegenUtils.iconRef(screen.empty?.icon ?: "info")
        funBuilder.addStatement("                icon = { Icon($emptyIcon, contentDescription = null, modifier = Modifier.size(64.dp)) },")
        val empty = screen.empty
        funBuilder.addStatement("                title = stringResource(R.string.screen_${screenKey}_empty_title),")
        if (empty?.message != null) {
            funBuilder.addStatement("                message = stringResource(R.string.screen_${screenKey}_empty_message),")
        }
        funBuilder.addStatement("            )")
        funBuilder.addStatement("            is AsyncValue.Success -> {")
        funBuilder.addStatement("                Text(")
        funBuilder.addStatement("                    text = stringResource(R.string.a11y_results_count, items.data.size),")
        funBuilder.addStatement("                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.padding(horizontal = 16.dp),")
        funBuilder.addStatement("                    style = MaterialTheme.typography.bodySmall,")
        funBuilder.addStatement("                    color = MaterialTheme.colorScheme.onSurfaceVariant,")
        funBuilder.addStatement("                )")
        funBuilder.addStatement("                LazyColumn(")
        funBuilder.addStatement("                    modifier = Modifier.fillMaxSize(),")
        funBuilder.addStatement("                    contentPadding = PaddingValues(16.dp),")
        funBuilder.addStatement("                    verticalArrangement = Arrangement.spacedBy(8.dp),")
        funBuilder.addStatement("                ) {")
        funBuilder.addStatement("                    items(items.data, key = { it.id }) { item ->")

        funBuilder.addStatement("                        ListItem(")
        // Title resolution: explicit items.title wins; otherwise prefer a
        // title/name/label field, then the first string-ish field — never a
        // raw id (device smoke-test caught UUIDs as row headlines).
        val STRING_TYPES = setOf(FieldType.TEXT, FieldType.LONG_TEXT, FieldType.EMAIL, FieldType.PHONE, FieldType.URL, FieldType.ENUM, FieldType.IMAGE, FieldType.FILE, FieldType.JSON, FieldType.PASSWORD, FieldType.RELATION)
        val declaredTitle = items?.title?.takeIf { entity?.fields?.containsKey(it) == true }
        val effectiveTitle = declaredTitle
            ?: entity?.fields?.entries?.firstOrNull { it.key in setOf("title", "name", "label") }?.key
            ?: entity?.fields?.entries?.firstOrNull { it.value.type in STRING_TYPES }?.key
            ?: "id"
        val titleField = entity?.fields?.get(effectiveTitle)
        val titleIsString = titleField == null || titleField.type in STRING_TYPES
        val titleBase = if (titleField != null && CodegenUtils.isNullable(titleField)) "item.$effectiveTitle ?: \"\"" else "item.$effectiveTitle"
        val titleExpr = if (titleIsString) titleBase else "$titleBase.toString()"
        funBuilder.addStatement("                            headlineContent = { Text($titleExpr) },")
        if (items?.subtitle != null) {
            val subField = entity?.fields?.get(items.subtitle)
            val subIsString = subField == null || subField.type in listOf(FieldType.TEXT, FieldType.LONG_TEXT, FieldType.EMAIL, FieldType.PHONE, FieldType.URL, FieldType.ENUM, FieldType.IMAGE, FieldType.FILE, FieldType.JSON, FieldType.PASSWORD, FieldType.RELATION)
            val subBase = if (subField != null && CodegenUtils.isNullable(subField)) "item.${items.subtitle} ?: \"\"" else "item.${items.subtitle}"
            val subExpr = if (subIsString) subBase else "$subBase.toString()"
            funBuilder.addStatement("                            supportingContent = { Text($subExpr) },")
        }
        if (items?.trailing != null) {
            val trailingField = entity?.fields?.get(items.trailing)
            if (trailingField?.type == FieldType.CURRENCY) {
                funBuilder.addStatement("                            trailingContent = { Text(CurrencyFormatter.format(item.${items.trailing})) },")
            } else {
                funBuilder.addStatement("                            trailingContent = { Text(item.${items.trailing}.toString()) },")
            }
        }
        if (items?.image != null) {
            funBuilder.addStatement("                            leadingContent = {")
            funBuilder.addStatement("                                AsyncImage(")
            funBuilder.addStatement("                                    model = item.${items.image},")
            funBuilder.addStatement("                                    contentDescription = stringResource(R.string.a11y_image, $titleExpr),")
            funBuilder.addStatement("                                    modifier = Modifier.size(48.dp).clip(CircleShape),")
            funBuilder.addStatement("                                    contentScale = ContentScale.Crop,")
            funBuilder.addStatement("                                )")
            funBuilder.addStatement("                            },")
        }
        funBuilder.addStatement("                            modifier = Modifier")
        val detailRouteEntry = spec.navigation?.routes?.entries?.firstOrNull {
            spec.screens[it.value.screen]?.type == ScreenType.DETAIL && spec.screens[it.value.screen]?.entity == screen.entity
        }
        val detailRoute = detailRouteEntry?.key ?: (screen.entity ?: "item") + "Detail"
        // The tap only exists if the destination declares exactly the id: without
        // params the route has no placeholder and navigating to "route/id"
        // matches no destination (NavController crash); without a detail with
        // params the list is flat, with no false affordance.
        val detailTakesId = detailRouteEntry?.value?.params?.size == 1 &&
            spec.screens[detailRouteEntry.value.screen]?.type == ScreenType.DETAIL &&
            spec.screens[detailRouteEntry.value.screen]?.entity == screen.entity
        if (detailTakesId) {
            funBuilder.addStatement("                                .clickable { onNavigate(%S + \"/\" + item.id) }", detailRoute)
        }
        funBuilder.addStatement("                                .semantics(mergeDescendants = true) { contentDescription = $titleExpr },")
        funBuilder.addStatement("                        )")

        funBuilder.addStatement("                    }")
        funBuilder.addStatement("                }")
        funBuilder.addStatement("            }")
        funBuilder.addStatement("        }")
        funBuilder.addStatement("    }")
        funBuilder.addStatement("}")
    }

    private fun generateFormScreen(spec: AppSpec, name: String, screen: Screen, funBuilder: FunSpec.Builder, entityPkg: String) {
        val entity = spec.entities[screen.entity ?: ""]
        val screenKey = CodegenUtils.snakeCase(name)
        val currencyFields = entity?.fields
            ?.filter { it.value.type == FieldType.CURRENCY }
            ?.keys ?: emptySet()
        val nullableFields = entity?.fields?.filter { CodegenUtils.isNullable(it.value) }?.keys ?: emptySet()

        funBuilder.addStatement("LaunchedEffect(Unit) {")
        funBuilder.addStatement("    if (state.form == null) viewModel.initNew()")
        if (hasRelationFields(entity)) {
            // Dropdown options: without this call the menu stayed at
            // "Content is loading" forever (toolcheck, 2026-12-12).
            funBuilder.addStatement("    viewModel.init()")
        }
        funBuilder.addStatement("}")
        // T4: image/file fields bring the import runtime (launcher +
        // snackbar) even when the screen declares no actions.
        val mediaFields = mediaFieldNames(spec, screen)
        val locationFields = locationFieldNames(spec, screen)
        if (screenNeedsActionRuntime(screen) || mediaFields.isNotEmpty() || locationFields.isNotEmpty() ||
            screenHasPostCommitCalls(screen)
        ) {
            funBuilder.addStatement("val actionScope = rememberCoroutineScope()")
            funBuilder.addStatement("val snackbarHostState = remember { SnackbarHostState() }")
            if (screenHasDialogActions(screen)) {
                emitDialogStateAndHost(funBuilder, "")
            }
        }
        // Field states (dropdowns, reveal, pickers, location
        // text) are declared BEFORE the launchers: their lambdas capture
        // them and Kotlin requires prior declaration.
        val formFieldNames = if (screen.fields.isNotEmpty()) {
            screen.fieldNames
        } else {
            entity?.fields?.entries?.filter { it.value.computed == null }?.map { it.key } ?: emptyList()
        }
        emitExpandedStateDeclarations(funBuilder, formFieldNames, entity)
        if (mediaFields.isNotEmpty()) {
            emitMediaLauncherDeclarations(funBuilder, mediaFields, entity)
        }
        if (locationFields.isNotEmpty()) {
            emitLocationLauncherDeclarations(funBuilder, locationFields, entity)
        }
        funBuilder.addStatement("LaunchedEffect(state.saveSuccess) {")
        funBuilder.addStatement("    if (state.saveSuccess) {")
        emitPostCommitChain(
            funBuilder = funBuilder,
            site = "form screen '$name' onSave",
            list = resolveActions(screen.onSave),
            ctx = CallCtx(
                entityName = screen.entity,
                currencyFields = currencyFields,
                nullableFields = nullableFields,
                itemVar = "state.form?.entity?",
                secretsFqn = "${packageName(spec)}.Secrets",
                settings = spec.settings,
            ),
        )
        funBuilder.addStatement("        a11yView.announceForAccessibility(context.getString(R.string.a11y_item_saved))")
        funBuilder.addStatement("        onNavigate(\"back\")")
        funBuilder.addStatement("    }")
        funBuilder.addStatement("}")
        funBuilder.addStatement("LaunchedEffect(state.deleted) {")
        funBuilder.addStatement("    if (state.deleted) {")
        emitPostCommitChain(
            funBuilder = funBuilder,
            site = "form screen '$name' onDelete",
            list = resolveActions(screen.onDelete),
            ctx = CallCtx(
                entityName = screen.entity,
                currencyFields = currencyFields,
                nullableFields = nullableFields,
                itemVar = "state.form?.entity?",
                secretsFqn = "${packageName(spec)}.Secrets",
                settings = spec.settings,
            ),
        )
        funBuilder.addStatement("        a11yView.announceForAccessibility(context.getString(R.string.a11y_item_deleted))")
        funBuilder.addStatement("        onNavigate(\"back\")")
        funBuilder.addStatement("    }")
        funBuilder.addStatement("}")
        emitResultObservers(funBuilder, spec, screen) { field, value ->
            "viewModel.setFromResult(${kotlinStringLiteral(field)}, $value)"
        }
        if (screenHasPermissionActions(screen)) {
            emitPermissionStateDeclarations(
                funBuilder = funBuilder,
                site = "form screen '$name'",
                screen = screen,
                ctx = CallCtx(
                    entityName = screen.entity,
                    currencyFields = currencyFields,
                    nullableFields = nullableFields,
                    itemVar = "state.form?.entity?",
                    secretsFqn = "${packageName(spec)}.Secrets",
                    settings = spec.settings,
                ),
                setStatement = { field, value ->
                    "viewModel.setFromResult(${kotlinStringLiteral(field)}, $value)"
                },
                indent = "",
            )
        }
        if (screenHasEvents(screen)) {
            emitEventSubscriptions(
                funBuilder = funBuilder,
                site = "form screen '$name'",
                screen = screen,
                ctx = CallCtx(
                    entityName = screen.entity,
                    currencyFields = currencyFields,
                    nullableFields = nullableFields,
                    itemVar = "state.form?.entity?",
                    secretsFqn = "${packageName(spec)}.Secrets",
                    settings = spec.settings,
                ),
                setStatement = { field, value ->
                    "viewModel.setFromResult(${kotlinStringLiteral(field)}, $value)"
                },
                indent = "",
            )
        }
        funBuilder.addStatement("val form = state.form")
        funBuilder.addStatement("Scaffold(")
        funBuilder.addStatement("    topBar = {")
        funBuilder.addStatement("        TopAppBar(")
        funBuilder.addStatement("            title = { Text(${formTitleExpr(spec, screen, name, screen.entity, currencyFields, screenKey)}) },")
        funBuilder.addStatement("            navigationIcon = {")
        funBuilder.addStatement("                IconButton(")
        funBuilder.addStatement("                    onClick = { onNavigate(%S) },", "back")
        funBuilder.addStatement("                    modifier = Modifier.semantics { contentDescription = context.getString(R.string.a11y_navigate_back) },")
        funBuilder.addStatement("                ) {")
        funBuilder.addStatement("                    Icon(Icons.Default.ArrowBack, contentDescription = null)")
        funBuilder.addStatement("                }")
        funBuilder.addStatement("            },")
        funBuilder.addStatement("        )")
        funBuilder.addStatement("    },")
        if (screenNeedsActionRuntime(screen) || mediaFieldNames(spec, screen).isNotEmpty() ||
            locationFieldNames(spec, screen).isNotEmpty()
        ) {
            funBuilder.addStatement("    snackbarHost = { SnackbarHost(snackbarHostState) },")
        }
        funBuilder.addStatement(") { padding ->")
        funBuilder.addStatement("    if (form == null) {")
        funBuilder.addStatement("        LoadingScreen()")
        funBuilder.addStatement("        return@Scaffold")
        funBuilder.addStatement("    }")
        funBuilder.addStatement("    Column(")
        funBuilder.addStatement("        modifier = Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),")
        funBuilder.addStatement("        verticalArrangement = Arrangement.spacedBy(16.dp),")
        funBuilder.addStatement("    ) {")

        val declaredRefs = screen.fields
        if (declaredRefs.isEmpty()) {
            val formFields = entity?.fields?.entries
                ?.filter { it.value.computed == null }
                ?.toList() ?: emptyList()
            for ((fieldName, field) in formFields) {
                generateFormField(funBuilder, fieldName, field, entity, screen.entity ?: "entity", allowCurrentLocation = spec.use.contains("location"))
            }
        } else {
            // YAML order: fields and embedded components (F4) mixed.
            var componentIndex = 0
            for (ref in declaredRefs) {
                when (ref) {
                    is FieldRef.Field -> {
                        val entry = entity?.fields?.entries?.firstOrNull { it.key == ref.name }
                        if (entry != null) {
                            generateFormField(funBuilder, entry.key, entry.value, entity, screen.entity ?: "entity", allowCurrentLocation = spec.use.contains("location"))
                        }
                    }
                    is FieldRef.Component -> emitComponent(
                        funBuilder = funBuilder,
                        site = "form screen '$name'",
                        component = ref.component,
                        index = componentIndex++,
                        setStatement = { field, value ->
                            "viewModel.setFromResult(${kotlinStringLiteral(field)}, $value)"
                        },
                        liveValue = { field -> "(state.form?.entity?.$field?.toString() ?: \"\")" },
                        indent = "        ",
                    )
                }
            }
        }

        funBuilder.addStatement("        Spacer(modifier = Modifier.height(16.dp))")

        funBuilder.addStatement("        Button(")
        funBuilder.addStatement("            colors = MagecDefaults.buttonColors(),")
        funBuilder.addStatement("            onClick = { viewModel.save() },")
        funBuilder.addStatement("            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),")
        funBuilder.addStatement("            enabled = !state.isSaving,")
        funBuilder.addStatement("        ) {")
        funBuilder.addStatement("            if (state.isSaving) {")
        funBuilder.addStatement("                CircularProgressIndicator(modifier = Modifier.size(20.dp).semantics { contentDescription = context.getString(R.string.a11y_saving) })")
        funBuilder.addStatement("            } else {")
        funBuilder.addStatement("                Text(stringResource(R.string.common_save))")
        funBuilder.addStatement("            }")
        funBuilder.addStatement("        }")
        // Real validation (required/min/max) inline: previously the form saved
        // anything and the message did not exist.
        if (formHasValidation(spec, screen)) {
            funBuilder.addStatement("        state.validationMessage?.let { message ->")
            funBuilder.addStatement("            Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })")
            funBuilder.addStatement("        }")
        }

        val deleteAction = resolveActions(screen.onDelete).firstOrNull { it.type == ActionType.DELETE }
        if (deleteAction != null) {
            val delConfirm = confirmResName(name, deleteAction)
            if (delConfirm != null) {
                funBuilder.addStatement("        var formDeleteConfirm by remember { mutableStateOf(false) }")
            }
            funBuilder.addStatement("        OutlinedButton(")
            funBuilder.addStatement(
                "            onClick = { ${if (delConfirm != null) "formDeleteConfirm = true" else "viewModel.delete()"} },",
            )
            funBuilder.addStatement("            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),")
            funBuilder.addStatement("            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),")
            funBuilder.addStatement("        ) {")
            funBuilder.addStatement("            Text(stringResource(R.string.common_delete))")
            funBuilder.addStatement("        }")
            if (delConfirm != null) {
                emitConfirmDialog(
                    funBuilder, "        ", "formDeleteConfirm", delConfirm,
                    actionLabelExpr(screenKey, deleteAction), "viewModel.delete()",
                )
            }
        }

        // Form actions: `call`, `showDialog`, `showChoose`
        // and `requestPermission` (F5) buttons, with `visibleIf`/`enabledIf` evaluated
        // against the live form state (T6).
        var formPermissionIndex = 0
        var formChooseIndex = 0
        var formActionIndex = 0
        for (formAction in screen.actions) {
            val formConfirmVar = "formConfirm$formActionIndex"
            formActionIndex++
            val formVisible = formConditionExpr(
                formAction.visibleIf, spec, screen,
                "form screen '$name' action '${formAction.label ?: formAction.type}' visibleIf",
            )
            val formEnabled = formConditionExpr(
                formAction.enabledIf, spec, screen,
                "form screen '$name' action '${formAction.label ?: formAction.type}' enabledIf",
            )
            if (formVisible != null) funBuilder.addStatement("        if ($formVisible) {")
            when (formAction.type) {
                ActionType.CALL -> emitCallButton(
                    funBuilder = funBuilder,
                    site = "form screen '$name' action '${formAction.label ?: formAction.action}'",
                    action = formAction,
                    screenKey = screenKey,
                    ctx = CallCtx(
                        entityName = screen.entity,
                        currencyFields = currencyFields,
                        nullableFields = nullableFields,
                        itemVar = "state.form?.entity?",
                        secretsFqn = "${packageName(spec)}.Secrets",
                        settings = spec.settings,
                    ),
                    setStatement = { field, value ->
                        "viewModel.setFromResult(${kotlinStringLiteral(field)}, $value)"
                    },
                    indent = "        ",
                    enabledExpr = formEnabled,
                    confirmRes = confirmResName(name, formAction),
                    confirmVar = formConfirmVar,
                )
                ActionType.SHOW_DIALOG -> emitDialogButton(
                    funBuilder = funBuilder,
                    site = "form screen '$name' action '${formAction.label ?: "showDialog"}'",
                    action = formAction,
                    screenKey = screenKey,
                    ctx = CallCtx(
                        entityName = screen.entity,
                        currencyFields = currencyFields,
                        nullableFields = nullableFields,
                        itemVar = "state.form?.entity?",
                        secretsFqn = "${packageName(spec)}.Secrets",
                        settings = spec.settings,
                    ),
                    indent = "        ",
                    enabledExpr = formEnabled,
                )
                ActionType.SHOW_CHOOSE -> emitChooseButton(
                    funBuilder = funBuilder,
                    site = "form screen '$name' action '${formAction.label ?: "showChoose"}'",
                    action = formAction,
                    screenKey = screenKey,
                    ctx = CallCtx(
                        entityName = screen.entity,
                        currencyFields = currencyFields,
                        nullableFields = nullableFields,
                        itemVar = "state.form?.entity?",
                        secretsFqn = "${packageName(spec)}.Secrets",
                        settings = spec.settings,
                    ),
                    setStatement = { field, value ->
                        "viewModel.setFromResult(${kotlinStringLiteral(field)}, $value)"
                    },
                    indent = "        ",
                    index = formChooseIndex++,
                    enabledExpr = formEnabled,
                )
                ActionType.REQUEST_PERMISSION -> emitPermissionButton(
                    funBuilder = funBuilder,
                    site = "form screen '$name' action '${formAction.label ?: formAction.permission}'",
                    action = formAction,
                    screenKey = screenKey,
                    ctx = CallCtx(
                        entityName = screen.entity,
                        currencyFields = currencyFields,
                        nullableFields = nullableFields,
                        itemVar = "state.form?.entity?",
                        secretsFqn = "${packageName(spec)}.Secrets",
                        settings = spec.settings,
                    ),
                    setStatement = { field, value ->
                        "viewModel.setFromResult(${kotlinStringLiteral(field)}, $value)"
                    },
                    indent = "        ",
                    index = formPermissionIndex++,
                    enabledExpr = formEnabled,
                    confirmRes = confirmResName(name, formAction),
                    confirmVar = formConfirmVar,
                )
                else -> Unit
            }
            if (formVisible != null) funBuilder.addStatement("        }")
        }

        funBuilder.addStatement("    }")
        funBuilder.addStatement("}")
    }

    /** `widget: slider`: a Material 3 Slider bound to a numeric field. */
    private fun emitSliderField(
        funBuilder: FunSpec.Builder,
        fieldName: String,
        field: Field,
        updateMethod: String,
        labelRes: String,
        label: String,
    ) {
        val min = field.min?.toDoubleOrNull() ?: 0.0
        val max = field.max?.toDoubleOrNull() ?: 100.0
        val valueExpr = when (field.type) {
            FieldType.INT -> "(form.entity.$fieldName ?: 0).toFloat()"
            FieldType.DECIMAL -> "(form.entity.$fieldName ?: 0.0).toFloat()"
            else -> "(form.entity.$fieldName ?: 0L).toFloat()"
        }
        val onValue = when (field.type) {
            FieldType.INT -> "$updateMethod(it.toInt())"
            // Compose hands the slider a Float and Kotlin never widens it
            // implicitly: the decimal setter takes Double/Double?, so the
            // bare `it` did not compile (round-2 authoring trial).
            FieldType.DECIMAL -> "$updateMethod(it.toDouble())"
            else -> "$updateMethod(it.toLong())"
        }
        funBuilder.addStatement("        Text($labelRes)")
        funBuilder.addStatement("        %M(", sliderMember)
        funBuilder.addStatement("            value = $valueExpr,")
        funBuilder.addStatement("            onValueChange = { $onValue },")
        funBuilder.addStatement("            valueRange = ${min}f..${max}f,")
        funBuilder.addStatement("            modifier = Modifier.fillMaxWidth().semantics { contentDescription = context.getString(R.string.a11y_form_field, %S) },", label)
        funBuilder.addStatement("        )")
    }

    private fun generateFormField(funBuilder: FunSpec.Builder, fieldName: String, field: Field, entity: Entity?, entityName: String, allowCurrentLocation: Boolean = false) {
        val label = field.label ?: fieldName.replaceFirstChar { it.uppercase() }
        val updateMethod = "viewModel.update${fieldName.replaceFirstChar { it.uppercase() }}"
        val labelRes = "stringResource(R.string.entity_${CodegenUtils.snakeCase(entityName)}_field_${CodegenUtils.snakeCase(fieldName)}_label)"

        // `widget: slider` on a numeric field renders a Slider (min..max,
        // default 0..100) instead of a text input.
        if (field.widget == "slider" && field.type in setOf(FieldType.INT, FieldType.DECIMAL, FieldType.CURRENCY)) {
            emitSliderField(funBuilder, fieldName, field, updateMethod, labelRes, label)
            return
        }

        when (field.type) {
            FieldType.TEXT, FieldType.EMAIL, FieldType.PHONE, FieldType.URL -> {
                funBuilder.addStatement("        MagecOutlinedTextField(")
                funBuilder.addStatement("            value = form.entity.$fieldName ?: \"\",")
                funBuilder.addStatement("            onValueChange = { $updateMethod(it) },")
                funBuilder.addStatement("            label = { Text($labelRes) },")
                funBuilder.addStatement("            modifier = Modifier.fillMaxWidth().semantics { contentDescription = context.getString(R.string.a11y_form_field, %S) },", label)
                funBuilder.addStatement("            singleLine = true,")
                if (field.type == FieldType.EMAIL) {
                    funBuilder.addStatement("            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),")
                }
                if (field.type == FieldType.PHONE) {
                    funBuilder.addStatement("            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),")
                }
                funBuilder.addStatement("        )")
            }
            FieldType.LONG_TEXT -> {
                funBuilder.addStatement("        MagecOutlinedTextField(")
                funBuilder.addStatement("            value = form.entity.$fieldName ?: \"\",")
                funBuilder.addStatement("            onValueChange = { $updateMethod(it) },")
                funBuilder.addStatement("            label = { Text($labelRes) },")
                funBuilder.addStatement("            modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp).semantics { contentDescription = context.getString(R.string.a11y_form_field, %S) },", label)
                funBuilder.addStatement("            maxLines = 5,")
                funBuilder.addStatement("        )")
            }
            FieldType.INT -> {
                val intSuffix = if (CodegenUtils.isNullable(field)) "?.toString() ?: \"\"" else ".toString()"
                funBuilder.addStatement("        MagecOutlinedTextField(")
                funBuilder.addStatement("            value = form.entity.$fieldName$intSuffix,")
                funBuilder.addStatement("            onValueChange = { $updateMethod(it.toIntOrNull() ?: 0) },")
                funBuilder.addStatement("            label = { Text($labelRes) },")
                funBuilder.addStatement("            modifier = Modifier.fillMaxWidth().semantics { contentDescription = context.getString(R.string.a11y_form_field, %S) },", label)
                funBuilder.addStatement("            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),")
                funBuilder.addStatement("            singleLine = true,")
                funBuilder.addStatement("        )")
            }
            FieldType.CURRENCY -> {
                val nullableSuffix = if (CodegenUtils.isNullable(field)) " ?: 0L" else ""
                funBuilder.addStatement("        MagecOutlinedTextField(")
                funBuilder.addStatement("            value = CurrencyFormatter.formatPlain(form.entity.$fieldName$nullableSuffix),")
                funBuilder.addStatement("            onValueChange = { $updateMethod(CurrencyFormatter.parse(it)) },")
                funBuilder.addStatement("            label = { Text($labelRes) },")
                funBuilder.addStatement("            modifier = Modifier.fillMaxWidth().semantics { contentDescription = context.getString(R.string.a11y_form_field, %S) },", label)
                funBuilder.addStatement("            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),")
                funBuilder.addStatement("            singleLine = true,")
                funBuilder.addStatement("        )")
            }
            FieldType.DECIMAL -> {
                val valueExpr = if (CodegenUtils.isNullable(field)) {
                    "form.entity.$fieldName?.toString() ?: \"\""
                } else {
                    "form.entity.$fieldName.toString()"
                }
                funBuilder.addStatement("        MagecOutlinedTextField(")
                funBuilder.addStatement("            value = $valueExpr,")
                funBuilder.addStatement("            onValueChange = { $updateMethod(it.toDoubleOrNull() ?: 0.0) },")
                funBuilder.addStatement("            label = { Text($labelRes) },")
                funBuilder.addStatement("            modifier = Modifier.fillMaxWidth().semantics { contentDescription = context.getString(R.string.a11y_form_field, %S) },", label)
                funBuilder.addStatement("            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),")
                funBuilder.addStatement("            singleLine = true,")
                funBuilder.addStatement("        )")
            }
            FieldType.BOOLEAN -> {
                val nullable = CodegenUtils.isNullable(field)
                val checkedExpr = if (nullable) "form.entity.$fieldName == true" else "form.entity.$fieldName"
                funBuilder.addStatement("        Row(")
                funBuilder.addStatement("            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),")
                funBuilder.addStatement("            horizontalArrangement = Arrangement.SpaceBetween,")
                funBuilder.addStatement("            verticalAlignment = Alignment.CenterVertically,")
                funBuilder.addStatement("        ) {")
                funBuilder.addStatement("            Text($labelRes)")
                funBuilder.addStatement("            Switch(")
                funBuilder.addStatement("                checked = $checkedExpr,")
                funBuilder.addStatement("                onCheckedChange = { $updateMethod(it) },")
                funBuilder.addStatement("                modifier = Modifier.semantics {")
                funBuilder.addStatement("                    stateDescription = if ($checkedExpr) context.getString(R.string.a11y_switch_on, %S) else context.getString(R.string.a11y_switch_off, %S)", label, label)
                funBuilder.addStatement("                },")
                funBuilder.addStatement("            )")
                funBuilder.addStatement("        }")
            }
            FieldType.ENUM -> {
                val values = field.values ?: emptyList()
                funBuilder.addStatement("        ExposedDropdownMenuBox(")
                funBuilder.addStatement("            expanded = ${fieldName}Expanded,")
                funBuilder.addStatement("            onExpandedChange = { ${fieldName}Expanded = it },")
                funBuilder.addStatement("        ) {")
                funBuilder.addStatement("            MagecOutlinedTextField(")
                funBuilder.addStatement("                value = form.entity.$fieldName ?: \"\",")
                funBuilder.addStatement("                onValueChange = {},")
                funBuilder.addStatement("                readOnly = true,")
                funBuilder.addStatement("                label = { Text($labelRes) },")
                funBuilder.addStatement("                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = ${fieldName}Expanded) },")
                funBuilder.addStatement("                modifier = Modifier.fillMaxWidth().menuAnchor().semantics { contentDescription = context.getString(R.string.a11y_dropdown, %S) },", label)
                funBuilder.addStatement("            )")
                funBuilder.addStatement("            ExposedDropdownMenu(")
                funBuilder.addStatement("                expanded = ${fieldName}Expanded,")
                funBuilder.addStatement("                onDismissRequest = { ${fieldName}Expanded = false },")
                funBuilder.addStatement("            ) {")
                for (value in values) {
                    funBuilder.addStatement("                DropdownMenuItem(")
                    funBuilder.addStatement("                    text = { Text(stringResource(R.string.entity_${CodegenUtils.snakeCase(entityName)}_field_${CodegenUtils.snakeCase(fieldName)}_${CodegenUtils.snakeCase(value)})) },")
                    funBuilder.addStatement("                    onClick = {")
                    funBuilder.addStatement("                        $updateMethod(%S)", value)
                    funBuilder.addStatement("                        ${fieldName}Expanded = false")
                    funBuilder.addStatement("                    },")
                    funBuilder.addStatement("                )")
                }
                funBuilder.addStatement("            }")
                funBuilder.addStatement("        }")
            }
            FieldType.RELATION -> {
                val prop = relationPropName(fieldName)
                funBuilder.addStatement("        val ${fieldName}Options = state.$prop")
                funBuilder.addStatement("        val ${fieldName}Loaded = state.${relationLoadedPropName(fieldName)}")
                funBuilder.addStatement("        ExposedDropdownMenuBox(")
                funBuilder.addStatement("            expanded = ${fieldName}Expanded,")
                funBuilder.addStatement("            onExpandedChange = { ${fieldName}Expanded = it },")
                funBuilder.addStatement("        ) {")
                funBuilder.addStatement("            MagecOutlinedTextField(")
                funBuilder.addStatement("                value = ${fieldName}Options.firstOrNull { it.id == form.entity.$fieldName }?.label ?: form.entity.$fieldName ?: \"\",")
                funBuilder.addStatement("                onValueChange = {},")
                funBuilder.addStatement("                readOnly = true,")
                funBuilder.addStatement("                label = { Text($labelRes) },")
                funBuilder.addStatement("                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = ${fieldName}Expanded) },")
                funBuilder.addStatement("                modifier = Modifier.fillMaxWidth().menuAnchor().semantics { contentDescription = context.getString(R.string.a11y_dropdown, %S) },", label)
                funBuilder.addStatement("            )")
                funBuilder.addStatement("            ExposedDropdownMenu(")
                funBuilder.addStatement("                expanded = ${fieldName}Expanded,")
                funBuilder.addStatement("                onDismissRequest = { ${fieldName}Expanded = false },")
                funBuilder.addStatement("            ) {")
                funBuilder.addStatement("                if (${fieldName}Options.isEmpty() && !${fieldName}Loaded) {")
                funBuilder.addStatement("                    DropdownMenuItem(text = { Text(stringResource(R.string.a11y_loading)) }, onClick = {})")
                funBuilder.addStatement("                } else if (${fieldName}Options.isEmpty()) {")
                // An empty relation table is not a loading state: telling a screen
                // reader user to wait is a lie, and it was what the sweeps saw on a
                // fresh install (relation dropdown showed "Content is loading").
                funBuilder.addStatement("                    DropdownMenuItem(text = { Text(stringResource(R.string.a11y_no_options)) }, onClick = {})")
                funBuilder.addStatement("                }")
                funBuilder.addStatement("                for (opt in ${fieldName}Options) {")
                funBuilder.addStatement("                    DropdownMenuItem(")
                funBuilder.addStatement("                        text = { Text(opt.label) },")
                funBuilder.addStatement("                        onClick = {")
                funBuilder.addStatement("                            $updateMethod(opt.id)")
                funBuilder.addStatement("                            ${fieldName}Expanded = false")
                funBuilder.addStatement("                        },")
                funBuilder.addStatement("                    )")
                funBuilder.addStatement("                }")
                funBuilder.addStatement("            }")
                funBuilder.addStatement("        }")
            }
            FieldType.PASSWORD -> {
                funBuilder.addStatement("        MagecOutlinedTextField(")
                funBuilder.addStatement("            value = form.entity.$fieldName ?: \"\",")
                funBuilder.addStatement("            onValueChange = { $updateMethod(it) },")
                funBuilder.addStatement("            label = { Text($labelRes) },")
                funBuilder.addStatement("            singleLine = true,")
                funBuilder.addStatement("            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),")
                funBuilder.addStatement("            visualTransformation = if (${fieldName}Revealed) VisualTransformation.None else PasswordVisualTransformation(),")
                funBuilder.addStatement("            trailingIcon = {")
                funBuilder.addStatement("                // Texto, no icono: el proyecto depende solo de icons-core")
                funBuilder.addStatement("                TextButton(modifier = Modifier.heightIn(min = 48.dp), onClick = { ${fieldName}Revealed = !${fieldName}Revealed }) {")
                funBuilder.addStatement("                    Text(stringResource(if (${fieldName}Revealed) R.string.a11y_hide_password else R.string.a11y_show_password))")
                funBuilder.addStatement("                }")
                funBuilder.addStatement("            },")
                funBuilder.addStatement("            modifier = Modifier.fillMaxWidth().semantics { contentDescription = context.getString(R.string.a11y_form_field, %S) },", label)
                funBuilder.addStatement("        )")
            }
            FieldType.DATE -> {
                // T2: real editor with the Material 3 date picker (previously it was
                // a read-only field with an icon suggesting a false click).
                val nullable = CodegenUtils.isNullable(field)
                funBuilder.addStatement("        MagecOutlinedTextField(")
                funBuilder.addStatement("            value = form.entity.$fieldName?.toString() ?: \"\",")
                funBuilder.addStatement("            onValueChange = {},")
                funBuilder.addStatement("            readOnly = true,")
                funBuilder.addStatement("            label = { Text($labelRes) },")
                funBuilder.addStatement("            trailingIcon = {")
                funBuilder.addStatement("                IconButton(onClick = { ${fieldName}Picking = true }) {")
                funBuilder.addStatement("                    Icon(Icons.Default.DateRange, contentDescription = stringResource(R.string.a11y_pick_date))")
                funBuilder.addStatement("                }")
                funBuilder.addStatement("            },")
                funBuilder.addStatement("            modifier = Modifier.fillMaxWidth().clickable { ${fieldName}Picking = true }.semantics { contentDescription = context.getString(R.string.a11y_form_field, %S) },", label)
                funBuilder.addStatement("        )")
                funBuilder.addStatement("        if (${fieldName}Picking) {")
                funBuilder.addStatement("            val ${fieldName}DateState = rememberDatePickerState(")
                funBuilder.addStatement("                initialSelectedDateMillis = form.entity.$fieldName?.atStartOfDay(java.time.ZoneOffset.UTC)?.toInstant()?.toEpochMilli(),")
                funBuilder.addStatement("            )")
                funBuilder.addStatement("            DatePickerDialog(")
                funBuilder.addStatement("                onDismissRequest = { ${fieldName}Picking = false },")
                funBuilder.addStatement("                confirmButton = {")
                funBuilder.addStatement("                    TextButton(modifier = Modifier.heightIn(min = 48.dp), onClick = {")
                funBuilder.addStatement("                        ${fieldName}DateState.selectedDateMillis?.let { millis ->")
                funBuilder.addStatement("                            $updateMethod(java.time.Instant.ofEpochMilli(millis).atZone(java.time.ZoneOffset.UTC).toLocalDate())")
                funBuilder.addStatement("                        }")
                funBuilder.addStatement("                        ${fieldName}Picking = false")
                funBuilder.addStatement("                    }) { Text(stringResource(R.string.common_ok)) }")
                funBuilder.addStatement("                },")
                funBuilder.addStatement("                dismissButton = {")
                if (nullable) {
                    funBuilder.addStatement("                    TextButton(modifier = Modifier.heightIn(min = 48.dp), onClick = { $updateMethod(null); ${fieldName}Picking = false }) { Text(stringResource(R.string.common_clear)) }")
                } else {
                    funBuilder.addStatement("                    TextButton(modifier = Modifier.heightIn(min = 48.dp), onClick = { ${fieldName}Picking = false }) { Text(stringResource(R.string.common_cancel)) }")
                }
                funBuilder.addStatement("                },")
                funBuilder.addStatement("            ) {")
                funBuilder.addStatement("                Column {")
                funBuilder.addStatement("                    Text($labelRes, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp).semantics { heading() })")
                funBuilder.addStatement("                    DatePicker(state = ${fieldName}DateState)")
                funBuilder.addStatement("                }")
                funBuilder.addStatement("            }")
                funBuilder.addStatement("        }")
            }
            FieldType.DATETIME -> {
                // T2: two real steps (date -> time) combined into an Instant
                // in the device's time zone.
                val nullable = CodegenUtils.isNullable(field)
                funBuilder.addStatement("        MagecOutlinedTextField(")
                funBuilder.addStatement("            value = form.entity.$fieldName?.toString() ?: \"\",")
                funBuilder.addStatement("            onValueChange = {},")
                funBuilder.addStatement("            readOnly = true,")
                funBuilder.addStatement("            label = { Text($labelRes) },")
                funBuilder.addStatement("            trailingIcon = {")
                funBuilder.addStatement("                IconButton(onClick = { ${fieldName}DatePicking = true }) {")
                funBuilder.addStatement("                    Icon(Icons.Default.DateRange, contentDescription = stringResource(R.string.a11y_pick_date))")
                funBuilder.addStatement("                }")
                funBuilder.addStatement("            },")
                funBuilder.addStatement("            modifier = Modifier.fillMaxWidth().clickable { ${fieldName}DatePicking = true }.semantics { contentDescription = context.getString(R.string.a11y_form_field, %S) },", label)
                funBuilder.addStatement("        )")
                funBuilder.addStatement("        if (${fieldName}DatePicking) {")
                funBuilder.addStatement("            val ${fieldName}CurrentZone = form.entity.$fieldName?.atZone(java.time.ZoneId.systemDefault())")
                funBuilder.addStatement("            val ${fieldName}DateState = rememberDatePickerState(")
                funBuilder.addStatement("                initialSelectedDateMillis = (${fieldName}CurrentZone?.toLocalDate() ?: java.time.LocalDate.now()).atStartOfDay(java.time.ZoneOffset.UTC)?.toInstant()?.toEpochMilli(),")
                funBuilder.addStatement("            )")
                funBuilder.addStatement("            DatePickerDialog(")
                funBuilder.addStatement("                onDismissRequest = { ${fieldName}DatePicking = false },")
                funBuilder.addStatement("                confirmButton = {")
                funBuilder.addStatement("                    TextButton(modifier = Modifier.heightIn(min = 48.dp), onClick = {")
                funBuilder.addStatement("                        ${fieldName}DateState.selectedDateMillis?.let { millis ->")
                funBuilder.addStatement("                            ${fieldName}PendingDate = java.time.Instant.ofEpochMilli(millis).atZone(java.time.ZoneOffset.UTC).toLocalDate()")
                funBuilder.addStatement("                        }")
                funBuilder.addStatement("                        ${fieldName}DatePicking = false")
                funBuilder.addStatement("                        ${fieldName}TimePicking = true")
                funBuilder.addStatement("                    }) { Text(stringResource(R.string.common_ok)) }")
                funBuilder.addStatement("                },")
                funBuilder.addStatement("                dismissButton = {")
                if (nullable) {
                    funBuilder.addStatement("                    TextButton(modifier = Modifier.heightIn(min = 48.dp), onClick = { $updateMethod(null); ${fieldName}DatePicking = false }) { Text(stringResource(R.string.common_clear)) }")
                } else {
                    funBuilder.addStatement("                    TextButton(modifier = Modifier.heightIn(min = 48.dp), onClick = { ${fieldName}DatePicking = false }) { Text(stringResource(R.string.common_cancel)) }")
                }
                funBuilder.addStatement("                },")
                funBuilder.addStatement("            ) {")
                funBuilder.addStatement("                Column {")
                funBuilder.addStatement("                    Text($labelRes, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp).semantics { heading() })")
                funBuilder.addStatement("                    DatePicker(state = ${fieldName}DateState)")
                funBuilder.addStatement("                }")
                funBuilder.addStatement("            }")
                funBuilder.addStatement("        }")
                funBuilder.addStatement("        if (${fieldName}TimePicking) {")
                funBuilder.addStatement("            val ${fieldName}TimeState = rememberTimePickerState(")
                funBuilder.addStatement("                initialHour = form.entity.$fieldName?.atZone(java.time.ZoneId.systemDefault())?.hour ?: java.time.LocalTime.now().hour,")
                funBuilder.addStatement("                initialMinute = form.entity.$fieldName?.atZone(java.time.ZoneId.systemDefault())?.minute ?: java.time.LocalTime.now().minute,")
                funBuilder.addStatement("                is24Hour = true,")
                funBuilder.addStatement("            )")
                funBuilder.addStatement("            androidx.compose.material3.AlertDialog(")
                funBuilder.addStatement("                onDismissRequest = { ${fieldName}TimePicking = false },")
                funBuilder.addStatement("                title = { Text($labelRes) },")
                funBuilder.addStatement("                text = { TimePicker(state = ${fieldName}TimeState) },")
                funBuilder.addStatement("                confirmButton = {")
                funBuilder.addStatement("                    TextButton(modifier = Modifier.heightIn(min = 48.dp), onClick = {")
                funBuilder.addStatement("                        ${fieldName}PendingDate?.let { day ->")
                funBuilder.addStatement("                            $updateMethod(java.time.ZonedDateTime.of(day, java.time.LocalTime.of(${fieldName}TimeState.hour, ${fieldName}TimeState.minute), java.time.ZoneId.systemDefault()).toInstant())")
                funBuilder.addStatement("                        }")
                funBuilder.addStatement("                        ${fieldName}TimePicking = false")
                funBuilder.addStatement("                    }) { Text(stringResource(R.string.common_ok)) }")
                funBuilder.addStatement("                },")
                funBuilder.addStatement("                dismissButton = {")
                funBuilder.addStatement("                    TextButton(modifier = Modifier.heightIn(min = 48.dp), onClick = { ${fieldName}TimePicking = false }) { Text(stringResource(R.string.common_cancel)) }")
                funBuilder.addStatement("                },")
                funBuilder.addStatement("            )")
                funBuilder.addStatement("        }")
            }
            FieldType.TIME -> {
                // T2: real Material 3 time picker.
                val nullable = CodegenUtils.isNullable(field)
                funBuilder.addStatement("        MagecOutlinedTextField(")
                funBuilder.addStatement("            value = form.entity.$fieldName?.toString() ?: \"\",")
                funBuilder.addStatement("            onValueChange = {},")
                funBuilder.addStatement("            readOnly = true,")
                funBuilder.addStatement("            label = { Text($labelRes) },")
                funBuilder.addStatement("            trailingIcon = {")
                funBuilder.addStatement("                IconButton(onClick = { ${fieldName}Picking = true }) {")
                funBuilder.addStatement("                    Icon(Icons.Default.DateRange, contentDescription = stringResource(R.string.a11y_pick_time))")
                funBuilder.addStatement("                }")
                funBuilder.addStatement("            },")
                funBuilder.addStatement("            modifier = Modifier.fillMaxWidth().clickable { ${fieldName}Picking = true }.semantics { contentDescription = context.getString(R.string.a11y_form_field, %S) },", label)
                funBuilder.addStatement("        )")
                funBuilder.addStatement("        if (${fieldName}Picking) {")
                funBuilder.addStatement("            val ${fieldName}TimeState = rememberTimePickerState(")
                funBuilder.addStatement("                initialHour = form.entity.$fieldName?.hour ?: java.time.LocalTime.now().hour,")
                funBuilder.addStatement("                initialMinute = form.entity.$fieldName?.minute ?: java.time.LocalTime.now().minute,")
                funBuilder.addStatement("                is24Hour = true,")
                funBuilder.addStatement("            )")
                funBuilder.addStatement("            androidx.compose.material3.AlertDialog(")
                funBuilder.addStatement("                onDismissRequest = { ${fieldName}Picking = false },")
                funBuilder.addStatement("                title = { Text($labelRes) },")
                funBuilder.addStatement("                text = { TimePicker(state = ${fieldName}TimeState) },")
                funBuilder.addStatement("                confirmButton = {")
                funBuilder.addStatement("                    TextButton(modifier = Modifier.heightIn(min = 48.dp), onClick = {")
                funBuilder.addStatement("                        $updateMethod(java.time.LocalTime.of(${fieldName}TimeState.hour, ${fieldName}TimeState.minute))")
                funBuilder.addStatement("                        ${fieldName}Picking = false")
                funBuilder.addStatement("                    }) { Text(stringResource(R.string.common_ok)) }")
                funBuilder.addStatement("                },")
                funBuilder.addStatement("                dismissButton = {")
                if (nullable) {
                    funBuilder.addStatement("                    TextButton(modifier = Modifier.heightIn(min = 48.dp), onClick = { $updateMethod(null); ${fieldName}Picking = false }) { Text(stringResource(R.string.common_clear)) }")
                } else {
                    funBuilder.addStatement("                    TextButton(modifier = Modifier.heightIn(min = 48.dp), onClick = { ${fieldName}Picking = false }) { Text(stringResource(R.string.common_cancel)) }")
                }
                funBuilder.addStatement("                },")
                funBuilder.addStatement("            )")
                funBuilder.addStatement("        }")
            }
            FieldType.IMAGE -> {
                funBuilder.addStatement("        Column {")
                funBuilder.addStatement("            Text($labelRes, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.semantics { heading() })")
                funBuilder.addStatement("            Spacer(modifier = Modifier.height(8.dp))")
                funBuilder.addStatement("            OutlinedCard(")
                funBuilder.addStatement("                modifier = Modifier.fillMaxWidth().height(200.dp),")
                funBuilder.addStatement("            ) {")
                funBuilder.addStatement("                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {")
                funBuilder.addStatement("                    if (form.entity.$fieldName != null) {")
                funBuilder.addStatement("                        AsyncImage(")
                funBuilder.addStatement("                            model = form.entity.$fieldName,")
                funBuilder.addStatement("                            contentDescription = stringResource(R.string.a11y_image, %S),", label)
                funBuilder.addStatement("                            modifier = Modifier.fillMaxSize(),")
                funBuilder.addStatement("                            contentScale = ContentScale.Crop,")
                funBuilder.addStatement("                        )")
                funBuilder.addStatement("                    } else {")
                funBuilder.addStatement("                        Icon(Icons.Default.Add, contentDescription = stringResource(R.string.a11y_add_item))")
                funBuilder.addStatement("                    }")
                funBuilder.addStatement("                }")
                funBuilder.addStatement("            }")
                emitMediaFieldButtons(funBuilder, fieldName, field, updateMethod, isImage = true, indent = "            ")
                funBuilder.addStatement("        }")
            }
            FieldType.FILE -> {
                // T4: the file is picked with the system picker and
                // copied to private storage; the field stores the path.
                funBuilder.addStatement("        Column {")
                funBuilder.addStatement("            Text($labelRes, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.semantics { heading() })")
                funBuilder.addStatement("            Spacer(modifier = Modifier.height(8.dp))")
                // The name shows as text, not as a read-only
                // field: a readOnly OutlinedTextField announces itself as
                // editable and reports a 35px semantics node (the
                // toolcheck sweep, 2026-12-12). The real action is the button.
                funBuilder.addStatement("            val ${fieldName}Display = com.magec.runtime.form.FormMedia.storedName(form.entity.$fieldName)")
                funBuilder.addStatement("            if (${fieldName}Display.isNotEmpty()) {")
                funBuilder.addStatement("                Text(")
                funBuilder.addStatement("                    text = ${fieldName}Display,")
                funBuilder.addStatement("                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = context.getString(R.string.a11y_form_field, %S) },", label)
                funBuilder.addStatement("                )")
                funBuilder.addStatement("            }")
                emitMediaFieldButtons(funBuilder, fieldName, field, updateMethod, isImage = false, indent = "            ")
                funBuilder.addStatement("        }")
            }
            FieldType.RELATION_LIST -> {
                // T3: real multiselection with the same options as
                // `relation` (the VM already loads the destination labels).
                val prop = relationPropName(fieldName)
                val curExpr = if (CodegenUtils.isNullable(field)) "form.entity.$fieldName ?: emptyList()" else "form.entity.$fieldName"
                funBuilder.addStatement("        val ${fieldName}Options = state.$prop")
                funBuilder.addStatement("        val ${fieldName}Loaded = state.${relationLoadedPropName(fieldName)}")
                funBuilder.addStatement("        ExposedDropdownMenuBox(")
                funBuilder.addStatement("            expanded = ${fieldName}Expanded,")
                funBuilder.addStatement("            onExpandedChange = { ${fieldName}Expanded = it },")
                funBuilder.addStatement("        ) {")
                funBuilder.addStatement("            MagecOutlinedTextField(")
                funBuilder.addStatement("                value = ${fieldName}Options.filter { it.id in $curExpr }.joinToString(\", \") { it.label },")
                funBuilder.addStatement("                onValueChange = {},")
                funBuilder.addStatement("                readOnly = true,")
                funBuilder.addStatement("                label = { Text($labelRes) },")
                funBuilder.addStatement("                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = ${fieldName}Expanded) },")
                funBuilder.addStatement("                modifier = Modifier.fillMaxWidth().menuAnchor().semantics { contentDescription = context.getString(R.string.a11y_dropdown_multi, %S) },", label)
                funBuilder.addStatement("            )")
                funBuilder.addStatement("            ExposedDropdownMenu(")
                funBuilder.addStatement("                expanded = ${fieldName}Expanded,")
                funBuilder.addStatement("                onDismissRequest = { ${fieldName}Expanded = false },")
                funBuilder.addStatement("            ) {")
                funBuilder.addStatement("                if (${fieldName}Options.isEmpty() && !${fieldName}Loaded) {")
                funBuilder.addStatement("                    DropdownMenuItem(text = { Text(stringResource(R.string.a11y_loading)) }, onClick = {})")
                funBuilder.addStatement("                } else if (${fieldName}Options.isEmpty()) {")
                // An empty relation table is not a loading state: telling a screen
                // reader user to wait is a lie, and it was what the sweeps saw on a
                // fresh install (relation dropdown showed "Content is loading").
                funBuilder.addStatement("                    DropdownMenuItem(text = { Text(stringResource(R.string.a11y_no_options)) }, onClick = {})")
                funBuilder.addStatement("                }")
                funBuilder.addStatement("                for (opt in ${fieldName}Options) {")
                funBuilder.addStatement("                    val selected = opt.id in $curExpr")
                funBuilder.addStatement("                    DropdownMenuItem(")
                funBuilder.addStatement("                        leadingIcon = { Checkbox(checked = selected, onCheckedChange = null) },")
                funBuilder.addStatement("                        text = { Text(opt.label) },")
                funBuilder.addStatement("                        onClick = {")
                funBuilder.addStatement("                            val current = $curExpr")
                funBuilder.addStatement("                            $updateMethod(if (opt.id in current) current - opt.id else current + opt.id)")
                funBuilder.addStatement("                        },")
                funBuilder.addStatement("                    )")
                funBuilder.addStatement("                }")
                funBuilder.addStatement("            }")
                funBuilder.addStatement("        }")
            }
            FieldType.LOCATION -> {
                // T5: real "lat, lng" editor with validated writing and, if the
                // app declares `use: [location]`, a current-location button
                // (runtime permission via a real launcher).
                funBuilder.addStatement("        Column {")
                funBuilder.addStatement("            Text($labelRes, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.semantics { heading() })")
                funBuilder.addStatement("            Spacer(modifier = Modifier.height(8.dp))")
                funBuilder.addStatement("            LaunchedEffect(form.entity.$fieldName) {")
                funBuilder.addStatement("                if (!com.magec.runtime.form.LocationCurrent.matchesText(form.entity.$fieldName, ${fieldName}Text)) {")
                funBuilder.addStatement("                    ${fieldName}Text = form.entity.$fieldName?.let { \"${'$'}{it.lat}, ${'$'}{it.lng}\" } ?: \"\"")
                funBuilder.addStatement("                }")
                funBuilder.addStatement("            }")
                funBuilder.addStatement("            MagecOutlinedTextField(")
                funBuilder.addStatement("                value = ${fieldName}Text,")
                funBuilder.addStatement("                onValueChange = { input ->")
                funBuilder.addStatement("                    ${fieldName}Text = input")
                funBuilder.addStatement("                    com.magec.runtime.form.LocationCurrent.parse(input)?.let { $updateMethod(it) }")
                funBuilder.addStatement("                },")
                funBuilder.addStatement("                label = { Text($labelRes) },")
                funBuilder.addStatement("                placeholder = { Text(stringResource(R.string.a11y_location_hint)) },")
                funBuilder.addStatement("                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),")
                funBuilder.addStatement("                singleLine = true,")
                funBuilder.addStatement("                modifier = Modifier.fillMaxWidth().semantics { contentDescription = context.getString(R.string.a11y_form_field, %S) },", label)
                funBuilder.addStatement("            )")
                if (allowCurrentLocation) {
                    funBuilder.addStatement("            Spacer(modifier = Modifier.height(8.dp))")
                    funBuilder.addStatement("            OutlinedButton(")
                    funBuilder.addStatement("                modifier = Modifier.heightIn(min = 48.dp),")
                    funBuilder.addStatement("                onClick = {")
                    funBuilder.addStatement("                    if (com.magec.runtime.form.LocationCurrent.hasPermission(context)) {")
                    emitLocationFetch(funBuilder, fieldName, updateMethod, "                ")
                    funBuilder.addStatement("                    } else {")
                    funBuilder.addStatement("                        ${fieldName}LocPermLauncher.launch(\"android.permission.ACCESS_FINE_LOCATION\")")
                    funBuilder.addStatement("                    }")
                    funBuilder.addStatement("                },")
                    funBuilder.addStatement("            ) { Text(stringResource(R.string.common_use_current_location)) }")
                }
                funBuilder.addStatement("        }")
            }
            else -> {
                funBuilder.addStatement("        MagecOutlinedTextField(")
                funBuilder.addStatement("            value = form.entity.$fieldName?.toString() ?: \"\",")
                funBuilder.addStatement("            onValueChange = { $updateMethod(it) },")
                funBuilder.addStatement("            label = { Text($labelRes) },")
                funBuilder.addStatement("            modifier = Modifier.fillMaxWidth().semantics { contentDescription = context.getString(R.string.a11y_form_field, %S) },", label)
                funBuilder.addStatement("        )")
            }
        }
    }

    /**
     * Field-reading row in detail (extracted from the loop to be able to
     * mix fields and embedded components in YAML order).
     */
    private fun emitDetailField(
        funBuilder: FunSpec.Builder,
        screen: Screen,
        screenKey: String,
        fieldName: String,
        field: Field,
    ) {
            val label = field.label ?: fieldName.replaceFirstChar { it.uppercase() }
            val labelRes = "stringResource(R.string.entity_${CodegenUtils.snakeCase(screen.entity ?: "item")}_field_${CodegenUtils.snakeCase(fieldName)}_label)"
            when (field.type) {
                FieldType.IMAGE -> {
                    funBuilder.addStatement("                AsyncImage(")
                    funBuilder.addStatement("                    model = item.data.$fieldName,")
                    funBuilder.addStatement("                    contentDescription = stringResource(R.string.a11y_image, %S),", label)
                    funBuilder.addStatement("                    modifier = Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(12.dp)),")
                    funBuilder.addStatement("                    contentScale = ContentScale.Crop,")
                    funBuilder.addStatement("                )")
                }
                FieldType.CURRENCY -> {
                    val nullableSuffix = if (CodegenUtils.isNullable(field)) " ?: 0L" else ""
                    funBuilder.addStatement("                DetailRow(label = $labelRes, value = CurrencyFormatter.format(item.data.$fieldName$nullableSuffix))")
                }
                FieldType.BOOLEAN -> {
                    val nullable = CodegenUtils.isNullable(field)
                    val checkedExpr = if (nullable) "item.data.$fieldName == true" else "item.data.$fieldName"
                    funBuilder.addStatement("                DetailRow(label = $labelRes, value = if ($checkedExpr) stringResource(R.string.common_yes) else stringResource(R.string.common_no))")
                }
                FieldType.PASSWORD -> {
                    // The password is never shown in the clear: the detail
                    // reports that a value exists without revealing it.
                    funBuilder.addStatement("                DetailRow(label = $labelRes, value = if ((item.data.$fieldName ?: \"\").isEmpty()) \"—\" else stringResource(R.string.a11y_password_hidden))")
                }
                FieldType.RELATION -> {
                    // Label of the related entity, not its id (the
                    // ViewModel loads the options when the detail opens).
                    val prop = relationPropName(fieldName)
                    val raw = if (CodegenUtils.isNullable(field))
                        "item.data.$fieldName ?: \"\"" else "item.data.$fieldName"
                    val valueExpr =
                        "($raw).let { id -> state.$prop.firstOrNull { it.id == id }?.label ?: id.ifEmpty { \"—\" } }"
                    funBuilder.addStatement("                DetailRow(label = $labelRes, value = $valueExpr)")
                }
                FieldType.RELATION_LIST -> {
                    // T3: the relation list reads as a list of
                    // labels ("Home, Work"), not as ids.
                    val prop = relationPropName(fieldName)
                    val listExpr = if (CodegenUtils.isNullable(field))
                        "(item.data.$fieldName ?: emptyList()).joinToString(\", \") { id -> state.$prop.firstOrNull { it.id == id }?.label ?: id }.ifEmpty { \"—\" }"
                    else
                        "item.data.$fieldName.joinToString(\", \") { id -> state.$prop.firstOrNull { it.id == id }?.label ?: id }.ifEmpty { \"—\" }"
                    funBuilder.addStatement("                DetailRow(label = $labelRes, value = $listExpr)")
                }
                FieldType.FILE -> {
                    // T27: readable name (never the private path) + "Open"
                    // with a real intent; the failure reason is announced via
                    // snackbar (never silence). The screen declares the
                    // feedback runtime when some `file` field exists.
                    val varName = "${fieldName}Path"
                    funBuilder.addStatement("                val $varName = item.data.$fieldName")
                    funBuilder.addStatement("                DetailRow(label = $labelRes, value = com.magec.runtime.form.FormMedia.storedName($varName).ifEmpty { \"—\" })")
                    funBuilder.addStatement("                if (!$varName.isNullOrEmpty()) {")
                    funBuilder.addStatement("                    Spacer(modifier = Modifier.height(4.dp))")
                    funBuilder.addStatement("                    OutlinedButton(")
                    funBuilder.addStatement("                        onClick = {")
                    funBuilder.addStatement("                            com.magec.runtime.form.FormMedia.open(context, $varName)?.let { failure ->")
                    funBuilder.addStatement("                                actionScope.launch { snackbarHostState.showSnackbar(failure) }")
                    funBuilder.addStatement("                            }")
                    funBuilder.addStatement("                        },")
                    funBuilder.addStatement("                        modifier = Modifier.heightIn(min = 48.dp),")
                    funBuilder.addStatement("                    ) { Text(stringResource(R.string.action_open_file)) }")
                    funBuilder.addStatement("                }")
                }
                else -> {
                    funBuilder.addStatement("                DetailRow(label = $labelRes, value = item.data.$fieldName?.toString() ?: \"—\")")
                }
            }
    }

    private fun generateDetailScreen(spec: AppSpec, name: String, screen: Screen, funBuilder: FunSpec.Builder, entityPkg: String) {
        val entity = spec.entities[screen.entity ?: ""]
        val screenKey = CodegenUtils.snakeCase(name)

        funBuilder.addStatement("LaunchedEffect(state.deleted) {")
        funBuilder.addStatement("    if (state.deleted) {")
        funBuilder.addStatement("        a11yView.announceForAccessibility(context.getString(R.string.a11y_item_deleted))")
        funBuilder.addStatement("        onNavigate(\"back\")")
        funBuilder.addStatement("    }")
        funBuilder.addStatement("}")
        if (screenNeedsActionRuntime(screen) || detailFileFieldNames(spec, screen).isNotEmpty()) {
            funBuilder.addStatement("val actionScope = rememberCoroutineScope()")
            funBuilder.addStatement("val snackbarHostState = remember { SnackbarHostState() }")
            if (screenHasDialogActions(screen)) {
                emitDialogStateAndHost(funBuilder, "")
            }
        }
        emitResultObservers(funBuilder, spec, screen) { field, value ->
            "viewModel.setField(${kotlinStringLiteral(field)}, $value)"
        }
        if (screenHasPermissionActions(screen)) {
            // The launcher lives in the unconditional composable region
            // (M12), outside the `when` that binds `item`: expose the loaded
            // record through the state, the same way event subscriptions do,
            // so `=field` chains inside permission branches compile.
            funBuilder.addStatement("val permissionItem = state.item.dataOrNull()")
            emitPermissionStateDeclarations(
                funBuilder = funBuilder,
                site = "detail screen '$name'",
                screen = screen,
                ctx = CallCtx(
                    entityName = screen.entity,
                    currencyFields = entity?.fields
                        ?.filter { it.value.type == FieldType.CURRENCY }
                        ?.keys ?: emptySet(),
                        nullableFields = entity?.fields?.filter { CodegenUtils.isNullable(it.value) }?.keys ?: emptySet(),
                    itemVar = "permissionItem?",
                    secretsFqn = "${packageName(spec)}.Secrets",
                    settings = spec.settings,
                ),
                setStatement = { field, value ->
                    "viewModel.setField(${kotlinStringLiteral(field)}, $value)"
                },
                indent = "",
            )
        }
        if (screenHasEvents(screen)) {
            val eventCurrencyFields = entity?.fields
                ?.filter { it.value.type == FieldType.CURRENCY }
                ?.keys ?: emptySet()
            // The event runs outside `when (val item = state.item)`: expose the
            // current record as `eventItem` (nullable) so `=field` and `if`
            // conditions have a valid scope.
            funBuilder.addStatement("val eventItem = state.item.dataOrNull()")
            emitEventSubscriptions(
                funBuilder = funBuilder,
                site = "detail screen '$name'",
                screen = screen,
                ctx = CallCtx(
                    entityName = screen.entity,
                    currencyFields = eventCurrencyFields,
                    nullableFields = entity?.fields?.filter { CodegenUtils.isNullable(it.value) }?.keys ?: emptySet(),
                    itemVar = "eventItem?",
                    secretsFqn = "${packageName(spec)}.Secrets",
                    settings = spec.settings,
                ),
                setStatement = { field, value ->
                    "viewModel.setField(${kotlinStringLiteral(field)}, $value)"
                },
                indent = "",
            )
        }
        val detailLabelField = screen.label?.takeIf {
            spec.entities[screen.entity]?.fields?.containsKey(it) == true
        }
        if (detailLabelField != null) {
            funBuilder.addStatement("val detailTitle = when (val current = state.item) {")
            funBuilder.addStatement("    is AsyncValue.Success -> current.data.$detailLabelField?.toString()?.takeIf { it.isNotBlank() } ?: stringResource(R.string.screen_${screenKey}_title)")
            funBuilder.addStatement("    else -> stringResource(R.string.screen_${screenKey}_title)")
            funBuilder.addStatement("}")
        }
        funBuilder.addStatement("Scaffold(")
        funBuilder.addStatement("    topBar = {")
        funBuilder.addStatement("        TopAppBar(")
        if (detailLabelField != null) {
            funBuilder.addStatement("            title = { Text(detailTitle) },")
        } else {
            funBuilder.addStatement("            title = { Text(stringResource(R.string.screen_${screenKey}_title)) },")
        }
        funBuilder.addStatement("            navigationIcon = {")
        funBuilder.addStatement("                IconButton(")
        funBuilder.addStatement("                    onClick = { onNavigate(%S) },", "back")
        funBuilder.addStatement("                    modifier = Modifier.semantics { contentDescription = context.getString(R.string.a11y_navigate_back) },")
        funBuilder.addStatement("                ) {")
        funBuilder.addStatement("                    Icon(Icons.Default.ArrowBack, contentDescription = null)")
        funBuilder.addStatement("                }")
        funBuilder.addStatement("            },")
        funBuilder.addStatement("        )")
        funBuilder.addStatement("    },")
        if (screenNeedsActionRuntime(screen) || mediaFieldNames(spec, screen).isNotEmpty() ||
            locationFieldNames(spec, screen).isNotEmpty() || detailFileFieldNames(spec, screen).isNotEmpty()
        ) {
            funBuilder.addStatement("    snackbarHost = { SnackbarHost(snackbarHostState) },")
        }
        funBuilder.addStatement(") { padding ->")
        funBuilder.addStatement("    when (val item = state.item) {")
        funBuilder.addStatement("        is AsyncValue.Loading -> LoadingScreen()")
        funBuilder.addStatement("        is AsyncValue.Error -> ErrorScreen(message = item.throwable.message ?: stringResource(R.string.common_error))")
        funBuilder.addStatement("        is AsyncValue.Empty -> EmptyScreen(")
        val detailEmptyIcon = CodegenUtils.iconRef(screen.empty?.icon ?: "info")
        funBuilder.addStatement("            icon = { Icon($detailEmptyIcon, contentDescription = null, modifier = Modifier.size(64.dp)) },")
        funBuilder.addStatement("            title = stringResource(R.string.screen_${screenKey}_empty_title),")
        funBuilder.addStatement("        )")
        funBuilder.addStatement("        is AsyncValue.Success -> {")
        funBuilder.addStatement("            Column(")
        funBuilder.addStatement("                modifier = Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),")
        funBuilder.addStatement("                verticalArrangement = Arrangement.spacedBy(16.dp),")
        funBuilder.addStatement("            ) {")

        val declaredRefs = screen.fields
        if (declaredRefs.isEmpty()) {
            val detailFields = entity?.fields?.entries
                ?.filter { it.value.computed == null }
                ?.toList() ?: emptyList()
            for ((fieldName, field) in detailFields) {
                emitDetailField(funBuilder, screen, screenKey, fieldName, field)
            }
        } else {
            // YAML order: fields and embedded components (F4) mixed.
            var componentIndex = 0
            for (ref in declaredRefs) {
                when (ref) {
                    is FieldRef.Field -> {
                        val entry = entity?.fields?.entries?.firstOrNull { it.key == ref.name }
                        if (entry != null) {
                            emitDetailField(funBuilder, screen, screenKey, entry.key, entry.value)
                        }
                    }
                    is FieldRef.Component -> emitComponent(
                        funBuilder = funBuilder,
                        site = "detail screen '$name'",
                        component = ref.component,
                        index = componentIndex++,
                        setStatement = { field, value ->
                            "viewModel.setField(${kotlinStringLiteral(field)}, $value)"
                        },
                        liveValue = { field -> "(item.data.$field?.toString() ?: \"\")" },
                        indent = "                ",
                    )
                }
            }
        }

        funBuilder.addStatement("                Spacer(modifier = Modifier.height(24.dp))")
        funBuilder.addStatement("                Column(")
        funBuilder.addStatement("                    modifier = Modifier.fillMaxWidth(),")
        funBuilder.addStatement("                    verticalArrangement = Arrangement.spacedBy(12.dp),")
        funBuilder.addStatement("                ) {")

        // Own index for the permission button's variables
        // (permissionGrantedN/permissionLauncherN) on this screen.
        var permissionButtonIndex = 0
        var detailChooseIndex = 0
        var detailActionIndex = 0
        for (action in screen.actions) {
            val detailConfirmVar = "detailConfirm$detailActionIndex"
            detailActionIndex++
            val entityName = screen.entity
            val currencyFields = entityName?.let { spec.entities[it]?.fields?.filter { f -> f.value.type == FieldType.CURRENCY }?.keys } ?: emptySet()
            val conditionNullableFields = entityName?.let { e ->
                spec.entities[e]?.fields?.filter { CodegenUtils.isNullable(it.value) }?.keys
            } ?: emptySet()

            val visibleIfExpr = action.visibleIf?.let {
                expandSettingsPlaceholders(
                    SelHelper.transpileConditionStrict(
                        it,
                        site = "detail screen '$name' action '${action.label ?: action.type}' visibleIf",
                        entityName, currencyFields, "item.data",
                        settingsPlaceholders = true,
                        nullableFields = conditionNullableFields,
                    ),
                    spec.settings,
                    "detail screen '$name' action '${action.label ?: action.type}' visibleIf",
                )
            }
            if (visibleIfExpr != null) {
                funBuilder.addStatement("                    if ($visibleIfExpr) {")
            }

            when (action.type) {
                ActionType.NAVIGATE -> {
                    val enabledIfExpr = action.enabledIf?.let {
                        expandSettingsPlaceholders(
                            SelHelper.transpileConditionStrict(
                                it,
                                site = "detail screen '$name' action '${action.label ?: action.type}' enabledIf",
                                entityName, currencyFields, "item.data",
                                settingsPlaceholders = true,
                                nullableFields = conditionNullableFields,
                            ),
                            spec.settings,
                            "detail screen '$name' action '${action.label ?: action.type}' enabledIf",
                        )
                    }
                    // The record id is only appended when the target route
                    // declares it: a route without params does not exist at
                    // runtime with "/id".
                    val routeName = action.route ?: ""
                    val routeHasParams = spec.navigation?.routes?.get(routeName)?.params?.isNotEmpty() == true
                    val navCtx = CallCtx(
                        entityName = entityName,
                        currencyFields = currencyFields,
                        nullableFields = conditionNullableFields,
                        itemVar = "item.data",
                        secretsFqn = "${packageName(spec)}.Secrets",
                        settings = spec.settings,
                    )
                    val navExpr = navigateParamsExpr(action, navCtx, "detail screen '$name' action '${action.label ?: action.type}'")
                        ?: if (routeHasParams) "${kotlinStringLiteral(routeName)} + \"/\" + item.data.id" else kotlinStringLiteral(routeName)
                    val navConfirm = confirmResName(name, action)
                    if (navConfirm != null) {
                        funBuilder.addStatement("                    var $detailConfirmVar by remember { mutableStateOf(false) }")
                    }
                    funBuilder.addStatement("                    Button(")
                    funBuilder.addStatement("                        colors = MagecDefaults.buttonColors(),")
                    funBuilder.addStatement(
                        "                        onClick = { ${if (navConfirm != null) "$detailConfirmVar = true" else "onNavigate($navExpr)"} },",
                    )
                    funBuilder.addStatement("                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),")
                    if (enabledIfExpr != null) {
                        funBuilder.addStatement("                        enabled = $enabledIfExpr,")
                    }
                    funBuilder.addStatement("                    ) {")
                    val navIcon = action.icon
                    if (navIcon != null) {
                        funBuilder.addStatement("                        Icon(${CodegenUtils.iconRef(navIcon)}, contentDescription = null, modifier = Modifier.size(18.dp))")
                        funBuilder.addStatement("                        Spacer(modifier = Modifier.width(8.dp))")
                    }
                    funBuilder.addStatement("                        Text(%L)", actionLabelExpr(screenKey, action))
                    funBuilder.addStatement("                    }")
                    if (navConfirm != null) {
                        emitConfirmDialog(
                            funBuilder, "                    ", detailConfirmVar, navConfirm,
                            actionLabelExpr(screenKey, action), "onNavigate($navExpr)",
                        )
                    }
                }
                ActionType.DELETE -> {
                    val enabledIfExpr = action.enabledIf?.let {
                        expandSettingsPlaceholders(
                            SelHelper.transpileConditionStrict(
                                it,
                                site = "detail screen '$name' action '${action.label ?: action.type}' enabledIf",
                                entityName, currencyFields, "item.data",
                                settingsPlaceholders = true,
                                nullableFields = conditionNullableFields,
                            ),
                            spec.settings,
                            "detail screen '$name' action '${action.label ?: action.type}' enabledIf",
                        )
                    }
                    val detailDelConfirm = confirmResName(name, action)
                    if (detailDelConfirm != null) {
                        funBuilder.addStatement("                    var $detailConfirmVar by remember { mutableStateOf(false) }")
                    }
                    funBuilder.addStatement("                    OutlinedButton(")
                    funBuilder.addStatement(
                        "                        onClick = { ${if (detailDelConfirm != null) "$detailConfirmVar = true" else "viewModel.delete()"} },",
                    )
                    funBuilder.addStatement("                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),")
                    if (enabledIfExpr != null) {
                        funBuilder.addStatement("                        enabled = $enabledIfExpr,")
                    }
                    funBuilder.addStatement("                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),")
                    funBuilder.addStatement("                    ) {")
                    val delIcon = action.icon
                    if (delIcon != null) {
                        funBuilder.addStatement("                        Icon(${CodegenUtils.iconRef(delIcon)}, contentDescription = null, modifier = Modifier.size(18.dp))")
                        funBuilder.addStatement("                        Spacer(modifier = Modifier.width(8.dp))")
                    }
                    funBuilder.addStatement("                        Text(%L)", actionLabelExpr(screenKey, action))
                    funBuilder.addStatement("                    }")
                    if (detailDelConfirm != null) {
                        emitConfirmDialog(
                            funBuilder, "                    ", detailConfirmVar, detailDelConfirm,
                            actionLabelExpr(screenKey, action), "viewModel.delete()",
                        )
                    }
                }
                ActionType.SET -> {
                    // `=expr` is transpiled and `secret.X` is resolved, just like
                    // in the chains: previously the literal "=today" was stored.
                    val setCtx = CallCtx(
                        entityName = entityName,
                        currencyFields = currencyFields,
                        nullableFields = conditionNullableFields,
                        itemVar = "item.data",
                        secretsFqn = "${packageName(spec)}.Secrets",
                        settings = spec.settings,
                    )
                    val setValueExpr = resolveActionValue(
                        action.value ?: "",
                        setCtx,
                        "detail screen '$name' action set value",
                    )
                    val setConfirm = confirmResName(name, action)
                    val setFieldName = action.field ?: ""
                    if (setConfirm != null) {
                        funBuilder.addStatement("                    var ${detailConfirmVar}S by remember { mutableStateOf(false) }")
                    }
                    funBuilder.addStatement("                    OutlinedButton(")
                    if (setConfirm != null) {
                        funBuilder.addStatement("                        onClick = { ${detailConfirmVar}S = true },")
                    } else {
                        funBuilder.addStatement("                        onClick = { viewModel.setField(%S, $setValueExpr) },", setFieldName)
                    }
                    funBuilder.addStatement("                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),")
                    funBuilder.addStatement("                    ) {")
                    val setIcon = action.icon
                    if (setIcon != null) {
                        funBuilder.addStatement("                        Icon(${CodegenUtils.iconRef(setIcon)}, contentDescription = null, modifier = Modifier.size(18.dp))")
                        funBuilder.addStatement("                        Spacer(modifier = Modifier.width(8.dp))")
                    }
                    funBuilder.addStatement("                        Text(%L)", actionLabelExpr(screenKey, action))
                    funBuilder.addStatement("                    }")
                    if (setConfirm != null) {
                        emitConfirmDialog(
                            funBuilder, "                    ", "${detailConfirmVar}S", setConfirm,
                            actionLabelExpr(screenKey, action),
                            "viewModel.setField(${kotlinStringLiteral(setFieldName)}, $setValueExpr)",
                        )
                    }
                }
                ActionType.BACK -> {
                    val backConfirm = confirmResName(name, action)
                    if (backConfirm != null) {
                        funBuilder.addStatement("                    var ${detailConfirmVar}B by remember { mutableStateOf(false) }")
                    }
                    funBuilder.addStatement("                    OutlinedButton(")
                    if (backConfirm != null) {
                        funBuilder.addStatement("                        onClick = { ${detailConfirmVar}B = true },")
                    } else {
                        funBuilder.addStatement("                        onClick = { onNavigate(\"back\") },")
                    }
                    funBuilder.addStatement("                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),")
                    funBuilder.addStatement("                    ) {")
                    funBuilder.addStatement("                        Text(%L)", actionLabelExpr(screenKey, action))
                    funBuilder.addStatement("                    }")
                    if (backConfirm != null) {
                        emitConfirmDialog(
                            funBuilder, "                    ", "${detailConfirmVar}B", backConfirm,
                            actionLabelExpr(screenKey, action), "onNavigate(\"back\")",
                        )
                    }
                }
                ActionType.CALL -> {
                    val enabledIfExpr = action.enabledIf?.let {
                        expandSettingsPlaceholders(
                            SelHelper.transpileConditionStrict(
                                it,
                                site = "detail screen '$name' action '${action.label ?: action.type}' enabledIf",
                                entityName, currencyFields, "item.data",
                                settingsPlaceholders = true,
                                nullableFields = conditionNullableFields,
                            ),
                            spec.settings,
                            "detail screen '$name' action '${action.label ?: action.type}' enabledIf",
                        )
                    }
                    emitCallButton(
                        funBuilder = funBuilder,
                        site = "detail screen '$name' action '${action.label ?: action.action}'",
                        action = action,
                        screenKey = screenKey,
                        ctx = CallCtx(
                            entityName = entityName,
                            currencyFields = currencyFields,
                            nullableFields = conditionNullableFields,
                            itemVar = "item.data",
                            secretsFqn = "${packageName(spec)}.Secrets",
                            settings = spec.settings,
                        ),
                        setStatement = { field, value ->
                            "viewModel.setField(${kotlinStringLiteral(field)}, $value)"
                        },
                        indent = "                    ",
                        enabledExpr = enabledIfExpr,
                        confirmRes = confirmResName(name, action),
                        confirmVar = detailConfirmVar,
                    )
                }
                ActionType.SHOW_DIALOG -> emitDialogButton(
                    funBuilder = funBuilder,
                    site = "detail screen '$name' action '${action.label ?: "showDialog"}'",
                    action = action,
                    screenKey = screenKey,
                    ctx = CallCtx(
                        entityName = entityName,
                        currencyFields = currencyFields,
                        nullableFields = conditionNullableFields,
                        itemVar = "item.data",
                        secretsFqn = "${packageName(spec)}.Secrets",
                        settings = spec.settings,
                    ),
                    indent = "                    ",
                )
                ActionType.SHOW_CHOOSE -> emitChooseButton(
                    funBuilder = funBuilder,
                    site = "detail screen '$name' action '${action.label ?: "showChoose"}'",
                    action = action,
                    screenKey = screenKey,
                    ctx = CallCtx(
                        entityName = entityName,
                        currencyFields = currencyFields,
                        nullableFields = conditionNullableFields,
                        itemVar = "item.data",
                        secretsFqn = "${packageName(spec)}.Secrets",
                        settings = spec.settings,
                    ),
                    setStatement = { field, value ->
                        "viewModel.setField(${kotlinStringLiteral(field)}, $value)"
                    },
                    indent = "                    ",
                    index = detailChooseIndex++,
                )
                ActionType.REQUEST_PERMISSION -> {
                    val enabledIfExpr = action.enabledIf?.let {
                        expandSettingsPlaceholders(
                            SelHelper.transpileConditionStrict(
                                it,
                                site = "detail screen '$name' action '${action.label ?: action.permission}' enabledIf",
                                entityName, currencyFields, "item.data",
                                settingsPlaceholders = true,
                                nullableFields = conditionNullableFields,
                            ),
                            spec.settings,
                            "detail screen '$name' action '${action.label ?: action.permission}' enabledIf",
                        )
                    }
                    emitPermissionButton(
                        funBuilder = funBuilder,
                        site = "detail screen '$name' action '${action.label ?: action.permission}'",
                        action = action,
                        screenKey = screenKey,
                        ctx = CallCtx(
                            entityName = entityName,
                            currencyFields = currencyFields,
                            nullableFields = conditionNullableFields,
                            itemVar = "item.data",
                            secretsFqn = "${packageName(spec)}.Secrets",
                            settings = spec.settings,
                        ),
                        setStatement = { field, value ->
                            "viewModel.setField(${kotlinStringLiteral(field)}, $value)"
                        },
                        indent = "                    ",
                        index = permissionButtonIndex++,
                        enabledExpr = enabledIfExpr,
                        confirmRes = confirmResName(name, action),
                        confirmVar = detailConfirmVar,
                    )
                }
                else -> {}
            }

            if (visibleIfExpr != null) {
                funBuilder.addStatement("                    }")
            }
        }

        funBuilder.addStatement("                }")
        funBuilder.addStatement("            }")
        funBuilder.addStatement("        }")
        funBuilder.addStatement("    }")
        funBuilder.addStatement("}")
    }

    private fun generateDashboardScreen(spec: AppSpec, name: String, screen: Screen, funBuilder: FunSpec.Builder, entityPkg: String) {
        val screenKey = CodegenUtils.snakeCase(name)
        funBuilder.addStatement("Scaffold(")
        funBuilder.addStatement("    topBar = {")
        funBuilder.addStatement("        TopAppBar(title = { Text(stringResource(R.string.screen_${screenKey}_title)) })")
        funBuilder.addStatement("    },")
        funBuilder.addStatement(") { padding ->")
        funBuilder.addStatement("    if (state.isLoading) {")
        funBuilder.addStatement("        LoadingScreen()")
        funBuilder.addStatement("        return@Scaffold")
        funBuilder.addStatement("    }")
        funBuilder.addStatement("    Column(")
        funBuilder.addStatement("        modifier = Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),")
        funBuilder.addStatement("        verticalArrangement = Arrangement.spacedBy(16.dp),")
        funBuilder.addStatement("    ) {")

        for ((i, widget) in screen.widgets.withIndex()) {
            val propName = widgetPropertyName(widget, i)
            val widgetLabel = widget.label ?: when (widget.type) {
                WidgetType.STAT -> "Statistic"
                WidgetType.CHART -> "Chart"
                WidgetType.LIST -> "List"
            }
            val widgetKey = CodegenUtils.snakeCase(widgetLabel)
            when (widget.type) {
                WidgetType.STAT -> {
                    // WCAG 1.3.1/4.1.2: announce label+value as ONE node
                    // (blind-auditor found them as separate "Total tasks"/"0").
                    funBuilder.addStatement("        Card(")
                    funBuilder.addStatement("            modifier = Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = context.getString(R.string.a11y_stat_value, %S, state.$propName.toString()) },", widgetLabel)
                    funBuilder.addStatement("        ) {")
                    funBuilder.addStatement("            Column(modifier = Modifier.padding(16.dp)) {")
                    funBuilder.addStatement("                Text(")
                    funBuilder.addStatement("                    text = state.$propName.toString(),")
                    funBuilder.addStatement("                    style = MaterialTheme.typography.headlineMedium,")
                    funBuilder.addStatement("                )")
                    funBuilder.addStatement("                Text(")
                    funBuilder.addStatement("                    text = stringResource(R.string.screen_${screenKey}_widget_${widgetKey}),")
                    funBuilder.addStatement("                    style = MaterialTheme.typography.bodyMedium,")
                    funBuilder.addStatement("                )")
                    funBuilder.addStatement("            }")
                    funBuilder.addStatement("        }")
                }
                WidgetType.CHART -> {
                    // T16: `kind` stops being decorative: bar, line and
                    // pie draw real charts; the legend label +
                    // value (+%) keeps the data readable through TalkBack.
                    val chartKind = widget.kind ?: WidgetKind.BAR
                    funBuilder.addStatement("        Card(")
                    funBuilder.addStatement("            modifier = Modifier.fillMaxWidth(),")
                    funBuilder.addStatement("        ) {")
                    funBuilder.addStatement("            Column(modifier = Modifier.padding(16.dp)) {")
                    funBuilder.addStatement("                Text(stringResource(R.string.screen_${screenKey}_widget_${widgetKey}), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })")
                    funBuilder.addStatement("                val ${propName}Entries = state.$propName.toList()")
                    funBuilder.addStatement("                val ${propName}Max = state.$propName.values.maxOrNull() ?: 0L")
                    funBuilder.addStatement("                val ${propName}Total = state.$propName.values.sum().coerceAtLeast(1L)")
                    when (chartKind) {
                        WidgetKind.BAR -> {
                            funBuilder.addStatement("                Spacer(modifier = Modifier.height(8.dp))")
                            funBuilder.addStatement("                ${propName}Entries.forEach { (label, value) ->")
                            funBuilder.addStatement("                    Row(")
                            funBuilder.addStatement("                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).semantics(mergeDescendants = true) { contentDescription = \"${'$'}label: ${'$'}value\" },")
                            funBuilder.addStatement("                        verticalAlignment = Alignment.CenterVertically,")
                            funBuilder.addStatement("                    ) {")
                            funBuilder.addStatement("                        Text(label, modifier = Modifier.width(96.dp), style = MaterialTheme.typography.bodyMedium)")
                            funBuilder.addStatement("                        Box(modifier = Modifier.weight(1f).height(14.dp)) {")
                            funBuilder.addStatement("                            Box(")
                            funBuilder.addStatement("                                modifier = Modifier.fillMaxWidth(")
                            funBuilder.addStatement("                                    if (${propName}Max > 0L) value.toFloat() / ${propName}Max.toFloat() else 0f")
                            funBuilder.addStatement("                                ).fillMaxHeight().background(MaterialTheme.colorScheme.primary, RoundedCornerShape(7.dp)),")
                            funBuilder.addStatement("                            ) {}")
                            funBuilder.addStatement("                        }")
                            funBuilder.addStatement("                        Spacer(modifier = Modifier.width(8.dp))")
                            funBuilder.addStatement("                        Text(value.toString(), style = MaterialTheme.typography.bodyMedium)")
                            funBuilder.addStatement("                    }")
                            funBuilder.addStatement("                }")
                        }
                        WidgetKind.LINE -> {
                            funBuilder.addStatement("                Spacer(modifier = Modifier.height(8.dp))")
                            funBuilder.addStatement("                if (${propName}Entries.size >= 2 && ${propName}Max > 0L) {")
                            funBuilder.addStatement("                    val chartColor = MaterialTheme.colorScheme.primary")
                            funBuilder.addStatement("                    Canvas(modifier = Modifier.fillMaxWidth().height(120.dp).semantics { contentDescription = context.getString(R.string.common_chart_line) }) {")
                            funBuilder.addStatement("                        val stepX = size.width / (${propName}Entries.size - 1)")
                            funBuilder.addStatement("                        val chartPath = androidx.compose.ui.graphics.Path()")
                            funBuilder.addStatement("                        ${propName}Entries.forEachIndexed { i, entry ->")
                            funBuilder.addStatement("                            val y = size.height * (1f - entry.second.toFloat() / ${propName}Max.toFloat())")
                            funBuilder.addStatement("                            if (i == 0) chartPath.moveTo(0f, y) else chartPath.lineTo(stepX * i, y)")
                            funBuilder.addStatement("                        }")
                            funBuilder.addStatement("                        drawPath(chartPath, color = chartColor, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 4f))")
                            funBuilder.addStatement("                    }")
                            funBuilder.addStatement("                }")
                            funBuilder.addStatement("                ${propName}Entries.forEach { (label, value) ->")
                            funBuilder.addStatement("                    Row(")
                            funBuilder.addStatement("                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp).semantics(mergeDescendants = true) { contentDescription = \"${'$'}label: ${'$'}value\" },")
                            funBuilder.addStatement("                        horizontalArrangement = Arrangement.SpaceBetween,")
                            funBuilder.addStatement("                    ) {")
                            funBuilder.addStatement("                        Text(label, style = MaterialTheme.typography.bodySmall)")
                            funBuilder.addStatement("                        Text(value.toString(), style = MaterialTheme.typography.bodySmall)")
                            funBuilder.addStatement("                    }")
                            funBuilder.addStatement("                }")
                        }
                        WidgetKind.PIE -> {
                            funBuilder.addStatement("                Spacer(modifier = Modifier.height(8.dp))")
                            funBuilder.addStatement("                Row(")
                            funBuilder.addStatement("                    verticalAlignment = Alignment.CenterVertically,")
                            funBuilder.addStatement("                    horizontalArrangement = Arrangement.spacedBy(12.dp),")
                            funBuilder.addStatement("                ) {")
                            funBuilder.addStatement("                    var sliceStart = -90f")
                            funBuilder.addStatement("                    val piePalette = listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.secondary, MaterialTheme.colorScheme.error, MaterialTheme.colorScheme.outline)")
                            funBuilder.addStatement("                    Canvas(modifier = Modifier.size(140.dp).semantics { contentDescription = context.getString(R.string.common_chart_pie) }) {")
                            funBuilder.addStatement("                        ${propName}Entries.forEachIndexed { i, entry ->")
                            funBuilder.addStatement("                            val sweep = 360f * entry.second / ${propName}Total")
                            funBuilder.addStatement("                            drawArc(color = piePalette[i %% piePalette.size], startAngle = sliceStart, sweepAngle = sweep, useCenter = true)")
                            funBuilder.addStatement("                            sliceStart += sweep")
                            funBuilder.addStatement("                        }")
                            funBuilder.addStatement("                    }")
                            funBuilder.addStatement("                    Column(modifier = Modifier.weight(1f)) {")
                            funBuilder.addStatement("                        ${propName}Entries.forEach { (label, value) ->")
                            funBuilder.addStatement("                            Row(")
                            funBuilder.addStatement("                                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp).semantics(mergeDescendants = true) { contentDescription = \"${'$'}label: ${'$'}value\" },")
                            funBuilder.addStatement("                                horizontalArrangement = Arrangement.SpaceBetween,")
                            funBuilder.addStatement("                            ) {")
                            funBuilder.addStatement("                                Text(label, style = MaterialTheme.typography.bodySmall)")
                            funBuilder.addStatement("                                Text(\"${'$'}value · \" + (value * 100 / ${propName}Total) + \"%%\", style = MaterialTheme.typography.bodySmall)")
                            funBuilder.addStatement("                            }")
                            funBuilder.addStatement("                        }")
                            funBuilder.addStatement("                    }")
                            funBuilder.addStatement("                }")
                        }
                    }
                    funBuilder.addStatement("            }")
                    funBuilder.addStatement("        }")
                }
                WidgetType.LIST -> {
                    // T16: the list uses a real title field (title/name/
                    // label as in CRUD lists); id only as a last
                    // resort (previously it showed the UUID on every row).
                    val listEntityName = widget.entity ?: spec.entities.keys.firstOrNull()
                    val listEntity = listEntityName?.let { spec.entities[it] }
                    val titleField = listOf("title", "name", "label").firstOrNull { f ->
                        val ft = listEntity?.fields?.get(f)?.type
                        ft == FieldType.TEXT || ft == FieldType.LONG_TEXT || ft == FieldType.ENUM
                    }
                    val headline = when {
                        titleField == null -> "item.id"
                        listEntity != null && CodegenUtils.isNullable(listEntity.fields.getValue(titleField)) ->
                            "item.$titleField ?: item.id"
                        else -> "item.$titleField"
                    }
                    funBuilder.addStatement("        Text(stringResource(R.string.screen_${screenKey}_widget_${widgetKey}), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })")
                    funBuilder.addStatement("        state.$propName.forEach { item ->")
                    funBuilder.addStatement("            ListItem(")
                    funBuilder.addStatement("                headlineContent = { Text($headline) },")
                    funBuilder.addStatement("                modifier = Modifier.semantics(mergeDescendants = true) {},")
                    funBuilder.addStatement("            )")
                    funBuilder.addStatement("            HorizontalDivider()")
                    funBuilder.addStatement("        }")
                }
            }
        }

        funBuilder.addStatement("    }")
        funBuilder.addStatement("}")
    }

    private fun generateSettingsScreen(spec: AppSpec, name: String, screen: Screen, funBuilder: FunSpec.Builder) {
        val screenKey = CodegenUtils.snakeCase(name)
        funBuilder.addStatement("Scaffold(")
        funBuilder.addStatement("    topBar = {")
        funBuilder.addStatement("        TopAppBar(title = { Text(stringResource(R.string.screen_${screenKey}_title)) })")
        funBuilder.addStatement("    },")
        funBuilder.addStatement(") { padding ->")
        funBuilder.addStatement("    Column(")
        funBuilder.addStatement("        modifier = Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()),")
        funBuilder.addStatement("    ) {")

        val sections = if (screen.sections.isNotEmpty()) {
            screen.sections
        } else {
            listOf(com.magec.dsl.model.SettingsSection(title = "Settings", fields = spec.settings.keys.toList()))
        }

        for (section in sections) {
            val sectionKey = CodegenUtils.snakeCase(section.title)
            funBuilder.addStatement("        Text(")
            funBuilder.addStatement("            text = stringResource(R.string.screen_${screenKey}_section_${sectionKey}),")
            funBuilder.addStatement("            style = MaterialTheme.typography.titleSmall,")
            funBuilder.addStatement("            color = MaterialTheme.colorScheme.onSurface,")
            funBuilder.addStatement("            modifier = Modifier.padding(16.dp, 16.dp, 16.dp, 8.dp).semantics { heading() },")
            funBuilder.addStatement("        )")

            for (fieldName in section.fields) {
                val setting = spec.settings[fieldName]
                if (setting == null) {
                    funBuilder.addStatement("        // Unknown setting: $fieldName")
                    continue
                }
                val label = setting.label ?: fieldName.replaceFirstChar { it.uppercase() }
                val labelRes = "stringResource(R.string.setting_${CodegenUtils.snakeCase(fieldName)}_label)"

                when (setting.type) {
                    SettingType.BOOLEAN -> {
                        funBuilder.addStatement("        Row(")
                        funBuilder.addStatement("            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 8.dp),")
                        funBuilder.addStatement("            horizontalArrangement = Arrangement.SpaceBetween,")
                        funBuilder.addStatement("            verticalAlignment = Alignment.CenterVertically,")
                        funBuilder.addStatement("        ) {")
                        funBuilder.addStatement("            Text($labelRes)")
                        funBuilder.addStatement("            Switch(")
                        funBuilder.addStatement("                checked = state.$fieldName,")
                        funBuilder.addStatement("                onCheckedChange = { viewModel.set${fieldName.replaceFirstChar { it.uppercase() }}(it) },")
                        funBuilder.addStatement("                modifier = Modifier.semantics {")
                        funBuilder.addStatement("                    contentDescription = context.getString(R.string.a11y_form_field, %S)", label)
                        funBuilder.addStatement("                    stateDescription = if (state.$fieldName) context.getString(R.string.a11y_switch_on, %S) else context.getString(R.string.a11y_switch_off, %S)", label, label)
                        funBuilder.addStatement("                },")
                        funBuilder.addStatement("            )")
                        funBuilder.addStatement("        }")
                    }
                    SettingType.ENUM -> {
                        val values = setting.values ?: emptyList()
                        funBuilder.addStatement("        var ${fieldName}Expanded by remember { mutableStateOf(false) }")
                        funBuilder.addStatement("        ExposedDropdownMenuBox(")
                        funBuilder.addStatement("            expanded = ${fieldName}Expanded,")
                        funBuilder.addStatement("            onExpandedChange = { ${fieldName}Expanded = it },")
                        funBuilder.addStatement("            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),")
                        funBuilder.addStatement("        ) {")
                        funBuilder.addStatement("            MagecOutlinedTextField(")
                        funBuilder.addStatement("                value = state.$fieldName,")
                        funBuilder.addStatement("                onValueChange = {},")
                        funBuilder.addStatement("                readOnly = true,")
                        funBuilder.addStatement("                label = { Text($labelRes) },")
                        funBuilder.addStatement("                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = ${fieldName}Expanded) },")
                        funBuilder.addStatement("                modifier = Modifier.fillMaxWidth().menuAnchor().semantics { contentDescription = context.getString(R.string.a11y_dropdown, %S) },", label)
                        funBuilder.addStatement("            )")
                        funBuilder.addStatement("            ExposedDropdownMenu(")
                        funBuilder.addStatement("                expanded = ${fieldName}Expanded,")
                        funBuilder.addStatement("                onDismissRequest = { ${fieldName}Expanded = false },")
                        funBuilder.addStatement("            ) {")
                        for (value in values) {
                            funBuilder.addStatement("                DropdownMenuItem(")
                            funBuilder.addStatement("                    text = { Text(stringResource(R.string.setting_${CodegenUtils.snakeCase(fieldName)}_${CodegenUtils.snakeCase(value)})) },")
                            funBuilder.addStatement("                    onClick = {")
                            funBuilder.addStatement("                        viewModel.set${fieldName.replaceFirstChar { it.uppercase() }}(%S)", value)
                            funBuilder.addStatement("                        ${fieldName}Expanded = false")
                            funBuilder.addStatement("                    },")
                            funBuilder.addStatement("                )")
                        }
                        funBuilder.addStatement("            }")
                        funBuilder.addStatement("        }")
                    }
                    else -> {
                        val setterName = "set${fieldName.replaceFirstChar { it.uppercase() }}"
                        // T17: date/time/datetime settings use the same
                        // M3 pickers as form fields; they
                        // persist as canonical ISO (LocalDate/LocalTime
                        // toString) so the round-trip with the DataStore is
                        // faithful (String) and readable.
                        if (setting.type == SettingType.DATE) {
                            funBuilder.addStatement("        var ${fieldName}DatePicking by remember { mutableStateOf(false) }")
                            funBuilder.addStatement("        MagecOutlinedTextField(")
                            funBuilder.addStatement("            value = state.$fieldName,")
                            funBuilder.addStatement("            onValueChange = {},")
                            funBuilder.addStatement("            readOnly = true,")
                            funBuilder.addStatement("            label = { Text($labelRes) },")
                            funBuilder.addStatement("            trailingIcon = {")
                            funBuilder.addStatement("                IconButton(onClick = { ${fieldName}DatePicking = true }) {")
                            funBuilder.addStatement("                    Icon(Icons.Default.DateRange, contentDescription = stringResource(R.string.a11y_pick_date))")
                            funBuilder.addStatement("                }")
                            funBuilder.addStatement("            },")
                            funBuilder.addStatement("            modifier = Modifier.fillMaxWidth().clickable { ${fieldName}DatePicking = true }.padding(horizontal = 16.dp, vertical = 8.dp).semantics { contentDescription = context.getString(R.string.a11y_form_field, %S) },", label)
                            funBuilder.addStatement("        )")
                            funBuilder.addStatement("        if (${fieldName}DatePicking) {")
                            funBuilder.addStatement("            val ${fieldName}DateState = rememberDatePickerState(")
                            funBuilder.addStatement("                initialSelectedDateMillis = runCatching { java.time.LocalDate.parse(state.$fieldName).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli() }.getOrNull(),")
                            funBuilder.addStatement("            )")
                            funBuilder.addStatement("            DatePickerDialog(")
                            funBuilder.addStatement("                onDismissRequest = { ${fieldName}DatePicking = false },")
                            funBuilder.addStatement("                confirmButton = {")
                            funBuilder.addStatement("                    TextButton(modifier = Modifier.heightIn(min = 48.dp), onClick = {")
                            funBuilder.addStatement("                        ${fieldName}DateState.selectedDateMillis?.let { millis ->")
                            funBuilder.addStatement("                            viewModel.$setterName(java.time.Instant.ofEpochMilli(millis).atZone(java.time.ZoneOffset.UTC).toLocalDate().toString())")
                            funBuilder.addStatement("                        }")
                            funBuilder.addStatement("                        ${fieldName}DatePicking = false")
                            funBuilder.addStatement("                    }) { Text(stringResource(R.string.common_ok)) }")
                            funBuilder.addStatement("                },")
                            funBuilder.addStatement("                dismissButton = {")
                            funBuilder.addStatement("                    TextButton(modifier = Modifier.heightIn(min = 48.dp), onClick = { ${fieldName}DatePicking = false }) { Text(stringResource(R.string.common_cancel)) }")
                            funBuilder.addStatement("                },")
                            funBuilder.addStatement("            ) {")
                            funBuilder.addStatement("                Column {")
                            funBuilder.addStatement("                    Text($labelRes, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp).semantics { heading() })")
                            funBuilder.addStatement("                    DatePicker(state = ${fieldName}DateState)")
                            funBuilder.addStatement("                }")
                            funBuilder.addStatement("            }")
                            funBuilder.addStatement("        }")
                        } else if (setting.type == SettingType.TIME) {
                            funBuilder.addStatement("        var ${fieldName}TimePicking by remember { mutableStateOf(false) }")
                            funBuilder.addStatement("        MagecOutlinedTextField(")
                            funBuilder.addStatement("            value = state.$fieldName,")
                            funBuilder.addStatement("            onValueChange = {},")
                            funBuilder.addStatement("            readOnly = true,")
                            funBuilder.addStatement("            label = { Text($labelRes) },")
                            funBuilder.addStatement("            trailingIcon = {")
                            funBuilder.addStatement("                IconButton(onClick = { ${fieldName}TimePicking = true }) {")
                            funBuilder.addStatement("                    Icon(Icons.Default.DateRange, contentDescription = stringResource(R.string.a11y_pick_time))")
                            funBuilder.addStatement("                }")
                            funBuilder.addStatement("            },")
                            funBuilder.addStatement("            modifier = Modifier.fillMaxWidth().clickable { ${fieldName}TimePicking = true }.padding(horizontal = 16.dp, vertical = 8.dp).semantics { contentDescription = context.getString(R.string.a11y_form_field, %S) },", label)
                            funBuilder.addStatement("        )")
                            funBuilder.addStatement("        if (${fieldName}TimePicking) {")
                            funBuilder.addStatement("            val parts = state.$fieldName.split(\":\")")
                            funBuilder.addStatement("            val ${fieldName}TimeState = rememberTimePickerState(")
                            funBuilder.addStatement("                initialHour = parts.getOrNull(0)?.toIntOrNull() ?: 9,")
                            funBuilder.addStatement("                initialMinute = parts.getOrNull(1)?.toIntOrNull() ?: 0,")
                            funBuilder.addStatement("                is24Hour = true,")
                            funBuilder.addStatement("            )")
                            funBuilder.addStatement("        androidx.compose.material3.AlertDialog(")
                            funBuilder.addStatement("                onDismissRequest = { ${fieldName}TimePicking = false },")
                            funBuilder.addStatement("                title = { Text($labelRes) },")
                            funBuilder.addStatement("                text = { TimePicker(state = ${fieldName}TimeState) },")
                            funBuilder.addStatement("                confirmButton = {")
                            funBuilder.addStatement("                    TextButton(modifier = Modifier.heightIn(min = 48.dp), onClick = {")
                            funBuilder.addStatement("                        viewModel.$setterName(\"%%02d:%%02d\".format(${fieldName}TimeState.hour, ${fieldName}TimeState.minute))")
                            funBuilder.addStatement("                        ${fieldName}TimePicking = false")
                            funBuilder.addStatement("                    }) { Text(stringResource(R.string.common_ok)) }")
                            funBuilder.addStatement("                },")
                            funBuilder.addStatement("                dismissButton = {")
                            funBuilder.addStatement("                    TextButton(modifier = Modifier.heightIn(min = 48.dp), onClick = { ${fieldName}TimePicking = false }) { Text(stringResource(R.string.common_cancel)) }")
                            funBuilder.addStatement("                },")
                            funBuilder.addStatement("            )")
                            funBuilder.addStatement("        }")
                        } else {
                        val parseExpr = when (setting.type) {
                            SettingType.INT -> "it.toIntOrNull() ?: 0"
                            SettingType.CURRENCY -> "CurrencyFormatter.parse(it)"
                            else -> "it"
                        }
                        // T10: min/max on numeric settings are validated WHEN
                        // typing: out of range does not persist and the error
                        // is announced live (previously: min/max was blocked for
                        // having no effect).
                        val numeric = setting.type in setOf(SettingType.INT, SettingType.DECIMAL, SettingType.CURRENCY)
                        val hasRange = numeric && (setting.min != null || setting.max != null)
                        if (hasRange) {
                            funBuilder.addStatement("        var ${fieldName}Range by remember { mutableStateOf<String?>(null) }")
                        }
                        funBuilder.addStatement("        MagecOutlinedTextField(")
                        funBuilder.addStatement("            value = state.$fieldName.toString(),")
                        if (hasRange) {
                            // `input` (not `it`): the range lambda declares the
                            // explicit parameter because it nests several statements.
                            val parseNull = when (setting.type) {
                                SettingType.INT -> "input.toIntOrNull()"
                                SettingType.DECIMAL -> "input.toDoubleOrNull()"
                                else -> "runCatching { CurrencyFormatter.parse(input) }.getOrNull()"
                            }
                            val minD = setting.min?.toDoubleOrNull()
                            val maxD = setting.max?.toDoubleOrNull()
                            funBuilder.addStatement("            onValueChange = { input ->")
                            funBuilder.addStatement("                val parsed = $parseNull")
                            funBuilder.addStatement("                val outOfRange = parsed != null && (${
                                listOfNotNull(
                                    minD?.let { "parsed.toDouble() < ${it}" },
                                    maxD?.let { "parsed.toDouble() > ${it}" },
                                ).joinToString(" || ").ifEmpty { "false" }
                            })")
                            funBuilder.addStatement("                ${fieldName}Range = when {")
                            funBuilder.addStatement("                    input.isNotBlank() && parsed == null -> %S", "$label must be a number")
                            funBuilder.addStatement("                    outOfRange -> %S", "$label must be between ${setting.min ?: "-∞"} and ${setting.max ?: "∞"}")
                            funBuilder.addStatement("                    else -> null")
                            funBuilder.addStatement("                }")
                            val saveExpr = when (setting.type) {
                                SettingType.INT -> "input.toIntOrNull() ?: 0"
                                SettingType.CURRENCY -> "CurrencyFormatter.parse(input)"
                                else -> "input"
                            }
                            funBuilder.addStatement("                if (${fieldName}Range == null) viewModel.$setterName($saveExpr)")
                            funBuilder.addStatement("            },")
                        } else {
                            funBuilder.addStatement("            onValueChange = { viewModel.$setterName($parseExpr) },")
                        }
                        funBuilder.addStatement("            label = { Text($labelRes) },")
                        funBuilder.addStatement("            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).semantics { contentDescription = context.getString(R.string.a11y_form_field, %S) },", label)
                        if (numeric) {
                            val kbd = if (setting.type == SettingType.DECIMAL) "Decimal" else "Number"
                            funBuilder.addStatement("            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.$kbd),")
                        }
                        funBuilder.addStatement("            singleLine = true,")
                        funBuilder.addStatement("        )")
                        if (hasRange) {
                            funBuilder.addStatement("        ${fieldName}Range?.let { message ->")
                            funBuilder.addStatement("            Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 16.dp).semantics { liveRegion = LiveRegionMode.Polite })")
                            funBuilder.addStatement("        }")
                        }
                        }
                    }
                }
            }
            funBuilder.addStatement("        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))")
        }

        funBuilder.addStatement("    }")
        funBuilder.addStatement("}")
    }

    private fun generateWebScreen(spec: AppSpec, name: String, screen: Screen, funBuilder: FunSpec.Builder) {
        val url = screen.actions.firstOrNull { it.url != null }?.url ?: "https://example.com"
        val screenKey = CodegenUtils.snakeCase(name)

        val jsCollect = "(function(){var hs=[].slice.call(document.querySelectorAll('h1,h2,h3,h4,h5,h6'));" +
            "hs.forEach(function(h,i){h.setAttribute('tabindex','-1');h.id='mg_h_'+i;});" +
            "return hs.map(function(h){return {id:h.id,text:(h.textContent||'').trim().substring(0,80)};});})()"
        funBuilder.addStatement("val jsCollect = %S", jsCollect)
        funBuilder.addStatement("var headings by remember { mutableStateOf(emptyList<Pair<String, String>>()) }")
        funBuilder.addStatement("var headIndex by remember { mutableStateOf(-1) }")
        funBuilder.addStatement("var currentHeading by remember { mutableStateOf(%S) }", "")
        funBuilder.addStatement("val webViewRef = remember { java.util.concurrent.atomic.AtomicReference<WebView?>(null) }")
        funBuilder.addStatement("")
        funBuilder.addStatement("val applyHeadings: (String) -> Unit = { json ->")
        funBuilder.addStatement("    val arr = runCatching { JSONArray(json) }.getOrNull()")
        funBuilder.addStatement("    if (arr != null) {")
        funBuilder.addStatement("        val list = buildList {")
        funBuilder.addStatement("            for (i in 0 until arr.length()) {")
        funBuilder.addStatement("                val o = arr.getJSONObject(i)")
        funBuilder.addStatement("                add(o.getString(\"id\") to o.getString(\"text\"))")
        funBuilder.addStatement("            }")
        funBuilder.addStatement("        }")
        funBuilder.addStatement("        headings = list")
        funBuilder.addStatement("        headIndex = if (list.isEmpty()) -1 else 0")
        funBuilder.addStatement("        currentHeading = list.firstOrNull()?.second ?: \"\"")
        funBuilder.addStatement("    }")
        funBuilder.addStatement("}")
        funBuilder.addStatement("val jumpTo: (Int) -> Unit = { target ->")
        funBuilder.addStatement("    headIndex = target")
        funBuilder.addStatement("    val h = headings.getOrNull(target)")
        funBuilder.addStatement("    currentHeading = h?.second ?: \"\"")
        funBuilder.addStatement("    if (h != null) {")
        funBuilder.addStatement("        webViewRef.get()?.evaluateJavascript(")
        funBuilder.addStatement("            \"(function(){var el=document.getElementById('\" + h.first + \"');if(el!=null){el.scrollIntoView({block:'start'});el.focus();}})()\",")
        funBuilder.addStatement("            null,")
        funBuilder.addStatement("        )")
        funBuilder.addStatement("    }")
        funBuilder.addStatement("}")
        funBuilder.addStatement("")
        funBuilder.addStatement("Scaffold(")
        funBuilder.addStatement("    topBar = {")
        funBuilder.addStatement("        TopAppBar(")
        funBuilder.addStatement("            title = { Text(stringResource(R.string.screen_${screenKey}_title)) },")
        funBuilder.addStatement("            navigationIcon = {")
        funBuilder.addStatement("                IconButton(")
        funBuilder.addStatement("                    onClick = { onNavigate(%S) },", "back")
        funBuilder.addStatement("                    modifier = Modifier.semantics { contentDescription = context.getString(R.string.a11y_navigate_back) },")
        funBuilder.addStatement("                ) {")
        funBuilder.addStatement("                    Icon(Icons.Default.ArrowBack, contentDescription = null)")
        funBuilder.addStatement("                }")
        funBuilder.addStatement("            },")
        funBuilder.addStatement("        )")
        funBuilder.addStatement("    },")
        funBuilder.addStatement(") { padding ->")
        funBuilder.addStatement("    Column(")
        funBuilder.addStatement("        modifier = Modifier.padding(padding).fillMaxSize(),")
        funBuilder.addStatement("    ) {")
        // Heading navigation bar (WCAG 2.4.1 bypass blocks inside embedded web content)
        funBuilder.addStatement("        Row(")
        funBuilder.addStatement("            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),")
        funBuilder.addStatement("            horizontalArrangement = Arrangement.spacedBy(8.dp),")
        funBuilder.addStatement("            verticalAlignment = Alignment.CenterVertically,")
        funBuilder.addStatement("        ) {")
        funBuilder.addStatement("            OutlinedButton(")
        funBuilder.addStatement("                onClick = { if (headIndex > 0) jumpTo(headIndex - 1) },")
        funBuilder.addStatement("                enabled = headIndex > 0,")
        funBuilder.addStatement("                modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = context.getString(R.string.a11y_prev_heading) },")
        funBuilder.addStatement("            ) { Icon(Icons.Default.KeyboardArrowUp, contentDescription = null) }")
        funBuilder.addStatement("            OutlinedButton(")
        funBuilder.addStatement("                onClick = { if (headIndex < headings.lastIndex) jumpTo(headIndex + 1) },")
        funBuilder.addStatement("                enabled = headIndex < headings.lastIndex,")
        funBuilder.addStatement("                modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = context.getString(R.string.a11y_next_heading) },")
        funBuilder.addStatement("            ) { Icon(Icons.Default.KeyboardArrowDown, contentDescription = null) }")
        funBuilder.addStatement("            Text(")
        funBuilder.addStatement("                text = if (currentHeading.isEmpty()) stringResource(R.string.web_no_headings) else currentHeading,")
        funBuilder.addStatement("                style = MaterialTheme.typography.bodyMedium,")
        funBuilder.addStatement("                maxLines = 1,")
        funBuilder.addStatement("                overflow = %T.Ellipsis,", textOverflowType)
        funBuilder.addStatement("                modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },")
        funBuilder.addStatement("            )")
        funBuilder.addStatement("        }")
        funBuilder.addStatement("        AndroidView(")
        funBuilder.addStatement("            modifier = Modifier.fillMaxSize().semantics { contentDescription = context.getString(R.string.screen_${screenKey}_title) },")
        funBuilder.addStatement("            factory = { ctx ->")
        funBuilder.addStatement("                WebView(ctx).apply {")
        funBuilder.addStatement("                    webViewClient = object : WebViewClient() {")
        funBuilder.addStatement("                        override fun onPageFinished(view: WebView?, url: String?) {")
        funBuilder.addStatement("                            view?.evaluateJavascript(%L) { json -> applyHeadings(json) }", "%S".replace("%S","jsCollect"))
        funBuilder.addStatement("                        }")
        funBuilder.addStatement("                    }")
        funBuilder.addStatement("                    settings.javaScriptEnabled = true // required by most targets; heading nav depends on it")
        funBuilder.addStatement("                    settings.allowFileAccess = false")
        funBuilder.addStatement("                    settings.allowContentAccess = false")
        funBuilder.addStatement("                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW")
        funBuilder.addStatement("                    contentDescription = %S", screen.label ?: "Web content")
        funBuilder.addStatement("                    loadUrl(%S)", url)
        funBuilder.addStatement("                    webViewRef.set(this)")
        funBuilder.addStatement("                }")
        funBuilder.addStatement("            },")
        funBuilder.addStatement("        )")
        funBuilder.addStatement("    }")
        funBuilder.addStatement("}")
    }

    private fun generateWizardScreen(spec: AppSpec, name: String, screen: Screen, funBuilder: FunSpec.Builder, entityPkg: String) {
        val entity = spec.entities[screen.entity ?: ""]
        val screenKey = CodegenUtils.snakeCase(name)
        val currencyFields = screen.entity?.let { spec.entities[it]?.fields?.filter { f -> f.value.type == FieldType.CURRENCY }?.keys } ?: emptySet()
        val nullableFields = screen.entity?.let { e -> spec.entities[e]?.fields?.filter { CodegenUtils.isNullable(it.value) }?.keys } ?: emptySet()

        // Steps: declared order wins; fields not listed go to the final step.
        // (Wizard steps take plain field names; embedded components render
        // after the field they write to — T7.)
        val declared = screen.steps.ifEmpty { mapOf("Step 1" to screen.fieldNames) }
        val stepFields = LinkedHashMap<String, List<String>>()
        for ((title, fs) in declared) stepFields[title] = fs
        if (screen.steps.isNotEmpty()) {
            val missing = screen.fieldNames.filter { f -> stepFields.values.none { it.contains(f) } }
            if (missing.isNotEmpty()) stepFields["_"] = missing
        }
        val totalSteps = stepFields.size.coerceAtLeast(1)

        emitExpandedStateDeclarations(
            funBuilder,
            stepFields.values.flatten().distinct(),
            entity,
        )
        funBuilder.addStatement("LaunchedEffect(Unit) {")
        funBuilder.addStatement("    if (state.form == null) viewModel.initNew()")
        if (hasRelationFields(entity)) {
            funBuilder.addStatement("    viewModel.init()")
        }
        funBuilder.addStatement("}")
        funBuilder.addStatement("LaunchedEffect(state.saveSuccess) {")
        funBuilder.addStatement("    if (state.saveSuccess) {")
        emitPostCommitChain(
            funBuilder = funBuilder,
            site = "wizard screen '$name' onSave",
            list = resolveActions(screen.onSave),
            ctx = CallCtx(
                entityName = screen.entity,
                currencyFields = currencyFields,
                nullableFields = nullableFields,
                itemVar = "state.form?.entity?",
                secretsFqn = "${packageName(spec)}.Secrets",
                settings = spec.settings,
            ),
        )
        funBuilder.addStatement("        a11yView.announceForAccessibility(context.getString(R.string.a11y_item_saved))")
        funBuilder.addStatement("        onNavigate(%S)", "back")
        funBuilder.addStatement("    }")
        funBuilder.addStatement("}")
        // T4: like the form, image/file fields activate the runtime.
        val wizardMediaFields = mediaFieldNames(spec, screen)
        val wizardLocationFields = locationFieldNames(spec, screen)
        if (screenNeedsActionRuntime(screen) || wizardMediaFields.isNotEmpty() ||
            wizardLocationFields.isNotEmpty() || screenHasPostCommitCalls(screen)
        ) {
            funBuilder.addStatement("val actionScope = rememberCoroutineScope()")
            funBuilder.addStatement("val snackbarHostState = remember { SnackbarHostState() }")
            if (screenHasDialogActions(screen)) {
                emitDialogStateAndHost(funBuilder, "")
            }
        }
        if (wizardMediaFields.isNotEmpty()) {
            emitMediaLauncherDeclarations(funBuilder, wizardMediaFields, entity)
        }
        if (wizardLocationFields.isNotEmpty()) {
            emitLocationLauncherDeclarations(funBuilder, wizardLocationFields, entity)
        }
        funBuilder.addStatement("LaunchedEffect(state.deleted) {")
        funBuilder.addStatement("    if (state.deleted) {")
        emitPostCommitChain(
            funBuilder = funBuilder,
            site = "wizard screen '$name' onDelete",
            list = resolveActions(screen.onDelete),
            ctx = CallCtx(
                entityName = screen.entity,
                currencyFields = currencyFields,
                nullableFields = nullableFields,
                itemVar = "state.form?.entity?",
                secretsFqn = "${packageName(spec)}.Secrets",
                settings = spec.settings,
            ),
        )
        funBuilder.addStatement("        a11yView.announceForAccessibility(context.getString(R.string.a11y_item_deleted))")
        funBuilder.addStatement("        onNavigate(%S)", "back")
        funBuilder.addStatement("    }")
        funBuilder.addStatement("}")
        emitResultObservers(funBuilder, spec, screen) { field, value ->
            "viewModel.setFromResult(${kotlinStringLiteral(field)}, $value)"
        }
        if (screenHasPermissionActions(screen)) {
            emitPermissionStateDeclarations(
                funBuilder = funBuilder,
                site = "wizard screen '$name'",
                screen = screen,
                ctx = CallCtx(
                    entityName = screen.entity,
                    currencyFields = currencyFields,
                    nullableFields = nullableFields,
                    itemVar = "state.form?.entity?",
                    secretsFqn = "${packageName(spec)}.Secrets",
                    settings = spec.settings,
                ),
                setStatement = { field, value ->
                    "viewModel.setFromResult(${kotlinStringLiteral(field)}, $value)"
                },
                indent = "",
            )
        }
        if (screenHasEvents(screen)) {
            emitEventSubscriptions(
                funBuilder = funBuilder,
                site = "wizard screen '$name'",
                screen = screen,
                ctx = CallCtx(
                    entityName = screen.entity,
                    currencyFields = currencyFields,
                    nullableFields = nullableFields,
                    itemVar = "state.form?.entity?",
                    secretsFqn = "${packageName(spec)}.Secrets",
                    settings = spec.settings,
                ),
                setStatement = { field, value ->
                    "viewModel.setFromResult(${kotlinStringLiteral(field)}, $value)"
                },
                indent = "",
            )
        }
        funBuilder.addStatement("var currentStep by remember { mutableStateOf(0) }")
        funBuilder.addStatement("val form = state.form")
        funBuilder.addStatement("Scaffold(")
        funBuilder.addStatement("    topBar = {")
        funBuilder.addStatement("        TopAppBar(title = { Text(${formTitleExpr(spec, screen, name, screen.entity, currencyFields, screenKey)}) })")
        funBuilder.addStatement("    },")
        if (screenNeedsActionRuntime(screen) || mediaFieldNames(spec, screen).isNotEmpty() ||
            locationFieldNames(spec, screen).isNotEmpty()
        ) {
            funBuilder.addStatement("    snackbarHost = { SnackbarHost(snackbarHostState) },")
        }
        funBuilder.addStatement(") { padding ->")
        funBuilder.addStatement("    if (form == null) {")
        funBuilder.addStatement("        LoadingScreen()")
        funBuilder.addStatement("        return@Scaffold")
        funBuilder.addStatement("    }")
        funBuilder.addStatement("    Column(")
        funBuilder.addStatement("        modifier = Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),")
        funBuilder.addStatement("        verticalArrangement = Arrangement.spacedBy(16.dp),")
        funBuilder.addStatement("    ) {")
        funBuilder.addStatement("        LinearProgressIndicator(")
        funBuilder.addStatement("            progress = { (currentStep + 1).toFloat() / $totalSteps },")
        funBuilder.addStatement("            modifier = Modifier.fillMaxWidth().semantics { contentDescription = context.getString(R.string.a11y_progress, currentStep + 1, $totalSteps) },")
        funBuilder.addStatement("        )")
        funBuilder.addStatement("        Text(")
        funBuilder.addStatement("            text = stringResource(R.string.format_step_progress, currentStep + 1, $totalSteps),")
        funBuilder.addStatement("            style = MaterialTheme.typography.titleMedium,")
        funBuilder.addStatement("            modifier = Modifier.semantics { heading(); liveRegion = LiveRegionMode.Polite },")
        funBuilder.addStatement("        )")

        // Emit each step; only the active one is composed (including step 0:
        // previously it stayed always visible and overlapped the others).
        var index = 0
        val emittedComponents = mutableSetOf<Int>()
        for ((_, fieldsInStep) in stepFields) {
            funBuilder.addStatement("        if (currentStep == $index) {")
            for ((fieldName, field) in resolveWizardFields(entity, fieldsInStep)) {
                generateFormField(funBuilder, fieldName, field, entity, screen.entity ?: "entity", allowCurrentLocation = spec.use.contains("location"))
                // T7: embedded components (F4) render after the
                // field they write into, in the step where that field lives.
                screen.fieldComponents.forEachIndexed { componentIndex, component ->
                    if (componentIndex in emittedComponents) return@forEachIndexed
                    if (component.props["field"]?.trim() != fieldName) return@forEachIndexed
                    emitComponent(
                        funBuilder = funBuilder,
                        site = "wizard screen '$name'",
                        component = component,
                        index = componentIndex,
                        setStatement = { targetField, value ->
                            "viewModel.setFromResult(${kotlinStringLiteral(targetField)}, $value)"
                        },
                        liveValue = { targetField -> "(state.form?.entity?.$targetField?.toString() ?: \"\")" },
                        indent = "            ",
                    )
                    emittedComponents += componentIndex
                }
            }
            funBuilder.addStatement("        }")
            index++
        }

        funBuilder.addStatement("        Spacer(modifier = Modifier.height(16.dp))")
        funBuilder.addStatement("        Row(")
        funBuilder.addStatement("            modifier = Modifier.fillMaxWidth(),")
        funBuilder.addStatement("            horizontalArrangement = Arrangement.spacedBy(12.dp),")
        funBuilder.addStatement("        ) {")
        funBuilder.addStatement("            if (currentStep > 0) {")
        funBuilder.addStatement("                OutlinedButton(")
        funBuilder.addStatement("                    onClick = { currentStep-- },")
        funBuilder.addStatement("                    modifier = Modifier.heightIn(min = 48.dp),")
        funBuilder.addStatement("                ) { Text(stringResource(R.string.common_back)) }")
        funBuilder.addStatement("            }")
        funBuilder.addStatement("            Button(")
        funBuilder.addStatement("            colors = MagecDefaults.buttonColors(),")
        funBuilder.addStatement("                onClick = {")
        funBuilder.addStatement("                    if (currentStep < $totalSteps - 1) currentStep++ else viewModel.save()")
        funBuilder.addStatement("                },")
        funBuilder.addStatement("                enabled = !state.isSaving,")
        funBuilder.addStatement("                modifier = Modifier.heightIn(min = 48.dp),")
        funBuilder.addStatement("            ) {")
        funBuilder.addStatement("                if (state.isSaving) {")
        funBuilder.addStatement("                    CircularProgressIndicator(modifier = Modifier.size(20.dp).semantics { contentDescription = context.getString(R.string.a11y_saving) })")
        funBuilder.addStatement("                } else {")
        funBuilder.addStatement("                    Text(if (currentStep < $totalSteps - 1) stringResource(R.string.common_next) else stringResource(R.string.common_save))")
        funBuilder.addStatement("                }")
        funBuilder.addStatement("            }")
        funBuilder.addStatement("        }")
        if (formHasValidation(spec, screen)) {
            funBuilder.addStatement("        state.validationMessage?.let { message ->")
            funBuilder.addStatement("            Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })")
            funBuilder.addStatement("        }")
        }

        // Wizard actions: `call`, `showDialog`, `showChoose` and
        // `requestPermission` (F5) buttons, with `visibleIf`/`enabledIf` over the
        // live form state (T6), same as in form.
        var wizardPermissionIndex = 0
        var wizardChooseIndex = 0
        var wizardActionIndex = 0
        for (wizardAction in screen.actions) {
            val wizardConfirmVar = "wizardConfirm$wizardActionIndex"
            wizardActionIndex++
            val wizardVisible = formConditionExpr(
                wizardAction.visibleIf, spec, screen,
                "wizard screen '$name' action '${wizardAction.label ?: wizardAction.type}' visibleIf",
            )
            val wizardEnabled = formConditionExpr(
                wizardAction.enabledIf, spec, screen,
                "wizard screen '$name' action '${wizardAction.label ?: wizardAction.type}' enabledIf",
            )
            if (wizardVisible != null) funBuilder.addStatement("        if ($wizardVisible) {")
            when (wizardAction.type) {
                ActionType.CALL -> emitCallButton(
                    funBuilder = funBuilder,
                    site = "wizard screen '$name' action '${wizardAction.label ?: wizardAction.action}'",
                    action = wizardAction,
                    screenKey = screenKey,
                    ctx = CallCtx(
                        entityName = screen.entity,
                        currencyFields = currencyFields,
                        nullableFields = nullableFields,
                        itemVar = "state.form?.entity?",
                        secretsFqn = "${packageName(spec)}.Secrets",
                        settings = spec.settings,
                    ),
                    setStatement = { field, value ->
                        "viewModel.setFromResult(${kotlinStringLiteral(field)}, $value)"
                    },
                    indent = "        ",
                    enabledExpr = wizardEnabled,
                    confirmRes = confirmResName(name, wizardAction),
                    confirmVar = wizardConfirmVar,
                )
                ActionType.SHOW_DIALOG -> emitDialogButton(
                    funBuilder = funBuilder,
                    site = "wizard screen '$name' action '${wizardAction.label ?: "showDialog"}'",
                    action = wizardAction,
                    screenKey = screenKey,
                    ctx = CallCtx(
                        entityName = screen.entity,
                        currencyFields = currencyFields,
                        nullableFields = nullableFields,
                        itemVar = "state.form?.entity?",
                        secretsFqn = "${packageName(spec)}.Secrets",
                        settings = spec.settings,
                    ),
                    indent = "        ",
                    enabledExpr = wizardEnabled,
                )
                ActionType.SHOW_CHOOSE -> emitChooseButton(
                    funBuilder = funBuilder,
                    site = "wizard screen '$name' action '${wizardAction.label ?: "showChoose"}'",
                    action = wizardAction,
                    screenKey = screenKey,
                    ctx = CallCtx(
                        entityName = screen.entity,
                        currencyFields = currencyFields,
                        nullableFields = nullableFields,
                        itemVar = "state.form?.entity?",
                        secretsFqn = "${packageName(spec)}.Secrets",
                        settings = spec.settings,
                    ),
                    setStatement = { field, value ->
                        "viewModel.setFromResult(${kotlinStringLiteral(field)}, $value)"
                    },
                    indent = "        ",
                    index = wizardChooseIndex++,
                    enabledExpr = wizardEnabled,
                )
                ActionType.REQUEST_PERMISSION -> emitPermissionButton(
                    funBuilder = funBuilder,
                    site = "wizard screen '$name' action '${wizardAction.label ?: wizardAction.permission}'",
                    action = wizardAction,
                    screenKey = screenKey,
                    ctx = CallCtx(
                        entityName = screen.entity,
                        currencyFields = currencyFields,
                        nullableFields = nullableFields,
                        itemVar = "state.form?.entity?",
                        secretsFqn = "${packageName(spec)}.Secrets",
                        settings = spec.settings,
                    ),
                    setStatement = { field, value ->
                        "viewModel.setFromResult(${kotlinStringLiteral(field)}, $value)"
                    },
                    indent = "        ",
                    index = wizardPermissionIndex++,
                    enabledExpr = wizardEnabled,
                    confirmRes = confirmResName(name, wizardAction),
                    confirmVar = wizardConfirmVar,
                )
                else -> Unit
            }
            if (wizardVisible != null) funBuilder.addStatement("        }")
        }

        funBuilder.addStatement("    }")
        funBuilder.addStatement("}")
    }

    private fun resolveWizardFields(entity: Entity?, names: List<String>): List<Pair<String, Field>> {
        if (entity == null) return emptyList()
        return names.mapNotNull { n -> entity.fields.entries.firstOrNull { it.key == n }?.let { it.key to it.value } }
    }

    /** True when the entity has relation/relationList fields (dropdowns). */
    private fun hasRelationFields(entity: Entity?): Boolean =
        entity?.fields?.values?.any {
            it.type == FieldType.RELATION || it.type == FieldType.RELATION_LIST
        } == true



    /**
     * Kotlin expression that updates a summary's prop from its
     * `expression` (same vocabulary as the validator: count/sum/avg with an
     * optional `where`). The condition is transpiled with real SEL over `it`.
     * Returns null when it is not a supported shape (should not happen: validated).
     */
    private fun summaryUpdateExpression(
        name: String,
        expression: String,
        entity: com.magec.dsl.model.Entity?,
        entityName: String,
        currencyFields: Set<String>,
        site: String,
    ): String? {
        val trimmed = expression.trim()
        val nullableFields = entity?.fields?.filter { CodegenUtils.isNullable(it.value) }?.keys ?: emptySet()
        val countForm = Regex("^count\\(\\s*(?:[A-Za-z0-9_]+\\s*)?(?:where\\s+(.+?))?\\s*\\)$")
            .find(trimmed)
        if (countForm != null) {
            val condition = countForm.groupValues[1].takeIf { it.isNotBlank() }
                ?: return "$name = items.size.toLong()"
            val predicate = CodegenUtils.qualifySelReferences(
                SelHelper.transpileStrict(
                    condition, site = site, entityName = entityName,
                    currencyFields = currencyFields, itemVar = "it",
                    nullableFields = nullableFields,
                    stringFields = CodegenUtils.stringFieldNames(entity),
                )
            )
            return "$name = items.filter { $predicate }.size.toLong()"
        }
        val match = Regex("^(sum|avg)\\(\\s*[A-Za-z0-9_]+\\s*(?:where\\s+(.+?))?\\s*,\\s*([A-Za-z0-9_]+)\\s*\\)$")
            .find(trimmed) ?: return null
        val op = match.groupValues[1]
        val condition = match.groupValues[2].takeIf { it.isNotBlank() }
        val field = match.groupValues[3]
        val f = entity?.fields?.get(field) ?: return null
        val zero = if (f.type == FieldType.DECIMAL) "0.0" else "0"
        val access = if (CodegenUtils.isNullable(f)) "it.$field ?: $zero" else "it.$field"
        val base = if (condition == null) {
            "items"
        } else {
            val predicate = CodegenUtils.qualifySelReferences(
                SelHelper.transpileStrict(
                    condition, site = site, entityName = entityName,
                    currencyFields = currencyFields, itemVar = "it",
                    nullableFields = nullableFields,
                    stringFields = CodegenUtils.stringFieldNames(entity),
                )
            )
            "items.filter { $predicate }"
        }
        return when (op) {
            "sum" -> "$name = $base.sumOf { $access }.toLong()"
            else -> if (base == "items") {
                "$name = if (items.isEmpty()) 0L else items.map { $access }.average().toLong()"
            } else {
                "$name = run { val filtered = $base; " +
                    "if (filtered.isEmpty()) 0L else filtered.map { $access }.average().toLong() }"
            }
        }
    }

    private fun widgetPropertyName(widget: com.magec.dsl.model.Widget, index: Int): String {
        val base = widget.label?.lowercase()?.replace(" ", "_")?.replace(Regex("[^a-z0-9_]"), "")
            ?.takeIf { it.isNotEmpty() }
            ?: "widget_$index"
        // UiState built-ins (FORM) must never be shadowed by a widget prop.
        return if (base in WIDGET_RESERVED) "${base}_w$index" else base
    }

    private companion object {
        val WIDGET_RESERVED = setOf(
            "form", "isSaving", "saveSuccess", "isLoading",
            "item", "deleted", "items", "searchQuery", "activeFilters", "count", "state",
        )
    }

    private fun resolveActions(actions: List<Action>?): List<Action> {
        return actions ?: emptyList()
    }

    /**
     * Generates `loadRelationOptions()` for a ViewModel with relation
     * dropdowns (form, wizard or detail): one collect per field, because
     * `Room.getAll()` is an infinite Flow and two sequential collects
     * would leave the second menu unloaded. The labels are resolved at
     * codegen time from the destination entity's fields.
     */
    private fun addRelationOptionsLoader(
        classBuilder: TypeSpec.Builder,
        relations: List<Pair<String, Field>>,
        spec: AppSpec,
    ) {
        if (relations.isEmpty()) return
        val initFun = FunSpec.builder("loadRelationOptions")
        for ((fieldName, field) in relations) {
            val depEntity = field.relationTo ?: continue
            val prop = relationPropName(fieldName)
            val dep = spec.entities[depEntity]
            val labelField = dep?.fields?.keys
                ?.firstOrNull { it == "title" || it == "name" || it == "label" } ?: "id"
            val labelAccessor =
                if (labelField == "id") "o.id" else "o.$labelField?.toString() ?: o.id"
            initFun.addStatement("viewModelScope.launch {")
            initFun.addStatement(
                "    ${CodegenUtils.snakeCase(fieldName)}Repo.getAll().collect { items ->",
            )
            initFun.addStatement(
                "        _state.update { it.copy(%N = items.map { o -> %T(o.id, $labelAccessor) }, %N = true) }",
                prop,
                ClassName("com.magec.runtime.form", "RelationOption"),
                relationLoadedPropName(fieldName),
            )
            initFun.addStatement("    }")
            initFun.addStatement("}")
        }
        classBuilder.addFunction(initFun.build())
    }

    private fun relationFields(entity: Entity?): List<Pair<String, Field>> =
        entity?.fields
            ?.filter {
                (it.value.type == FieldType.RELATION || it.value.type == FieldType.RELATION_LIST) &&
                    it.value.computed == null
            }
            ?.map { it.key to it.value }
            ?: emptyList()

    private fun relationPropName(fieldName: String): String =
        "relationOptions_${CodegenUtils.snakeCase(fieldName)}"

    /** Whether the relation flow has emitted: separates an empty table from a
     * query still in flight. */
    private fun relationLoadedPropName(fieldName: String): String =
        "relationLoaded_${CodegenUtils.snakeCase(fieldName)}"

    // ─── Acciones type: call (F2) ────────────────────────────────────────

    private data class CallCtx(
        val entityName: String?,
        val currencyFields: Set<String>,
        /** Kotlin prefix to access the fields (e.g. "item.data"). */
        val itemVar: String,
        /** FQN of the generated object with the build secrets (F6). */
        val secretsFqn: String,
        /** Declared settings: `settings.<leaf>` reads from the DataStore. */
        val settings: Map<String, com.magec.dsl.model.Setting>,
        /** Nullable fields: ordering comparisons are emitted with a null guard. */
        val nullableFields: Set<String> = emptySet(),
        /** Variable `pluginResultN` whose scope resolves `${result.x}`. */
        val resultVar: String? = null,
        /** Variable `eventN` whose scope resolves `${event.x}` (F3). */
        val eventVar: String? = null,
    )

    private fun screenHasCallActions(screen: Screen): Boolean =
        screen.actions.any { it.type == ActionType.CALL }

    private fun screenHasPermissionActions(screen: Screen): Boolean =
        screen.actions.any { it.type == ActionType.REQUEST_PERMISSION }

    private fun screenHasEvents(screen: Screen): Boolean = screen.events.isNotEmpty()

    /**
     * Screens that need `actionScope`/`snackbarHostState`: `call`
     * buttons, `requestPermission` buttons or `events:` subscriptions (all
     * report errors via snackbar and launch coroutines).
     */
    /** True si onSave/onDelete declaran cadenas `call` (T11). */
    private fun screenHasPostCommitCalls(screen: Screen): Boolean =
        resolveActions(screen.onSave).any { it.type == ActionType.CALL } ||
            resolveActions(screen.onDelete).any { it.type == ActionType.CALL }

    private fun screenNeedsActionRuntime(screen: Screen): Boolean =
        screenHasCallActions(screen) || screenHasPermissionActions(screen) ||
            screenHasEvents(screen) || screenHasDialogActions(screen) || screenHasChooseActions(screen)

    /**
     * SEL condition of a form/wizard action transpiled against the
     * live form state (T6): same scope as the `=campo` values.
     */
    private fun formConditionExpr(
        raw: String?,
        spec: AppSpec,
        screen: Screen,
        site: String,
    ): String? = raw?.let {
        val entityName = screen.entity
        val currencyFields = entityName?.let { e ->
            spec.entities[e]?.fields?.filter { f -> f.value.type == FieldType.CURRENCY }?.keys
        } ?: emptySet()
        val nullableFields = entityName?.let { e ->
            spec.entities[e]?.fields?.filter { CodegenUtils.isNullable(it.value) }?.keys
        } ?: emptySet()
        expandSettingsPlaceholders(
            SelHelper.transpileConditionStrict(
                it, site, entityName, currencyFields, "state.form?.entity?",
                settingsPlaceholders = true, nullableFields = nullableFields,
            ),
            spec.settings,
            site,
        )
    }

    /**
     * `image`/`file` fields the edit screen shows (T4): with them the
     * form/wizard needs a picker launcher + error snackbar
     * even when no actions are declared.
     */
    private fun mediaFieldNames(spec: AppSpec, screen: Screen): List<String> {
        if (screen.type != ScreenType.FORM && screen.type != ScreenType.WIZARD) return emptyList()
        val entity = spec.entities[screen.entity ?: ""] ?: return emptyList()
        val visible = when {
            screen.type == ScreenType.WIZARD && screen.steps.isNotEmpty() ->
                screen.steps.values.flatten().distinct()
            screen.fieldNames.isNotEmpty() -> screen.fieldNames
            else -> entity.fields.entries.filter { it.value.computed == null }.map { it.key }
        }
        return visible.filter { name ->
            val f = entity.fields[name]
            f != null && f.computed == null && (f.type == FieldType.IMAGE || f.type == FieldType.FILE)
        }
    }

    /**
     * `file` fields the DETAIL shows (T27): the row prints the readable
     * name (never the private path) and offers "Open" with an intent; the button
     * needs a snackbar to announce failures, so its presence activates the
     * screen's feedback runtime.
     */
    private fun detailFileFieldNames(spec: AppSpec, screen: Screen): List<String> {
        if (screen.type != ScreenType.DETAIL) return emptyList()
        val entity = spec.entities[screen.entity ?: ""] ?: return emptyList()
        val visible = screen.fieldNames.ifEmpty {
            entity.fields.entries.filter { it.value.computed == null }.map { it.key }
        }
        return visible.filter { name ->
            val f = entity.fields[name]
            f != null && f.computed == null && f.type == FieldType.FILE
        }
    }

    /**
     * Picker launchers per `image`/`file` field (T4): emitted in the
     * unconditional part (M12: the launcher contract admits no conditional
     * registration) and copy the selection to private storage via
     * `FormMedia.persist`, writing the path into the field. The import
     * failure is announced via snackbar (never silence).
     */
    private fun emitMediaLauncherDeclarations(
        funBuilder: FunSpec.Builder,
        fieldNames: List<String>,
        entity: Entity?,
    ) {
        for (fieldName in fieldNames) {
            val field = entity?.fields?.get(fieldName) ?: continue
            val isImage = field.type == FieldType.IMAGE
            val cap = if (isImage) {
                "com.magec.runtime.form.FormMedia.MAX_IMAGE_BYTES"
            } else {
                "com.magec.runtime.form.FormMedia.MAX_FILE_BYTES"
            }
            val update = "viewModel.update${fieldName.replaceFirstChar { it.uppercase() }}"
            funBuilder.addStatement(
                "val ${fieldName}PickLauncher = %M(contract = %T.GetContent()) { picked: Uri? ->",
                rememberLauncherMember,
                activityResultContractsType,
            )
            funBuilder.addStatement("    if (picked != null) {")
            funBuilder.addStatement("        actionScope.launch {")
            funBuilder.addStatement("            runCatching { com.magec.runtime.form.FormMedia.persist(context, picked, $cap) }")
            funBuilder.addStatement("                .onSuccess { path -> $update(path) }")
            funBuilder.addStatement(
                "                .onFailure { error -> snackbarHostState.showSnackbar(context.getString(R.string.a11y_media_import_failed, error.message ?: \"\")) }",
            )
            funBuilder.addStatement("        }")
            funBuilder.addStatement("    }")
            funBuilder.addStatement("}")
        }
    }

    /** Picker/remove button row for an `image`/`file` field (T4). */
    private fun emitMediaFieldButtons(
        funBuilder: FunSpec.Builder,
        fieldName: String,
        field: Field,
        updateMethod: String,
        isImage: Boolean,
        indent: String,
    ) {
        val nullable = CodegenUtils.isNullable(field)
        val mime = if (isImage) "image/*" else "*/*"
        val pickRes = if (isImage) "common_pick_image" else "common_pick_file"
        funBuilder.addStatement("${indent}Spacer(modifier = Modifier.height(8.dp))")
        funBuilder.addStatement("${indent}Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {")
        funBuilder.addStatement(
            "${indent}    OutlinedButton(modifier = Modifier.heightIn(min = 48.dp), onClick = { ${fieldName}PickLauncher.launch(%S) }) { Text(stringResource(if (%L) R.string.%L else R.string.$pickRes)) }",
            mime,
            if (isImage) "form.entity.$fieldName != null" else "com.magec.runtime.form.FormMedia.storedName(form.entity.$fieldName).isNotEmpty()",
            if (isImage) "common_change_image" else "common_change_file",
        )
        if (nullable) {
            funBuilder.addStatement("${indent}    OutlinedButton(modifier = Modifier.heightIn(min = 48.dp), onClick = { $updateMethod(null) }) { Text(stringResource(R.string.common_remove)) }")
        }
        funBuilder.addStatement("${indent}}")
    }

    /**
     * `location` fields the edit screen shows (T5). The current-location
     * button is emitted only if the app also declared `use: [location]`.
     */
    private fun locationFieldNames(spec: AppSpec, screen: Screen): List<String> {
        if (!spec.use.contains("location")) return emptyList()
        if (screen.type != ScreenType.FORM && screen.type != ScreenType.WIZARD) return emptyList()
        val entity = spec.entities[screen.entity ?: ""] ?: return emptyList()
        val visible = when {
            screen.type == ScreenType.WIZARD && screen.steps.isNotEmpty() ->
                screen.steps.values.flatten().distinct()
            screen.fieldNames.isNotEmpty() -> screen.fieldNames
            else -> entity.fields.entries.filter { it.value.computed == null }.map { it.key }
        }
        return visible.filter { name ->
            val f = entity.fields[name]
            f != null && f.computed == null && f.type == FieldType.LOCATION
        }
    }

    /** Location read + write (shared by button and permission branch). */
    private fun emitLocationFetch(
        funBuilder: FunSpec.Builder,
        fieldName: String,
        updateMethod: String,
        indent: String,
    ) {
        funBuilder.addStatement("${indent}actionScope.launch {")
        funBuilder.addStatement("${indent}    runCatching { com.magec.runtime.form.LocationCurrent.fetch(context) }")
        funBuilder.addStatement("${indent}        .onSuccess { loc -> $updateMethod(loc); ${fieldName}Text = \"${'$'}{loc.lat}, ${'$'}{loc.lng}\" }")
        funBuilder.addStatement(
            "${indent}        .onFailure { error -> snackbarHostState.showSnackbar(context.getString(R.string.a11y_location_unavailable, error.message ?: \"\")) }",
        )
        funBuilder.addStatement("${indent}}")
    }

    /**
     * Location permission launcher per `location` field (T5): emitted
     * unconditionally next to the media ones; denial is announced, never silent.
     */
    private fun emitLocationLauncherDeclarations(
        funBuilder: FunSpec.Builder,
        fieldNames: List<String>,
        entity: Entity?,
    ) {
        for (fieldName in fieldNames) {
            val field = entity?.fields?.get(fieldName) ?: continue
            if (field.type != FieldType.LOCATION) continue
            val update = "viewModel.update${fieldName.replaceFirstChar { it.uppercase() }}"
            funBuilder.addStatement(
                "val ${fieldName}LocPermLauncher = %M(contract = %T.RequestPermission()) { granted: Boolean ->",
                rememberLauncherMember,
                activityResultContractsType,
            )
            funBuilder.addStatement("    if (granted) {")
            emitLocationFetch(funBuilder, fieldName, update, "        ")
            funBuilder.addStatement("    } else {")
            funBuilder.addStatement("        actionScope.launch { snackbarHostState.showSnackbar(context.getString(R.string.a11y_location_denied)) }")
            funBuilder.addStatement("    }")
            funBuilder.addStatement("}")
        }
    }

    /** True when the form/wizard has fields with required/min/max to validate. */
    private fun formHasValidation(spec: AppSpec, screen: Screen): Boolean {
        val entity = spec.entities[screen.entity ?: ""] ?: return false
        return entity.fields.values.any { f ->
            f.computed == null && (f.required == true || f.min != null || f.max != null)
        }
    }

    /** Kotlin-safe string for a literal (backslash, quotes, $, newlines). */
    private fun kotlinStringLiteral(value: String): String {
        val escaped = value
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("$", "\\$")
            .replace("\n", "\\n")
            .replace("\r", "\\r")
        return "\"$escaped\""
    }

    /**
     * Whether a form/wizard label reads as SEL. A trailing "?" is prose
     * ("¿Cómo te llamas?", "Who's there?"), never a ternary (which ends in
     * its last branch): without this guard every Spanish question-label
     * would fail the build.
     */
    private fun looksLikeSelLabel(label: String): Boolean {
        if (label.contains("item.") || label.contains("settings.")) return true
        if (!label.contains("?")) return false
        return !label.trimEnd().endsWith("?")
    }

    /**
     * Title expression for form/wizard TopAppBar. A label that looks like SEL
     * (`item.id != null ? "Edit" : "New"`, documented in AGENTS.md) evaluates
     * against the live record; anything else stays a string resource (also
     * the fallback while the form loads). Invalid SEL fails the build
     * loudly with its site instead of silently showing a wrong title.
     */
    private fun formTitleExpr(
        spec: AppSpec,
        screen: com.magec.dsl.model.Screen,
        name: String,
        entityName: String?,
        currencyFields: Set<String>,
        screenKey: String,
    ): String {
        val label = screen.label
        if (label == null || !looksLikeSelLabel(label)) {
            return "stringResource(R.string.screen_${screenKey}_title)"
        }
        val site = "form screen '$name' label"
        val transpiled = expandSettingsPlaceholders(
            SelHelper.transpileStrict(
                label,
                site = site,
                entityName = entityName,
                currencyFields = currencyFields,
                itemVar = "item",
                nullableFields = entityName?.let { e ->
                    spec.entities[e]?.fields?.filter { CodegenUtils.isNullable(it.value) }?.keys
                } ?: emptySet(),
                stringFields = entityName?.let { e -> CodegenUtils.stringFieldNames(spec.entities[e]) } ?: emptySet(),
                settingsPlaceholders = true,
            ),
            spec.settings,
            site,
        )
        return "state.form?.entity?.let { item -> ($transpiled) } ?: stringResource(R.string.screen_${screenKey}_title)"
    }

    /** Kotlin `Any?` expression from an action value. */
    private fun resolveActionValue(raw: String, ctx: CallCtx, site: String): String {
        // F6: `secret.NAME` -> constant generated at build (never in the YAML).
        if (raw.startsWith("secret.")) {
            return "${ctx.secretsFqn}.${raw.removePrefix("secret.")}"
        }
        // A lone `=` is a literal (there is no SEL expression behind it); the
        // SEL prefix requires content.
        if (raw.length > 1 && raw.startsWith("=")) {
            val expression = raw.removePrefix("=")
            // `settings.<leaf>` transpiles to a placeholder and is replaced
            // by the read of the `setting_<leaf>` snapshot emitted at the start
            // of the composable (reactive, also valid in onClick).
            val transpiled = SelHelper.transpileStrict(
                expression,
                site = site,
                entityName = ctx.entityName,
                currencyFields = ctx.currencyFields,
                itemVar = ctx.itemVar,
                nullableFields = ctx.nullableFields,
                settingsPlaceholders = true,
            )
            return "(" + expandSettingsPlaceholders(transpiled, ctx.settings, site) + ")"
        }
        return expandTemplates(raw, ctx.resultVar, ctx.eventVar)
    }

    /**
     * `settings.<leaf>` leaves referenced by a raw SEL (without `=`).
     * String literals do not count (`"settings.x"` is not a read).
     */
    private fun collectSettingsRefsFromSel(expression: String): List<String> {
        val withoutStrings = expression
            .replace(Regex("\"([^\"\\\\]|\\\\.)*\""), " ")
            .replace(Regex("'([^'\\\\]|\\\\.)*'"), " ")
        return Regex("settings\\.([A-Za-z][A-Za-z0-9_]*)")
            .findAll(withoutStrings)
            .map { it.groupValues[1] }
            .toList()
    }

    /**
     * Replaces each `__SETTING_X__` with the read of the declared
     * `setting_<key>` snapshot. Fails loud when the leaf does not exist (the
     * validator rejects it earlier with a better message).
     */
    private fun expandSettingsPlaceholders(
        transpiled: String,
        settings: Map<String, com.magec.dsl.model.Setting>,
        site: String,
    ): String {
        if ("__SETTING_" !in transpiled) return transpiled
        var out = transpiled
        for (match in Regex("__SETTING_([A-Z0-9_]+)__").findAll(transpiled)) {
            val shadow = match.groupValues[1]
            val defKey = settings.keys.firstOrNull { it.equals(shadow, ignoreCase = true) }
                ?: error("$site: unknown setting '$shadow' (declared: ${settings.keys.joinToString(", ").ifEmpty { "(none)" }})")
            out = out.replace(match.value, "setting_$defKey")
        }
        return out
    }

    /**
     * Settings used by a screen's SELs (actions, chains,
     * conditions and events), in appearance order and without duplicates.
     * Only declared leaves count: unknown ones are rejected by the
     * validator and [expandSettingsPlaceholders] fails loud.
     */
    private fun screenSettingsRefs(
        spec: AppSpec,
        screen: com.magec.dsl.model.Screen,
    ): List<String> {
        val seen = LinkedHashSet<String>()
        fun scanSel(raw: String?, selMarker: Boolean) {
            if (raw == null) return
            // value/message/url/data/params carry `=` when they are SEL; the
            // visibleIf/enabledIf conditions are always SEL.
            val expression = if (selMarker) {
                if (raw.length <= 1 || !raw.startsWith("=")) return
                raw.removePrefix("=")
            } else {
                raw
            }
            for (leaf in collectSettingsRefsFromSel(expression)) {
                spec.settings.keys.firstOrNull { it.equals(leaf, ignoreCase = true) }?.let { seen.add(it) }
            }
        }
        fun scanAction(action: com.magec.dsl.model.Action) {
            scanSel(action.value, true)
            scanSel(action.message, true)
            scanSel(action.url, true)
            scanSel(action.data, true)
            action.params?.values?.forEach { scanSel(it, true) }
            scanSel(action.visibleIf, false)
            scanSel(action.enabledIf, false)
            scanSel(action.left, true)
            scanSel(action.right, true)
            action.onSuccess?.forEach { scanAction(it) }
            action.onError?.forEach { scanAction(it) }
            action.thenActions?.forEach { scanAction(it) }
            action.elseActions?.forEach { scanAction(it) }
        }
        screen.actions.forEach { scanAction(it) }
        screen.events.forEach { subscription ->
            subscription.onEvent.forEach { scanAction(it) }
        }
        // SEL labels share the same snapshots (same heuristic as the title).
        val label = screen.label
        if (label != null && looksLikeSelLabel(label)) {
            scanSel(label, false)
        }
        return seen.toList()
    }

    /**
     * Emits one reactive snapshot per used setting (`val setting_<key> by
     * DataStore…collectAsStateWithLifecycle`), tras `val context`. Sin
     * references nothing is emitted (zero dead code).
     */
    private fun emitSettingsSnapshots(
        spec: AppSpec,
        screen: com.magec.dsl.model.Screen,
        funBuilder: FunSpec.Builder,
    ) {
        for (key in screenSettingsRefs(spec, screen)) {
            val setting = spec.settings.getValue(key)
            val getter = when (setting.type) {
                SettingType.BOOLEAN -> "getBoolean"
                SettingType.INT -> "getInt"
                SettingType.CURRENCY -> "getLong"
                else -> "getString"
            }
            val defaultValue = when (setting.type) {
                SettingType.BOOLEAN -> (setting.default?.toBooleanStrictOrNull() ?: false).toString()
                SettingType.INT -> (setting.default?.toIntOrNull() ?: 0).toString()
                SettingType.CURRENCY -> "${setting.default?.toLongOrNull() ?: 0L}L"
                else -> kotlinStringLiteral(setting.default ?: "")
            }
            funBuilder.addStatement(
                "val setting_$key by %T.getKoin()" +
                    ".get<%T>()" +
                    ".$getter(%S, $defaultValue).collectAsStateWithLifecycle(initialValue = $defaultValue)",
                koinType,
                ClassName("com.magec.runtime.data", "SettingsDataStore"),
                key,
            )
        }
    }

    /**
     * Kotlin expression for `onNavigate` with dynamic plugin-screen params:
     * `"Route?k=" + Uri.encode(value) + "&k2=" + …`. Returns null when the
     * action carries no params (the caller keeps the plain route / record id).
     */
    private fun navigateParamsExpr(action: Action, ctx: CallCtx, site: String): String? {
        val params = action.params.orEmpty()
        if (params.isEmpty()) return null
        val parts = params.entries.joinToString(" + \"&\" + ") { (key, value) ->
            "${kotlinStringLiteral("$key=")} + android.net.Uri.encode(${resolveActionString(value, ctx, "$site.params.$key")})"
        }
        return "${kotlinStringLiteral("${action.route ?: ""}?")} + $parts"
    }

    /** Kotlin `String` expression (with defensive `?.toString()`) from a value. */
    private fun resolveActionString(raw: String, ctx: CallCtx, site: String): String =
        "(${resolveActionValue(raw, ctx, site)})?.toString() ?: \"\""

    /** Replaces `${result.<key>}` with access to the result map. */
    private fun expandResultTemplates(raw: String, resultVar: String?): String =
        expandTemplates(raw, resultVar, eventVar = null)

    /**
     * Replaces `${result.<key>}` and `${event.<key>}` with map accesses.
     * Both can coexist in one value: inside a nested call within
     * onEvent, `${result.x}` is the innermost result and `${event.x}` the
     * event that fired the chain.
     */
    private fun expandTemplates(raw: String, resultVar: String?, eventVar: String?): String {
        if (!raw.contains("\${")) return kotlinStringLiteral(raw)
        val regex = Regex("\\$\\{(result|event)\\.([A-Za-z0-9_]+)}")
        val pieces = mutableListOf<String>()
        var cursor = 0
        for (match in regex.findAll(raw)) {
            if (match.range.first > cursor) {
                pieces.add(kotlinStringLiteral(raw.substring(cursor, match.range.first)))
            }
            val scope = match.groupValues[1]
            val key = match.groupValues[2]
            if (scope == "result") {
                val variable = resultVar ?: "pluginResult"
                pieces.add("($variable.data[${
                    kotlinStringLiteral(key)
                }]?.toString() ?: \"\")")
            } else {
                // Event flows emit the flat map directly
                // (not an ActionResult): `event0["x"]`, not `event0.data["x"]`.
                val variable = eventVar ?: "event"
                pieces.add("($variable[${
                    kotlinStringLiteral(key)
                }]?.toString() ?: \"\")")
            }
            cursor = match.range.last + 1
        }
        if (cursor < raw.length) {
            pieces.add(kotlinStringLiteral(raw.substring(cursor)))
        }
        return "(" + pieces.joinToString(" + ") + ")"
    }

    /**
     * Emits a `call` action button: dispatches the plugin action and runs
     * onSuccess/onError (with `${result.x}` available). Requires the screen
     * haya declarado `actionScope` / `snackbarHostState` / `context`.
     */
    /** Resource key of the `confirm` message (mirror of ResourceGenerator), or null. */
    private fun confirmResName(screenName: String, action: Action): String? {
        if (action.confirm.isNullOrBlank()) return null
        val actionLabel = action.buttonLabel()
        return "screen_${CodegenUtils.snakeCase(screenName)}_action_${CodegenUtils.snakeCase(actionLabel)}_confirm"
    }

    /** Button text resource (mirror of ResourceGenerator: zero literals). */
    private fun actionResName(screenKey: String, action: Action): String =
        "screen_${screenKey}_action_${CodegenUtils.snakeCase(action.buttonLabel())}"

    /** Compose expression of the label: `stringResource(...)`, never a literal. */
    private fun actionLabelExpr(screenKey: String, action: Action): String =
        "stringResource(R.string.${actionResName(screenKey, action)})"

    /**
     * Confirmation dialog (T15): `confirm` stopped being decorative - the
     * button opens this AlertDialog and `onConfirm` (one or more Kotlin statements)
     * runs only on Accept. Cancel/dismiss executes nothing.
     */
    private fun emitConfirmDialog(
        funBuilder: FunSpec.Builder,
        indent: String,
        varName: String,
        confirmRes: String,
        titleExpr: String,
        onConfirm: String,
    ) {
        funBuilder.addStatement("${indent}if ($varName) {")
        funBuilder.addStatement("${indent}    %M(", alertDialogMember)
        funBuilder.addStatement("${indent}        onDismissRequest = { $varName = false },")
        funBuilder.addStatement("${indent}        title = { Text($titleExpr) },")
        funBuilder.addStatement("${indent}        text = { Text(stringResource(R.string.$confirmRes)) },")
        funBuilder.addStatement("${indent}        confirmButton = {")
        funBuilder.addStatement("${indent}            TextButton(modifier = Modifier.heightIn(min = 48.dp), onClick = { $varName = false; $onConfirm }) { Text(stringResource(R.string.common_ok)) }")
        funBuilder.addStatement("${indent}        },")
        funBuilder.addStatement("${indent}        dismissButton = {")
        funBuilder.addStatement("${indent}            TextButton(modifier = Modifier.heightIn(min = 48.dp), onClick = { $varName = false }) { Text(stringResource(R.string.common_cancel)) }")
        funBuilder.addStatement("${indent}        },")
        funBuilder.addStatement("${indent}    )")
        funBuilder.addStatement("${indent}}")
    }

    private fun emitCallButton(
        funBuilder: FunSpec.Builder,
        site: String,
        action: Action,
        screenKey: String,
        ctx: CallCtx,
        setStatement: (field: String, valueExpr: String) -> String,
        indent: String,
        enabledExpr: String? = null,
        confirmRes: String? = null,
        confirmVar: String = "confirmAction",
    ) {
        if (confirmRes != null) {
            // T15: the body lives ONCE in a lambda shared by the button
            // (which only opens the dialog) and the dialog's Accept.
            funBuilder.addStatement("${indent}var $confirmVar by remember { mutableStateOf(false) }")
            funBuilder.addStatement("${indent}val ${confirmVar}Body: () -> Unit = {")
            funBuilder.addStatement("${indent}    actionScope.launch {")
            resultSeq = 0
            emitPluginCall(funBuilder, site, action, ctx, "$indent        ", setStatement, resultPrefix = "pluginResult")
            funBuilder.addStatement("${indent}    }")
            funBuilder.addStatement("${indent}}")
            emitConfirmDialog(
                funBuilder, indent, confirmVar, confirmRes,
                actionLabelExpr(screenKey, action),
                "$confirmVar" + "Body()",
            )
            funBuilder.addStatement("${indent}Button(")
            funBuilder.addStatement("${indent}    colors = MagecDefaults.buttonColors(),")
            funBuilder.addStatement("${indent}    onClick = { $confirmVar = true },")
        } else {
            funBuilder.addStatement("${indent}Button(")
            funBuilder.addStatement("${indent}    colors = MagecDefaults.buttonColors(),")
            funBuilder.addStatement("${indent}    onClick = {")
            funBuilder.addStatement("${indent}        actionScope.launch {")
            resultSeq = 0
            emitPluginCall(funBuilder, site, action, ctx, "$indent            ", setStatement, resultPrefix = "pluginResult")
            funBuilder.addStatement("${indent}        }")
            funBuilder.addStatement("${indent}    },")
        }
        funBuilder.addStatement("${indent}    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),")
        if (enabledExpr != null) {
            funBuilder.addStatement("${indent}    enabled = $enabledExpr,")
        }
        funBuilder.addStatement("${indent}) {")
        val icon = action.icon
        if (icon != null) {
            funBuilder.addStatement("${indent}    Icon(${CodegenUtils.iconRef(icon)}, contentDescription = null, modifier = Modifier.size(18.dp))")
            funBuilder.addStatement("${indent}    Spacer(modifier = Modifier.width(8.dp))")
        }
        funBuilder.addStatement("${indent}    Text(%L)", actionLabelExpr(screenKey, action))
        funBuilder.addStatement("${indent}}")
    }


    /**
     * Declares the expansion state of the dropdowns (ENUM/RELATION) and the
     * password reveal state (PASSWORD) in the unconditional part of the
     * composable (M12b): inside
     * `if (currentStep == N)` a `remember` changes slot when the step changes
     * and violates the Compose contract.
     */
    private fun emitExpandedStateDeclarations(
        funBuilder: FunSpec.Builder,
        fieldNames: List<String>,
        entity: Entity?,
    ) {
        for (name in fieldNames) {
            val f = entity?.fields?.get(name) ?: continue
            if (f.type == FieldType.ENUM || f.type == FieldType.RELATION || f.type == FieldType.RELATION_LIST) {
                funBuilder.addStatement("var ${name}Expanded by remember { mutableStateOf(false) }")
            }
            if (f.type == FieldType.PASSWORD) {
                funBuilder.addStatement("var ${name}Revealed by remember { mutableStateOf(false) }")
            }
            if (f.type == FieldType.DATE || f.type == FieldType.TIME) {
                funBuilder.addStatement("var ${name}Picking by remember { mutableStateOf(false) }")
            }
            if (f.type == FieldType.LOCATION) {
                funBuilder.addStatement("var ${name}Text by remember { mutableStateOf(\"\") }")
            }
            if (f.type == FieldType.DATETIME) {
                funBuilder.addStatement("var ${name}DatePicking by remember { mutableStateOf(false) }")
                funBuilder.addStatement("var ${name}TimePicking by remember { mutableStateOf(false) }")
                funBuilder.addStatement("var ${name}PendingDate by remember { mutableStateOf<java.time.LocalDate?>(null) }")
            }
        }
    }

    /**
     * Declares state + launcher for every `requestPermission` button of the
     * screen in the **unconditional** part of the composable (M12): inside a
     * conditional `when`/`if`, the launcher registration changes slot when the
     * data loads (the first composition does not register it) and violates the
     * `rememberLauncherForActivityResult` contract.
     */
    private fun emitPermissionStateDeclarations(
        funBuilder: FunSpec.Builder,
        site: String,
        screen: Screen,
        ctx: CallCtx,
        setStatement: (field: String, valueExpr: String) -> String,
        indent: String,
    ) {
        var index = 0
        for (action in screen.actions) {
            if (action.type != ActionType.REQUEST_PERMISSION) continue
            val entry = KnownPermissions.resolve(action.permission)
            if (entry == null) {
                index++
                continue
            }
            val manifest = entry.manifest
            val grantedVar = "permissionGranted$index"
            val launcherVar = "permissionLauncher$index"
            val sdkGuard = if (manifest == "android.permission.POST_NOTIFICATIONS") {
                "android.os.Build.VERSION.SDK_INT < 33 || "
            } else {
                ""
            }
            funBuilder.addStatement(
                "${indent}val $grantedVar = %M { %M(${sdkGuard}%T.checkSelfPermission(context, %S) == %T.PERMISSION_GRANTED) }",
                rememberMember,
                mutableStateOfMember,
                contextCompatType,
                manifest,
                packageManagerType,
            )
            funBuilder.addStatement(
                "${indent}val $launcherVar = %M(contract = %T.RequestPermission()) { granted: Boolean ->",
                rememberLauncherMember,
                activityResultContractsType,
            )
            funBuilder.addStatement("$indent    $grantedVar.value = granted")
            funBuilder.addStatement("$indent    if (granted) {")
            emitPermissionBranch(
                funBuilder = funBuilder,
                site = "$site action '${action.label ?: manifest}' onSuccess",
                branch = action.onSuccess,
                ctx = ctx,
                setStatement = setStatement,
                indent = "$indent        ",
                nullFallback = null,
            )
            funBuilder.addStatement("$indent    } else {")
            emitPermissionBranch(
                funBuilder = funBuilder,
                site = "$site action '${action.label ?: manifest}' onError",
                branch = action.onError,
                ctx = ctx,
                setStatement = setStatement,
                indent = "$indent        ",
                nullFallback = "snackbarHostState.showSnackbar(${kotlinStringLiteral("Permission denied: ${entry.humanName}")})",
            )
            funBuilder.addStatement("$indent    }")
            funBuilder.addStatement("$indent}")
            index++
        }
    }

    /**
     * `requestPermission` button (F5): real system dialog with granted
     * (`onSuccess`) and denied (`onError`) branches.
     *
     * - Initial state via `checkSelfPermission` (an already-granted permission
     *   is not requested again: the tap runs `onSuccess` directly).
     * - `POST_NOTIFICATIONS` does not exist before API 33: there it is treated
     *   as granted (the system has no dialog to show).
     * - `onError` absent: denial is reported via snackbar. Explicit
     *   `onError: []` silences it (same rule as `call`).
     * - Everything uses fully qualified names (no new imports).
     */
    private fun emitPermissionButton(
        funBuilder: FunSpec.Builder,
        site: String,
        action: Action,
        screenKey: String,
        ctx: CallCtx,
        setStatement: (field: String, valueExpr: String) -> String,
        indent: String,
        index: Int,
        enabledExpr: String? = null,
        confirmRes: String? = null,
        confirmVar: String = "confirmPerm",
    ) {
        // Validated at build; if something unresolvable arrived, honest button
        // instead of code that does not compile.
        val entry = KnownPermissions.resolve(action.permission)
        if (entry == null) {
            funBuilder.addStatement(
                "${indent}%M(%L, color = %T.colorScheme.error)",
                textMember,
                kotlinStringLiteral("Unknown permission '${action.permission}'"),
                materialThemeType,
            )
            return
        }
        val manifest = entry.manifest
        val grantedVar = "permissionGranted$index"
        val launcherVar = "permissionLauncher$index"
        if (confirmRes != null) {
            // T15: single body in a lambda shared by the button and the
            // Accept of the confirmation dialog.
            funBuilder.addStatement("${indent}var $confirmVar by remember { mutableStateOf(false) }")
            funBuilder.addStatement("${indent}val ${confirmVar}Body: () -> Unit = {")
            funBuilder.addStatement("${indent}    if ($grantedVar.value) {")
            emitPermissionBranch(
                funBuilder = funBuilder,
                site = "$site.onSuccess",
                branch = action.onSuccess,
                ctx = ctx,
                setStatement = setStatement,
                indent = "$indent        ",
                nullFallback = null,
            )
            funBuilder.addStatement("${indent}    } else {")
            funBuilder.addStatement("${indent}        $launcherVar.launch(\"$manifest\")")
            funBuilder.addStatement("${indent}    }")
            funBuilder.addStatement("${indent}}")
            emitConfirmDialog(
                funBuilder, indent, confirmVar, confirmRes,
                actionLabelExpr(screenKey, action),
                "$confirmVar" + "Body()",
            )
            funBuilder.addStatement("${indent}Button(")
            funBuilder.addStatement("${indent}    colors = MagecDefaults.buttonColors(),")
            funBuilder.addStatement("${indent}    onClick = { $confirmVar = true },")
        } else {
        funBuilder.addStatement("${indent}Button(")
        funBuilder.addStatement("${indent}    colors = MagecDefaults.buttonColors(),")
        funBuilder.addStatement("${indent}    onClick = {")
        funBuilder.addStatement("${indent}        if ($grantedVar.value) {")
        emitPermissionBranch(
            funBuilder = funBuilder,
            site = "$site.onSuccess",
            branch = action.onSuccess,
            ctx = ctx,
            setStatement = setStatement,
            indent = "${indent}            ",
            nullFallback = null,
        )
        funBuilder.addStatement("${indent}        } else {")
        funBuilder.addStatement("${indent}            $launcherVar.launch(\"$manifest\")")
        funBuilder.addStatement("${indent}        }")
        funBuilder.addStatement("${indent}    },")
        }
        funBuilder.addStatement("${indent}    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),")
        if (enabledExpr != null) {
            funBuilder.addStatement("${indent}    enabled = $enabledExpr,")
        }
        funBuilder.addStatement("${indent}) {")
        val icon = action.icon
        if (icon != null) {
            funBuilder.addStatement("${indent}    Icon(${CodegenUtils.iconRef(icon)}, contentDescription = null, modifier = Modifier.size(18.dp))")
            funBuilder.addStatement("${indent}    Spacer(modifier = Modifier.width(8.dp))")
        }
        funBuilder.addStatement("${indent}    Text(%L)", actionLabelExpr(screenKey, action))
        funBuilder.addStatement("${indent}}")
    }

    /**
     * A granted/denied branch: each chained action in its own
     * `actionScope.launch` (chains with `call` or snackbar are suspend).
     *
     * Honest distinction between `null` and an empty list:
     * - `branch == null` (key absent) → runs [nullFallback] if any (for
     *   example the denial snackbar), otherwise nothing.
     * - empty `branch` (`onError: []`) → deliberate silence.
     */
    private fun emitPermissionBranch(
        funBuilder: FunSpec.Builder,
        site: String,
        branch: List<Action>?,
        ctx: CallCtx,
        setStatement: (field: String, valueExpr: String) -> String,
        indent: String,
        nullFallback: String?,
    ) {
        if (branch == null) {
            if (nullFallback != null) {
                funBuilder.addStatement("${indent}actionScope.launch {")
                funBuilder.addStatement("$indent    $nullFallback")
                funBuilder.addStatement("${indent}}")
            }
            return
        }
        for (chained in branch) {
            funBuilder.addStatement("${indent}actionScope.launch {")
            resultSeq = 0
            emitChainAction(funBuilder, site, chained, ctx, "$indent    ", setStatement)
            funBuilder.addStatement("${indent}}")
        }
    }

    /** Body of a plugin action dispatch with its chains. */
    private fun emitPluginCall(
        funBuilder: FunSpec.Builder,
        site: String,
        action: Action,
        ctx: CallCtx,
        indent: String,
        setStatement: (field: String, valueExpr: String) -> String,
        /** Prefix of the result variables (avoids clashes between chains). */
        resultPrefix: String = "pluginResult",
    ) {
        val pluginId = action.plugin ?: return
        val actionId = action.action ?: return
        val params = action.params.orEmpty().entries.joinToString(", ") { (key, value) ->
            "${kotlinStringLiteral(key)} to ${resolveActionValue(value, ctx, "$site params.$key")}"
        }
        val resultVar = "$resultPrefix${resultSeq++}"
        funBuilder.addStatement(
            "${indent}val $resultVar = %T.getKoin().get<%T>()",
            koinType,
            pluginRegistryType,
        )
        funBuilder.addStatement(
            "${indent}    .dispatchAction(${kotlinStringLiteral("$pluginId.$actionId")}, com.magec.runtime.plugin.ActionInput(mapOf($params)))"
        )
        funBuilder.addStatement("${indent}when ($resultVar) {")
        funBuilder.addStatement("${indent}    is %T.Success -> {", actionResultType)
        val chainCtx = ctx.copy(resultVar = resultVar)
        for (chainAction in action.onSuccess.orEmpty()) {
            emitChainAction(funBuilder, "$site.onSuccess", chainAction, chainCtx, "$indent        ", setStatement, resultPrefix)
        }
        funBuilder.addStatement("${indent}    }")
        funBuilder.addStatement("${indent}    is %T.Error -> {", actionResultType)
        // `onError` absent (null) → default snackbar; explicit `onError: []`
        // → deliberate silence (a transient polling failure must not spam).
        val errorChain = action.onError
        if (errorChain == null) {
            funBuilder.addStatement("${indent}        snackbarHostState.showSnackbar($resultVar.message)")
        } else {
            for (chainAction in errorChain) {
                emitChainAction(funBuilder, "$site.onError", chainAction, chainCtx, "$indent        ", setStatement, resultPrefix)
            }
        }
        funBuilder.addStatement("${indent}    }")
        funBuilder.addStatement("${indent}}")
    }

    /**
     * `events:` subscriptions (F3): collects the plugin flow while the
     * screen is in composition and runs `onEvent` with `${event.x}`.
     * Requires `snackbarHostState` (already declared by [screenNeedsActionRuntime]).
     */
    private fun emitEventSubscriptions(
        funBuilder: FunSpec.Builder,
        site: String,
        screen: Screen,
        ctx: CallCtx,
        setStatement: (field: String, valueExpr: String) -> String,
        indent: String,
    ) {
        screen.events.forEachIndexed { index, subscription ->
            val pluginId = subscription.plugin?.trim().orEmpty()
            val eventId = subscription.event?.trim().orEmpty()
            val throttle = subscription.throttleMs?.trim()?.toLongOrNull() ?: 0L
            val eventVar = "event$index"
            val registryVar = "eventRegistry$index"
            val flowVar = "eventFlow$index"
            funBuilder.addStatement("${indent}LaunchedEffect(Unit) {")
            funBuilder.addStatement("${indent}    val $registryVar = %T.getKoin().get<%T>()", koinType, pluginRegistryType)
            funBuilder.addStatement("${indent}    val $flowVar = $registryVar.getEvent(${kotlinStringLiteral("$pluginId.$eventId")})")
            funBuilder.addStatement("${indent}    if ($flowVar == null) {")
            funBuilder.addStatement("${indent}        snackbarHostState.showSnackbar(context.getString(R.string.error_event_unavailable, ${kotlinStringLiteral("$pluginId.$eventId")}))")
            funBuilder.addStatement("${indent}    } else {")
            val collected = if (throttle > 0) "$flowVar.sample(${throttle}L)" else flowVar
            funBuilder.addStatement("${indent}        $collected.collect { $eventVar ->")
            val eventCtx = ctx.copy(resultVar = null, eventVar = eventVar)
            resultSeq = 0
            for (chainAction in subscription.onEvent) {
                emitChainAction(
                    funBuilder, "$site.events[$index].onEvent", chainAction, eventCtx,
                    "$indent            ", setStatement, resultPrefix = "event${index}Result",
                )
            }
            funBuilder.addStatement("${indent}        }")
            funBuilder.addStatement("${indent}    }")
            funBuilder.addStatement("${indent}}")
        }
    }

    /** True when the screen (buttons, chains or events) opens a modal dialog. */
    private fun screenHasDialogActions(screen: Screen): Boolean {
        fun has(actions: List<Action>?): Boolean = actions.orEmpty().any { a ->
            a.type == ActionType.SHOW_DIALOG ||
                has(a.onSuccess) || has(a.onError) || has(a.thenActions) || has(a.elseActions)
        }
        return has(screen.actions) || screen.events.any { has(it.onEvent) }
    }

    /**
     * Dialog state + host. Emitted once per action-runtime screen: `showDialog`
     * actions set the state, and the `AlertDialog` re-renders on recomposition.
     * Fully qualified Material 3 names (no new imports).
     */
    private fun emitDialogStateAndHost(funBuilder: FunSpec.Builder, indent: String) {
        funBuilder.addStatement("${indent}var dialogTitle by remember { mutableStateOf<String?>(null) }")
        funBuilder.addStatement("${indent}var dialogMessage by remember { mutableStateOf<String?>(null) }")
        funBuilder.addStatement("${indent}val dialogMsg = dialogMessage")
        funBuilder.addStatement("${indent}if (dialogMsg != null) {")
        funBuilder.addStatement("${indent}    %M(", alertDialogMember)
        funBuilder.addStatement("${indent}        onDismissRequest = { dialogMessage = null },")
        funBuilder.addStatement("${indent}        confirmButton = {")
        funBuilder.addStatement("${indent}            %M(onClick = { dialogMessage = null }) {", textButtonMember)
        funBuilder.addStatement("${indent}                Text(stringResource(R.string.common_ok))")
        funBuilder.addStatement("${indent}            }")
        funBuilder.addStatement("${indent}        },")
        funBuilder.addStatement("${indent}        title = { Text(dialogTitle ?: \"\") },")
        funBuilder.addStatement("${indent}        text = { Text(dialogMsg) },")
        funBuilder.addStatement("${indent}    )")
        funBuilder.addStatement("${indent}}")
    }

    /** Assigns the dialog state from a `showDialog` action (button or chain). */
    private fun emitDialogOpen(
        funBuilder: FunSpec.Builder,
        site: String,
        action: Action,
        ctx: CallCtx,
        indent: String,
    ) {
        val message = resolveActionString(action.message ?: "", ctx, "$site.message")
        val title = action.title?.let { resolveActionString(it, ctx, "$site.title") }
            ?: kotlinStringLiteral("")
        funBuilder.addStatement("${indent}dialogTitle = $title")
        funBuilder.addStatement("${indent}dialogMessage = $message")
    }

    /** `showDialog` button (detail/form/wizard actions). */
    private fun emitDialogButton(
        funBuilder: FunSpec.Builder,
        site: String,
        action: Action,
        screenKey: String,
        ctx: CallCtx,
        indent: String,
        enabledExpr: String? = null,
    ) {
        funBuilder.addStatement("${indent}OutlinedButton(")
        funBuilder.addStatement("${indent}    onClick = {")
        emitDialogOpen(funBuilder, site, action, ctx, "$indent        ")
        funBuilder.addStatement("${indent}    },")
        funBuilder.addStatement("${indent}    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),")
        if (enabledExpr != null) {
            funBuilder.addStatement("${indent}    enabled = $enabledExpr,")
        }
        funBuilder.addStatement("${indent}) {")
        val icon = action.icon
        if (icon != null) {
            funBuilder.addStatement("${indent}    Icon(${CodegenUtils.iconRef(icon)}, contentDescription = null, modifier = Modifier.size(18.dp))")
            funBuilder.addStatement("${indent}    Spacer(modifier = Modifier.width(8.dp))")
        }
        funBuilder.addStatement("${indent}    Text(%L)", actionLabelExpr(screenKey, action))
        funBuilder.addStatement("${indent}}")
    }

    /** (plugin-route, field) pairs from `navigate` actions that expect a result. */
    private fun screenResultObservers(spec: AppSpec, screen: Screen): List<Pair<String, String>> {
        val out = LinkedHashMap<String, String>()
        fun walk(actions: List<Action>?) {
            actions.orEmpty().forEach { a ->
                if (a.type == ActionType.NAVIGATE && a.resultField != null) {
                    val target = a.route?.let { spec.screens[it] }
                    if (target != null && target.type == ScreenType.PLUGIN) {
                        val key = "${target.plugin}/${target.screen}"
                        out[key] = a.resultField!!
                    }
                }
                walk(a.onSuccess)
                walk(a.onError)
                walk(a.thenActions)
                walk(a.elseActions)
            }
        }
        walk(screen.actions)
        screen.events.forEach { walk(it.onEvent) }
        return out.entries.map { it.key to it.value }
    }

    /**
     * Observes [com.magec.runtime.plugin.PluginResults] for every plugin screen
     * a `navigate` action expects a result from, storing the value in the field
     * and consuming it. The plugin screen writes under its canonical route
     * (`<pluginId>/<screenId>`), e.g. `camera/capture`.
     */
    private fun emitResultObservers(
        funBuilder: FunSpec.Builder,
        spec: AppSpec,
        screen: Screen,
        setStatement: (field: String, valueExpr: String) -> String,
    ) {
        for ((key, field) in screenResultObservers(spec, screen)) {
            funBuilder.addStatement("LaunchedEffect(${kotlinStringLiteral("magec_result_$key")}) {")
            funBuilder.addStatement("    %T.flow.collect { results ->", pluginResultsType)
            funBuilder.addStatement("        results[${kotlinStringLiteral(key)}]?.let { value ->")
            funBuilder.addStatement("            ${setStatement(field, "value")}")
            funBuilder.addStatement("            %T.clear(%L)", pluginResultsType, kotlinStringLiteral(key))
            funBuilder.addStatement("        }")
            funBuilder.addStatement("    }")
            funBuilder.addStatement("}")
        }
    }

    /** True when the screen (buttons) opens a choose dialog. */
    private fun screenHasChooseActions(screen: Screen): Boolean =
        screen.actions.orEmpty().any { it.type == ActionType.SHOW_CHOOSE }

    /**
     * `showChoose` button: a self-contained `AlertDialog` with two buttons,
     * each running its branch in `actionScope`. The dialog state is local to
     * the composable (`remember`), so several choose actions can coexist.
     */
    private fun emitChooseButton(
        funBuilder: FunSpec.Builder,
        site: String,
        action: Action,
        screenKey: String,
        ctx: CallCtx,
        setStatement: (field: String, valueExpr: String) -> String,
        indent: String,
        index: Int,
        enabledExpr: String? = null,
    ) {
        val options = action.options.orEmpty()
        val varName = "showChoose$index"
        val titleExpr = action.title?.let { resolveActionString(it, ctx, "$site.title") } ?: kotlinStringLiteral("")
        val messageExpr = resolveActionString(action.message ?: "", ctx, "$site.message")
        val optionExpr = { i: Int ->
            options.getOrNull(i)?.let { resolveActionString(it, ctx, "$site.options[$i]") } ?: kotlinStringLiteral("")
        }
        funBuilder.addStatement("${indent}var $varName by remember { mutableStateOf(false) }")
        funBuilder.addStatement("${indent}if ($varName) {")
        funBuilder.addStatement("${indent}    %M(", alertDialogMember)
        // `cancelable: false` blocks outside-tap/Back dismissal (the branches
        // still close the dialog); default keeps it dismissable.
        if (action.cancelable == false) {
            funBuilder.addStatement("${indent}        onDismissRequest = { /* not cancelable */ },")
        } else {
            funBuilder.addStatement("${indent}        onDismissRequest = { $varName = false },")
        }
        funBuilder.addStatement("${indent}        title = { Text($titleExpr) },")
        funBuilder.addStatement("${indent}        text = { Text($messageExpr) },")
        for ((branchIndex, branch) in listOf(action.thenActions, action.elseActions).withIndex()) {
            val slot = if (branchIndex == 0) "confirmButton" else "dismissButton"
            funBuilder.addStatement("${indent}        $slot = {")
            funBuilder.addStatement("${indent}            %M(onClick = {", textButtonMember)
            funBuilder.addStatement("${indent}                $varName = false")
            funBuilder.addStatement("${indent}                actionScope.launch {")
            for (chained in branch.orEmpty()) {
                emitChainAction(funBuilder, "$site.${if (branchIndex == 0) "then" else "else"}", chained, ctx, "$indent                    ", setStatement)
            }
            funBuilder.addStatement("${indent}                }")
            funBuilder.addStatement("${indent}            }) { Text(${optionExpr(branchIndex)}) }")
            funBuilder.addStatement("${indent}        },")
        }
        funBuilder.addStatement("${indent}    )")
        funBuilder.addStatement("${indent}}")
        funBuilder.addStatement("${indent}OutlinedButton(")
        funBuilder.addStatement("${indent}    onClick = { $varName = true },")
        funBuilder.addStatement("${indent}    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),")
        if (enabledExpr != null) {
            funBuilder.addStatement("${indent}    enabled = $enabledExpr,")
        }
        funBuilder.addStatement("${indent}) {")
        val icon = action.icon
        if (icon != null) {
            funBuilder.addStatement("${indent}    Icon(${CodegenUtils.iconRef(icon)}, contentDescription = null, modifier = Modifier.size(18.dp))")
            funBuilder.addStatement("${indent}    Spacer(modifier = Modifier.width(8.dp))")
        }
        funBuilder.addStatement("${indent}    Text(%L)", actionLabelExpr(screenKey, action))
        funBuilder.addStatement("${indent}}")
    }

    /** Action inside onSuccess/onError (one level; validated in SemanticValidator). */
    /**
     * `onSave`/`onDelete` chains (T11): emitted inside the
     * success LaunchedEffect, BEFORE the back, so the `call`s
     * finish dispatching while the screen lives. `save`/`back`/`delete`
     * are skipped (the flow already runs them); `set` is banned by the
     * validador.
     */
    private fun emitPostCommitChain(
        funBuilder: FunSpec.Builder,
        site: String,
        list: List<Action>,
        ctx: CallCtx,
    ) {
        var idx = 0
        var emitted = false
        for (action in list) {
            if (action.type == ActionType.CALL) {
                if (emitted) funBuilder.addStatement("")
                resultSeq = 0
                emitChainAction(
                    funBuilder = funBuilder,
                    site = "$site[$idx]",
                    action = action,
                    ctx = ctx,
                    indent = "            ",
                    setStatement = { _, _ -> error("$site: set is rejected by validation") },
                    resultPrefix = "postSaveResult",
                )
                emitted = true
            }
            idx++
        }
    }

    private fun emitChainAction(
        funBuilder: FunSpec.Builder,
        site: String,
        action: Action,
        ctx: CallCtx,
        indent: String,
        setStatement: (field: String, valueExpr: String) -> String,
        resultPrefix: String = "pluginResult",
    ) {
        when (action.type) {
            ActionType.CALL -> emitPluginCall(funBuilder, site, action, ctx, indent, setStatement, resultPrefix)
            ActionType.SET -> {
                val field = action.field ?: return
                val value = action.value ?: ""
                funBuilder.addStatement("$indent${setStatement(field, resolveActionValue(value, ctx, "$site.value"))}")
            }
            ActionType.NAVIGATE -> {
                val navExpr = navigateParamsExpr(action, ctx, site)
                    ?: kotlinStringLiteral(action.route ?: "")
                funBuilder.addStatement("${indent}onNavigate($navExpr)")
            }
            ActionType.BACK -> funBuilder.addStatement("${indent}onNavigate(\"back\")")
            ActionType.OPEN_URL -> {
                val url = resolveActionString(action.url ?: "", ctx, "$site.url")
                funBuilder.addStatement(
                    "${indent}context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse($url)))"
                )
            }
            ActionType.SHARE -> {
                val data = resolveActionString(action.data ?: "", ctx, "$site.data")
                funBuilder.addStatement("${indent}run {")
                funBuilder.addStatement("${indent}    val sendIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {")
                funBuilder.addStatement("${indent}        type = \"text/plain\"")
                funBuilder.addStatement("${indent}        putExtra(android.content.Intent.EXTRA_TEXT, $data)")
                funBuilder.addStatement("${indent}    }")
                funBuilder.addStatement("${indent}    context.startActivity(android.content.Intent.createChooser(sendIntent, null))")
                funBuilder.addStatement("${indent}}")
            }
            ActionType.SHOW_SNACKBAR -> {
                val message = resolveActionString(action.message ?: "", ctx, "$site.message")
                funBuilder.addStatement("${indent}snackbarHostState.showSnackbar($message)")
            }
            ActionType.SHOW_DIALOG -> {
                emitDialogOpen(funBuilder, site, action, ctx, indent)
            }
            ActionType.IF -> {
                val op = action.op?.trim().orEmpty()
                val left = resolveActionValue(action.left ?: "", ctx, "$site.left")
                val right = action.right?.let { resolveActionValue(it, ctx, "$site.right") } ?: "null"
                funBuilder.addStatement(
                    "${indent}if (%T.compare($left, ${kotlinStringLiteral(op)}, $right)) {",
                    ClassName("com.magec.runtime.data", "ConditionEval"),
                )
                for (branch in action.thenActions.orEmpty()) {
                    emitChainAction(funBuilder, "$site.then", branch, ctx, "$indent    ", setStatement, resultPrefix)
                }
                funBuilder.addStatement("${indent}} else {")
                for (branch in action.elseActions.orEmpty()) {
                    emitChainAction(funBuilder, "$site.else", branch, ctx, "$indent    ", setStatement, resultPrefix)
                }
                funBuilder.addStatement("${indent}}")
            }
            else -> Unit
        }
    }

    /**
     * Embedded plugin component (F4) inside a form or detail.
     *
     * Looks up `"plugin/component"` in the registry; if missing (it should not:
     * validated at build) it shows an honest error instead of breaking the
     * screen. Static props come from the YAML; `"selected"` is
     * overwritten with the field's live value to avoid desync when
     * editing an existing record. The `select` event writes into the field
     * given by the `field` prop (also validated at build).
     */
    private fun emitComponent(
        funBuilder: FunSpec.Builder,
        site: String,
        component: com.magec.dsl.model.ComponentRef,
        index: Int,
        setStatement: (field: String, valueExpr: String) -> String,
        liveValue: (field: String) -> String,
        indent: String,
    ) {
        val pluginId = component.plugin?.trim().orEmpty()
        val componentId = component.component?.trim().orEmpty()
        val fullId = "$pluginId/$componentId"
        val field = component.props["field"]?.trim().orEmpty()
        val componentVar = "component$index"
        funBuilder.addStatement("${indent}val $componentVar = %T.getKoin().get<%T>().getComponent(%L)", koinType, pluginRegistryType, kotlinStringLiteral(fullId))
        funBuilder.addStatement("${indent}if ($componentVar == null) {")
        funBuilder.addStatement("${indent}    Text(stringResource(R.string.error_component_unavailable, ${kotlinStringLiteral("$fullId")}), color = MaterialTheme.colorScheme.error)")
        funBuilder.addStatement("${indent}} else {")
        if (field.isEmpty()) {
            funBuilder.addStatement("${indent}    Text(stringResource(R.string.error_component_needs_field, ${kotlinStringLiteral("$fullId")}), color = MaterialTheme.colorScheme.error)")
        } else {
            val staticProps = component.props.entries.joinToString(", ") { (key, value) ->
                "${kotlinStringLiteral(key)} to ${kotlinStringLiteral(value)}"
            }
            val selectedExpr = "${kotlinStringLiteral("selected")} to ${liveValue(field)}"
            val propsExpr = if (staticProps.isEmpty()) "mapOf($selectedExpr)" else "(mapOf($staticProps) + ($selectedExpr))"
            funBuilder.addStatement("${indent}    $componentVar.render(props = $propsExpr, onEvent = { event, value ->")
            funBuilder.addStatement("${indent}        if (event == \"select\") {")
            funBuilder.addStatement("${indent}            ${setStatement(field, "value")}")
            funBuilder.addStatement("${indent}        }")
            funBuilder.addStatement("${indent}    })")
        }
        funBuilder.addStatement("${indent}}")
    }

    /**
     * Conversion of `text: String` to the field type, with fallback to the current
     * value ([fallbackExpr]) when parsing fails (non-nullable fields).
     */
    private fun fieldFromStringExpr(fieldName: String, field: Field, fallbackExpr: String): String {
        val nullable = CodegenUtils.isNullable(field)
        fun withFallback(parse: String, nullableValue: Boolean = nullable): String =
            if (nullableValue) parse else "$parse ?: $fallbackExpr"
        return when (field.type) {
            FieldType.TEXT, FieldType.LONG_TEXT, FieldType.EMAIL, FieldType.PHONE,
            FieldType.URL, FieldType.ENUM, FieldType.IMAGE, FieldType.FILE,
            FieldType.JSON, FieldType.PASSWORD, FieldType.RELATION ->
                if (nullable) "text.ifBlank { null }" else "text"
            FieldType.INT -> withFallback("text.toIntOrNull()")
            FieldType.DECIMAL -> withFallback("text.toDoubleOrNull()")
            FieldType.CURRENCY -> withFallback("text.toLongOrNull()")
            FieldType.BOOLEAN -> withFallback(
                "when (text.trim().lowercase()) { \"true\" -> true; \"false\" -> false; else -> null }"
            )
            FieldType.DATE -> withFallback("runCatching { java.time.LocalDate.parse(text) }.getOrNull()")
            FieldType.DATETIME -> withFallback("runCatching { java.time.Instant.parse(text) }.getOrNull()")
            FieldType.TIME -> withFallback("runCatching { java.time.LocalTime.parse(text) }.getOrNull()")
            FieldType.RELATION_LIST -> "text.split(\",\").map { it.trim() }.filter { it.isNotEmpty() }"
            FieldType.LOCATION ->
                if (nullable) {
                    "(text.split(\",\").let { p -> p.getOrNull(0)?.trim()?.toDoubleOrNull()?.let { lat -> " +
                        "p.getOrNull(1)?.trim()?.toDoubleOrNull()?.let { lng -> com.magec.runtime.model.Location(lat, lng) } } })"
                } else {
                    "(text.split(\",\").let { p -> p.getOrNull(0)?.trim()?.toDoubleOrNull()?.let { lat -> " +
                        "p.getOrNull(1)?.trim()?.toDoubleOrNull()?.let { lng -> com.magec.runtime.model.Location(lat, lng) } } }) ?: $fallbackExpr"
                }
        }
    }

}
