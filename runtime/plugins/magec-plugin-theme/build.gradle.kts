plugins {
    id("magec.android-feature")
}

android {
    namespace = "com.magec.runtime.plugins.theme"
}

dependencies {
    implementation(libs.koin.android)
}
