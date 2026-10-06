plugins {
    id("magec.android-feature")
}

android {
    namespace = "com.magec.runtime.plugins.alarms"
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.coroutines.core)
    implementation(libs.kotlinx.serialization.json)
}
