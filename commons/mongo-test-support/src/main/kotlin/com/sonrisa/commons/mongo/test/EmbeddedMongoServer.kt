package com.sonrisa.commons.mongo.test

import de.flapdoodle.embed.mongo.config.Net
import de.flapdoodle.embed.mongo.distribution.Versions
import de.flapdoodle.embed.mongo.transitions.Mongod
import de.flapdoodle.reverse.transitions.Start
import de.flapdoodle.embed.process.distribution.Version as ProcessVersion

/**
 * One embedded mongod per test JVM, started on first use and stopped on JVM exit.
 * Version and port come from `embedded.mongodb.version` / `embedded.mongodb.port` (set by prep.support.mongodb-tests).
 */
object EmbeddedMongoServer {

    val connectionString: String by lazy { start() }

    private fun start(): String {
        val version = System.getProperty("embedded.mongodb.version")
            ?: error("embedded.mongodb.version is not set; apply prep.support.mongodb-tests")
        val port = System.getProperty("embedded.mongodb.port", "0").toInt()
        val net = if (port == 0) Net.defaults() else Net.of("localhost", port, false)

        val running = Mongod.instance()
            .withNet(Start.to(Net::class.java).initializedWith(net))
            .start(Versions.withFeatures(ProcessVersion.of(version)))
        Runtime.getRuntime().addShutdownHook(Thread { running.close() })

        val address = running.current().serverAddress
        return "mongodb://${address.host}:${address.port}"
    }
}
