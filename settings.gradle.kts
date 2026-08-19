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

rootProject.name = "coin-ponzi-android"

include(
    ":app",
    ":core:common",
    ":core:model",
    ":core:network",
    ":core:database",
    ":core:preferences",
    ":domain:analytics",
    ":data:market",
    ":feature:terminal",
)
