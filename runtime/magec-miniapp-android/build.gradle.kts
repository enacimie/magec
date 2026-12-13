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
// in the release variant: the test manifest only exists in debug.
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
    // P8: `items.image` in mini-app lists (AsyncImage like native CRUD).
    implementation(libs.coil.compose)

    testImplementation(libs.junit.api)
    testRuntimeOnly(libs.junit.engine)
    testRuntimeOnly(libs.junit.launcher)
    // UI tests of the Compose host: JUnit4 + Robolectric (the existing tests
    // are JUnit5; the vintage engine runs both on the same platform).
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    testImplementation(libs.robolectric)
    testRuntimeOnly(libs.junit.vintage)
    debugImplementation(libs.compose.ui.test.manifest)
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
}
