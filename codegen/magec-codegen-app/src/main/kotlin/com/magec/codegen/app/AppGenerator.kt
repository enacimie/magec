package com.magec.codegen.app

import com.magec.codegen.core.BaseGenerator
import com.magec.codegen.core.CodegenUtils
import com.magec.codegen.core.CodegenUtils.addAppImports
import com.magec.codegen.core.CodegenUtils.addNavImports
import com.magec.dsl.model.AppSpec
import com.magec.dsl.model.Backend
import com.magec.dsl.model.fieldNames
import com.magec.dsl.model.NavigationType
import com.magec.dsl.model.PluginCatalog
import com.magec.dsl.model.ScreenType
import com.squareup.kotlinpoet.AnnotationSpec
import com.squareup.kotlinpoet.ClassName
import com.squareup.kotlinpoet.CodeBlock
import com.squareup.kotlinpoet.FileSpec
import com.squareup.kotlinpoet.FunSpec
import com.squareup.kotlinpoet.KModifier
import com.squareup.kotlinpoet.LambdaTypeName
import com.squareup.kotlinpoet.MemberName
import com.squareup.kotlinpoet.ParameterSpec
import com.squareup.kotlinpoet.ParameterizedTypeName.Companion.parameterizedBy
import com.squareup.kotlinpoet.PropertySpec
import com.squareup.kotlinpoet.TypeSpec
import com.squareup.kotlinpoet.UNIT
import com.squareup.kotlinpoet.joinToCode
import java.nio.file.Path

