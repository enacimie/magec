plugins {
    id("magec.android-feature")
}

android {
    namespace = "com.magec.runtime.plugins.http"
}

dependencies {
    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.coroutines.core)
}
