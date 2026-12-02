pluginManagement {
    includeBuild("gradle/build-logic")
}

plugins {
    id("prep.settings")
}

rootProject.name = "sonrisa"

includeBuild("gradle/build-logic/platform") {
    dependencySubstitution {
        substitute(module("prep:platform")).using(project(":"))
    }
}

include(
    ":commons:mongo-reactive",
    ":commons:mongo-test-support",
    ":commons:rabbit-reactive",
    ":commons:web",
    ":services:alerting-service",
    ":services:notification-service",
)
