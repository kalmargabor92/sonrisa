import com.sonrisa.buildlogic.EmbeddedMongoArguments

plugins {
    java
}

dependencies {
    testImplementation(project(":commons:mongo-test-support"))
}

tasks.withType<Test>().configureEach {
    jvmArgumentProviders.add(
        EmbeddedMongoArguments(
            version = providers.gradleProperty("embedded.mongodb.version"),
            port = providers.gradleProperty("embedded.mongodb.port"),
        ),
    )
}
