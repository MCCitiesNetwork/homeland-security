plugins {
    kotlin("jvm") version "2.3.0-RC3"
    id("com.gradleup.shadow") version "9.6.0"
    id("xyz.jpenilla.run-paper") version "3.0.2"
}

val targetJavaVersion = 25
val projectVersion: String = "1.1.0"
// WeaponMechanics and MechanicsCore release the same version number in lockstep. Shared by
// the compileOnly dependencies and by runServer's GitHub-release download, so the two never drift.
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
        // Only ever asked for Nexo. It is consulted for every dependency otherwise, and when it is
        // down it answers 502 rather than 404 - which Gradle treats as fatal, so an unrelated
        // outage there fails resolution of artifacts that live somewhere else entirely.
        content {
            includeGroup("com.nexomc")
            includeGroup("team.unnamed")
        }
    }
    maven("https://repo.extendedclip.com/releases/") {
        // Only ever asked for PlaceholderAPI, for the same reason the Nexo block is filtered.
        content {
            includeGroup("me.clip")
        }
    }
    maven(uri("https://repo.codemc.io/repository/maven-releases/"))
    maven(uri("https://repo.codemc.io/repository/maven-snapshots/"))
    maven(uri("https://jitpack.io"))
    maven(uri("https://maven.enginehub.org/repo/"))
    maven("https://maven.democracycraft.net/snapshots") {
        name = "democracycraft-snapshots"
    }
    maven("https://maven.minecraftcitiesnetwork.com/releases") {
        name = "mccities-releases"
    }
    maven("https://repo.paradaux.io/releases") {
        name = "paradaux-releases"
    }

}

