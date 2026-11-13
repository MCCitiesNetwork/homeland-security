plugins {
    kotlin("jvm") version "2.3.0-RC3"
    id("com.gradleup.shadow") version "9.6.0"
    id("xyz.jpenilla.run-paper") version "3.0.2"
}

val targetJavaVersion = 25
val projectVersion: String = "1.1.0"
val weaponMechanicsVersion = "4.3.1"
group = "net.democracycraft"
version = projectVersion

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(targetJavaVersion))
}

kotlin {
    jvmToolchain(targetJavaVersion)
}

repositories {
    mavenCentral()
    maven("https://repo.essentialsx.net/releases/")
    maven("https://repo.papermc.io/repository/maven-public/") {
        name = "papermc-repo"
    }

    maven("https://repo.opencollab.dev/main/")
    maven("https://repo.nexomc.com/releases") {
        // Filtered: when down it answers 502, which Gradle treats as fatal for every dependency.
        content {
            includeGroup("com.nexomc")
            includeGroup("team.unnamed")
        }
    }
    maven("https://repo.extendedclip.com/releases/") {
        content {
            includeGroup("me.clip")
        }
    }
    maven(uri("https://repo.codemc.io/repository/maven-releases/"))
    maven(uri("https://repo.codemc.io/repository/maven-snapshots/"))
    maven(uri("https://jitpack.io"))
    maven(uri("https://maven.enginehub.org/repo/"))
    maven("https://maven.minecraftcitiesnetwork.com/releases") {
        name = "minecraftcitiesnetwork-releases"
    }
    maven("https://maven.minecraftcitiesnetwork.com/snapshots") {
        name = "minecraftcitiesnetwork-snapshots"
    }
    maven("https://repo.paradaux.io/releases") {
        name = "paradaux-releases"
    }
    maven("https://repo.paradaux.io/snapshots") {
        name = "paradaux-snapshots"
    }

}

