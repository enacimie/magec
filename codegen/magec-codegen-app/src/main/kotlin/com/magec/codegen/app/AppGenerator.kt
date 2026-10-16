package com.magec.codegen.app

import com.magec.codegen.core.BaseGenerator
import com.magec.codegen.core.CodegenUtils
import com.magec.codegen.core.CodegenUtils.addAppImports
import com.magec.codegen.core.CodegenUtils.addNavImports
import com.magec.dsl.model.AppSpec
import com.magec.dsl.model.Backend
import com.magec.dsl.model.NavigationType
import com.magec.dsl.model.PluginCatalog
import com.magec.dsl.model.ScreenType
import com.squareup.kotlinpoet.AnnotationSpec
import com.squareup.kotlinpoet.ClassName
import com.squareup.kotlinpoet.FileSpec
import com.squareup.kotlinpoet.FunSpec
import com.squareup.kotlinpoet.KModifier
import com.squareup.kotlinpoet.LambdaTypeName
import com.squareup.kotlinpoet.ParameterSpec
import com.squareup.kotlinpoet.ParameterizedTypeName.Companion.parameterizedBy
import com.squareup.kotlinpoet.PropertySpec
import com.squareup.kotlinpoet.TypeSpec
import com.squareup.kotlinpoet.UNIT
import java.nio.file.Path

