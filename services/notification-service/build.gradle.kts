plugins {
    id("prep.module.webflux-app")
    id("prep.lang.kotlin-conventions")
    id("prep.support.componentTest")
    id("prep.support.mongodb-tests")
}

springBoot {
    mainClass.set("com.sonrisa.notification.NotificationServiceApplicationKt")
}

dependencies {
    implementation(libs.bundles.reactor)
    implementation(project(":commons:mongo-reactive"))
    implementation(project(":commons:rabbit-reactive"))
    implementation(project(":commons:web"))
    implementation(libs.spring.boot.starter.mail)
    implementation(libs.spring.boot.starter.security)

    testImplementation(libs.reactor.test)
    testImplementation(libs.spring.security.test)
    testImplementation(libs.bundles.testcontainers.rabbitmq)
}
