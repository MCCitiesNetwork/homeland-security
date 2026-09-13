plugins {
    // Lets Gradle download the Java 25 toolchain on a machine that lacks it. Auto-provisioning with
    // no toolchain repository configured is deprecated and becomes an error in Gradle 10.
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "HomelandSecurity"
