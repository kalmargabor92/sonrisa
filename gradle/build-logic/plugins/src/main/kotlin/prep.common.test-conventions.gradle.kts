import com.sonrisa.buildlogic.catalog
import com.sonrisa.buildlogic.lib
import org.gradle.api.tasks.testing.logging.TestExceptionFormat

plugins.withId("java") {
    dependencies {
        "testImplementation"(catalog.lib("junit-jupiter"))
        "testRuntimeOnly"(catalog.lib("junit-platform-launcher"))
    }
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
    testLogging {
        events("failed", "skipped")
        exceptionFormat = TestExceptionFormat.FULL
    }
}
