import com.sonrisa.buildlogic.codestyleFile
import io.gitlab.arturbosch.detekt.Detekt

plugins {
    id("io.gitlab.arturbosch.detekt")
}

detekt {
    buildUponDefaultConfig = true
    config.setFrom(codestyleFile("detekt.yml"))
    source.setFrom("src/main/kotlin", "src/test/kotlin", "src/componentTest/kotlin")
}

tasks.withType<Detekt>().configureEach {
    jvmTarget = "17"
}
