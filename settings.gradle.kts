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
    ":services:ocr",
    ":services:conversion",
    ":services:translate",
    ":feature:translate",
    ":feature:ocr",
    ":feature:pdf",
    ":feature:convert",
    ":feature:office",
    ":feature:home",
    ":feature:files",
    ":feature:viewer",
    ":feature:settings",
)
