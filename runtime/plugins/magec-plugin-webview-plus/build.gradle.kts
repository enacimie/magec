plugins {
    id("magec.android-feature")
}

android {
    namespace = "com.magec.runtime.plugins.webviewplus"
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.coroutines.core)
}
