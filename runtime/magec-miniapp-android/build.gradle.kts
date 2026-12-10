plugins {
    id("magec.android-feature")
}

android {
    namespace = "com.magec.runtime.miniapp"
    testOptions {
        unitTests {
            // Compose UI tests en JVM (Robolectric) necesitan recursos reales.
            isIncludeAndroidResources = true
        }
    }
}

// Los UI tests (Robolectric + ui-test-manifest, debug-only) no se ejecutan
// en el variant release: el manifest de test solo existe en debug.
androidComponents {
    beforeVariants(selector().withBuildType("release")) { variant ->
        variant.enableUnitTest = false
    }
}

dependencies {
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.kaml)
    implementation(libs.coroutines.core)
    implementation(libs.kotlinx.serialization.json)
    // P8: `items.image` en listas de mini-app (AsyncImage como en CRUD nativo).
    implementation(libs.coil.compose)

    testImplementation(libs.junit.api)
    testRuntimeOnly(libs.junit.engine)
    testRuntimeOnly(libs.junit.launcher)
    // UI tests del host Compose: JUnit4 + Robolectric (los tests existentes
    // son JUnit5; el vintage engine corre ambos en la misma plataforma).
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    testImplementation(libs.robolectric)
    testRuntimeOnly(libs.junit.vintage)
    debugImplementation(libs.compose.ui.test.manifest)
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
}
