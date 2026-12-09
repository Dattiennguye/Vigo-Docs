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

rootProject.name = "VigoDocs"

include(
    ":app",
    ":core:common",
    ":core:designsystem",
    ":domain",
    ":data",
    ":services:pdf",
    ":feature:home",
    ":feature:files",
    ":feature:viewer",
    ":feature:settings",
)
