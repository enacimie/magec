plugins {
    id("magec.android-feature")
}

android {
    namespace = "com.magec.runtime.plugins.openai"
}

dependencies {
    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.coroutines.core)
}
