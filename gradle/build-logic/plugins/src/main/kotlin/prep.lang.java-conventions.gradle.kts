import com.sonrisa.buildlogic.codestyleFile

plugins {
    java
    checkstyle
    pmd
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(17))
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.compilerArgs.add("-parameters")
}

// -Werror on production code only; tests may use deprecated test APIs.
tasks.named<JavaCompile>("compileJava") {
    options.compilerArgs.add("-Werror")
}

checkstyle {
    configFile = codestyleFile("checkstyle.xml").asFile
}

pmd {
    ruleSets = emptyList()
    ruleSetFiles = files(codestyleFile("pmd.xml"))
    isConsoleOutput = true
}
