// Applied by the root settings.gradle.kts: repositories and the shared version catalog for every module.
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        mavenCentral()
    }
    versionCatalogs {
        create("libs") {
            from(files("gradle/build-logic/versions/libs.versions.toml"))
        }
    }
}