dependencies {
    implementation("org.jetbrains:annotations:15.0")
    // Shared with the test source set below. Hoisted so the two versions cannot drift.
    val paperApi = "io.papermc.paper:paper-api:1.21.8-R0.1-SNAPSHOT"
    val worldGuard = "com.sk89q.worldguard:worldguard-bukkit:7.0.17"
    val packetEvents = "com.github.retrooper:packetevents-spigot:2.13.0"

    val directionsVersion = "-SNAPSHOT"
    val directions = "com.github.MCCitiesNetwork:directions:$directionsVersion"
    compileOnly(directions)

    val democracyLibVersion = "e5ddf4ac24"
    val democracyLib = "com.github.MCCitiesNetwork:DemocracyLib:$democracyLibVersion"
    implementation(democracyLib)

    compileOnly("org.geysermc.floodgate:api:2.2.5-SNAPSHOT")

    compileOnly("net.luckperms:api:5.5")

    implementation("de.bsommerfeld.pathetic:engine:5.5.2")

    // The network's shared message store: MiniMessage templates by dotted key, with runtime values
    // bound as tags rather than substituted as text. Realty uses the same one, so a message reads
    // the same across plugins. Configurate is compileOnlyApi upstream, so it is provided here.
    implementation("com.minecraftcitiesnetwork:plugin-infrastructure:1.0.0-SNAPSHOT")
    implementation("org.spongepowered:configurate-yaml:4.2.0")
    compileOnly("net.essentialsx:EssentialsX:2.21.2")
    // The network's notification hub: a persistent, dismissible inbox that fans a notification out
    // to whichever medium the recipient prefers. compileOnly and read through the ServicesManager,
    // so a server without it simply falls back.
    compileOnly("io.github.md5sha256:player-notifications-api:1.2.0")

    // The network's command framework, over Paper's Brigadier. Realty runs the same one, so a
    // command reads the same across both plugins. Shaded and relocated: two plugins bundling
    // different Cloud versions must not fight over one package.
    implementation("org.incendo:cloud-paper:2.0.0")
    // Treasury pays officers and detectives out of a government account and records each payout in
    // that government's ledger. Optional: without it, payouts stay off - see PayoutService.
    compileOnly("net.democracycraft:treasury-api:2.0.0")

    compileOnly("com.github.MilkBowl:VaultAPI:1.7"){
        exclude(group = "org.bukkit", module = "bukkit") // ancient Bukkit, conflicts with paper-api on the same capability
    }
    // Publishes wanted level to scoreboards, tab lists and nametags as %hs_*% placeholders.
    // compileOnly and registered behind a class probe, so a server without it simply has none.
    compileOnly("me.clip:placeholderapi:2.11.6")
    // WeaponMechanics is how DemocracyCraft's guns work. Its bullets are not entities, so without
    // listening to it a shooting records as a beating with an iron hoe and a missed shot records
    // as nothing. compileOnly and constructed behind a class probe: a server without it keeps
    // recording exactly as before. MechanicsCore is named in its event signatures.
    //
    // The Maven Central artifact is a library jar with no plugin.yml - fine to compile against,
    // but not something runServer can drop into plugins/ and boot. weaponMechanicsVersion below
    // is also what pins the GitHub release runServer downloads, so the two never drift apart.
    compileOnly("com.cjcrafter:weaponmechanics:$weaponMechanicsVersion")
    compileOnly("com.cjcrafter:mechanicscore:$weaponMechanicsVersion")
    compileOnly(packetEvents)
    compileOnly(paperApi)
    compileOnly(worldGuard)
    compileOnly("com.nexomc:nexo:1.21.0"){
        exclude(group = "com.google.code.gson", module = "gson") // incompatible with paper
    }
    annotationProcessor(democracyLib)

    // compileOnly does not reach the test classpath, and javac must complete a class symbol
    // before resolving any member of it - so a test calling LocationDto.of(...) needs paper-api
    // present purely because LocationDto declares asBukkitLocation(). Adventure ships inside
    // paper-api too, which the config POJOs need at runtime to render components.
    // Deliberately NOT configurations.testImplementation.extendsFrom(compileOnly): that pulls in
    // Nexo, whose transitive triumph-gui:3.2.0-SNAPSHOT resolves from no configured repository.
    testImplementation(paperApi)
    testImplementation(worldGuard)
    // Named in HomelandSecurity's own signatures, so javac must resolve it before a test can
    // mention the plugin class at all.
    testImplementation(packetEvents)

    testImplementation(platform("org.junit:junit-bom:5.11.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testImplementation("org.assertj:assertj-core:3.27.3")
    testImplementation("io.github.classgraph:classgraph:4.8.179")
    testImplementation("org.ow2.asm:asm:9.9")
    testImplementation("org.yaml:snakeyaml:2.3")
    testImplementation("org.mockito:mockito-core:5.20.0")
    // Byte Buddy must be new enough to instrument Java 25 class files. Mockito's own transitive
    // version lagged and failed with "could not instrument all classes within the mock's type
    // hierarchy", which reads like a Mockito limitation and is really a version floor.
    testImplementation("net.bytebuddy:byte-buddy:1.17.8")
    testImplementation("net.bytebuddy:byte-buddy-agent:1.17.8")
    // Builds a dialog controller without running its constructor. Mockito uses it already; named
    // here because DialogWiringTest calls it directly, instead of the JDK's internal ReflectionFactory.
    testImplementation("org.objenesis:objenesis:3.3")
    // MySQL for real. H2 and SQLite both reject the generated DDL - it emits ENGINE=InnoDB,
    // utf8mb4 and backtick quoting - so an embedded database cannot stand in for one here.
    testImplementation("org.testcontainers:mysql:1.21.3")
    testImplementation("org.testcontainers:junit-jupiter:1.21.3")
    testRuntimeOnly("com.mysql:mysql-connector-j:9.1.0")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.register<Copy>("stageGameConfig") {
    description = "Overwrites the run server's game-config/ with the files as they are in the repo."
    group = "verification"
    // Not a dependency of runServer. The jar ships every config file and the plugin seeds a missing
    // one and adds new keys to an existing one on its own - which is exactly what runServer should
    // exercise. Run this by hand to throw away edits made in run/ and start from the repo's files.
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
        minecraftVersion("1.21.8")
        dependsOn(acceptEula)
        // The guns. Fetched from GitHub releases rather than Maven Central: that artifact is a
        // library jar with no plugin.yml and cannot boot as a server plugin. Pinned to the same
        // version the compileOnly dependencies above use, so the classes match what is loaded.
        // Cached under run-server/caches after the first launch, so this costs nothing on repeat runs.
        downloadPlugins {
            // HomelandSecurity's hard dependencies. Without them Paper refuses to load the plugin at
            // all, so nothing it does on boot - config seeding included - can be watched here.
            // WorldEdit by version ID, not number: its Bukkit and Fabric/NeoForge builds are both
            // numbered 7.4.5 on Modrinth, and the number alone resolved to the mod jar.
            modrinth("worldedit", "F5ea2ov3") // 7.4.5, bukkit
            modrinth("worldguard", "7.0.14")
            github("retrooper", "packetevents", "v2.13.0", "packetevents-spigot-2.13.0.jar")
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
        // Configurate reads every config file. Relocated for the same reason as Cloud, and as Realty
        // does: this plugin joins other plugins' classpaths, and one of them bundling a different
        // Configurate must not decide which one reads our files. The service files are merged so
        // Configurate's own lookups still find its relocated classes.
        relocate("org.spongepowered.configurate", "net.democracycraft.homelandSecurity.libs.org.spongepowered.configurate")
        relocate("io.leangen.geantyref", "net.democracycraft.homelandSecurity.libs.io.leangen.geantyref")
        mergeServiceFiles()
        // Pathetic keeps everything - api, engine, and its own shaded fastutil - under this one
        // package root, so a single relocation moves all of it out of the shared namespace.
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
    // No -A processor options: DemocracyLib's processor declares none, so javac answers any of them
    // with "options not recognized by any processor" and the option itself does nothing.
    named<JavaCompile>("compileJava") {
        options.compilerArgs.addAll(listOf(
            "-Xlint:all",
            "-Xmaxerrs", "500"
        ))
    }
    named<JavaCompile>("compileTestJava") {
        options.compilerArgs.addAll(listOf("-Xlint:all,-serial", "-Xmaxerrs", "500"))
    }
    test {
        useJUnitPlatform()
        // TimeDto.now() reads the default zone while toEpochMilliUtc() reads UTC. Pin the JVM
        // so a CI runner in another zone cannot flip a result.
        jvmArgs("-Duser.timezone=UTC")

        // Testcontainers finds the daemon through DOCKER_HOST, and a Gradle test JVM does not
        // inherit a shell's environment. Docker Desktop and colima both put the socket under the
        // user's home rather than at /var/run, so point at whichever one is actually there and
        // otherwise say nothing - the database tests skip themselves when there is no daemon.
        val dockerSocket = listOf(
            File(System.getProperty("user.home"), ".docker/run/docker.sock"),
            File(System.getProperty("user.home"), ".colima/default/docker.sock"),
            File("/var/run/docker.sock"),
        ).firstOrNull { it.exists() }
        if (System.getenv("DOCKER_HOST") == null && dockerSocket != null) {
            environment("DOCKER_HOST", "unix://${dockerSocket.absolutePath}")
            // Ryuk is Testcontainers' cleanup sidecar; it needs the same socket bind-mounted in.
            environment("TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE", dockerSocket.absolutePath)
        }
        // Docker Engine 29 answers 400 to any API version below 1.44, and the client underneath
        // Testcontainers negotiates an older one by default. The failure is silent: the database
        // tests are disabledWithoutDocker, so they skip as if Docker were not running at all.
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