class AppGenerator(
    /**
     * F6: values of the secrets declared in app.yaml, resolved at build
     * from `.env.local`/the environment. They are injected as constants in `Secrets.kt`.
     */
    private val secrets: Map<String, String> = emptyMap(),
) : BaseGenerator() {

    /** Plugins with a `MagecPlugin` class declared in the spec. */
    private val AppSpec.codePlugins: List<Pair<com.magec.dsl.model.PluginRef, PluginCatalog.Entry>>
        get() = plugins.mapNotNull { ref ->
            PluginCatalog.find(ref.id)
                ?.takeIf { it.kind == PluginCatalog.Kind.CODE_PLUGIN && it.className != null }
                ?.let { ref to it }
        }

    /** True when the app declares the mini-apps capability (`plugins: [miniapps]`). */
    private val AppSpec.hasMiniApps: Boolean
        get() = plugins.any { PluginCatalog.find(it.id)?.kind == PluginCatalog.Kind.CAPABILITY }

    // Shared type references for `%T`: KotlinPoet manages the
    // imports (previously qualified names were hand-written in the code).
    private val koinType = ClassName("org.koin.java", "KoinJavaComponent")
    private val pluginRegistryType = ClassName("com.magec.runtime.plugin", "PluginRegistry")
    private val navArgument = MemberName("androidx.navigation", "navArgument")
    private val pluginScreenRoute = MemberName("com.magec.runtime.plugin", "PluginScreenRoute")
    private val fileType = ClassName("java.io", "File")

    // Top-level composables: `MemberName` (KotlinPoet imports them the same).
    private val rememberDrawerState = MemberName("androidx.compose.material3", "rememberDrawerState")
    private val rememberCoroutineScope = MemberName("androidx.compose.runtime", "rememberCoroutineScope")
    private val modalNavigationDrawer = MemberName("androidx.compose.material3", "ModalNavigationDrawer")
    private val modalDrawerSheet = MemberName("androidx.compose.material3", "ModalDrawerSheet")
    private val navigationDrawerItem = MemberName("androidx.compose.material3", "NavigationDrawerItem")
    private val miniAppScreenHost = MemberName("com.magec.runtime.miniapp", "MiniAppScreenHost")
    private val navDeepLink = MemberName("androidx.navigation", "navDeepLink")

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
     * `Secrets.kt` with the constants injected at build (F6). Only generated
     * when app.yaml declares secrets; no value travels in the YAML.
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
            initPluginsFun.addStatement(
                "val registry = %T.getKoin().get<%T>()",
                koinType,
                pluginRegistryType,
            )
            for ((plugin, entry) in codePlugins) {
                val pkgSegment = entry.packageSegment
                initPluginsFun.addStatement(
                    "val %N = %T()",
                    pkgSegment,
                    ClassName("com.magec.runtime.plugins.$pkgSegment", entry.className!!),
                )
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
                    .addStatement(
                        "val manager = %T.getKoin().get<%T>()",
                        koinType,
                        ClassName("com.magec.runtime.miniapp", "MiniAppManager"),
                    )
                    .addStatement(
                        "val bundled = %T.read(this)",
                        ClassName("com.magec.runtime.miniapp", "BundledMiniApps"),
                    )
                    .addStatement("bundled.failures.forEach { failure -> android.util.Log.e(\"Magec\", \"Mini-app empaquetada no legible: \" + failure) }")
                    .addStatement("if (bundled.packages.isEmpty()) return")
                    .addStatement(
                        "%T(%T.IO).launch {",
                        ClassName("kotlinx.coroutines", "CoroutineScope"),
                        ClassName("kotlinx.coroutines", "Dispatchers"),
                    )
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

        // Life-cycle close (hook M11/B14): when the Activity is destroyed
        // because it finishes (not on rotation), the plugins release
        // their native resources. Only emitted when there are plugins to close;
        // without them it would be dead code in the APK.
        if (spec.codePlugins.isNotEmpty() || spec.hasMiniApps) {
            val onDestroyFun = FunSpec.builder("onDestroy")
                .addModifiers(KModifier.OVERRIDE)
                .addStatement("if (isFinishing) {")
                .addStatement("    runCatching {")
                .addStatement("        val failures = %T.getKoin()", koinType)
                .addStatement("            .get<%T>()", pluginRegistryType)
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
        // Announce the screen title on navigation (accessibility by construction): without this,
        // tab/destination navigation inside the same Activity is silent for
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
                funBuilder.addStatement("                icon = { Icon(imageVector = ${CodegenUtils.iconRef(tab.icon)}, contentDescription = stringResource(R.string.a11y_nav_tab_${CodegenUtils.snakeCase(tab.label)})) },")
                funBuilder.addStatement("                label = { Text(stringResource(R.string.nav_tab_${CodegenUtils.snakeCase(tab.label)})) },")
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
        } else if (nav != null && nav.type == NavigationType.RAIL) {
            // T8: real NavigationRail (previously blocked for not existing). The
            // tabs live in a side rail; the content, next to it.
            funBuilder.addStatement("val navBackStackEntry by navController.currentBackStackEntryAsState()")
            funBuilder.addStatement("val currentRoute = navBackStackEntry?.destination?.route")
            funBuilder.addStatement("Row(modifier = Modifier.fillMaxSize()) {")
            funBuilder.addStatement("    NavigationRail {")
            for (tab in nav.tabs) {
                funBuilder.addStatement("        NavigationRailItem(")
                funBuilder.addStatement("            selected = currentRoute == %S,", tab.route)
                funBuilder.addStatement("            onClick = {")
                funBuilder.addStatement("                navController.navigate(%S) {", tab.route)
                funBuilder.addStatement("                    popUpTo(navController.graph.startDestinationId) { saveState = true }")
                funBuilder.addStatement("                    launchSingleTop = true")
                funBuilder.addStatement("                    restoreState = true")
                funBuilder.addStatement("                }")
                funBuilder.addStatement("            },")
                funBuilder.addStatement("            icon = { Icon(imageVector = ${CodegenUtils.iconRef(tab.icon)}, contentDescription = stringResource(R.string.a11y_nav_tab_${CodegenUtils.snakeCase(tab.label)})) },")
                funBuilder.addStatement("            label = { Text(stringResource(R.string.nav_tab_${CodegenUtils.snakeCase(tab.label)})) },")
                funBuilder.addStatement("        )")
            }
            funBuilder.addStatement("    }")
            funBuilder.addStatement("    NavHost(")
            funBuilder.addStatement("        navController = navController,")
            funBuilder.addStatement("        startDestination = %S,", nav.start)
            funBuilder.addStatement("        modifier = Modifier.fillMaxSize(),")
            funBuilder.addStatement("    ) {")
        } else if (nav != null && nav.type == NavigationType.DRAWER) {
            funBuilder.addStatement("val navBackStackEntry by navController.currentBackStackEntryAsState()")
            funBuilder.addStatement("val currentRoute = navBackStackEntry?.destination?.route")
            funBuilder.addStatement(
                "val drawerState = %M(%T.Closed)",
                rememberDrawerState,
                ClassName("androidx.compose.material3", "DrawerValue"),
            )
            funBuilder.addStatement("val drawerScope = %M()", rememberCoroutineScope)
            funBuilder.addStatement("%M(", modalNavigationDrawer)
            funBuilder.addStatement("    drawerState = drawerState,")
            funBuilder.addStatement("    drawerContent = {")
            funBuilder.addStatement("        %M {", modalDrawerSheet)
            for (tab in nav.tabs) {
                funBuilder.addStatement("            %M(", navigationDrawerItem)
                funBuilder.addStatement("                label = { Text(stringResource(R.string.nav_tab_${CodegenUtils.snakeCase(tab.label)})) },")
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
            // A form or wizard with a parameterized route still needs its
            // record-less target: it is the creation destination (list FAB). Without
            // it, editing and creating could not coexist (device toolcheck,
            // 2026-12-12: "Edit" opened a blank form), and the bare navigation
            // crashes with "Navigation destination that matches route X cannot be
            // found" (wizard-settings device sweep, 2026-12-13: the reading-log
            // trial spec died on the FAB because only "BookForm/{id}" was
            // registered while the list navigates to "BookForm"). Detail does
            // require its parameter.
            if (screenName in parameterizedScreens && screen.type != ScreenType.FORM &&
                screen.type != ScreenType.WIZARD
            ) continue
            if (screen.type == ScreenType.PLUGIN && screen.params.isNotEmpty()) {
                funBuilder.emitParameterizedPluginScreen(screenName, screen)
                continue
            }
            funBuilder.addStatement("        composable(%S) {", screenName)
            if (screen.type == ScreenType.PLUGIN) {
                // The plugin screen replaces the generated Scaffold: without
                // this announcement, switching to its tab is silent for
                // TalkBack (Layer 4 audit of the Voice tab, 2026-12-12).
                funBuilder.addStatement(
                    "            LaunchedEffect(Unit) { a11yView.announceForAccessibility(a11yContext.getString(R.string.screen_${CodegenUtils.snakeCase(screenName)}_title)) }",
                )
            }
            funBuilder.emitScreenBody(screenName, screen, screenPkg, navigateLambda)
            funBuilder.addStatement("        }")
        }

        if (nav != null) {
            for ((routeName, route) in nav.routes) {
                val composableName = CodegenUtils.screenClassName(route.screen)
                val viewModelName = CodegenUtils.viewModelClassName(route.screen)
                val screenDef = spec.screens[route.screen]

                val deepLinkList = route.deepLinks.filter { it.isNotBlank() }
                val deepLinkArgs = deepLinkList
                    .map { CodeBlock.of("%M { uriPattern = %S }", navDeepLink, "magec://${spec.app.id}/$it") }
                    .joinToCode(", ")
                val deepLinksParam =
                    if (deepLinkList.isEmpty()) CodeBlock.of("")
                    else CodeBlock.of(", deepLinks = listOf(%L)", deepLinkArgs)
                if (route.params.isNotEmpty()) {
                    val routePattern = "$routeName/{${route.params.keys.joinToString("/")}}"
                    funBuilder.addStatement("        composable(route = %S%L) { backStackEntry ->", routePattern, deepLinksParam)
                    for (param in route.params.keys) {
                        funBuilder.addStatement("            val $param = backStackEntry.arguments?.getString(%S) ?: return@composable", param)
                    }
                    funBuilder.addStatement("            val viewModel: $screenPkg.$viewModelName = koinViewModel()")
                    funBuilder.addStatement("            LaunchedEffect(Unit) { a11yView.announceForAccessibility(a11yContext.getString(R.string.screen_${CodegenUtils.snakeCase(route.screen)}_title)) }")
                    // The first declared parameter is the record id
                    // (validado: detail/form admiten exactamente uno).
                    val recordParam = route.params.keys.first()
                    if (screenDef?.type == ScreenType.DETAIL) {
                        funBuilder.addStatement("            LaunchedEffect($recordParam) { viewModel.loadItem($recordParam) }")
                    } else if (screenDef?.type == ScreenType.FORM || screenDef?.type == ScreenType.WIZARD) {
                        // Wizards emit the same form ViewModel (loadForEdit exists),
                        // so an id-bearing wizard route must load the record too.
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

        // Register factory plugin screens dynamically
        if (spec.codePlugins.isNotEmpty()) {
            funBuilder.addStatement("        // Plugin screens (registered dynamically)")
            funBuilder.addStatement("        val pluginRegistry = %T.getKoin().get<%T>()", koinType, pluginRegistryType)
            funBuilder.addStatement("        val pluginScreens = pluginRegistry.activeScreens()")
            funBuilder.addStatement("        pluginScreens.forEach { screen ->")
            // NOTE: the composable lambda parameter is a NavBackStackEntry;
            // capture the outer NavController instead (no shadowing).
            funBuilder.addStatement("            composable(screen.route) {")
            // Plugin screens replace the composed screen: without
            // this announcement, switching to a plugin tab is silent
            // for TalkBack (Layer 4 audit of the Voice tab, 2026-12-12).
            funBuilder.addStatement("                LaunchedEffect(screen.route) { a11yView.announceForAccessibility(a11yContext.getString(R.string.a11y_screen_changed)) }")
            funBuilder.addStatement("                screen.composable(navController)")
            funBuilder.addStatement("            }")
            funBuilder.addStatement("        }")
        }

        // Register installed mini-app screens (Phase 2) dynamically.
        // Only when the app declares the `miniapps` capability in app.yaml:
        // the mini-app runtime is a separate module and is not compiled when unused.
        if (spec.hasMiniApps) {
            funBuilder.addStatement("        // Mini-app screens (installed at runtime)")
            funBuilder.addStatement(
                "        val miniAppRegistry = %T.getKoin().get<%T>()",
                koinType,
                ClassName("com.magec.runtime.miniapp", "MiniAppRegistry"),
            )
            funBuilder.addStatement(
                "        val miniAppController = %T.getKoin().get<%T>()",
                koinType,
                ClassName("com.magec.runtime.miniapp", "MiniAppScreenController"),
            )
            funBuilder.addStatement(
                "        val miniAppExecutor = %T.getKoin().get<%T>()",
                koinType,
                ClassName("com.magec.runtime.miniapp", "MiniAppActionExecutor"),
            )
            funBuilder.addStatement("        miniAppRegistry.getRoutes().forEach { route ->")
            funBuilder.addStatement("            composable(")
            funBuilder.addStatement("                route = route.route + \"?recordId={recordId}\",")
            funBuilder.addStatement("                arguments = listOf(%M(\"recordId\") { defaultValue = \"\" }),", navArgument)
            funBuilder.addStatement("            ) { entry ->")
            funBuilder.addStatement("                %M(", miniAppScreenHost)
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

        if (nav != null && (nav.type == NavigationType.BOTTOM_TABS || nav.type == NavigationType.DRAWER || nav.type == NavigationType.RAIL)) {
            funBuilder.addStatement("    }")
            funBuilder.addStatement("}")
        } else {
            funBuilder.addStatement("    }")
        }

        val file = CodegenUtils.buildFileSpec(pkg, "NavGraph") {
            addNavImports()
            addImport("androidx.compose.runtime", "LaunchedEffect")
            // Tab labels (drawer/rail/bar) via resources: zero literals.
            if (nav != null && nav.tabs.isNotEmpty()) {
                addImport("androidx.compose.ui.res", "stringResource")
            }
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
            addStatement("                %M(%S) { defaultValue = %S },", navArgument, key, screenDef.params[key] ?: "")
        }
        addStatement("            ),")
        addStatement("        ) { entry ->")
        addStatement("            LaunchedEffect(Unit) { a11yView.announceForAccessibility(a11yContext.getString(R.string.screen_${CodegenUtils.snakeCase(screenName)}_title)) }")
        addStatement("            val pluginParams = mapOf(")
        for (key in keys) {
            addStatement("                %S to (entry.arguments?.getString(%S) ?: %S),", key, key, screenDef.params[key] ?: "")
        }
        addStatement("            )")
        addStatement("            %M(", pluginScreenRoute)
        addStatement("                pluginId = %S,", screenDef.plugin ?: "")
        addStatement("                screenId = %S,", screenDef.screen ?: screenName)
        addStatement("                navController = navController,")
        addStatement("                params = pluginParams,")
        addStatement("            )")
        addStatement("        }")
    }

    /**
     * Body of a NavGraph destination for a screen. The screens
     * `type: plugin` delegan en [com.magec.runtime.plugin.PluginScreenRoute];
     * the rest uses the generated composable + ViewModel.
     */
    private fun FunSpec.Builder.emitScreenBody(
        screenName: String,
        screenDef: com.magec.dsl.model.Screen?,
        screenPkg: String,
        navigateLambda: String,
    ) {
        if (screenDef?.type == ScreenType.PLUGIN) {
            addStatement("            %M(", pluginScreenRoute)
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
        val composableType = ClassName(screenPkg, CodegenUtils.screenClassName(screenName))
        val viewModelType = ClassName(screenPkg, CodegenUtils.viewModelClassName(screenName))
        addStatement("            val viewModel: %T = koinViewModel()", viewModelType)
        addStatement("            LaunchedEffect(Unit) { a11yView.announceForAccessibility(a11yContext.getString(R.string.screen_${CodegenUtils.snakeCase(screenName)}_title)) }")
        addStatement("            %T(", composableType)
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

        val hasEntities = spec.entities.isNotEmpty()
        fileBuilder.addProperty(
            PropertySpec.builder("databaseModule", ClassName("org.koin.core.module", "Module"))
                .initializer(buildString {
                    append("module {\n")
                    if (hasEntities) {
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
                .initializer(
                    CodeBlock.builder()
                        .add("module {\n")
                        .apply {
                            for ((screenName, screen) in spec.screens) {
                                // Plugin screens have no ViewModel: their render
                                // lives in the plugin (PluginScreenRoute).
                                if (screen.type == com.magec.dsl.model.ScreenType.PLUGIN) continue
                                val vmType = ClassName(screenPkg, CodegenUtils.viewModelClassName(screenName))
                                val entity = spec.entities[screen.entity]
                                // Constructor args mirror ScreenGenerator's per-type
                                // ViewModels: entity-backed ones take their repository,
                                // settings takes the DataStore, web/login/register are
                                // parameterless. The dashboard takes one repo per distinct
                                // entity used in its widgets (not a single get()).
                                fun repoGet(name: String) = CodeBlock.of(
                                    "get<%T>()",
                                    ClassName(entityPkg, CodegenUtils.repositoryClassName(name)),
                                )
                                val deps: List<CodeBlock> = when (screen.type) {
                                    com.magec.dsl.model.ScreenType.FORM,
                                    com.magec.dsl.model.ScreenType.WIZARD,
                                    -> entity?.fields
                                        ?.filter {
                                            (it.value.type == com.magec.dsl.model.FieldType.RELATION ||
                                                it.value.type == com.magec.dsl.model.FieldType.RELATION_LIST) &&
                                                it.value.computed == null
                                        }
                                        ?.mapNotNull { (_, f) -> f.relationTo?.let(::repoGet) }
                                        ?: emptyList()
                                    com.magec.dsl.model.ScreenType.DETAIL -> entity?.fields
                                        ?.filter {
                                            (it.value.type == com.magec.dsl.model.FieldType.RELATION ||
                                                it.value.type == com.magec.dsl.model.FieldType.RELATION_LIST) &&
                                                it.value.computed == null &&
                                                it.key in screen.fieldNames
                                        }
                                        ?.mapNotNull { (_, f) -> f.relationTo?.let(::repoGet) }
                                        ?: emptyList()
                                    com.magec.dsl.model.ScreenType.DASHBOARD -> {
                                        val defaultEntity = spec.entities.keys.firstOrNull() ?: "Entity"
                                        screen.widgets.map { it.entity ?: defaultEntity }.distinct().map(::repoGet)
                                    }
                                    else -> emptyList()
                                }
                                val baseArg: CodeBlock? = when (screen.type) {
                                    com.magec.dsl.model.ScreenType.SETTINGS ->
                                        CodeBlock.of("get<%T>()", ClassName("com.magec.runtime.data", "SettingsDataStore"))
                                    com.magec.dsl.model.ScreenType.LIST,
                                    com.magec.dsl.model.ScreenType.FORM,
                                    com.magec.dsl.model.ScreenType.WIZARD,
                                    com.magec.dsl.model.ScreenType.DETAIL,
                                    -> CodeBlock.of("get()")
                                    com.magec.dsl.model.ScreenType.DASHBOARD -> deps.firstOrNull()
                                    else -> null
                                }
                                val extraDeps = if (screen.type == com.magec.dsl.model.ScreenType.DASHBOARD) {
                                    deps.drop(1)
                                } else {
                                    deps
                                }
                                val args = (listOfNotNull(baseArg) + extraDeps).joinToCode(", ")
                                add("    viewModel { %T(%L) }\n", vmType, args)
                            }
                        }
                        .add("}")
                        .build()
                )
                .build()
        )

        fileBuilder.addProperty(
            PropertySpec.builder("runtimeModule", ClassName("org.koin.core.module", "Module"))
                .initializer(
                    CodeBlock.builder()
                        .add("module {\n")
                        .add("    single { %T() }\n", pluginRegistryType)
                        .add("    single { %T() }\n", ClassName("com.magec.runtime.error", "ErrorMapper"))
                        .apply {
                            if (spec.hasMiniApps) {
                                add("    // Mini-apps (Phase 2): data, not code - installable from the store.\n")
                                add("    // Present only when app.yaml declares `plugins: [miniapps]`.\n")
                                add("    single { %T() }\n", ClassName("com.magec.runtime.miniapp", "MiniAppVerifier"))
                                add("    single {\n")
                                add("        %T(\n", ClassName("com.magec.runtime.miniapp", "MiniAppRegistry"))
                                add("            %T(\n", ClassName("com.magec.runtime.miniapp", "FileMiniAppStorage"))
                                add("                %T(androidContext().filesDir, %S)\n", fileType, "miniapps/registry.json")
                                add("            )\n")
                                add("        )\n")
                                add("    }\n")
                                add("    single {\n")
                                add("        %T(\n", ClassName("com.magec.runtime.miniapp", "MiniAppInterpreter"))
                                add("            %T(androidContext().filesDir, %S)\n", fileType, "miniapps/installed")
                                add("        )\n")
                                add("    }\n")
                                add("    single {\n")
                                add("        %T(\n", ClassName("com.magec.runtime.miniapp", "MiniAppDataStore"))
                                add("            %T(androidContext().filesDir, %S)\n", fileType, "miniapps/installed")
                                add("        )\n")
                                add("    }\n")
                                add(
                                    "    single { %T(get(), get()) }\n",
                                    ClassName("com.magec.runtime.miniapp", "MiniAppScreenController"),
                                )
                                add("    single {\n")
                                add("        %T(\n", ClassName("com.magec.runtime.miniapp", "MiniAppActionExecutor"))
                                add("            get(),\n")
                                add(
                                    "            { name, params -> get<%T>().dispatchAction(name, %T(params)) },\n",
                                    pluginRegistryType,
                                    ClassName("com.magec.runtime.plugin", "ActionInput"),
                                )
                                add("        )\n")
                                add("    }\n")
                                add("    // No store backend in this app: the downloader fails with an\n")
                                add("    // honest message. Mini-apps packaged in assets/miniapps\n")
                                add("    // install on startup (BundledMiniApps).\n")
                                add("    single {\n")
                                add("        %T(\n", ClassName("com.magec.runtime.miniapp", "MiniAppManager"))
                                add("            get(),\n")
                                add("            get(),\n")
                                add("            %T(androidContext().filesDir, %S),\n", fileType, "miniapps/installed")
                                add(
                                    "            { url -> throw %T(%S + url + %S) },\n",
                                    ClassName("com.magec.runtime.miniapp", "MiniAppException"),
                                    "Store no configurado: usa mini-apps empaquetadas en assets/miniapps o añade el backend del store (",
                                    ")",
                                )
                                add("            { get<%T>().registeredIds() },\n", pluginRegistryType)
                                add("            { get<%T>().registeredEvents() },\n", pluginRegistryType)
                                add("            { get<%T>().registeredComponentProps() },\n", pluginRegistryType)
                                add("            {\n")
                                add("                try {\n")
                                add("                    val pmContext: %T = androidContext()\n", ClassName("android.content", "Context"))
                                add("                    @Suppress(%S)\n", "DEPRECATION")
                                add(
                                    "                    val info = pmContext.packageManager.getPackageInfo(pmContext.packageName, %T.GET_PERMISSIONS)\n",
                                    ClassName("android.content.pm", "PackageManager"),
                                )
                                add("                    info.requestedPermissions?.toSet().orEmpty()\n")
                                add("                } catch (_: Exception) {\n")
                                add("                    emptySet<String>()\n")
                                add("                }\n")
                                add("            },\n")
                                add(
                                    "            { changedId -> get<%T>().clearCache(changedId) },\n",
                                    ClassName("com.magec.runtime.miniapp", "MiniAppInterpreter"),
                                )
                                add("        )\n")
                                add("    }\n")
                            }
                        }
                        .add("}")
                        .build()
                )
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
                    .initializer(
                        CodeBlock.builder()
                            .add("module {\n")
                            .add("    single {\n")
                            .add("        %T.create(\n", ClassName("com.magec.runtime.data", "HttpClientFactory"))
                            .add("            baseUrl = %S,\n", baseUrl)
                            .apply {
                                if (dataConfig?.auth == com.magec.dsl.model.AuthType.BEARER) {
                                    add("            authManager = getOrNull(),\n")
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
                                        CodeBlock.of("%T.%N", ClassName(packageName(spec), "Secrets"), secretName)
                                    } else {
                                        CodeBlock.of("%S", raw)
                                    }
                                    add("            apiKeyName = %S,\n", dataConfig.apiKeyName ?: "")
                                    add("            apiKeyValue = %L,\n", valueExpr)
                                    add("            apiKeyIn = %S,\n", dataConfig.apiKeyIn.name.lowercase())
                                }
                                add("            debug = BuildConfig.DEBUG,\n")
                                add("        )\n")
                                add("    }\n")
                                for (entityName in spec.entities.keys) {
                                    add(
                                        "    single { %T(get()) }\n",
                                        ClassName(entityPkg, CodegenUtils.apiClassName(entityName)),
                                    )
                                }
                                add("}")
                            }
                            .build()
                    )
                    .build()
            )
        }

        if (spec.settings.isNotEmpty()) {
            fileBuilder.addProperty(
                PropertySpec.builder("settingsModule", ClassName("org.koin.core.module", "Module"))
                    .initializer(
                        CodeBlock.builder()
                            .add("module {\n")
                            .add(
                                "    single { %T(androidContext()) }\n",
                                ClassName("com.magec.runtime.data", "SettingsDataStore"),
                            )
                            .add("}")
                            .build()
                    )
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

        // With the `theme` plugin declared, the mode (light/dark/system) is
        // controlled at runtime and persisted; without it, the behavior is the
        // usual one (app.yaml) and no plugin code is dragged along.
        val darkThemeParameter = ParameterSpec.builder("darkTheme", ClassName("kotlin", "Boolean"))
        if (spec.plugins.any { it.id == "theme" }) {
            darkThemeParameter.defaultValue(
                "%T.isDark(%L)",
                ClassName("com.magec.runtime.theme", "ThemeManager"),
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
     * Kotlin expression for a plugin config value: `secret.NAME`
     * becomes the generated constant (F6); the rest is a literal.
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