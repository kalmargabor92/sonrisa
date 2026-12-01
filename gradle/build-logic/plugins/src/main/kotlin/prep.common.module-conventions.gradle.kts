import com.sonrisa.buildlogic.bundle
import com.sonrisa.buildlogic.catalog

plugins {
    id("prep.common.module-conventions-nodeps")
    id("prep.common.test-conventions")
}

plugins.withId("java") {
    dependencies {
        "implementation"(catalog.bundle("jackson-default"))
    }
}
