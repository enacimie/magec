plugins {
    `kotlin-dsl`
}

repositories {
    gradlePluginPortal()
    google()
    mavenCentral()
}

dependencies {
    implementation(libs.kotlin.gradle.plugin)
    implementation(libs.android.gradle.plugin)
}

gradlePlugin {
    plugins {
        register("magecJvmLibrary") {
            id = "magec.jvm-library"
            implementationClass = "com.magec.convention.JvmLibraryConventionPlugin"
        }
        register("magecAndroidLibrary") {
            id = "magec.android-library"
            implementationClass = "com.magec.convention.AndroidLibraryConventionPlugin"
        }
    }
}