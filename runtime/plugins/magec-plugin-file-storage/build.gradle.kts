plugins {
    id("magec.android-feature")
}

android {
    namespace = "com.magec.runtime.plugins.file_storage"
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.coroutines.core)
    implementation(libs.kotlinx.serialization.json)
}
