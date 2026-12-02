plugins {
    id("prep.module.library")
    id("prep.lang.kotlin-conventions")
}

dependencies {
    // Declarables, MessageConverter and the AMQP builders are part of this module's public API.
    api(libs.spring.boot.starter.amqp)
    implementation(libs.bundles.jackson.default)
}
