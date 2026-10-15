plugins {
    id("magec.android-feature")
}

android {
    namespace = "com.magec.runtime.plugins.timer"
}

dependencies {
    implementation(libs.coroutines.core)
}
