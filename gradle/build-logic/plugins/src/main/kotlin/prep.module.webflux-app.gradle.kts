import com.sonrisa.buildlogic.bundle
import com.sonrisa.buildlogic.catalog
import com.sonrisa.buildlogic.lib

plugins {
    java
    id("prep.common.module-conventions")
    id("prep.common.app-conventions")
}

dependencies {
    implementation(catalog.bundle("spring-webflux-default"))
    testImplementation(catalog.lib("spring-boot-starter-test"))
}