dependencies {
    implementation("org.jetbrains:annotations:15.0")
    val paperApi = "io.papermc.paper:paper-api:26.3.build.222-stable"
    val worldGuard = "com.sk89q.worldguard:worldguard-bukkit:7.0.20"
    val packetEvents = "com.github.retrooper:packetevents-spigot:2.14.0"

    val directionsVersion = "-SNAPSHOT"
    val directions = "com.github.MCCitiesNetwork:directions:$directionsVersion"
    compileOnly(directions)

    compileOnly("org.geysermc.floodgate:api:2.2.5-SNAPSHOT")

    compileOnly("net.luckperms:api:5.5")
    compileOnly("com.minecraftcitiesnetwork:namebook-api:1.0.0-SNAPSHOT")

    implementation("de.bsommerfeld.pathetic:engine:5.5.2")

    implementation("com.minecraftcitiesnetwork:plugin-infrastructure:1.0.0-SNAPSHOT")
    implementation("org.spongepowered:configurate-yaml:4.2.0")
    compileOnly("net.essentialsx:EssentialsX:2.21.2")
    compileOnly("io.github.md5sha256:player-notifications-api:1.2.0")

    implementation("org.incendo:cloud-paper:2.0.1")
    implementation("org.mybatis:mybatis:3.5.19")
    compileOnly("io.paradaux:treasury-api:2.3.0-SNAPSHOT")

    compileOnly("com.github.MilkBowl:VaultAPI:1.7"){
        exclude(group = "org.bukkit", module = "bukkit") // ancient Bukkit, conflicts with paper-api on the same capability
    }
    compileOnly("me.clip:placeholderapi:2.11.6")
    compileOnly("com.cjcrafter:weaponmechanics:$weaponMechanicsVersion")
    compileOnly("com.cjcrafter:mechanicscore:$weaponMechanicsVersion")
    compileOnly(packetEvents)
    compileOnly(paperApi)
    compileOnly(worldGuard)
    compileOnly("com.nexomc:nexo:1.21.0"){
        exclude(group = "com.google.code.gson", module = "gson") // incompatible with paper
    }

    // Not testImplementation.extendsFrom(compileOnly): Nexo's triumph-gui snapshot resolves nowhere.
    testImplementation(paperApi)
    testImplementation(worldGuard)
    testImplementation(packetEvents)
    testImplementation("io.paradaux:treasury-api:2.3.0-SNAPSHOT")

    testImplementation(platform("org.junit:junit-bom:5.11.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testImplementation("org.assertj:assertj-core:3.27.3")
    testImplementation("io.github.classgraph:classgraph:4.8.179")
    testImplementation("org.ow2.asm:asm:9.9")
    testImplementation("org.yaml:snakeyaml:2.3")
    testImplementation("org.mockito:mockito-core:5.20.0")
    // Mockito's own Byte Buddy cannot instrument Java 25 class files.
    testImplementation("net.bytebuddy:byte-buddy:1.17.8")
    testImplementation("net.bytebuddy:byte-buddy-agent:1.17.8")
    testImplementation("org.objenesis:objenesis:3.3")
    testImplementation("org.testcontainers:mysql:1.21.3")
    testImplementation("org.testcontainers:junit-jupiter:1.21.3")
    testRuntimeOnly("com.mysql:mysql-connector-j:9.1.0")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.register<Copy>("stageGameConfig") {
    description = "Overwrites the run server's game-config/ with the files as they are in the repo."
    group = "verification"
    from(layout.projectDirectory.dir("src/main/resources/game-config"))
    into(layout.projectDirectory.dir("run/plugins/HomelandSecurity/game-config"))
}

val acceptEula = tasks.register("acceptEula") {
    description = "Writes run/eula.txt so the server does not stop on first boot."
    group = "verification"
    val eula = layout.projectDirectory.file("run/eula.txt").asFile
    outputs.file(eula)
    doLast {
        eula.parentFile.mkdirs()
        eula.writeText("# Accepted for local testing only.\neula=true\n")
    }
}

tasks {
    runServer {
        minecraftVersion("26.3")
        dependsOn(acceptEula)
        downloadPlugins {
            // By version ID: the version number alone resolves to the Fabric jar.
            modrinth("worldedit", "YFnqiUlL") // 7.4.6, bukkit
            modrinth("worldguard", "7.0.20")
            github("retrooper", "packetevents", "v2.14.0", "packetevents-spigot-2.14.0.jar")
            github("WeaponMechanics", "WeaponMechanics", "v$weaponMechanicsVersion", "WeaponMechanics-$weaponMechanicsVersion.jar")
            github("WeaponMechanics", "MechanicsCore", "v$weaponMechanicsVersion", "MechanicsCore-$weaponMechanicsVersion.jar")
        }
    }
    shadowJar {
        configurations = listOf(project.configurations.runtimeClasspath.get())

        archiveVersion.set(projectVersion)
        archiveClassifier.set("")
        archiveBaseName.set(project.name)

        dependencies {
            exclude(dependency("net.kyori:.*"))
        }

        relocate("org.incendo.cloud", "net.democracycraft.homelandSecurity.libs.org.incendo.cloud")
        relocate("org.spongepowered.configurate", "net.democracycraft.homelandSecurity.libs.org.spongepowered.configurate")
        relocate("io.leangen.geantyref", "net.democracycraft.homelandSecurity.libs.io.leangen.geantyref")
        mergeServiceFiles()
        relocate("org.apache.ibatis", "net.democracycraft.homelandSecurity.libs.org.apache.ibatis")
        relocate("de.bsommerfeld.pathetic", "net.democracycraft.homelandSecurity.libs.de.bsommerfeld.pathetic")
    }
    build {
        dependsOn("shadowJar")
    }
    processResources {
        val props = mapOf("version" to version)
        inputs.properties(props)
        filteringCharset = "UTF-8"
        filesMatching("paper-plugin.yml") {
            expand(props)
        }
    }
    withType<JavaCompile> {
        options.release.set(targetJavaVersion)
    }
    // -classfile: JOML, from paper-api, warns once per class read.
    named<JavaCompile>("compileJava") {
        options.compilerArgs.addAll(listOf(
            "-Xlint:all,-classfile",
            "-Xmaxerrs", "500"
        ))
    }
    named<JavaCompile>("compileTestJava") {
        options.compilerArgs.addAll(listOf("-Xlint:all,-serial", "-Xmaxerrs", "500"))
    }
    test {
        useJUnitPlatform()
        // TimeDto mixes the default zone and UTC.
        jvmArgs("-Duser.timezone=UTC")

        // A Gradle test JVM inherits no shell environment, so Testcontainers needs the socket named.
        val dockerSocket = listOf(
            File(System.getProperty("user.home"), ".docker/run/docker.sock"),
            File(System.getProperty("user.home"), ".colima/default/docker.sock"),
            File("/var/run/docker.sock"),
        ).firstOrNull { it.exists() }
        if (System.getenv("DOCKER_HOST") == null && dockerSocket != null) {
            environment("DOCKER_HOST", "unix://${dockerSocket.absolutePath}")
            environment("TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE", dockerSocket.absolutePath)
        }
        // Docker Engine 29 rejects API versions below 1.44, and the database tests then skip silently.
        if (System.getenv("DOCKER_API_VERSION") == null) {
            environment("DOCKER_API_VERSION", "1.44")
            systemProperty("api.version", "1.44")
        }
        testLogging {
            events("failed", "skipped")
            exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        }
    }
}
