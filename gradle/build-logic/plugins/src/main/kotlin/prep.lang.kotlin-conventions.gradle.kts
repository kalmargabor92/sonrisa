import com.sonrisa.buildlogic.bundle
import com.sonrisa.buildlogic.catalog
import com.sonrisa.buildlogic.lib

plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jetbrains.kotlin.plugin.spring")
    id("prep.codestyle.detekt")
}

kotlin {
    jvmToolchain(17)
    compilerOptions {
        allWarningsAsErrors.set(true)
        freeCompilerArgs.addAll("-java-parameters", "-Xjvm-default=all", "-Xjsr305=strict")
    }
}

dependencies {
    implementation(catalog.bundle("kotlin"))
    testImplementation(catalog.lib("kotest-assertions-core"))
}
