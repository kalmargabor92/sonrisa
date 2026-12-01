package com.sonrisa.commons.mongo.test

import org.springframework.boot.test.util.TestPropertyValues
import org.springframework.context.ApplicationContextInitializer
import org.springframework.context.ConfigurableApplicationContext
import org.springframework.test.context.ContextConfiguration

/** Points a Spring test context at the shared embedded mongod. Use next to `@SpringBootTest`. */
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.RUNTIME)
@ContextConfiguration(initializers = [EmbeddedMongoInitializer::class])
annotation class EmbeddedMongo

class EmbeddedMongoInitializer : ApplicationContextInitializer<ConfigurableApplicationContext> {
    override fun initialize(context: ConfigurableApplicationContext) {
        TestPropertyValues.of("spring.data.mongodb.uri=${EmbeddedMongoServer.connectionString}/test")
            .applyTo(context)
    }
}
