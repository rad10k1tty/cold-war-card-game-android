pluginManagement {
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

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

rootProject.name = "ColdWar"

// :engine — pure Kotlin/JVM (catalogue model, rules engine, AI, domain use cases); no Android dependencies.
// :app    — everything Android (data, design system, screens, DI, navigation).
include(":engine", ":app")
