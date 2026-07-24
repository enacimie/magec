package com.simploid.codegen.app

import com.simploid.codegen.core.BaseGenerator
import com.simploid.codegen.core.CodegenUtils
import com.simploid.codegen.core.CodegenUtils.addAppImports
import com.simploid.codegen.core.CodegenUtils.addNavImports
import com.simploid.dsl.model.AppSpec
import com.simploid.dsl.model.Backend
import com.simploid.dsl.model.NavigationType
import com.simploid.dsl.model.ScreenType
import com.squareup.kotlinpoet.AnnotationSpec
import com.squareup.kotlinpoet.ClassName
import com.squareup.kotlinpoet.FileSpec
import com.squareup.kotlinpoet.FunSpec
import com.squareup.kotlinpoet.KModifier
import com.squareup.kotlinpoet.ParameterizedTypeName.Companion.parameterizedBy
import com.squareup.kotlinpoet.PropertySpec
import com.squareup.kotlinpoet.TypeSpec
import com.squareup.kotlinpoet.UNIT
import java.nio.file.Path

class AppGenerator : BaseGenerator() {

    override fun generate(spec: AppSpec, outputDir: Path): List<Path> {
        val generated = mutableListOf<Path>()
        generated.addAll(generateAppClass(spec, outputDir))
        generated.addAll(generateMainActivity(spec, outputDir))
        generated.addAll(generateNavGraph(spec, outputDir))
        generated.addAll(generateDiModules(spec, outputDir))
        generated.addAll(generateTheme(spec, outputDir))
        return generated
    }

    private fun generateAppClass(spec: AppSpec, outputDir: Path): List<Path> {
        val pkg = packageName(spec)
        val diPkg = diPackage(spec)

        val classBuilder = TypeSpec.classBuilder("SimploidApp")
            .superclass(ClassName("android.app", "Application"))

        val onCreateFun = FunSpec.builder("onCreate")
            .addModifiers(KModifier.OVERRIDE)
            .addStatement("super.onCreate()")
            .addStatement("startKoin {")
            .addStatement("    androidContext(this@SimploidApp)")
            .addStatement("    modules(")
            .addStatement("        ${diPkg}.databaseModule,")
            .addStatement("        ${diPkg}.repositoryModule,")
            .addStatement("        ${diPkg}.screenModule,")
            .addStatement("        ${diPkg}.runtimeModule,")

        if (spec.data?.backend == Backend.REST) {
            onCreateFun.addStatement("        ${diPkg}.networkModule,")
        }
        if (spec.auth != null) {
            onCreateFun.addStatement("        ${diPkg}.authModule,")
        }
        if (spec.settings.isNotEmpty()) {
            onCreateFun.addStatement("        ${diPkg}.settingsModule,")
        }

        onCreateFun.addStatement("    )")
            .addStatement("}")
            .addStatement("initializePlugins()")

        classBuilder.addFunction(onCreateFun.build())

        val initPluginsFun = FunSpec.builder("initializePlugins")
            .addModifiers(KModifier.PRIVATE)
        if (spec.plugins.isNotEmpty()) {
            initPluginsFun.addStatement("val registry = org.koin.java.KoinJavaComponent.getKoin().get<com.simploid.runtime.plugin.PluginRegistry>()")
            for (plugin in spec.plugins) {
                initPluginsFun.addStatement("registry.register(%S, %S)", plugin.id, plugin.version)
            }
        } else {
            initPluginsFun.addStatement("// No plugins configured")
        }
        classBuilder.addFunction(initPluginsFun.build())

        val file = CodegenUtils.buildFileSpec(pkg, "SimploidApp") {
            addAppImports()
            addType(classBuilder.build())
        }
        file.writeTo(outputDir)
        return listOf(outputPath(outputDir, pkg, "SimploidApp.kt"))
    }

