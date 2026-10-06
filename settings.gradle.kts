pluginManagement {
    includeBuild("gradle/convention-plugins")
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "magec"

include(":dsl:magec-dsl-schema")
include(":dsl:magec-dsl-model")
include(":dsl:magec-dsl-parser")

include(":sel:magec-sel-grammar")
include(":sel:magec-sel-parser")
include(":sel:magec-sel-transpiler")

include(":codegen:magec-codegen-core")
include(":codegen:magec-codegen-entity")
include(":codegen:magec-codegen-screen")
include(":codegen:magec-codegen-app")
include(":codegen:magec-codegen-gradle")

include(":gradle-plugin:magec-gradle-plugin")

include(":runtime:magec-runtime-android")
include(":runtime:magec-miniapp-android")

include(":runtime:plugins:magec-plugin-analytics")
include(":runtime:plugins:magec-plugin-chat")
include(":runtime:plugins:magec-plugin-file-storage")
include(":runtime:plugins:magec-plugin-i18n")
include(":runtime:plugins:magec-plugin-maps")
include(":runtime:plugins:magec-plugin-payments")
include(":runtime:plugins:magec-plugin-push")
include(":runtime:plugins:magec-plugin-social-auth")
include(":runtime:plugins:magec-plugin-sync")
include(":runtime:plugins:magec-plugin-theme")

// Port de Puntal (Fase A/C): capacidades reales
include(":runtime:plugins:magec-plugin-keyvalue")
include(":runtime:plugins:magec-plugin-tts")
include(":runtime:plugins:magec-plugin-sensors")
include(":runtime:plugins:magec-plugin-canvas")
include(":runtime:plugins:magec-plugin-http")
include(":runtime:plugins:magec-plugin-openai")
include(":runtime:plugins:magec-plugin-speech")
include(":runtime:plugins:magec-plugin-sound")
include(":runtime:plugins:magec-plugin-camera")
include(":runtime:plugins:magec-plugin-media")
include(":runtime:plugins:magec-plugin-translate")
include(":runtime:plugins:magec-plugin-webview-plus")
include(":runtime:plugins:magec-plugin-alarms")

include(":cli:magec-cli")