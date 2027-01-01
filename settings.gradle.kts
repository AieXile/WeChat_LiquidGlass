pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories {
        google()
        mavenCentral()
        maven(if (file(".coui17-maven").isDirectory) uri(".coui17-maven") else uri("https://raw.githubusercontent.com/Costben/coui17/ce6d3c4ce6834f513336e79e3896a694b0a01920/coui-repo")) {
            content { includeGroup("io.github.costben.coui17") }
        }
    }
}

rootProject.name = "LiquidGlass"
include(":app")
