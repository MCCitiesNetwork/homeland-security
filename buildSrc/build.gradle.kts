plugins {
    `kotlin-dsl`
}

repositories {
    mavenCentral()
    gradlePluginPortal()
}

dependencies {
    // Gradle rejects a versioned request for a plugin already on the classpath, so the project
    // applies com.gradleup.shadow without one.
    implementation(libs.shadow.gradle.plugin)
    implementation(libs.errorprone.gradle.plugin)
}
