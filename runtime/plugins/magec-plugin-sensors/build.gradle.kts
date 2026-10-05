plugins {
    id("magec.android-feature")
}

android {
    namespace = "com.magec.runtime.plugins.sensors"
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
}