    private fun generateMainActivity(spec: AppSpec, outputDir: Path): List<Path> {
        val pkg = packageName(spec)
        val navPkg = navPackage(spec)
        val themePkg = themePackage(spec)

        val classBuilder = TypeSpec.classBuilder("MainActivity")
            .superclass(ClassName("androidx.activity", "ComponentActivity"))

        val onCreateFun = FunSpec.builder("onCreate")
            .addModifiers(KModifier.OVERRIDE)
            .addParameter("savedInstanceState", ClassName("android.os", "Bundle").copy(nullable = true))
            .addStatement("super.onCreate(savedInstanceState)")
            .addStatement("enableEdgeToEdge()")
            .addStatement("setContent {")
            .addStatement("    ${themePkg}.SimploidTheme {")
            .addStatement("        ${navPkg}.SimploidNavGraph()")
            .addStatement("    }")
            .addStatement("}")

        classBuilder.addFunction(onCreateFun.build())

        val file = CodegenUtils.buildFileSpec(pkg, "MainActivity") {
            addAppImports()
            addType(classBuilder.build())
        }
        file.writeTo(outputDir)
        return listOf(outputPath(outputDir, pkg, "MainActivity.kt"))
    }

    private fun generateNavGraph(spec: AppSpec, outputDir: Path): List<Path> {
        val pkg = navPackage(spec)
        val screenPkg = screenPackage(spec)
        val nav = spec.navigation

        val funBuilder = FunSpec.builder("SimploidNavGraph")
            .addAnnotation(AnnotationSpec.builder(ClassName("androidx.compose.runtime", "Composable")).build())

        funBuilder.addStatement("val navController = rememberNavController()")

        if (nav != null && nav.type == NavigationType.BOTTOM_TABS) {
            funBuilder.addStatement("val navBackStackEntry by navController.currentBackStackEntryAsState()")
            funBuilder.addStatement("val currentRoute = navBackStackEntry?.destination?.route")
            funBuilder.addStatement("Scaffold(")
            funBuilder.addStatement("    bottomBar = {")
            funBuilder.addStatement("        NavigationBar {")
            for (tab in nav.tabs) {
                funBuilder.addStatement("            NavigationBarItem(")
                funBuilder.addStatement("                selected = currentRoute == %S,", tab.route)
                funBuilder.addStatement("                onClick = {")
                funBuilder.addStatement("                    navController.navigate(%S) {", tab.route)
                funBuilder.addStatement("                        popUpTo(navController.graph.startDestinationId) { saveState = true }")
                funBuilder.addStatement("                        launchSingleTop = true")
                funBuilder.addStatement("                        restoreState = true")
                funBuilder.addStatement("                    }")
                funBuilder.addStatement("                },")
                funBuilder.addStatement("                icon = { Icon(imageVector = Icons.Default.Home, contentDescription = %S) },", tab.label)
                funBuilder.addStatement("                label = { Text(%S) },", tab.label)
                funBuilder.addStatement("            )")
            }
            funBuilder.addStatement("        }")
            funBuilder.addStatement("    }")
            funBuilder.addStatement(") { padding ->")
            funBuilder.addStatement("    NavHost(")
            funBuilder.addStatement("        navController = navController,")
            funBuilder.addStatement("        startDestination = %S,", nav.start)
            funBuilder.addStatement("        modifier = Modifier.padding(padding),")
            funBuilder.addStatement("    ) {")
        } else {
            funBuilder.addStatement("NavHost(")
            funBuilder.addStatement("    navController = navController,")
            funBuilder.addStatement("    startDestination = %S,", nav?.start ?: spec.screens.keys.firstOrNull() ?: "Home")
            funBuilder.addStatement(") {")
        }

        for ((screenName, screen) in spec.screens) {
            val composableName = CodegenUtils.screenClassName(screenName)
            val viewModelName = CodegenUtils.viewModelClassName(screenName)
            funBuilder.addStatement("        composable(%S) {", screenName)
            funBuilder.addStatement("            val viewModel: $screenPkg.$viewModelName = koinViewModel()")
            funBuilder.addStatement("            $screenPkg.$composableName(")
            funBuilder.addStatement("                viewModel = viewModel,")
            funBuilder.addStatement("                onNavigate = { route -> navController.navigate(route) },")
            funBuilder.addStatement("            )")
            funBuilder.addStatement("        }")
        }

        if (nav != null) {
            for ((routeName, route) in nav.routes) {
                if (route.params.isNotEmpty()) {
                    val routePattern = "$routeName/{${route.params.keys.joinToString("/")}}"
                    val composableName = CodegenUtils.screenClassName(route.screen)
                    val viewModelName = CodegenUtils.viewModelClassName(route.screen)
                    funBuilder.addStatement("        composable(%S) { backStackEntry ->", routePattern)
                    for (param in route.params.keys) {
                        funBuilder.addStatement("            val $param = backStackEntry.arguments?.getString(%S) ?: return@composable", param)
                    }
                    funBuilder.addStatement("            val viewModel: $screenPkg.$viewModelName = koinViewModel()")
                    funBuilder.addStatement("            $screenPkg.$composableName(")
                    funBuilder.addStatement("                viewModel = viewModel,")
                    funBuilder.addStatement("                onNavigate = { route -> navController.navigate(route) },")
                    funBuilder.addStatement("            )")
                    funBuilder.addStatement("        }")
                }
            }
        }

        if (nav != null && nav.type == NavigationType.BOTTOM_TABS) {
            funBuilder.addStatement("    }")
            funBuilder.addStatement("}")
        } else {
            funBuilder.addStatement("    }")
        }

        val file = CodegenUtils.buildFileSpec(pkg, "NavGraph") {
            addNavImports()
            addFunction(funBuilder.build())
        }
        file.writeTo(outputDir)
        return listOf(outputPath(outputDir, pkg, "NavGraph.kt"))
    }

