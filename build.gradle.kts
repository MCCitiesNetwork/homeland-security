plugins {
    kotlin("jvm") version "2.3.0-RC3"
    id("com.gradleup.shadow") version "8.3.0"
    id("xyz.jpenilla.run-paper") version "2.3.1"
}

val projectVersion: String = "1.0.0-ALPHA"
group = "net.democracycraft"
version = projectVersion

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/") {
        name = "papermc-repo"
    }
    maven("https://repo.nexomc.com/releases")
    maven(uri("https://repo.codemc.io/repository/maven-releases/"))
    maven(uri("https://repo.codemc.io/repository/maven-snapshots/"))
    maven(uri("https://jitpack.io"))
    maven(uri("https://maven.enginehub.org/repo/"))

}

dependencies {
    val democracyLibVersion = "3f0213ee92"
    val democracyLib = "com.github.MCCitiesNetwork:DemocracyLib:$democracyLibVersion"
    implementation(democracyLib)
    implementation("com.github.retrooper:packetevents-spigot:2.10.1")
    compileOnly("io.papermc.paper:paper-api:1.21.8-R0.1-SNAPSHOT")
    compileOnly("com.sk89q.worldguard:worldguard-bukkit:7.0.14")
    compileOnly("com.nexomc:nexo:1.21.0"){
        exclude(group = "com.google.code.gson", module = "gson") // incompatible with paper
    }
    annotationProcessor(democracyLib)
}

tasks {
    runServer {
        minecraftVersion("1.21.8")

    }
    shadowJar {
        relocate("com.github.retrooper.packetevents", "net.democracycraft.homelandSecurity.libs.packetevents")
        configurations = listOf(project.configurations.runtimeClasspath.get())

        archiveVersion.set(projectVersion)
        archiveClassifier.set("")
        archiveBaseName.set(project.name)
    }
    build {
        dependsOn("shadowJar")
    }
    processResources {
        val props = mapOf("version" to version)
        inputs.properties(props)
        filteringCharset = "UTF-8"
        filesMatching("plugin.yml") {
            expand(props)
        }
    }
    withType<JavaCompile> {
        version = targetJavaVersion.toString()
        options.compilerArgs.addAll(listOf(
            "-Xlint:all",
            "-Xmaxerrs", "500",
            "-Averbose=true"
        ))
    }
}

val targetJavaVersion = 21


