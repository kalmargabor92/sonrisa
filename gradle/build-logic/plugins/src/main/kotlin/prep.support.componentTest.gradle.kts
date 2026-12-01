plugins {
    java
}

@Suppress("UnstableApiUsage")
testing {
    suites {
        register<JvmTestSuite>("componentTest") {
            useJUnitJupiter()
            targets.configureEach {
                testTask.configure {
                    shouldRunAfter(tasks.named("test"))
                }
            }
        }
    }
}

// Main classes come from the source set output, like for `test`. `implementation(project())` would resolve the
// plain jar, which `prep.common.app-conventions` disables for Boot apps, so the suite wouldn't see any main class.
sourceSets.named("componentTest") {
    val main = sourceSets.main.get()
    compileClasspath += main.output
    runtimeClasspath += main.output
}

// Component tests reuse everything the unit tests have (test starters, assertions, Mongo support).
configurations.named("componentTestImplementation") {
    extendsFrom(configurations.testImplementation.get())
}
configurations.named("componentTestRuntimeOnly") {
    extendsFrom(configurations.testRuntimeOnly.get())
}

tasks.named("check") {
    dependsOn(testing.suites.named("componentTest"))
}
