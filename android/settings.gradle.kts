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
rootProject.name = "sb-home"
include(":app")
include(":core:ui")
include(":core:daten")
include(":feature:kalender")
include(":feature:leseliste")
include(":feature:notizen")
include(":feature:todo")
