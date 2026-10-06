plugins {
    id("magec.android-feature")
}

android {
    namespace = "com.magec.runtime.plugins.media"
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.coroutines.core)
}
