plugins {
    id("magec.android-feature")
}

android {
    namespace = "com.magec.runtime.plugins.arcade"
}

dependencies {
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.coroutines.core)
}
