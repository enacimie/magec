plugins {
    id("magec.android-feature")
}

android {
    namespace = "com.magec.runtime.plugins.translate"
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.coroutines.core)
    implementation(libs.mlkit.translate)
}
