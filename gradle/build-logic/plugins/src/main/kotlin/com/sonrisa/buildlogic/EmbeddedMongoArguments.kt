package com.sonrisa.buildlogic

import org.gradle.api.provider.Provider
import org.gradle.api.tasks.Input
import org.gradle.process.CommandLineArgumentProvider

/**
 * Passes `embedded.mongodb.version` / `embedded.mongodb.port` from gradle.properties to the test JVM.
 * Read lazily, so it works with the configuration cache.
 */
class EmbeddedMongoArguments(
    @get:Input val version: Provider<String>,
    @get:Input val port: Provider<String>,
) : CommandLineArgumentProvider {
    override fun asArguments(): Iterable<String> = listOf(
        "-Dembedded.mongodb.version=${version.get()}",
        "-Dembedded.mongodb.port=${port.get()}",
    )
}
