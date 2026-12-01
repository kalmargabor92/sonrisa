package com.sonrisa.buildlogic

import org.gradle.api.Project
import org.gradle.api.file.RegularFile

/** Shared code style configs live in `gradle/build-logic/codestyle`. */
fun Project.codestyleFile(name: String): RegularFile =
    layout.settingsDirectory.file("gradle/build-logic/codestyle/$name")
