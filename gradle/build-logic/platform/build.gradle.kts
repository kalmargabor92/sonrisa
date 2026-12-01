plugins {
    `java-platform`
}

group = "prep"

javaPlatform {
    allowDependencies()
}

dependencies {
    api(platform(libs.kotlin.bom))
    api(platform(libs.spring.boot.dependencies))

    constraints {
        api(libs.flapdoodle.embed.mongo)
        api(libs.kotest.assertions.core)
    }
}
