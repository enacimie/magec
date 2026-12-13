package com.magec.convention

import com.android.build.api.dsl.LibraryExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.api.publish.PublishingExtension
import org.gradle.api.publish.maven.MavenPublication
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.create
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinAndroidProjectExtension

/**
 * Convention for Magec feature modules: factory plugins
 * (`magec-plugin-*`) and the mini-app runtime (`magec-miniapp-android`).
 *
 * Each module is an independent AAR artifact that is only published and
 * consumed when an app declares it in `app.yaml`. This is what makes the
 * build compile only the plugins the app uses.
 *
 * - minSdk 24 (same as the runtime core) so the manifest merge does not
 *   fail in apps with a low minSdk.
 * - `api` dependency on the runtime core: the plugin exposes the SPI types
 *   (`MagecPlugin`, `PluginRegistry`) in its public API.
 * - Publishes `com.magec:<project-name>:<version>` to mavenLocal.
 */
class AndroidFeatureConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("com.android.library")
        pluginManager.apply("org.jetbrains.kotlin.android")
        pluginManager.apply("org.jetbrains.kotlin.plugin.compose")
        pluginManager.apply("org.jetbrains.kotlin.plugin.serialization")
        pluginManager.apply("maven-publish")

        extensions.configure<LibraryExtension> {
            compileSdk = 35
            defaultConfig {
                minSdk = 24
                targetSdk = 35
            }
            compileOptions {
                sourceCompatibility = JavaVersion.VERSION_17
                targetCompatibility = JavaVersion.VERSION_17
            }
            buildFeatures {
                compose = true
            }
        }

        extensions.configure<KotlinAndroidProjectExtension> {
            compilerOptions {
                jvmTarget.set(JvmTarget.JVM_17)
                freeCompilerArgs.addAll(
                    "-Xjvm-default=all",
                    "-opt-in=kotlin.RequiresOptIn",
                )
            }
        }

        val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")
        dependencies {
            "api"(project(":runtime:magec-runtime-android"))
            "implementation"(platform(libs.findLibrary("compose-bom").get()))
            "implementation"(libs.findLibrary("compose-ui").get())
            "implementation"(libs.findLibrary("compose-ui-graphics").get())
            "implementation"(libs.findLibrary("compose-material3").get())
            "implementation"(libs.findLibrary("compose-material-icons-core").get())
            "implementation"(libs.findLibrary("compose-navigation").get())
            // Plugins that resolve Context/state via Koin (keyvalue,
            // tts, sensors, theme…) lo necesitan en su classpath.
            "implementation"(libs.findLibrary("koin-android").get())

            "testImplementation"(libs.findLibrary("junit-api").get())
            "testRuntimeOnly"(libs.findLibrary("junit-engine").get())
            "testRuntimeOnly"(libs.findLibrary("junit-launcher").get())
        }

        tasks.withType<org.gradle.api.tasks.testing.Test>().configureEach {
            useJUnitPlatform()
        }

        extensions.configure<PublishingExtension> {
            publications {
                create<MavenPublication>("release") {
                    groupId = "com.magec"
                    artifactId = project.name
                    version = project.version.toString()
                    afterEvaluate { from(target.components.getByName("release")) }
                }
            }
        }
    }
}
