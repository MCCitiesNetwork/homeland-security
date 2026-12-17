pluginManagement {
    repositories {
        gradlePluginPortal()
        // The live-server tests' plugwright, MCCitiesNetwork's fork.
        maven("https://maven.minecraftcitiesnetwork.com/snapshots") {
            content { includeGroupAndSubgroups("com.minecraftcitiesnetwork") }
        }
    }
}

plugins {
    // Lets Gradle download the Java 25 toolchain on a machine that lacks it. Auto-provisioning with
    // no toolchain repository configured is deprecated and becomes an error in Gradle 10.
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "homelandsecurity-parent"

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

// Dependencies run platform to core to api.
include("api", "core")
include("platform:paper-plugin")
