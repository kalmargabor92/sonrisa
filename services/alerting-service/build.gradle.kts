plugins {
    id("prep.module.webflux-app")
    id("prep.lang.kotlin-conventions")
    id("prep.support.componentTest")
    id("prep.support.mongodb-tests")
}

springBoot {
    mainClass.set("com.sonrisa.alerting.AlertingServiceApplicationKt")
}

dependencies {
    implementation(libs.bundles.reactor)
    implementation(project(":commons:mongo-reactive"))
    implementation(project(":commons:web"))
    implementation(libs.spring.security.crypto)

    testImplementation(libs.reactor.test)
}
