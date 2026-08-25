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

include(":cli:magec-cli")