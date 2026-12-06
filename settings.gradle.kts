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
        // LiquidGlass (QWEA0/Liquid-Glass-Android) is published on JitPack.
        maven { url = uri("https://jitpack.io") }
    }
}

rootProject.name = "OpenShade"
include(":app")