class AppGenerator(
    /**
     * F6: valores de los secretos declarados en app.yaml, resueltos en build
     * desde `.env.local`/entorno. Se inyectan como constantes en `Secrets.kt`.
     */
    private val secrets: Map<String, String> = emptyMap(),
) : BaseGenerator() {

    /** Plugins con clase `MagecPlugin` declarados en el spec. */
    private val AppSpec.codePlugins: List<Pair<com.magec.dsl.model.PluginRef, PluginCatalog.Entry>>
        get() = plugins.mapNotNull { ref ->
            PluginCatalog.find(ref.id)
                ?.takeIf { it.kind == PluginCatalog.Kind.CODE_PLUGIN && it.className != null }
                ?.let { ref to it }
        }

    /** True cuando la app declara la capacidad de mini-apps (`plugins: miniapps`). */
    private val AppSpec.hasMiniApps: Boolean
        get() = plugins.any { PluginCatalog.find(it.id)?.kind == PluginCatalog.Kind.CAPABILITY }

    override fun generate(spec: AppSpec, outputDir: Path): List<Path> {
        val generated = mutableListOf<Path>()
        generated.addAll(generateSecrets(spec, outputDir))
        generated.addAll(generateAppClass(spec, outputDir))
        generated.addAll(generateMainActivity(spec, outputDir))
        generated.addAll(generateNavGraph(spec, outputDir))
        generated.addAll(generateDiModules(spec, outputDir))
        generated.addAll(generateTheme(spec, outputDir))
        generated.addAll(generateScriptTypography(spec, outputDir))
        return generated
    }

    /**
     * `Secrets.kt` con las constantes inyectadas en build (F6). Solo se genera
     * cuando app.yaml declara secretos; ningún valor viaja en el YAML.
     */
    private fun generateSecrets(spec: AppSpec, outputDir: Path): List<Path> {
        if (secrets.isEmpty()) return emptyList()
        val classBuilder = TypeSpec.objectBuilder("Secrets")
        for ((name, value) in secrets) {
            classBuilder.addProperty(
                PropertySpec.builder(name, String::class, KModifier.CONST)
                    .initializer("%S", value)
                    .build()
            )
        }
        val file = CodegenUtils.buildFileSpec(packageName(spec), "Secrets") {
            addType(classBuilder.build())
        }
        file.writeTo(outputDir)
        return listOf(outputPath(outputDir, packageName(spec), "Secrets.kt"))
    }

    private fun generateAppClass(spec: AppSpec, outputDir: Path): List<Path> {
        val pkg = packageName(spec)
        val diPkg = diPackage(spec)

        val classBuilder = TypeSpec.classBuilder("MagecApp")
            .superclass(ClassName("android.app", "Application"))

        val onCreateFun = FunSpec.builder("onCreate")
            .addModifiers(KModifier.OVERRIDE)
            .addStatement("super.onCreate()")
            .addStatement("startKoin {")
            .addStatement("    androidContext(this@MagecApp)")
            .addStatement("    modules(")
            .addStatement("        ${diPkg}.databaseModule,")
            .addStatement("        ${diPkg}.repositoryModule,")
            .addStatement("        ${diPkg}.screenModule,")
            .addStatement("        ${diPkg}.runtimeModule,")

        if (spec.data?.backend == Backend.REST) {
            onCreateFun.addStatement("        ${diPkg}.networkModule,")
        }
        if (spec.settings.isNotEmpty()) {
            onCreateFun.addStatement("        ${diPkg}.settingsModule,")
        }

        onCreateFun.addStatement("    )")
            .addStatement("}")
            .addStatement("initializePlugins()")
        if (spec.hasMiniApps) {
            onCreateFun.addStatement("installBundledMiniApps()")
        }

        classBuilder.addFunction(onCreateFun.build())

        val initPluginsFun = FunSpec.builder("initializePlugins")
            .addModifiers(KModifier.PRIVATE)
        val codePlugins = spec.codePlugins
        if (codePlugins.isNotEmpty()) {
            initPluginsFun.addStatement("val registry = org.koin.java.KoinJavaComponent.getKoin().get<com.magec.runtime.plugin.PluginRegistry>()")
            for ((plugin, entry) in codePlugins) {
                val pkgSegment = entry.packageSegment
                initPluginsFun.addStatement("val %N = com.magec.runtime.plugins.%N.%N()", pkgSegment, pkgSegment, entry.className!!)
                if (plugin.config.isNotEmpty()) {
                    val configEntries = plugin.config.entries.joinToString(", ") {
                        "${kotlinLiteral(it.key)} to ${configValueExpr(spec, it.value)}"
                    }
                    initPluginsFun.addStatement("%N.configure(mapOf(%L))", pkgSegment, configEntries)
                }
                initPluginsFun.addStatement("registry.registerPlugin(%N)", pkgSegment)
            }
        } else {
            initPluginsFun.addStatement("// No plugins configured")
        }
        classBuilder.addFunction(initPluginsFun.build())

        if (spec.hasMiniApps) {
            classBuilder.addFunction(
                FunSpec.builder("installBundledMiniApps")
                    .addModifiers(KModifier.PRIVATE)
                    .addStatement("val manager = org.koin.java.KoinJavaComponent.getKoin().get<com.magec.runtime.miniapp.MiniAppManager>()")
                    .addStatement("val bundled = com.magec.runtime.miniapp.BundledMiniApps.read(this)")
                    .addStatement("bundled.failures.forEach { failure -> android.util.Log.e(\"Magec\", \"Mini-app empaquetada no legible: \" + failure) }")
                    .addStatement("if (bundled.packages.isEmpty()) return")
                    .addStatement("kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {")
                    .addStatement("    val report = manager.installBundled(bundled.packages)")
                    .addStatement("    report.failures.forEach { failure -> android.util.Log.e(\"Magec\", \"Mini-app no instalada: \" + failure) }")
                    .addStatement("}")
                    .build()
            )
        }

        val file = CodegenUtils.buildFileSpec(pkg, "MagecApp") {
            addAppImports()
            if (spec.hasMiniApps) {
                addImport("kotlinx.coroutines", "launch")
            }
            addType(classBuilder.build())
        }
        file.writeTo(outputDir)
        return listOf(outputPath(outputDir, pkg, "MagecApp.kt"))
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
            .addStatement("    ${themePkg}.AppTheme {")
            .addStatement("        ${navPkg}.MagecNavGraph()")
            .addStatement("    }")
            .addStatement("}")

        classBuilder.addFunction(onCreateFun.build())

        // Cierre del ciclo de vida (hook M11/B14): al destruirse la
        // Activity porque termina (no por rotación), los plugins liberan
        // sus recursos nativos. Solo se emite si hay plugins que cerrar;
        // sin ellos sería código muerto en el APK.
        if (spec.codePlugins.isNotEmpty() || spec.hasMiniApps) {
            val onDestroyFun = FunSpec.builder("onDestroy")
                .addModifiers(KModifier.OVERRIDE)
                .addStatement("if (isFinishing) {")
                .addStatement("    runCatching {")
                .addStatement("        val failures = org.koin.java.KoinJavaComponent.getKoin()")
                .addStatement("            .get<com.magec.runtime.plugin.PluginRegistry>()")
                .addStatement("            .teardown()")
                .addStatement("        failures.forEach { failure -> android.util.Log.w(%S, failure) }", "Magec")
                .addStatement("    }")
                .addStatement("}")
                .addStatement("super.onDestroy()")
            classBuilder.addFunction(onDestroyFun.build())
        }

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

        val funBuilder = FunSpec.builder("MagecNavGraph")
            .addAnnotation(AnnotationSpec.builder(ClassName("androidx.compose.runtime", "Composable")).build())

        funBuilder.addStatement("val navController = rememberNavController()")
        // Anunciar el título de pantalla al navegar (accesibilidad por construcción): sin esto,
        // la navegación entre pestañas/destinos dentro de la misma Activity es silenciosa para
        // TalkBack (no dispara TYPE_WINDOW_STATE_CHANGED) → WCAG 4.1.3 / 2.4.1.
        funBuilder.addStatement("val a11yView = LocalView.current")
        funBuilder.addStatement("val a11yContext = LocalContext.current")

        val navigateLambda = "{ route -> if (route == \"back\") navController.popBackStack() else navController.navigate(route) }"

        if (nav != null && nav.type == NavigationType.BOTTOM_TABS) {
            funBuilder.addStatement("val navBackStackEntry by navController.currentBackStackEntryAsState()")
            funBuilder.addStatement("val currentRoute = navBackStackEntry?.destination?.route")
            val tabRoutesLiteral = nav.tabs.joinToString(", ") { "\"" + it.route + "\"" }
            funBuilder.addStatement("val tabRoutes = setOf($tabRoutesLiteral)")
            funBuilder.addStatement("Scaffold(")
            funBuilder.addStatement("    bottomBar = {")
            funBuilder.addStatement("        if (currentRoute in tabRoutes) {")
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
                funBuilder.addStatement("                icon = { Icon(imageVector = ${CodegenUtils.iconRef(tab.icon)}, contentDescription = %S) },", tab.label)
                funBuilder.addStatement("                label = { Text(%S) },", tab.label)
                funBuilder.addStatement("            )")
            }
            funBuilder.addStatement("        }")
            funBuilder.addStatement("        }")
            funBuilder.addStatement("    }")
            funBuilder.addStatement(") { padding ->")
            funBuilder.addStatement("    NavHost(")
            funBuilder.addStatement("        navController = navController,")
            funBuilder.addStatement("        startDestination = %S,", nav.start)
            funBuilder.addStatement("        modifier = Modifier.padding(padding),")
            funBuilder.addStatement("    ) {")
        } else if (nav != null && nav.type == NavigationType.DRAWER) {
            funBuilder.addStatement("val navBackStackEntry by navController.currentBackStackEntryAsState()")
            funBuilder.addStatement("val currentRoute = navBackStackEntry?.destination?.route")
            funBuilder.addStatement("val drawerState = androidx.compose.material3.rememberDrawerState(androidx.compose.material3.DrawerValue.Closed)")
            funBuilder.addStatement("val drawerScope = androidx.compose.runtime.rememberCoroutineScope()")
            funBuilder.addStatement("androidx.compose.material3.ModalNavigationDrawer(")
            funBuilder.addStatement("    drawerState = drawerState,")
            funBuilder.addStatement("    drawerContent = {")
            funBuilder.addStatement("        androidx.compose.material3.ModalDrawerSheet {")
            for (tab in nav.tabs) {
                funBuilder.addStatement("            androidx.compose.material3.NavigationDrawerItem(")
                funBuilder.addStatement("                label = { Text(%S) },", tab.label)
                funBuilder.addStatement("                icon = { Icon(imageVector = ${CodegenUtils.iconRef(tab.icon)}, contentDescription = null) },")
                funBuilder.addStatement("                selected = currentRoute == %S,", tab.route)
                funBuilder.addStatement("                onClick = {")
                funBuilder.addStatement("                    drawerScope.launch { drawerState.close() }")
                funBuilder.addStatement("                    navController.navigate(%S) {", tab.route)
                funBuilder.addStatement("                        popUpTo(navController.graph.startDestinationId) { saveState = true }")
                funBuilder.addStatement("                        launchSingleTop = true")
                funBuilder.addStatement("                        restoreState = true")
                funBuilder.addStatement("                    }")
                funBuilder.addStatement("                },")
                funBuilder.addStatement("            )")
            }
            funBuilder.addStatement("        }")
            funBuilder.addStatement("    },")
            funBuilder.addStatement(") {")
            funBuilder.addStatement("    NavHost(")
            funBuilder.addStatement("        navController = navController,")
            funBuilder.addStatement("        startDestination = %S,", nav.start)
            funBuilder.addStatement("    ) {")
        } else {
            funBuilder.addStatement("NavHost(")
            funBuilder.addStatement("    navController = navController,")
            funBuilder.addStatement("    startDestination = %S,", nav?.start ?: spec.screens.keys.firstOrNull() ?: "Home")
            funBuilder.addStatement(") {")
        }

        val parameterizedScreens = nav?.routes?.filter { it.value.params.isNotEmpty() }?.map { it.value.screen }?.toSet() ?: emptySet()

        for ((screenName, screen) in spec.screens) {
            if (screenName in parameterizedScreens) continue
            if (screen.type == ScreenType.PLUGIN && screen.params.isNotEmpty()) {
                funBuilder.emitParameterizedPluginScreen(screenName, screen)
                continue
            }
            funBuilder.addStatement("        composable(%S) {", screenName)
            funBuilder.emitScreenBody(screenName, screen, screenPkg, navigateLambda)
            funBuilder.addStatement("        }")
        }

        if (nav != null) {
            for ((routeName, route) in nav.routes) {
                val composableName = CodegenUtils.screenClassName(route.screen)
                val viewModelName = CodegenUtils.viewModelClassName(route.screen)
                val screenDef = spec.screens[route.screen]

                val deepLinkArgs = route.deepLinks
                    .filter { it.isNotBlank() }
                    .joinToString(", ") { deepLink ->
                        "androidx.navigation.navDeepLink { uriPattern = " +
                            kotlinLiteral("magec://${spec.app.id}/$deepLink") + " }"
                    }
                val deepLinksParam = if (deepLinkArgs.isEmpty()) "" else ", deepLinks = listOf($deepLinkArgs)"
                if (route.params.isNotEmpty()) {
                    val routePattern = "$routeName/{${route.params.keys.joinToString("/")}}"
                    funBuilder.addStatement("        composable(route = %S$deepLinksParam) { backStackEntry ->", routePattern)
                    for (param in route.params.keys) {
                        funBuilder.addStatement("            val $param = backStackEntry.arguments?.getString(%S) ?: return@composable", param)
                    }
                    funBuilder.addStatement("            val viewModel: $screenPkg.$viewModelName = koinViewModel()")
                    funBuilder.addStatement("            LaunchedEffect(Unit) { a11yView.announceForAccessibility(a11yContext.getString(R.string.screen_${CodegenUtils.snakeCase(route.screen)}_title)) }")
                    // El primer parámetro declarado es el id del registro
                    // (validado: detail/form admiten exactamente uno).
                    val recordParam = route.params.keys.first()
                    if (screenDef?.type == ScreenType.DETAIL) {
                        funBuilder.addStatement("            LaunchedEffect($recordParam) { viewModel.loadItem($recordParam) }")
                    } else if (screenDef?.type == ScreenType.FORM) {
                        funBuilder.addStatement("            LaunchedEffect($recordParam) { viewModel.loadForEdit($recordParam) }")
                    }
                    funBuilder.addStatement("            $screenPkg.$composableName(")
                    funBuilder.addStatement("                viewModel = viewModel,")
                    funBuilder.addStatement("                onNavigate = $navigateLambda,")
                    funBuilder.addStatement("            )")
                    funBuilder.addStatement("        }")
                } else {
                    funBuilder.addStatement("        composable(route = %S$deepLinksParam) {", routeName)
                    funBuilder.emitScreenBody(route.screen, screenDef, screenPkg, navigateLambda)
                    funBuilder.addStatement("        }")
                }
            }
        }

        // Registrar pantallas de plugins de fábrica dinámicamente
        if (spec.codePlugins.isNotEmpty()) {
            funBuilder.addStatement("        // Plugin screens (registered dynamically)")
            funBuilder.addStatement("        val pluginRegistry = org.koin.java.KoinJavaComponent.getKoin().get<com.magec.runtime.plugin.PluginRegistry>()")
            funBuilder.addStatement("        val pluginScreens = pluginRegistry.activeScreens()")
            funBuilder.addStatement("        pluginScreens.forEach { screen ->")
            // NOTE: the composable lambda parameter is a NavBackStackEntry;
            // capture the outer NavController instead (no shadowing).
            funBuilder.addStatement("            composable(screen.route) {")
            funBuilder.addStatement("                screen.composable(navController)")
            funBuilder.addStatement("            }")
            funBuilder.addStatement("        }")
        }

        // Registrar pantallas de mini-apps instaladas (Fase 2) dinámicamente.
        // Solo cuando la app declara la capacidad `miniapps` en app.yaml:
        // el runtime de mini-apps es un módulo aparte y no se compila si no se usa.
        if (spec.hasMiniApps) {
            funBuilder.addStatement("        // Mini-app screens (installed at runtime)")
            funBuilder.addStatement("        val miniAppRegistry = org.koin.java.KoinJavaComponent.getKoin().get<com.magec.runtime.miniapp.MiniAppRegistry>()")
            funBuilder.addStatement("        val miniAppController = org.koin.java.KoinJavaComponent.getKoin().get<com.magec.runtime.miniapp.MiniAppScreenController>()")
            funBuilder.addStatement("        val miniAppExecutor = org.koin.java.KoinJavaComponent.getKoin().get<com.magec.runtime.miniapp.MiniAppActionExecutor>()")
            funBuilder.addStatement("        miniAppRegistry.getRoutes().forEach { route ->")
            funBuilder.addStatement("            composable(")
            funBuilder.addStatement("                route = route.route + \"?recordId={recordId}\",")
            funBuilder.addStatement("                arguments = listOf(androidx.navigation.navArgument(\"recordId\") { defaultValue = \"\" }),")
            funBuilder.addStatement("            ) { entry ->")
            funBuilder.addStatement("                com.magec.runtime.miniapp.MiniAppScreenHost(")
            funBuilder.addStatement("                    miniAppId = route.miniAppId,")
            funBuilder.addStatement("                    screenId = route.screenId,")
            funBuilder.addStatement("                    controller = miniAppController,")
            funBuilder.addStatement("                    executor = miniAppExecutor,")
            funBuilder.addStatement("                    recordId = entry.arguments?.getString(\"recordId\")?.takeIf { it.isNotEmpty() },")
            funBuilder.addStatement("                    navController = navController,")
            funBuilder.addStatement("                    onNavigate = $navigateLambda,")
            funBuilder.addStatement("                )")
            funBuilder.addStatement("            }")
            funBuilder.addStatement("        }")
        }

        if (nav != null && (nav.type == NavigationType.BOTTOM_TABS || nav.type == NavigationType.DRAWER)) {
            funBuilder.addStatement("    }")
            funBuilder.addStatement("}")
        } else {
            funBuilder.addStatement("    }")
        }

        val file = CodegenUtils.buildFileSpec(pkg, "NavGraph") {
            addNavImports()
            addImport("androidx.compose.runtime", "LaunchedEffect")
            if (nav?.type == NavigationType.DRAWER) {
                addImport("kotlinx.coroutines", "launch")
            }
            addImport(spec.app.id, "R")
            if (spec.codePlugins.isNotEmpty()) {
                addImport("org.koin.java", "KoinJavaComponent")
                addImport("com.magec.runtime.plugin", "PluginRegistry")
            }
            nav?.tabs?.forEach { tab ->
                addImport("androidx.compose.material.icons.filled", CodegenUtils.iconClassName(tab.icon))
            }
            addFunction(funBuilder.build())
        }
        file.writeTo(outputDir)
        return listOf(outputPath(outputDir, pkg, "NavGraph.kt"))
    }

    /**
     * A `type: plugin` screen that declares `params:` is registered with an
     * optional query-arg route (`Name?k={k}`), so a `navigate` action can pass
     * dynamic values (`params: {k: "=field"}`) while a plain navigation keeps
     * the declared defaults.
     */
    private fun FunSpec.Builder.emitParameterizedPluginScreen(
        screenName: String,
        screenDef: com.magec.dsl.model.Screen,
    ) {
        val keys = screenDef.params.keys.toList()
        val pattern = "$screenName?" + keys.joinToString("&") { "$it={$it}" }
        addStatement("        composable(")
        addStatement("            route = %S,", pattern)
        addStatement("            arguments = listOf(")
        for (key in keys) {
            addStatement("                androidx.navigation.navArgument(%S) { defaultValue = %S },", key, screenDef.params[key] ?: "")
        }
        addStatement("            ),")
        addStatement("        ) { entry ->")
        addStatement("            val pluginParams = mapOf(")
        for (key in keys) {
            addStatement("                %S to (entry.arguments?.getString(%S) ?: %S),", key, key, screenDef.params[key] ?: "")
        }
        addStatement("            )")
        addStatement("            com.magec.runtime.plugin.PluginScreenRoute(")
        addStatement("                pluginId = %S,", screenDef.plugin ?: "")
        addStatement("                screenId = %S,", screenDef.screen ?: screenName)
        addStatement("                navController = navController,")
        addStatement("                params = pluginParams,")
        addStatement("            )")
        addStatement("        }")
    }

    /**
     * Cuerpo de un destino del NavGraph para una pantalla. Las pantallas
     * `type: plugin` delegan en [com.magec.runtime.plugin.PluginScreenRoute];
     * el resto usa el composable generado + ViewModel.
     */
    private fun FunSpec.Builder.emitScreenBody(
        screenName: String,
        screenDef: com.magec.dsl.model.Screen?,
        screenPkg: String,
        navigateLambda: String,
    ) {
        if (screenDef?.type == ScreenType.PLUGIN) {
            addStatement("            com.magec.runtime.plugin.PluginScreenRoute(")
            addStatement("                pluginId = %S,", screenDef.plugin ?: "")
            addStatement("                screenId = %S,", screenDef.screen ?: screenName)
            addStatement("                navController = navController,")
            if (screenDef.params.isNotEmpty()) {
                val entries = screenDef.params.entries.joinToString(", ") {
                    "${kotlinLiteral(it.key)} to ${kotlinLiteral(it.value)}"
                }
                addStatement("                params = mapOf($entries),")
            }
            addStatement("            )")
            return
        }
        val composableName = CodegenUtils.screenClassName(screenName)
        val viewModelName = CodegenUtils.viewModelClassName(screenName)
        addStatement("            val viewModel: $screenPkg.$viewModelName = koinViewModel()")
        addStatement("            LaunchedEffect(Unit) { a11yView.announceForAccessibility(a11yContext.getString(R.string.screen_${CodegenUtils.snakeCase(screenName)}_title)) }")
        addStatement("            $screenPkg.$composableName(")
        addStatement("                viewModel = viewModel,")
        addStatement("                onNavigate = $navigateLambda,")
        addStatement("            )")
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
                    append("            \"magec.db\",\n")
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
                    for ((screenName, screen) in spec.screens) {
                        // Las pantallas de plugin no tienen ViewModel: su render
                        // vive en el plugin (PluginScreenRoute).
                        if (screen.type == com.magec.dsl.model.ScreenType.PLUGIN) continue
                        val vmClass = CodegenUtils.viewModelClassName(screenName)
                        val entity = spec.entities[screen.entity]
                        // Constructor args mirror ScreenGenerator's per-type
                        // ViewModels: entity-backed ones take their repository,
                        // settings takes the DataStore, web/login/register are
                        // parameterless. El dashboard toma un repo por entidad
                        // distinta usada en sus widgets (no un único get()).
                        val deps = when (screen.type) {
                            com.magec.dsl.model.ScreenType.FORM,
                            com.magec.dsl.model.ScreenType.WIZARD,
                            -> entity?.fields
                                ?.filter { it.value.type == com.magec.dsl.model.FieldType.RELATION && it.value.computed == null }
                                ?.mapNotNull { (_, f) ->
                                    f.relationTo?.let {
                                        "get<${entityPkg}.${CodegenUtils.repositoryClassName(it)}>()"
                                    }
                                }
                                ?: emptyList()
                            com.magec.dsl.model.ScreenType.DASHBOARD -> {
                                val defaultEntity = spec.entities.keys.firstOrNull() ?: "Entity"
                                screen.widgets.map { it.entity ?: defaultEntity }.distinct()
                                    .map { "get<${entityPkg}.${CodegenUtils.repositoryClassName(it)}>()" }
                            }
                            else -> emptyList()
                        }
                        val baseArg = when (screen.type) {
                            com.magec.dsl.model.ScreenType.SETTINGS ->
                                "get<com.magec.runtime.data.SettingsDataStore>()"
                            com.magec.dsl.model.ScreenType.LIST,
                            com.magec.dsl.model.ScreenType.FORM,
                            com.magec.dsl.model.ScreenType.WIZARD,
                            com.magec.dsl.model.ScreenType.DETAIL,
                            -> "get()"
                            com.magec.dsl.model.ScreenType.DASHBOARD ->
                                deps.firstOrNull().orEmpty()
                            else -> ""
                        }
                        val extraDeps = if (screen.type == com.magec.dsl.model.ScreenType.DASHBOARD) {
                            deps.drop(1)
                        } else {
                            deps
                        }
                        val args = (listOf(baseArg).filter { it.isNotEmpty() } + extraDeps).joinToString(", ")
                        append("    viewModel { $screenPkg.$vmClass($args) }\n")
                    }
                    append("}")
                })
                .build()
        )

        fileBuilder.addProperty(
            PropertySpec.builder("runtimeModule", ClassName("org.koin.core.module", "Module"))
                .initializer(buildString {
                    append("module {\n")
                    append("    single { com.magec.runtime.plugin.PluginRegistry() }\n")
                    append("    single { com.magec.runtime.error.ErrorMapper() }\n")
                    if (spec.hasMiniApps) {
                        append("    // Mini-apps (Fase 2): datos, no código — instalables desde el store.\n")
                        append("    // Solo presentes si app.yaml declara `plugins: [miniapps]`.\n")
                        append("    single { com.magec.runtime.miniapp.MiniAppVerifier() }\n")
                        append("    single {\n")
                        append("        com.magec.runtime.miniapp.MiniAppRegistry(\n")
                        append("            com.magec.runtime.miniapp.FileMiniAppStorage(\n")
                        append("                java.io.File(androidContext().filesDir, \"miniapps/registry.json\")\n")
                        append("            )\n")
                        append("        )\n")
                        append("    }\n")
                        append("    single {\n")
                        append("        com.magec.runtime.miniapp.MiniAppInterpreter(\n")
                        append("            java.io.File(androidContext().filesDir, \"miniapps/installed\")\n")
                        append("        )\n")
                        append("    }\n")
                        append("    single {\n")
                        append("        com.magec.runtime.miniapp.MiniAppDataStore(\n")
                        append("            java.io.File(androidContext().filesDir, \"miniapps/installed\")\n")
                        append("        )\n")
                        append("    }\n")
                        append("    single { com.magec.runtime.miniapp.MiniAppScreenController(get(), get()) }\n")
                        append("    single {\n")
                        append("        com.magec.runtime.miniapp.MiniAppActionExecutor(\n")
                        append("            get(),\n")
                        append("            { name, params -> get<com.magec.runtime.plugin.PluginRegistry>().dispatchAction(name, com.magec.runtime.plugin.ActionInput(params)) },\n")
                        append("        )\n")
                        append("    }\n")
                        append("    // Sin backend de store en esta app: el downloader falla con un\n")
                        append("    // mensaje honesto. Las mini-apps empaquetadas en assets/miniapps\n")
                        append("    // se instalan al arrancar (BundledMiniApps).\n")
                        append("    single {\n")
                        append("        com.magec.runtime.miniapp.MiniAppManager(\n")
                        append("            get(),\n")
                        append("            get(),\n")
                        append("            java.io.File(androidContext().filesDir, \"miniapps/installed\"),\n")
                        append("            { url -> throw com.magec.runtime.miniapp.MiniAppException(\"Store no configurado: usa mini-apps empaquetadas en assets/miniapps o añade el backend del store (\" + url + \")\") },\n")
                        append("            { get<com.magec.runtime.plugin.PluginRegistry>().registeredIds() },\n")
                        append("            { get<com.magec.runtime.plugin.PluginRegistry>().registeredEvents() },\n")
                        append("            { get<com.magec.runtime.plugin.PluginRegistry>().registeredComponentProps() },\n")
                        append("            {\n")
                        append("                try {\n")
                        append("                    val pmContext: android.content.Context = androidContext()\n")
                        append("                    @Suppress(\"DEPRECATION\")\n")
                        append("                    val info = pmContext.packageManager.getPackageInfo(pmContext.packageName, android.content.pm.PackageManager.GET_PERMISSIONS)\n")
                        append("                    info.requestedPermissions?.toSet().orEmpty()\n")
                        append("                } catch (_: Exception) {\n")
                        append("                    emptySet<String>()\n")
                        append("                }\n")
                        append("            },\n")
                        append("            { changedId -> get<com.magec.runtime.miniapp.MiniAppInterpreter>().clearCache(changedId) },\n")
                        append("        )\n")
                        append("    }\n")
                    }
                    append("}")
                })
                .build()
        )

        if (hasBackend) {
            val dataConfig = spec.data
            val baseUrl = dataConfig?.baseUrl ?: "https://api.example.com"
            require(baseUrl.startsWith("http://") || baseUrl.startsWith("https://")) {
                "data.baseUrl must start with http:// or https:// — got '$baseUrl'"
            }
            fileBuilder.addProperty(
                PropertySpec.builder("networkModule", ClassName("org.koin.core.module", "Module"))
                    .initializer(buildString {
                        append("module {\n")
                        append("    single {\n")
                        append("        com.magec.runtime.data.HttpClientFactory.create(\n")
                        append("            baseUrl = ${kotlinLiteral(baseUrl)},\n")
                        if (dataConfig?.auth == com.magec.dsl.model.AuthType.BEARER) {
                            append("            authManager = getOrNull(),\n")
                        }
                        if (dataConfig?.auth == com.magec.dsl.model.AuthType.API_KEY && dataConfig.apiKeyName != null) {
                            // `secret.NAME` / `secret:NAME` → constante inyectada en build (F6).
                            val raw = dataConfig.apiKey.orEmpty()
                            val secretName = when {
                                raw.startsWith("secret:") -> raw.removePrefix("secret:")
                                raw.startsWith("secret.") -> raw.removePrefix("secret.")
                                else -> null
                            }
                            val valueExpr = if (secretName != null && secretName.isNotBlank()) {
                                "${packageName(spec)}.Secrets.$secretName"
                            } else {
                                kotlinLiteral(raw)
                            }
                            append("            apiKeyName = ${kotlinLiteral(dataConfig.apiKeyName ?: "")},\n")
                            append("            apiKeyValue = $valueExpr,\n")
                            append("            apiKeyIn = ${kotlinLiteral(dataConfig.apiKeyIn.name.lowercase())},\n")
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

        if (spec.settings.isNotEmpty()) {
            fileBuilder.addProperty(
                PropertySpec.builder("settingsModule", ClassName("org.koin.core.module", "Module"))
                    .initializer(buildString {
                        append("module {\n")
                        append("    single { com.magec.runtime.data.SettingsDataStore(androidContext()) }\n")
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
        val surface = theme?.surface ?: "#FFFFFF"

        val darkMode = theme?.darkMode
        val useDarkTheme = when (darkMode) {
            com.magec.dsl.model.DarkMode.ALWAYS -> "true"
            com.magec.dsl.model.DarkMode.NEVER -> "false"
            else -> "isSystemInDarkTheme()"
        }

        // `theme.rounding` maps to a base corner radius (dp). Before this the
        // field was declared but ignored (silent no-op).
        val cornerRadius = when (theme?.rounding) {
            com.magec.dsl.model.Rounding.NONE -> "0f"
            com.magec.dsl.model.Rounding.SMALL -> "4f"
            com.magec.dsl.model.Rounding.LARGE -> "16f"
            else -> "8f"
        }

        val fileBuilder = FileSpec.builder(pkg, "Theme")
            .addFileComment(CodegenUtils.fileHeader())
            .addImport("androidx.compose.foundation", "isSystemInDarkTheme")
            .addImport("androidx.compose.ui.graphics", "Color")
            .addImport("com.magec.runtime.ui", "MagecTheme")

        val composableLambda = LambdaTypeName.get(returnType = UNIT)
            .copy(annotations = listOf(AnnotationSpec.builder(ClassName("androidx.compose.runtime", "Composable")).build()))

        // Con el plugin `theme` declarado, el modo (claro/oscuro/sistema) se
        // controla en runtime y persiste; sin él, el comportamiento es el de
        // siempre (app.yaml) y no se arrastra código del plugin.
        val darkThemeParameter = ParameterSpec.builder("darkTheme", ClassName("kotlin", "Boolean"))
        if (spec.plugins.any { it.id == "theme" }) {
            darkThemeParameter.defaultValue(
                "com.magec.runtime.theme.ThemeManager.isDark(%L)",
                useDarkTheme,
            )
        } else {
            darkThemeParameter.defaultValue(useDarkTheme)
        }

        val themeFun = FunSpec.builder("AppTheme")
            .addAnnotation(AnnotationSpec.builder(ClassName("androidx.compose.runtime", "Composable")).build())
            .addParameter(darkThemeParameter.build())
            .addParameter("content", composableLambda)
            .addStatement("MagecTheme(")
            .addStatement("    primary = Color(%L),", composeArgb(primary))
            .addStatement("    secondary = Color(%L),", composeArgb(secondary))
            .addStatement("    surface = Color(%L),", composeArgb(surface))
            .addStatement("    darkTheme = darkTheme,")
            .addStatement("    cornerRadius = %L,", cornerRadius)
            .addStatement("    content = content,")
            .addStatement(")")

        fileBuilder.addFunction(themeFun.build())

        val file = fileBuilder.build()
        file.writeTo(outputDir)
        return listOf(outputPath(outputDir, pkg, "Theme.kt"))
    }

    private fun contrastTextColor(bgHex: String): String {
        val clean = bgHex.removePrefix("#")
        if (clean.length != 6) return "#000000"
        val r = clean.substring(0, 2).toInt(16) / 255.0
        val g = clean.substring(2, 4).toInt(16) / 255.0
        val b = clean.substring(4, 6).toInt(16) / 255.0
        val luminance = 0.2126 * linearize(r) + 0.7152 * linearize(g) + 0.0722 * linearize(b)
        return if (luminance > 0.179) "#000000" else "#FFFFFF"
    }

    private fun contrastRatio(hex1: String, hex2: String): Double {
        val l1 = relativeLuminance(hex1)
        val l2 = relativeLuminance(hex2)
        val lighter = maxOf(l1, l2)
        val darker = minOf(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    private fun relativeLuminance(hex: String): Double {
        val clean = hex.removePrefix("#")
        if (clean.length != 6) return 0.0
        val r = clean.substring(0, 2).toInt(16) / 255.0
        val g = clean.substring(2, 4).toInt(16) / 255.0
        val b = clean.substring(4, 6).toInt(16) / 255.0
        return 0.2126 * linearize(r) + 0.7152 * linearize(g) + 0.0722 * linearize(b)
    }


    private fun linearize(c: Double): Double {
        return if (c <= 0.03928) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
    }

    private fun generateScriptTypography(spec: AppSpec, outputDir: Path): List<Path> {
        val pkg = themePackage(spec)

        val fileBuilder = FileSpec.builder(pkg, "ScriptTypography")
            .addFileComment(CodegenUtils.fileHeader())
            .addImport("androidx.compose.ui.text", "TextStyle")
            .addImport("androidx.compose.ui.unit", "sp", "em")
            .addImport("java.util", "Locale")

        fileBuilder.addType(
            TypeSpec.classBuilder("ScriptMetrics")
                .addModifiers(KModifier.DATA)
                .primaryConstructor(
                    FunSpec.constructorBuilder()
                        .addParameter("lineHeightMultiplier", ClassName("kotlin", "Float"))
                        .addParameter("letterSpacingEm", ClassName("kotlin", "Float"))
                        .build()
                )
                .addProperty(
                    PropertySpec.builder("lineHeightMultiplier", ClassName("kotlin", "Float"))
                        .initializer("lineHeightMultiplier")
                        .build()
                )
                .addProperty(
                    PropertySpec.builder("letterSpacingEm", ClassName("kotlin", "Float"))
                        .initializer("letterSpacingEm")
                        .build()
                )
                .build()
        )

        val resolveFun = FunSpec.builder("resolveForLocale")
            .addParameter("locale", ClassName("java.util", "Locale"))
            .returns(ClassName(pkg, "ScriptMetrics"))
            .addStatement("val script = locale.script.lowercase()")
            .addStatement("val language = locale.language.lowercase()")
            .addStatement("return when {")
            .addStatement("    script == \"arab\" || language == \"ar\" || language == \"fa\" || language == \"ur\" ->")
            .addStatement("        ScriptMetrics(lineHeightMultiplier = 1.8f, letterSpacingEm = 0.0f)")
            .addStatement("    script == \"deva\" || language == \"hi\" || language == \"mr\" || language == \"ne\" ->")
            .addStatement("        ScriptMetrics(lineHeightMultiplier = 1.7f, letterSpacingEm = 0.0f)")
            .addStatement("    script == \"thai\" || language == \"th\" || language == \"lo\" ->")
            .addStatement("        ScriptMetrics(lineHeightMultiplier = 1.8f, letterSpacingEm = 0.0f)")
            .addStatement("    script == \"hebr\" || language == \"he\" || language == \"yi\" ->")
            .addStatement("        ScriptMetrics(lineHeightMultiplier = 1.7f, letterSpacingEm = 0.0f)")
            .addStatement("    script == \"hans\" || script == \"hant\" || language == \"zh\" || language == \"ja\" || language == \"ko\" ->")
            .addStatement("        ScriptMetrics(lineHeightMultiplier = 1.6f, letterSpacingEm = 0.05f)")
            .addStatement("    script == \"beng\" || language == \"bn\" || language == \"as\" ->")
            .addStatement("        ScriptMetrics(lineHeightMultiplier = 1.7f, letterSpacingEm = 0.0f)")
            .addStatement("    script == \"taml\" || language == \"ta\" ->")
            .addStatement("        ScriptMetrics(lineHeightMultiplier = 1.7f, letterSpacingEm = 0.0f)")
            .addStatement("    script == \"telu\" || language == \"te\" ->")
            .addStatement("        ScriptMetrics(lineHeightMultiplier = 1.7f, letterSpacingEm = 0.0f)")
            .addStatement("    script == \"mymr\" || language == \"my\" ->")
            .addStatement("        ScriptMetrics(lineHeightMultiplier = 1.9f, letterSpacingEm = 0.0f)")
            .addStatement("    script == \"khmr\" || language == \"km\" ->")
            .addStatement("        ScriptMetrics(lineHeightMultiplier = 1.9f, letterSpacingEm = 0.0f)")
            .addStatement("    else ->")
            .addStatement("        ScriptMetrics(lineHeightMultiplier = 1.5f, letterSpacingEm = 0.0f)")
            .addStatement("}")
            .build()
        fileBuilder.addFunction(resolveFun)

        val adaptFun = FunSpec.builder("adaptTextStyle")
            .addParameter("base", ClassName("androidx.compose.ui.text", "TextStyle"))
            .addParameter("locale", ClassName("java.util", "Locale"))
            .returns(ClassName("androidx.compose.ui.text", "TextStyle"))
            .addStatement("val metrics = resolveForLocale(locale)")
            .addStatement("return base.copy(")
            .addStatement("    lineHeight = base.fontSize * metrics.lineHeightMultiplier,")
            .addStatement("    letterSpacing = metrics.letterSpacingEm.sp,")
            .addStatement(")")
            .build()
        fileBuilder.addFunction(adaptFun)

        val file = fileBuilder.build()
        file.writeTo(outputDir)
        return listOf(outputPath(outputDir, pkg, "ScriptTypography.kt"))
    }


    /**
     * Expresión Kotlin para un valor de configuración de plugin: `secret.NAME`
     * se convierte en la constante generada (F6); el resto es un literal.
     */
    private fun configValueExpr(spec: AppSpec, value: String): String {
        if (value.startsWith("secret.")) {
            val name = value.removePrefix("secret.")
            return "${packageName(spec)}.Secrets.$name"
        }
        return kotlinLiteral(value)
    }

    private fun kotlinLiteral(value: Any?): String = buildString {
        append('"')
        for (ch in value.toString()) {
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '$' -> append("\\$")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> append(ch)
            }
        }
        append('"')
    }

    /**
     * Normalizes #RGB / #RRGGBB into a Compose ARGB literal (alpha first).
     * The previous emission appended FF *after* RGB, which placed alpha in the
     * wrong channel and produced near-transparent colors.
     */
    private fun composeArgb(hex: String?): String {
        val raw = hex?.removePrefix("#").orEmpty()
        val rgb = when (raw.length) {
            3 -> raw.map { "$it$it" }.joinToString("")
            6 -> raw
            else -> "1B5E20"
        }
        val valid = rgb.all { it.isDigit() || it in 'a'..'f' || it in 'A'..'F' }
        return "0xFF${if (valid) rgb.uppercase() else "1B5E20"}"
    }
}