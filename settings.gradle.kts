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

rootProject.name = "kazetsumi"
include(":app")
// The source API and the pack come from the kazetsumi-sources repository (git submodule).
// Release builds use only the API; debug builds also compile the sources in.
include(":source-api")
project(":source-api").projectDir = file("kazetsumi-sources/source-api")
include(":sources")
project(":sources").projectDir = file("kazetsumi-sources/sources")
