package com.magec.codegen.gradle

import com.magec.codegen.core.BaseGenerator
import com.magec.dsl.model.AppSpec
import com.magec.dsl.model.Backend
import java.nio.file.Files
import java.nio.file.Path

class GradleGenerator(
    /** Consume com.magec:magec-runtime-android from mavenLocal (AAR) in
     *  stead of the copied-sources composite module. */
    private val useRuntimeArtifact: Boolean = false,
) : BaseGenerator() {

    companion object {
        /**
         * Minimum `compileSdk` required by the bundled androidx dependencies
         * (androidx.core 1.15.0 needs 35). A spec may legitimately target a
         * lower API; compilation uses whichever of that target or this floor
         * is higher, so a lower `targetSdk` never breaks the build.
         */
        const val MIN_COMPILE_SDK = 35
    }

    private fun compileSdkFor(spec: AppSpec): Int =
        maxOf(spec.app.targetSdkInt, MIN_COMPILE_SDK)

    override fun generate(spec: AppSpec, outputDir: Path): List<Path> {
        val generated = mutableListOf<Path>()
        generated.add(generateSettingsGradle(spec, outputDir))
        generated.add(generateRootBuildGradle(spec, outputDir))
        generated.add(generateAppBuildGradle(spec, outputDir))
        generated.add(generateGradleProperties(spec, outputDir))
        generated.add(generateVersionCatalog(spec, outputDir))
        generated.add(generateProguardRules(spec, outputDir))
        generated.add(generateGradlew(spec, outputDir))
        generated.add(generateWrapperProperties(spec, outputDir))
        if (!useRuntimeArtifact) {
            generated.add(generateRuntimeBuildGradle(spec, outputDir))
        }
        return generated
    }

    private fun generateSettingsGradle(spec: AppSpec, outputDir: Path): Path {
        val content = buildString {
            appendLine("pluginManagement {")
            appendLine("    repositories {")
            appendLine("        google()")
            appendLine("        mavenCentral()")
            appendLine("        gradlePluginPortal()")
            appendLine("    }")
            appendLine("}")
            appendLine()
            appendLine("dependencyResolutionManagement {")
            appendLine("    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)")
            appendLine("    repositories {")
            if (useRuntimeArtifact) {
                appendLine("        mavenLocal()")
            }
            appendLine("        google()")
            appendLine("        mavenCentral()")
            appendLine("    }")
            appendLine("}")
            appendLine()
            // Sanitized: app.name is free-form user input and must never reach
            // the Gradle script as a raw interpolated literal.
            val safeProjectName = spec.app.name.lowercase()
                .map { if (it.isLetterOrDigit()) it else '-' }
                .joinToString("")
                .trim('-')
                .ifEmpty { "magec-app" }
            appendLine("rootProject.name = \"$safeProjectName\"")
            appendLine("include(\":app\")")
            if (!useRuntimeArtifact) {
                appendLine("include(\":magec-runtime\")")
            }
        }
        val path = outputDir.resolve("settings.gradle.kts")
        Files.createDirectories(path.parent)
        Files.writeString(path, content)
        return path
    }

    private fun generateRootBuildGradle(spec: AppSpec, outputDir: Path): Path {
        val content = buildString {
            appendLine("plugins {")
            appendLine("    alias(libs.plugins.android.application) apply false")
            appendLine("    alias(libs.plugins.kotlin.android) apply false")
            appendLine("    alias(libs.plugins.kotlin.compose) apply false")
            appendLine("    alias(libs.plugins.kotlin.serialization) apply false")
            appendLine("    alias(libs.plugins.ksp) apply false")
            appendLine("}")
        }
        val path = outputDir.resolve("build.gradle.kts")
        Files.writeString(path, content)
        return path
    }

    private fun generateAppBuildGradle(spec: AppSpec, outputDir: Path): Path {
        val hasBackend = spec.data?.backend == Backend.REST
        val hasSettings = spec.settings.isNotEmpty()

        val content = buildString {
            appendLine("plugins {")
            appendLine("    alias(libs.plugins.android.application)")
            appendLine("    alias(libs.plugins.kotlin.android)")
            appendLine("    alias(libs.plugins.kotlin.compose)")
            appendLine("    alias(libs.plugins.kotlin.serialization)")
            appendLine("    alias(libs.plugins.ksp)")
            appendLine("}")
            appendLine()
            appendLine("android {")
            appendLine("    namespace = \"${spec.app.id}\"")
            appendLine("    compileSdk = ${compileSdkFor(spec)}")
            appendLine()
            appendLine("    defaultConfig {")
            appendLine("        applicationId = \"${spec.app.id}\"")
            appendLine("        minSdk = ${spec.app.minSdk}")
            appendLine("        targetSdk = ${spec.app.targetSdkInt}")
            appendLine("        versionCode = ${spec.app.versionCode}")
            appendLine("        versionName = \"${spec.app.version}\"")
            appendLine("    }")
            appendLine()
            appendLine("    buildTypes {")
            appendLine("        release {")
            appendLine("            isMinifyEnabled = true")
            appendLine("            proguardFiles(getDefaultProguardFile(\"proguard-android-optimize.txt\"), \"proguard-rules.pro\")")
            appendLine("        }")
            appendLine("    }")
            appendLine()
            appendLine("    compileOptions {")
            appendLine("        sourceCompatibility = JavaVersion.VERSION_17")
            appendLine("        targetCompatibility = JavaVersion.VERSION_17")
            appendLine("    }")
            appendLine()
            appendLine("    buildFeatures {")
            appendLine("        compose = true")
            appendLine("        buildConfig = true")
            appendLine("    }")
            appendLine("}")
            appendLine()
            appendLine("kotlin {")
            appendLine("    compilerOptions {")
            appendLine("        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)")
            appendLine("    }")
            appendLine("}")
            appendLine()
            appendLine("dependencies {")
            appendLine("    implementation(platform(libs.compose.bom))")
            appendLine("    implementation(libs.compose.ui)")
            appendLine("    implementation(libs.compose.ui.graphics)")
            appendLine("    implementation(libs.compose.ui.tooling.preview)")
            appendLine("    implementation(libs.compose.material3)")
            if (com.magec.codegen.core.CodegenUtils.canUseCoreIcons(spec)) {
                appendLine("    // All icons used are in the core set — avoids the ~20 MB extended artifact in debug builds.")
                appendLine("    implementation(libs.compose.material.icons.core)")
            } else {
                appendLine("    implementation(libs.compose.material.icons)")
            }
            appendLine("    implementation(libs.compose.navigation)")
            appendLine()
            appendLine("    implementation(libs.androidx.core.ktx)")
            appendLine("    implementation(libs.androidx.lifecycle.viewmodel)")
            appendLine("    implementation(libs.androidx.lifecycle.runtime.compose)")
            appendLine("    implementation(libs.androidx.activity.compose)")
            appendLine("    implementation(libs.androidx.splash)")
            appendLine()
            appendLine("    implementation(libs.room.runtime)")
            appendLine("    implementation(libs.room.ktx)")
            appendLine("    ksp(libs.room.compiler)")
            appendLine()
            appendLine("    implementation(libs.koin.android)")
            appendLine("    implementation(libs.koin.compose)")
            appendLine()
            if (hasBackend) {
                appendLine("    implementation(libs.ktor.client.core)")
                appendLine("    implementation(libs.ktor.client.okhttp)")
                appendLine("    implementation(libs.ktor.client.content.negotiation)")
                appendLine("    implementation(libs.ktor.serialization.json)")
                appendLine("    implementation(libs.ktor.client.auth)")
                appendLine()
            }
            // Paging is never referenced by generated/runtime sources.
            val hasImages = spec.entities.values.any { e ->
                e.fields.values.any { it.type == com.magec.dsl.model.FieldType.IMAGE }
            }
            if (hasImages) {
                appendLine("    implementation(libs.coil.compose)")
            }
            appendLine("    implementation(libs.coroutines.android)")
            appendLine("    implementation(libs.kotlinx.serialization.json)")
            appendLine()
            if (hasSettings) {
                appendLine("    implementation(libs.datastore.preferences)")
                appendLine()
            }
            if (useRuntimeArtifact) {
                appendLine("    implementation(\"com.magec:magec-runtime-android:${com.magec.codegen.core.CodegenUtils.PLATFORM_VERSION}\")")
                // Compile by need: only the plugins declared in
                // app.yaml enter the APK. Without a declaration, its code is not even
                // descarga ni se compila.
                for (plugin in spec.plugins) {
                    val entry = com.magec.dsl.model.PluginCatalog.find(plugin.id) ?: continue
                    appendLine("    implementation(\"com.magec:${entry.artifactId}:${com.magec.codegen.core.CodegenUtils.PLATFORM_VERSION}\")")
                }
            } else {
                appendLine("    implementation(project(\":magec-runtime\"))")
            }
            appendLine()
            appendLine("    debugImplementation(libs.compose.ui.tooling)")
            appendLine("}")
        }

        val appDir = outputDir.resolve("app")
        Files.createDirectories(appDir)
        val path = appDir.resolve("build.gradle.kts")
        Files.writeString(path, content)
        return path
    }

    private fun generateGradleProperties(spec: AppSpec, outputDir: Path): Path {
        val content = buildString {
            appendLine("android.useAndroidX=true")
            appendLine("org.gradle.jvmargs=-Xmx2g -XX:MaxMetaspaceSize=512m")
            appendLine("org.gradle.parallel=true")
            appendLine("org.gradle.caching=true")
            appendLine("kotlin.code.style=official")
        }
        val path = outputDir.resolve("gradle.properties")
        Files.writeString(path, content)
        return path
    }

    private fun generateVersionCatalog(spec: AppSpec, outputDir: Path): Path {
        val content = buildString {
            appendLine("[versions]")
            appendLine("kotlin = \"2.3.21\"")
            appendLine("agp = \"8.9.0\"")
            appendLine("compose-bom = \"2025.01.00\"")
            appendLine("compose-navigation = \"2.8.5\"")
            appendLine("koin = \"4.0.1\"")
            appendLine("room = \"2.7.1\"")
            appendLine("ksp = \"2.3.7\"")
            appendLine("ktor = \"3.0.3\"")
            appendLine("paging = \"3.3.5\"")
            appendLine("coil = \"2.7.0\"")
            appendLine("datastore = \"1.1.2\"")
            appendLine("workmanager = \"2.10.0\"")
            appendLine("mlkit = \"17.0.3\"")
            appendLine("coroutines = \"1.9.0\"")
            appendLine("serialization = \"1.7.3\"")
            appendLine("kaml = \"0.104.0\"")
            appendLine("security-crypto = \"1.1.0-alpha06\"")
            appendLine("core-ktx = \"1.15.0\"")
            appendLine("lifecycle = \"2.8.7\"")
            appendLine("activity-compose = \"1.9.3\"")
            appendLine("material3 = \"1.3.1\"")
            appendLine("splash = \"1.0.1\"")
            appendLine()
            appendLine("[libraries]")
            appendLine("compose-bom = { module = \"androidx.compose:compose-bom\", version.ref = \"compose-bom\" }")
            appendLine("compose-ui = { module = \"androidx.compose.ui:ui\" }")
            appendLine("compose-ui-graphics = { module = \"androidx.compose.ui:ui-graphics\" }")
            appendLine("compose-ui-tooling = { module = \"androidx.compose.ui:ui-tooling\" }")
            appendLine("compose-ui-tooling-preview = { module = \"androidx.compose.ui:ui-tooling-preview\" }")
            appendLine("compose-material3 = { module = \"androidx.compose.material3:material3\", version.ref = \"material3\" }")
            appendLine("compose-material-icons = { module = \"androidx.compose.material:material-icons-extended\" }")
            appendLine("compose-material-icons-core = { module = \"androidx.compose.material:material-icons-core\" }")
            appendLine("compose-navigation = { module = \"androidx.navigation:navigation-compose\", version.ref = \"compose-navigation\" }")
            appendLine("androidx-core-ktx = { module = \"androidx.core:core-ktx\", version.ref = \"core-ktx\" }")
            appendLine("androidx-lifecycle-viewmodel = { module = \"androidx.lifecycle:lifecycle-viewmodel-ktx\", version.ref = \"lifecycle\" }")
            appendLine("androidx-lifecycle-runtime-compose = { module = \"androidx.lifecycle:lifecycle-runtime-compose\", version.ref = \"lifecycle\" }")
            appendLine("androidx-activity-compose = { module = \"androidx.activity:activity-compose\", version.ref = \"activity-compose\" }")
            appendLine("androidx-splash = { module = \"androidx.core:core-splashscreen\", version.ref = \"splash\" }")
            appendLine("room-runtime = { module = \"androidx.room:room-runtime\", version.ref = \"room\" }")
            appendLine("room-compiler = { module = \"androidx.room:room-compiler\", version.ref = \"room\" }")
            appendLine("room-ktx = { module = \"androidx.room:room-ktx\", version.ref = \"room\" }")
            appendLine("koin-android = { module = \"io.insert-koin:koin-android\", version.ref = \"koin\" }")
            appendLine("koin-compose = { module = \"io.insert-koin:koin-androidx-compose\", version.ref = \"koin\" }")
            appendLine("ktor-client-core = { module = \"io.ktor:ktor-client-core\", version.ref = \"ktor\" }")
            appendLine("ktor-client-okhttp = { module = \"io.ktor:ktor-client-okhttp\", version.ref = \"ktor\" }")
            appendLine("ktor-client-content-negotiation = { module = \"io.ktor:ktor-client-content-negotiation\", version.ref = \"ktor\" }")
            appendLine("ktor-serialization-json = { module = \"io.ktor:ktor-serialization-kotlinx-json\", version.ref = \"ktor\" }")
            appendLine("ktor-client-auth = { module = \"io.ktor:ktor-client-auth\", version.ref = \"ktor\" }")
            appendLine("ktor-client-logging = { module = \"io.ktor:ktor-client-logging\", version.ref = \"ktor\" }")
            appendLine("paging-runtime = { module = \"androidx.paging:paging-runtime-ktx\", version.ref = \"paging\" }")
            appendLine("paging-compose = { module = \"androidx.paging:paging-compose\", version.ref = \"paging\" }")
            appendLine("coil-compose = { module = \"io.coil-kt:coil-compose\", version.ref = \"coil\" }")
            appendLine("datastore-preferences = { module = \"androidx.datastore:datastore-preferences\", version.ref = \"datastore\" }")
            appendLine("workmanager = { module = \"androidx.work:work-runtime-ktx\", version.ref = \"workmanager\" }")
            appendLine("mlkit-translate = { module = \"com.google.mlkit:translate\", version.ref = \"mlkit\" }")
            appendLine("coroutines-core = { module = \"org.jetbrains.kotlinx:kotlinx-coroutines-core\", version.ref = \"coroutines\" }")
            appendLine("coroutines-android = { module = \"org.jetbrains.kotlinx:kotlinx-coroutines-android\", version.ref = \"coroutines\" }")
            appendLine("kotlinx-serialization-json = { module = \"org.jetbrains.kotlinx:kotlinx-serialization-json\", version.ref = \"serialization\" }")
            appendLine("kaml = { module = \"com.charleskorn.kaml:kaml\", version.ref = \"kaml\" }")
            appendLine("security-crypto = { module = \"androidx.security:security-crypto\", version.ref = \"security-crypto\" }")
            appendLine()
            appendLine("[plugins]")
            appendLine("android-application = { id = \"com.android.application\", version.ref = \"agp\" }")
            appendLine("kotlin-android = { id = \"org.jetbrains.kotlin.android\", version.ref = \"kotlin\" }")
            appendLine("kotlin-compose = { id = \"org.jetbrains.kotlin.plugin.compose\", version.ref = \"kotlin\" }")
            appendLine("kotlin-serialization = { id = \"org.jetbrains.kotlin.plugin.serialization\", version.ref = \"kotlin\" }")
            appendLine("ksp = { id = \"com.google.devtools.ksp\", version.ref = \"ksp\" }")
        }

        val gradleDir = outputDir.resolve("gradle")
        Files.createDirectories(gradleDir)
        val path = gradleDir.resolve("libs.versions.toml")
        Files.writeString(path, content)
        return path
    }

    private fun generateProguardRules(spec: AppSpec, outputDir: Path): Path {
        val content = buildString {
            appendLine("# Magec generated proguard rules")
            appendLine("# Keep Room entities")
            appendLine("-keep class ${spec.app.id}.generated.entity.** { *; }")
            appendLine()
            appendLine("# Keep kotlinx.serialization")
            appendLine("-keepattributes *Annotation*, InnerClasses")
            appendLine("-dontnote kotlinx.serialization.AnnotationsKt")
            appendLine("-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }")
            appendLine("-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }")
            appendLine("-keep,includedescriptorclasses class ${spec.app.id}.generated.**${'$'}${'$'}serializer { *; }")
            appendLine("-keepclassmembers class ${spec.app.id}.generated.** { *** Companion; }")
            appendLine("-keepclasseswithmembers class ${spec.app.id}.generated.** { kotlinx.serialization.KSerializer serializer(...); }")
            appendLine()
            // Ktor ships its own consumer rules; silence optional deps.
            appendLine("-dontwarn io.ktor.**")
            appendLine()
            // Koin ships consumer rules (3.5+) covering service loading.
            appendLine("-dontwarn org.koin.**")
            appendLine()
            // Keep runtime identifiers (crash-report readability) while
            // letting R8 shrink unused bodies.
            appendLine("-keepnames class com.magec.runtime.** { *; }")
            appendLine()
            // Optional compile-only annotations referenced by transitive
            // dependencies (Tink via security-crypto). Absent from the
            // classpath; safe to ignore during shrinking.
            appendLine("# Optional annotations (compile-only, not on classpath)")
            appendLine("-dontwarn com.google.errorprone.annotations.**")
            appendLine("-dontwarn javax.annotation.**")
            appendLine("-dontwarn org.checkerframework.**")
        }

        val appDir = outputDir.resolve("app")
        Files.createDirectories(appDir)
        val path = appDir.resolve("proguard-rules.pro")
        Files.writeString(path, content)
        return path
    }

    private fun generateGradlew(spec: AppSpec, outputDir: Path): Path {
        val content = buildString {
            appendLine("#!/bin/sh")
            appendLine()
            appendLine("#")
            appendLine("# Gradle start up script for POSIX generated by Magec")
            appendLine("#")
            appendLine()
            appendLine("APP_NAME=\"Gradle\"")
            appendLine("APP_BASE_NAME=\$(basename \"\$0\")")
            appendLine()
            appendLine("DEFAULT_JVM_OPTS='\"-Xmx64m\" \"-Xms64m\"'")
            appendLine()
            appendLine("MAX_FD=maximum")
            appendLine()
            appendLine("warn () {")
            appendLine("    echo \"\$*\"")
            appendLine("} >&2")
            appendLine()
            appendLine("die () {")
            appendLine("    echo")
            appendLine("    echo \"\$*\"")
            appendLine("    echo")
            appendLine("    exit 1")
            appendLine("} >&2")
            appendLine()
            appendLine("# Determine the Java command to use to start the JVM.")
            appendLine("if [ -n \"\$JAVA_HOME\" ] ; then")
            appendLine("    if [ -x \"\$JAVA_HOME/jre/sh/java\" ] ; then")
            appendLine("        JAVACMD=\$JAVA_HOME/jre/sh/java")
            appendLine("    else")
            appendLine("        JAVACMD=\$JAVA_HOME/bin/java")
            appendLine("    fi")
            appendLine("    if [ ! -x \"\$JAVACMD\" ] ; then")
            appendLine("        die \"ERROR: JAVA_HOME is set to an invalid directory: \$JAVA_HOME\"")
            appendLine("    fi")
            appendLine("else")
            appendLine("    JAVACMD=java")
            appendLine("    if ! command -v java >/dev/null 2>&1 ; then")
            appendLine("        die \"ERROR: JAVA_HOME is not set and no 'java' command could be found in your PATH.\"")
            appendLine("    fi")
            appendLine("fi")
            appendLine()
            appendLine("# Resolve links")
            appendLine("PRG=\"\$0\"")
            appendLine("while [ -h \"\$PRG\" ] ; do")
            appendLine("    ls=\$(ls -ld \"\$PRG\")")
            appendLine("    link=\$(expr \"\$ls\" : '.*-> \\(.*\\)$')")
            appendLine("    if expr \"\$link\" : '/.*' > /dev/null; then")
            appendLine("        PRG=\"\$link\"")
            appendLine("    else")
            appendLine("        PRG=\$(dirname \"\$PRG\")/\"\$link\"")
            appendLine("    fi")
            appendLine("done")
            appendLine("SAVED=\"\$(pwd)\"")
            appendLine("cd \"\$(dirname \"\$PRG\")/\" >/dev/null")
            appendLine("APP_HOME=\$(pwd -P)")
            appendLine("cd \"\$SAVED\" >/dev/null")
            appendLine()
            appendLine("CLASSPATH=\$APP_HOME/gradle/wrapper/gradle-wrapper.jar")
            appendLine()
            appendLine("exec \"\$JAVACMD\" \\")
            appendLine("    \$DEFAULT_JVM_OPTS \\")
            appendLine("    \$JAVA_OPTS \\")
            appendLine("    \$GRADLE_OPTS \\")
            appendLine("    \"-Dorg.gradle.appname=\$APP_BASE_NAME\" \\")
            appendLine("    -classpath \"\$CLASSPATH\" \\")
            appendLine("    org.gradle.wrapper.GradleWrapperMain \\")
            appendLine("    \"\$@\"")
        }

        val path = outputDir.resolve("gradlew")
        Files.writeString(path, content)
        path.toFile().setExecutable(true)
        return path
    }

    private fun generateWrapperProperties(spec: AppSpec, outputDir: Path): Path {
        val content = buildString {
            appendLine("distributionBase=GRADLE_USER_HOME")
            appendLine("distributionPath=wrapper/dists")
            appendLine("distributionUrl=https\\://services.gradle.org/distributions/gradle-9.6.1-bin.zip")
            appendLine("networkTimeout=10000")
            appendLine("validateDistributionUrl=true")
            appendLine("zipStoreBase=GRADLE_USER_HOME")
            appendLine("zipStorePath=wrapper/dists")
        }

        val wrapperDir = outputDir.resolve("gradle/wrapper")
        Files.createDirectories(wrapperDir)
        val path = wrapperDir.resolve("gradle-wrapper.properties")
        Files.writeString(path, content)
        return path
    }

    private fun generateRuntimeBuildGradle(spec: AppSpec, outputDir: Path): Path {
        val runtimeDir = outputDir.resolve("magec-runtime")
        Files.createDirectories(runtimeDir)

        val content = buildString {
            appendLine("plugins {")
            appendLine("    id(\"com.android.library\")")
            appendLine("    id(\"org.jetbrains.kotlin.android\")")
            appendLine("    id(\"org.jetbrains.kotlin.plugin.compose\")")
            appendLine("    id(\"org.jetbrains.kotlin.plugin.serialization\")")
            appendLine("}")
            appendLine()
            appendLine("android {")
            appendLine("    namespace = \"com.magec.runtime\"")
            appendLine("    compileSdk = 35")
            appendLine()
            appendLine("    defaultConfig {")
            appendLine("        minSdk = ${spec.app.minSdk}")
            appendLine("    }")
            appendLine()
            appendLine("    compileOptions {")
            appendLine("        sourceCompatibility = JavaVersion.VERSION_17")
            appendLine("        targetCompatibility = JavaVersion.VERSION_17")
            appendLine("    }")
            appendLine()
            appendLine("    buildFeatures {")
            appendLine("        compose = true")
            appendLine("    }")
            appendLine("}")
            appendLine()
            appendLine("kotlin {")
            appendLine("    compilerOptions {")
            appendLine("        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)")
            appendLine("    }")
            appendLine("}")
            appendLine()
            appendLine("dependencies {")
            appendLine("    implementation(platform(libs.compose.bom))")
            appendLine("    implementation(libs.compose.ui)")
            appendLine("    implementation(libs.compose.ui.graphics)")
            appendLine("    implementation(libs.compose.material3)")
            if (com.magec.codegen.core.CodegenUtils.canUseCoreIcons(spec)) {
                appendLine("    // All icons used are in the core set — avoids the ~20 MB extended artifact in debug builds.")
                appendLine("    implementation(libs.compose.material.icons.core)")
            } else {
                appendLine("    implementation(libs.compose.material.icons)")
            }
            appendLine("    implementation(libs.androidx.core.ktx)")
            appendLine("    implementation(libs.androidx.lifecycle.viewmodel)")
            appendLine("    implementation(libs.androidx.lifecycle.runtime.compose)")
            appendLine("    implementation(libs.room.runtime)")
            appendLine("    implementation(libs.room.ktx)")
            appendLine("    implementation(libs.koin.android)")
            appendLine("    implementation(libs.ktor.client.core)")
            appendLine("    implementation(libs.ktor.client.okhttp)")
            appendLine("    implementation(libs.ktor.client.content.negotiation)")
            appendLine("    implementation(libs.ktor.serialization.json)")
            appendLine("    implementation(libs.ktor.client.logging)")
            appendLine("    implementation(libs.datastore.preferences)")
            // kaml is only used by the mini-app runtime: without the capability
            // declared it is not compiled (same rule as artifact mode).
            if (spec.plugins.any { it.id == "miniapps" }) {
                appendLine("    implementation(libs.kaml)")
            }
            appendLine("    implementation(libs.compose.navigation)")
            appendLine("    implementation(libs.coroutines.core)")
            appendLine("    implementation(libs.coroutines.android)")
            appendLine("    implementation(libs.kotlinx.serialization.json)")
            appendLine("    implementation(libs.security.crypto)")
            if (spec.plugins.any { it.id == "translate" }) {
                appendLine("    implementation(libs.mlkit.translate)")
            }
            appendLine("}")
        }

        val path = runtimeDir.resolve("build.gradle.kts")
        Files.writeString(path, content)
        return path
    }
}