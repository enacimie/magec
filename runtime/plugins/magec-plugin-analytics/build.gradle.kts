plugins {
    id("magec.android-feature")
}

android {
    namespace = "com.magec.runtime.plugins.analytics"
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.serialization.json)
}
