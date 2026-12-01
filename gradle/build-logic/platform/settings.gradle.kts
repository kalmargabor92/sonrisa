dependencyResolutionManagement {
    repositories {
        mavenCentral()
    }
    versionCatalogs {
        create("libs") {
            from(files("../versions/libs.versions.toml"))
        }
    }
}

rootProject.name = "platform"
