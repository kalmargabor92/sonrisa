import com.sonrisa.buildlogic.addPlatform
import com.sonrisa.buildlogic.configureReproducibleArchives

group = "com.sonrisa"

plugins.withId("java") {
    addPlatform()
}

configureReproducibleArchives()
