plugins {
    `kotlin-dsl`
}

dependencies {
    implementation(libs.plugins.detekt.asDependency())
    implementation(libs.plugins.kotlin.jvm.asDependency())
    implementation(libs.plugins.kotlin.spring.asDependency())
    implementation(libs.plugins.spring.boot.asDependency())
}

// Plugin marker coordinates, so plugin versions are declared once in the [plugins] section of the catalog.
fun Provider<PluginDependency>.asDependency(): Provider<String> =
    map { "${it.pluginId}:${it.pluginId}.gradle.plugin:${it.version.requiredVersion}" }
