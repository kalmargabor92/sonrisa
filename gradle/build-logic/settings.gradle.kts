dependencyResolutionManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
    versionCatalogs {
        create("libs") {
            from(files("versions/libs.versions.toml"))
        }
    }
}

rootProject.name = "build-logic"

include("settings-plugins", "plugins")