    private fun generateDiModules(spec: AppSpec, outputDir: Path): List<Path> {
        val pkg = diPackage(spec)
        val entityPkg = entityPackage(spec)
        val screenPkg = screenPackage(spec)
        val hasBackend = spec.data?.backend == Backend.REST

        val fileBuilder = FileSpec.builder(pkg, "AppModule")
            .addFileComment(CodegenUtils.fileHeader())
            .addImport("org.koin.dsl", "module")
            .addImport("org.koin.android.ext.koin", "androidContext")
            .addImport("org.koin.androidx.viewmodel.dsl", "viewModel")
            .addImport("androidx.room", "Room")
            .addImport("${spec.app.id}", "BuildConfig")
            .addImport("org.koin.core.module", "Module")

        fileBuilder.addProperty(
            PropertySpec.builder("databaseModule", ClassName("org.koin.core.module", "Module"))
                .initializer(buildString {
                    append("module {\n")
                    append("    single {\n")
                    append("        val builder = Room.databaseBuilder(\n")
                    append("            androidContext(),\n")
                    append("            $entityPkg.AppDatabase::class.java,\n")
                    append("            \"simploid.db\",\n")
                    append("        )\n")
                    append("        if (BuildConfig.DEBUG) {\n")
                    append("            builder.fallbackToDestructiveMigration()\n")
                    append("        }\n")
                    append("        builder.build()\n")
                    append("    }\n")
                    for (entityName in spec.entities.keys) {
                        append("    single { get<$entityPkg.AppDatabase>().${entityName.lowercase()}Dao() }\n")
                    }
                    append("}")
                })
                .build()
        )

        fileBuilder.addProperty(
            PropertySpec.builder("repositoryModule", ClassName("org.koin.core.module", "Module"))
                .initializer(buildString {
                    append("module {\n")
                    for (entityName in spec.entities.keys) {
                        val repoClass = CodegenUtils.repositoryClassName(entityName)
                        if (hasBackend) {
                            val apiClass = CodegenUtils.apiClassName(entityName)
                            append("    single { $entityPkg.$repoClass(get(), get()) }\n")
                        } else {
                            append("    single { $entityPkg.$repoClass(get()) }\n")
                        }
                    }
                    append("}")
                })
                .build()
        )

        fileBuilder.addProperty(
            PropertySpec.builder("screenModule", ClassName("org.koin.core.module", "Module"))
                .initializer(buildString {
                    append("module {\n")
                    for (screenName in spec.screens.keys) {
                        val vmClass = CodegenUtils.viewModelClassName(screenName)
                        append("    viewModel { $screenPkg.$vmClass(get()) }\n")
                    }
                    append("}")
                })
                .build()
        )

        fileBuilder.addProperty(
            PropertySpec.builder("runtimeModule", ClassName("org.koin.core.module", "Module"))
                .initializer(buildString {
                    append("module {\n")
                    append("    single { com.simploid.runtime.plugin.PluginRegistry() }\n")
                    append("    single { com.simploid.runtime.error.ErrorMapper() }\n")
                    append("}")
                })
                .build()
        )

        if (hasBackend) {
            val dataConfig = spec.data
            val baseUrl = dataConfig?.baseUrl ?: "https://api.example.com"
            fileBuilder.addProperty(
                PropertySpec.builder("networkModule", ClassName("org.koin.core.module", "Module"))
                    .initializer(buildString {
                        append("module {\n")
                        append("    single {\n")
                        append("        com.simploid.runtime.data.HttpClientFactory.create(\n")
                        append("            baseUrl = \"$baseUrl\",\n")
                        if (dataConfig?.auth == com.simploid.dsl.model.AuthType.BEARER) {
                            append("            authManager = getOrNull(),\n")
                        }
                        if (dataConfig?.auth == com.simploid.dsl.model.AuthType.API_KEY && dataConfig.apiKeyName != null) {
                            append("            apiKeyName = \"${dataConfig.apiKeyName}\",\n")
                            append("            apiKeyValue = System.getenv(\"${dataConfig.apiKey ?: dataConfig.apiKeyName}\") ?: \"\",\n")
                            append("            apiKeyIn = \"${dataConfig.apiKeyIn.name.lowercase()}\",\n")
                        }
                        append("            debug = BuildConfig.DEBUG,\n")
                        append("        )\n")
                        append("    }\n")
                        for (entityName in spec.entities.keys) {
                            val apiClass = CodegenUtils.apiClassName(entityName)
                            append("    single { $entityPkg.$apiClass(get()) }\n")
                        }
                        append("}")
                    })
                    .build()
            )
        }

        if (spec.auth != null) {
            fileBuilder.addProperty(
                PropertySpec.builder("authModule", ClassName("org.koin.core.module", "Module"))
                    .initializer(buildString {
                        append("module {\n")
                        append("    single { com.simploid.runtime.auth.TokenStorage(androidContext()) }\n")
                        append("    single { com.simploid.runtime.auth.AuthManager(get()) }\n")
                        append("}")
                    })
                    .build()
            )
        }

        if (spec.settings.isNotEmpty()) {
            fileBuilder.addProperty(
                PropertySpec.builder("settingsModule", ClassName("org.koin.core.module", "Module"))
                    .initializer(buildString {
                        append("module {\n")
                        append("    single { com.simploid.runtime.data.SettingsDataStore(androidContext()) }\n")
                        append("}")
                    })
                    .build()
            )
        }

        val file = fileBuilder.build()
        file.writeTo(outputDir)
        return listOf(outputPath(outputDir, pkg, "AppModule.kt"))
    }

