package com.sonrisa.buildlogic

import org.gradle.api.Project
import org.gradle.api.tasks.bundling.AbstractArchiveTask

/** An unchanged module must produce a byte-identical jar: no timestamps, stable entry order. */
fun Project.configureReproducibleArchives() {
    tasks.withType(AbstractArchiveTask::class.java).configureEach {
        isPreserveFileTimestamps = false
        isReproducibleFileOrder = true
    }
}
