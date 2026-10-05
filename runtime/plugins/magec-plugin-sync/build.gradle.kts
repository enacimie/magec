plugins {
    id("magec.android-feature")
}

android {
    namespace = "com.magec.runtime.plugins.sync"
}

dependencies {
    implementation(libs.workmanager)
}