    private fun generateTheme(spec: AppSpec, outputDir: Path): List<Path> {
        val pkg = themePackage(spec)
        val theme = spec.theme

        val primary = theme?.primary ?: "#2563EB"
        val secondary = theme?.secondary ?: "#7C3AED"

        val fileBuilder = FileSpec.builder(pkg, "Theme")
            .addFileComment(CodegenUtils.fileHeader())
            .addImport("androidx.compose.material3", "lightColorScheme", "MaterialTheme")

        fileBuilder.addProperty(
            PropertySpec.builder("PrimaryColor", ClassName("androidx.compose.ui.graphics", "Color"))
                .initializer("Color(0x${primary.removePrefix("#")}FF)")
                .build()
        )
        fileBuilder.addProperty(
            PropertySpec.builder("SecondaryColor", ClassName("androidx.compose.ui.graphics", "Color"))
                .initializer("Color(0x${secondary.removePrefix("#")}FF)")
                .build()
        )

        val composableLambda = ClassName("kotlin", "Function0").parameterizedBy(UNIT)
            .copy(annotations = listOf(AnnotationSpec.builder(ClassName("androidx.compose.runtime", "Composable")).build()))

        val themeFun = FunSpec.builder("SimploidTheme")
            .addAnnotation(AnnotationSpec.builder(ClassName("androidx.compose.runtime", "Composable")).build())
            .addParameter("content", composableLambda)
            .addStatement("val colorScheme = lightColorScheme(")
            .addStatement("    primary = PrimaryColor,")
            .addStatement("    secondary = SecondaryColor,")
            .addStatement(")")
            .addStatement("MaterialTheme(")
            .addStatement("    colorScheme = colorScheme,")
            .addStatement("    content = content,")
            .addStatement(")")

        fileBuilder.addFunction(themeFun.build())

        val file = fileBuilder.build()
        file.writeTo(outputDir)
        return listOf(outputPath(outputDir, pkg, "Theme.kt"))
    }
}