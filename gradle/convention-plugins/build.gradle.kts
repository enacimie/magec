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
        register("simploidJvmLibrary") {
            id = "simploid.jvm-library"
            implementationClass = "com.simploid.convention.JvmLibraryConventionPlugin"
        }
        register("simploidAndroidLibrary") {
            id = "simploid.android-library"
            implementationClass = "com.simploid.convention.AndroidLibraryConventionPlugin"
        }
    }
}