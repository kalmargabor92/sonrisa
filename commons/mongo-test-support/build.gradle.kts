plugins {
    id("prep.module.library")
    id("prep.lang.kotlin-conventions")
}

dependencies {
    api(libs.spring.test)
    implementation(libs.flapdoodle.embed.mongo)
    implementation(libs.spring.boot.test)
}
