package com.sonrisa.buildlogic

import org.gradle.api.Project

/** Coordinates of `gradle/build-logic/platform`, substituted by the root settings via `includeBuild`. */
const val PLATFORM_COORDINATES = "prep:platform"

/**
 * Declared configurations that resolve classpaths on their own. Everything else (test, componentTest)
 * extends `implementation`, so the platform constraints reach it from there.
 */
private val PLATFORM_CONFIGURATIONS = listOf("implementation", "compileOnly", "annotationProcessor")

fun Project.addPlatform() {
    PLATFORM_CONFIGURATIONS.forEach { name ->
        dependencies.add(name, dependencies.platform(PLATFORM_COORDINATES))
    }
}
