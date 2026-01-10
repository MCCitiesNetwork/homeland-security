plugins {
    kotlin("jvm") version "2.3.0-RC"
    id("com.gradleup.shadow") version "8.3.0"
    id("xyz.jpenilla.run-paper") version "2.3.1"
}

group = "net.democracycraft"
version = "1.0.0"

repositories {
    mavenCentral()
    maven(uri("https://jitpack.io"))
    maven("https://repo.papermc.io/repository/maven-public/") {
        name = "papermc-repo"
    }
    maven(uri("https://repo.codemc.io/repository/maven-releases/"))
    maven(uri("https://repo.codemc.io/repository/maven-snapshots/"))
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:1.21.8-R0.1-SNAPSHOT")
    implementation("com.github.MCCitiesNetwork:DemocracyLib:fcf84a03f2")
    implementation("com.github.retrooper:packetevents-spigot:2.10.1")
}

tasks {
    runServer {
        minecraftVersion("1.21.8")

    }
    shadowJar {
        configurations = listOf(project.configurations.runtimeClasspath.get())

        archiveClassifier.set("")
    }
}

val targetJavaVersion = 21
kotlin {
    jvmToolchain(targetJavaVersion)
}

tasks.build {
    dependsOn("shadowJar")
}

tasks.processResources {
    val props = mapOf("version" to version)
    inputs.properties(props)
    filteringCharset = "UTF-8"
    filesMatching("plugin.yml") {
        expand(props)
    }
}
