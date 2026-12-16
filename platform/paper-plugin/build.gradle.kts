import java.io.IOException
import java.net.URI
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream
import java.util.zip.ZipFile
import me.drownek.plugwright.local.LocalMode

plugins {
    `java-library`
    id("homelandsecurity-conventions")
    id("com.gradleup.shadow")
    id("homelandsecurity-shared-relocation")
    alias(libs.plugins.run.paper)
    alias(libs.plugins.plugwright)
}

dependencies {
    implementation(projects.core)

    // Paper, WorldGuard and packetevents are declared again because this module's own code names them.
    compileOnly(libs.paper.api)
    compileOnly(libs.worldguard)
    compileOnly(libs.packetevents)
    compileOnly(libs.directions)
    compileOnly(libs.floodgate)
    compileOnly(libs.luckperms)
    compileOnly(libs.namebook.api)
    compileOnly(libs.essentialsx)
    compileOnly(libs.player.notifications.api)
    compileOnly(libs.treasury.api)
    compileOnly(libs.vault) {
        exclude(group = "org.bukkit", module = "bukkit") // ancient Bukkit, conflicts with paper-api on the same capability
    }
    compileOnly(libs.placeholderapi)
    compileOnly(libs.weaponmechanics)
    compileOnly(libs.mechanicscore)
    compileOnly(libs.nexo) {
        exclude(group = "com.google.code.gson", module = "gson") // incompatible with paper
    }

    // plugin-infrastructure, Configurate and MyBatis come through core.
    implementation(libs.pathetic)

    // Not testImplementation.extendsFrom(compileOnly): Nexo's triumph-gui snapshot resolves nowhere.
    testImplementation(libs.paper.api)
    testImplementation(libs.worldguard)
    testImplementation(libs.packetevents)
    testImplementation(libs.treasury.api)
    testImplementation(libs.weaponmechanics)
    testImplementation(libs.mechanicscore)
    testImplementation(libs.vault) {
        exclude(group = "org.bukkit", module = "bukkit")
    }

    testImplementation(libs.assertj)
    testImplementation(libs.classgraph)
    testImplementation(libs.asm)
    testImplementation(libs.asm.analysis)
    testImplementation(libs.asm.commons)
    testImplementation(libs.snakeyaml)
    testImplementation(libs.mockito)
    // Mockito's own Byte Buddy cannot instrument Java 25 class files.
    testImplementation(libs.byte.buddy)
    testImplementation(libs.byte.buddy.agent)
    testImplementation(libs.objenesis)
    testImplementation(libs.testcontainers.mariadb)
    testImplementation(libs.testcontainers.junit.jupiter)
    testRuntimeOnly(libs.mysql.connector)
    // The container checks it is up through MariaDB's own driver; the plugin connects with MySQL's.
    testRuntimeOnly(libs.mariadb.client)
}

// Live-server tests. A separate task: never wired into test, check or build.
// The bots speak 26.1, the newest protocol Mineflayer has. ViaVersion and ViaBackwards let
// them join the server; platform/paper-plugin/src/test/e2e/plugins/legacy-client.ts tells the runner which protocol.
// Every version below is in gradle/libs.versions.toml, under the e2e- names where it is only for these tests.
// -Pe2eLane=1 moves the server, its console and its database up one port and names the database
// apart, so a second checkout can run the live tests while this one does.
val e2eLane = (findProperty("e2eLane") as String?)?.toInt() ?: 0
val e2eDatabasePort = 3311 + e2eLane
val e2eDatabasePassword = "e2e-only"
val e2eDatabaseName = if (e2eLane == 0) "hs-e2e-db" else "hs-e2e-db-$e2eLane"
// The same image the Testcontainers database tests run on.
val e2eDatabaseImage = "mariadb:10.11"
val e2eDirectory = layout.projectDirectory.dir("src/test/e2e")
val e2eRunDirectory = e2eDirectory.dir("generated/local/run")

/** A Modrinth file: the project and version ids are fixed by the site, and the file's name is the plugin's and its version. */
fun modrinth(project: String, versionId: Provider<String>, file: String) =
    "https://cdn.modrinth.com/data/$project/versions/${versionId.get()}/$file"

plugwright {
    testsDir.set(e2eDirectory)

    environments {
        create("local", LocalMode) {
            minecraftVersion.set(libs.versions.minecraft.get())
            // Agreement to the Minecraft EULA for the generated test server.
            acceptEula.set(true)
            // Not the defaults: another project's test server on this machine would share them,
            // and two servers on one port fail in ways that read as test failures.
            port.set(25865 + e2eLane)
            rconPort.set(25875 + e2eLane)
            // Lets a webhook post to the specs' own receiver on 127.0.0.1, never anywhere else.
            jvmArgs.add("-Dhomelandsecurity.webhooks.allowLoopback=true")
            downloadPlugins {
                url(modrinth("1u6JkXh5", libs.versions.e2e.modrinth.worldedit, "worldedit-bukkit-${libs.versions.e2e.worldedit.get()}.jar"))
                url(modrinth("DKY9btbd", libs.versions.e2e.modrinth.worldguard, "worldguard-bukkit-${libs.versions.worldguard.get()}.jar"))
                url("https://github.com/retrooper/packetevents/releases/download/v${libs.versions.packetevents.get()}/packetevents-spigot-${libs.versions.packetevents.get()}.jar")
                url(modrinth("P1OZGk5p", libs.versions.e2e.modrinth.viaversion, "ViaVersion-${libs.versions.e2e.viaversion.get()}.jar"))
                url(modrinth("NpvuJQoq", libs.versions.e2e.modrinth.viabackwards, "ViaBackwards-${libs.versions.e2e.viabackwards.get()}.jar"))
                // Permission nodes one at a time: a detective who is not staff, an officer who is no detective.
                url(modrinth("Vebnzrzj", libs.versions.e2e.modrinth.luckperms, "LuckPerms-Bukkit-${libs.versions.e2e.luckperms.get()}.jar"))
            }
            // Only the database is written: every other key is read from the shipped file.
            writeFiles {
                file("plugins/HomelandSecurity/config.yml", """
                    mysql:
                      enabled: true
                      host: "127.0.0.1"
                      port: $e2eDatabasePort
                      database: "homeland_security"
                      user: "root"
                      password: "$e2eDatabasePassword"
                      useSSL: false
                """.trimIndent())
                // The regions the specs play in, as WorldGuard stores them, so they are there when
                // the plugin indexes its police regions at boot. A jail needs a teleport point, which
                // the console cannot set: a location flag is set by a player standing there.
                file("plugins/WorldGuard/worlds/world/regions.yml", """
                    regions:
                      e2ejail:
                        type: cuboid
                        priority: 0
                        min: {x: 20, y: 90, z: 20}
                        max: {x: 30, y: 110, z: 30}
                        owners: {}
                        members: {}
                        flags:
                          police-jail: allow
                          teleport: {world: world, x: 25.5, y: 100.0, z: 25.5, yaw: 0.0, pitch: 0.0}
                      e2esolitary:
                        type: cuboid
                        priority: 0
                        min: {x: 60, y: 90, z: 20}
                        max: {x: 70, y: 110, z: 30}
                        owners: {}
                        members: {}
                        flags:
                          police-jail-solitary-confinement: allow
                          jail-solitary-confinement-jail: e2ejail
                          teleport: {world: world, x: 65.5, y: 100.0, z: 25.5, yaw: 0.0, pitch: 0.0}
                      e2eroom:
                        type: cuboid
                        priority: 0
                        min: {x: 40, y: 90, z: 40}
                        max: {x: 50, y: 110, z: 50}
                        owners: {}
                        members: {}
                        flags:
                          police-processing-room: allow
                          processing-room-jail: e2ejail
                      e2earena:
                        type: cuboid
                        priority: 0
                        min: {x: -60, y: 90, z: -60}
                        max: {x: -50, y: 110, z: -50}
                        owners: {}
                        members: {}
                        flags:
                          police-murder-cases: deny
                          pvp: allow
                """.trimIndent())
                // The shipped list names production's world. Empty means every world makes cases.
                file("plugins/HomelandSecurity/game-config/clue-collector/clue-collector.yml", """
                    investigation-worlds: []
                """.trimIndent())
                // Two console commands are two round trips, and a hit then lava has to fall inside
                // hazard-kill-start-seconds. A function runs both on one tick: fights.spec.ts calls it.
                file("world/datapacks/e2e/pack.mcmeta", """
                    {"pack": {"description": "Live-server test helpers", "pack_format": 121, "min_format": 121, "max_format": 121}}
                """.trimIndent())
                file("world/datapacks/e2e/data/e2e/function/hit_then_lava.mcfunction", """
                    ${'$'}damage ${'$'}(victim) 1 minecraft:player_attack by ${'$'}(attacker)
                    ${'$'}damage ${'$'}(victim) 100 minecraft:lava
                """.trimIndent())
            }
            plugins {
                local("legacy-client")
            }
        }
    }
}

// Plugwright takes the first build Paper lists for a version, which for 26.3 is an alpha from
// before dialogs worked. This puts the build the plugin compiles against where it looks.
val e2eServerJar = tasks.register("e2eServerJar") {
    description = "Downloads the Paper build the live-server tests run on."
    group = "verification"
    val minecraft = libs.versions.minecraft.get()
    val pinnedMinecraft = libs.versions.e2e.paper.minecraft.get()
    val pinnedBuild = libs.versions.e2e.paper.build.get()
    val paperApi = libs.versions.paper.api.get()
    val sha256 = libs.versions.e2e.paper.sha256.get()
    val url = "https://fill-data.papermc.io/v1/objects/$sha256/paper-$pinnedMinecraft-$pinnedBuild.jar"
    val runDir = e2eRunDirectory
    doLast {
        check(minecraft == pinnedMinecraft && paperApi.contains(".build.$pinnedBuild")) {
            "The live-server tests run on Paper $pinnedMinecraft build $pinnedBuild, but the catalog has minecraft = $minecraft and " +
                "paper-api = $paperApi. Update e2e-paper-minecraft, e2e-paper-build and e2e-paper-sha256 in gradle/libs.versions.toml " +
                "to the build the plugin now compiles against."
        }
        val jar = runDir.file("server.jar").asFile
        fun digest(file: File) = MessageDigest.getInstance("SHA-256")
            .digest(file.readBytes()).joinToString("") { "%02x".format(it) }
        if (!jar.exists() || digest(jar) != sha256) {
            jar.parentFile.mkdirs()
            URI(url).toURL().openStream().use { input -> jar.outputStream().use { input.copyTo(it) } }
            check(digest(jar) == sha256) { "the downloaded Paper jar does not match its checksum" }
        }
        runDir.file(".minecraft-version").asFile.writeText(minecraft)
        // Every run's bots are opped for their tests; the list is not carried from run to run.
        runDir.file("ops.json").asFile.delete()
    }
}

// Removes the database container when the build ends, however it ends: a finalizer is skipped when
// a task before it fails.
abstract class E2eDatabase : BuildService<E2eDatabase.Parameters>, AutoCloseable {
    interface Parameters : BuildServiceParameters {
        val container: Property<String>
    }

    override fun close() {
        try {
            val process = ProcessBuilder("docker", "rm", "-f", "-v", parameters.container.get())
                .redirectErrorStream(true).start()
            // The output is drained on its own thread: reading it here would wait for the process to end, so the limit could never fire.
            Thread { process.inputStream.readAllBytes() }.apply { isDaemon = true }.start()
            if (!process.waitFor(60, TimeUnit.SECONDS)) {
                process.destroyForcibly()
            }
        } catch (_: IOException) {
            // No docker, so there is no container to remove.
        }
    }
}

val e2eDatabase = gradle.sharedServices.registerIfAbsent("e2eDatabase", E2eDatabase::class) {
    parameters.container.set(e2eDatabaseName)
}

/** Runs docker, with the output kept. The exit code is -1 when the time ran out. */
fun docker(timeoutSeconds: Long, vararg args: String): Pair<Int, String> {
    val builder = ProcessBuilder(listOf("docker") + args).redirectErrorStream(true)
    // Git Bash on Windows would rewrite a container path such as /var/lib/mysql into a Windows one.
    builder.environment()["MSYS_NO_PATHCONV"] = "1"
    val process = try {
        builder.start()
    } catch (_: IOException) {
        throw GradleException("docker is not on the PATH. The live-server tests start their database in a container, so they need Docker running.")
    }
    // Read on a thread of its own: reading here would wait for the process to end, so the limit below could never fire.
    val output = StringBuffer()
    val reader = Thread { output.append(process.inputStream.bufferedReader().readText()) }.apply { isDaemon = true }
    reader.start()
    if (!process.waitFor(timeoutSeconds, TimeUnit.SECONDS)) {
        process.destroyForcibly()
        return -1 to output.toString()
    }
    reader.join(5000)
    return process.exitValue() to output.toString()
}

val startE2eDatabase = tasks.register("startE2eDatabase") {
    description = "Starts a throwaway $e2eDatabaseImage for the live-server tests."
    group = "verification"
    usesService(e2eDatabase)
    doLast {
        // The service is what removes the container when the build ends; using it here creates it.
        e2eDatabase.get()
        docker(60, "rm", "-f", "-v", e2eDatabaseName)
        // A container still shutting down keeps its name and its port for a moment.
        waitFor("the previous live-server test database to go", 30) {
            // A docker that did not answer is not a container that is gone.
            val (listed, names) = docker(10, "ps", "-a", "--format", "{{.Names}}")
            listed == 0 && names.lines().none { it == e2eDatabaseName }
        }
        // The data lives in memory: a volume would outlive the container and fill Docker's disk.
        val (started, output) = docker(
            300, "run", "-d", "--rm", "--name", e2eDatabaseName, "--tmpfs", "/var/lib/mysql",
            "-e", "MARIADB_ROOT_PASSWORD=$e2eDatabasePassword", "-p", "127.0.0.1:$e2eDatabasePort:3306", e2eDatabaseImage,
        )
        check(started == 0) { "docker could not start $e2eDatabaseImage:\n$output" }
        // Over TCP: while the image sets itself up its first server listens on a socket only, and a ping through the socket would pass.
        waitFor("the live-server test database to answer", 90) {
            docker(10, "exec", e2eDatabaseName, "mariadb-admin", "ping", "-h127.0.0.1", "-uroot", "-p$e2eDatabasePassword", "--silent").first == 0
        }
    }
}

/** Tries {@code ready} once a second for up to {@code seconds}, and fails the build, saying what it waited for, if it never holds. */
fun waitFor(what: String, seconds: Int, ready: () -> Boolean) {
    val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(seconds.toLong())
    while (!ready()) {
        check(System.nanoTime() < deadline) { "gave up waiting $seconds seconds for $what" }
        Thread.sleep(1000)
    }
}

// What the live-server tests leave behind: the server, its worlds and logs, and the plugins it downloaded.
tasks.register<Delete>("cleanE2e") {
    description = "Deletes the live-server tests' generated server folder (platform/paper-plugin/src/test/e2e/generated)."
    group = "verification"
    delete(e2eDirectory.dir("generated"))
}

// Lines of the server log a spec causes on purpose, by the spec that causes them: each a regular
// expression for the whole line, and how many times the specs cause it. Add one here, with the spec
// that causes it, rather than loosen the check. A line logged more often than that is an error like
// any other. Only a logged line, one that starts with its time, is held to the list. The exception
// printed under it has no time and is excused with it (see e2eLogFailures), so no such line is listed
// here. A frame of this plugin's own code printed under the line fails the run unless `ourStack` says
// the spec causes that too.
data class E2eExpectedLine(val line: Regex, val times: Int, val ourStack: Boolean = false)

val e2eExpectedLogLines = mapOf(
    // self.spec.ts breaks duel-config.yml once on purpose, to see a reload refuse it and change nothing.
    "self" to listOf(
        E2eExpectedLine(
            Regex("""^\[[^\]]*] \[[^\]]*/ERROR]: \[HomelandSecurity] \[Config] game-config/duel-config\.yml could not be read\. The file is not valid YAML: .*"""),
            1,
            ourStack = true,
        ),
        E2eExpectedLine(
            Regex("""^\[[^\]]*] \[[^\]]*/ERROR]: \[HomelandSecurity] \[Config] Failed to load Duel config \(game-config/duel-config\.yml\)"""),
            1,
            ourStack = true,
        ),
    ),
)

// Lines the server or another plugin logs whatever the specs do. Excused as the lines above are, but no
// spec causes them, so a run that logs none of them is not told its list is stale.
val e2eServerNoise = listOf(
    // Many bots disconnect at the end of a run while the server sends "left the game" to the rest: server noise, not the
    // plugin. Not counted, since how many bots are still connected varies; a frame of ours under it still fails the run.
    E2eExpectedLine(
        Regex("""^\[[^\]]*] \[Netty [^\]]*/WARN]: Failed to deliver packet, sending fallback clientbound/minecraft:system_chat$"""),
        Int.MAX_VALUE,
    ),
    // packetevents' own update check at boot, when GitHub rate-limits it (HTTP 403): not ours, and it cannot be switched off.
    E2eExpectedLine(
        Regex("""^\[[^\]]*] \[packetevents-update-check-thread/WARN]: $"""),
        1,
    ),
)

// Every expected line, whichever spec causes it, and the noise.
val e2eExpectedLines = e2eExpectedLogLines.values.flatten() + e2eServerNoise

// The specs this run was asked for, as -PtestFiles names them: the runner keeps a spec whose name
// holds one of the words. Every spec, when it is not given.
val e2eSpecFilters = providers.gradleProperty("testFiles").orNull?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }
fun e2eSpecRan(spec: String): Boolean = e2eSpecFilters?.any { spec.contains(it) } ?: true

/** The lines of a server log that say something went wrong, less what a spec causes on purpose. */
fun e2eLogFailures(lines: List<String>): List<String> {
    // An ERROR line, whatever thread says it, the first line of an exception printed without one, or a
    // stack frame of this plugin's own code under a line of any level: a spec sees chat and dialogs,
    // never the console, so a handler that throws can leave every spec green. A frame is written after
    // the jar it is in, as HomelandSecurity-2.0.0.jar//com.minecraftcitiesnetwork...
    val wrong = listOf(
        Regex("""^\[[^\]]*] \[[^\]]*/(ERROR|FATAL)]"""),
        Regex("""^[\w.$]+(Exception|Error)\b"""),
    )
    val ourFrame = Regex("""^\s+at (\S+//)?com\.minecraftcitiesnetwork\.homelandsecurity\.""")
    // A line with no timestamp continues the logged line above it, so an exception printed under an
    // expected line is expected too, and a frame of ours where that line says so. Each expected line
    // is counted, and one past its count is not.
    val logged = Regex("""^\[\d""")
    val seen = IntArray(e2eExpectedLines.size)
    var expected: E2eExpectedLine? = null
    return lines.filter { line ->
        if (logged.containsMatchIn(line)) {
            val which = e2eExpectedLines.indexOfFirst { it.line.matches(line) }
            expected = e2eExpectedLines.getOrNull(which)?.takeIf { ++seen[which] <= it.times }
        }
        if (ourFrame.containsMatchIn(line)) expected?.ourStack != true else expected == null && wrong.any { it.containsMatchIn(line) }
    }
}

// The specs passing is not enough: a plugin that did not enable, or logged an error, still answers tab
// completion. This reads the server's log after the specs, and runs even when they failed, so a log
// that explains the failure is shown with it.
val checkE2eServerLog = tasks.register("checkE2eServerLog") {
    description = "Fails if the live-server tests' server logged an error, or the plugin did not enable or finish starting."
    group = "verification"
    val log = e2eRunDirectory.file("logs/latest.log").asFile
    // generated/ is kept between runs, so a log older than this build is a previous run's.
    val configured = System.currentTimeMillis()
    doLast {
        check(log.exists() && log.lastModified() >= configured) { "the live-server tests left no server log at $log in this run" }
        // Paper rolls latest.log at midnight, so a run that crosses it has its start in an archive. The
        // provision step empties the folder, so every archive in it is this run's.
        val rolled = log.parentFile.listFiles { file -> file.name.endsWith(".log.gz") }
            .orEmpty().sortedBy { it.lastModified() }
        val lines = rolled.flatMap { file -> GZIPInputStream(file.inputStream()).bufferedReader().use { it.readLines() } } +
            log.readLines()
        check(lines.any { it.contains("HomelandSecurity plugin enabled!") }) {
            "the plugin never reported that it enabled. See $log"
        }
        check(lines.any { it.contains("Other plugins can now load HomelandSecurityApi.") }) {
            "the plugin never registered its api, so its boot chain did not finish. See $log"
        }
        val failures = e2eLogFailures(lines)
        check(failures.isEmpty()) {
            "the test server logged ${failures.size} error line(s). See $log:\n" + failures.take(20).joinToString("\n")
        }
        // A line no run logs any more leaves its entry excusing nothing, and the next one like it passes.
        // Checked after the errors, so a run with both shows the errors first.
        val unused = e2eExpectedLogLines.filterKeys(::e2eSpecRan).values.flatten().filter { expected -> lines.none(expected.line::matches) }
        check(unused.isEmpty()) {
            "no line of the server log matched these expected lines, so the spec that causes them changed: $unused. See $log"
        }
    }
}

// Plugwright registers its tasks after this script has run, so they are looked up once the project is
// evaluated. tasks.named throws if a name is not there, so a rename in a later plugwright fails the
// build at once instead of leaving the database and the pinned jar unwired.
afterEvaluate {
    tasks.named("plugwrightProvisionLocal") {
        dependsOn(startE2eDatabase, e2eServerJar)
        // Paper rolls the last run's latest.log into an archive as it starts, which the log check would read as this run's.
        val logs = e2eRunDirectory.dir("logs").asFile
        doFirst { logs.deleteRecursively() }
    }
    // plugwrightTest runs the environments itself, so the one task a person types is the one finalized.
    listOf("plugwrightTest", "plugwrightTestLocal").forEach { name -> tasks.named(name) { finalizedBy(checkE2eServerLog) } }
}

// A relocation as wide as this name's package would rewrite it, and Namebook would never be found.
tasks.named("checkShadedJar") {
    val jar = tasks.shadowJar.flatMap { it.archiveFile }
    doLast {
        val resolver = "com/minecraftcitiesnetwork/homelandsecurity/integration/IntegrationResolver.class"
        val namebook = "com.minecraftcitiesnetwork.namebook.api.Namebook"
        val bytes = ZipFile(jar.get().asFile).use { zip ->
            zip.getInputStream(checkNotNull(zip.getEntry(resolver)) { "The shaded jar has no $resolver." }).readBytes()
        }
        check(String(bytes, Charsets.ISO_8859_1).contains(namebook)) {
            "A relocation rewrote $namebook in $resolver, so Namebook would never be found."
        }
    }
}

tasks.register<Copy>("stageGameConfig") {
    description = "Overwrites the run server's game-config/ with the files as they are in the repo."
    group = "verification"
    from(layout.projectDirectory.dir("src/main/resources/game-config"))
    into(rootProject.layout.projectDirectory.dir("run/plugins/HomelandSecurity/game-config"))
}

val weaponMechanicsVersion = libs.versions.weaponmechanics.get()
val packetEventsVersion = libs.versions.packetevents.get()

val acceptEula = tasks.register("acceptEula") {
    description = "Writes run/eula.txt so the server does not stop on first boot."
    group = "verification"
    val eula = rootProject.layout.projectDirectory.file("run/eula.txt").asFile
    outputs.file(eula)
    doLast {
        eula.parentFile.mkdirs()
        eula.writeText("# Accepted for local testing only.\neula=true\n")
    }
}

tasks {
    runServer {
        minecraftVersion(libs.versions.minecraft.get())
        // The server's folder stays at the repository root, where it has always been.
        runDirectory.set(rootProject.layout.projectDirectory.dir("run"))
        dependsOn(acceptEula)
        downloadPlugins {
            // By version ID: the version number alone resolves to the Fabric jar.
            modrinth("worldedit", "YFnqiUlL") // 7.4.6, bukkit
            modrinth("worldguard", libs.versions.worldguard.get())
            github("retrooper", "packetevents", "v$packetEventsVersion", "packetevents-spigot-$packetEventsVersion.jar")
            github("WeaponMechanics", "WeaponMechanics", "v$weaponMechanicsVersion", "WeaponMechanics-$weaponMechanicsVersion.jar")
            github("WeaponMechanics", "MechanicsCore", "v$weaponMechanicsVersion", "MechanicsCore-$weaponMechanicsVersion.jar")
        }
    }
    // The shaded jar takes the plain name.
    jar {
        archiveClassifier = "unshaded"
    }
    shadowJar {
        configurations = listOf(project.configurations.runtimeClasspath.get())

        archiveClassifier.set("")
        // The jar keeps the name operators deploy: HomelandSecurity-<version>.jar.
        archiveBaseName.set("HomelandSecurity")

        dependencies {
            exclude(dependency("net.kyori:.*"))
        }
        mergeServiceFiles()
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
    test {
        // For a machine with no Docker that runs Linux containers, such as the Windows CI runner.
        // Said in the output, so a run with it never reads as one that ran the database tests.
        if (providers.gradleProperty("skipDatabaseTests").isPresent) {
            exclude("**/*IT.class")
            // Wall-clock budgets: a shared Windows runner is not the machine they were measured on.
            useJUnitPlatform { excludeTags("load") }
            doFirst {
                logger.lifecycle("-PskipDatabaseTests: the database tests (every *IT class) are left out of this run.")
            }
        }
        // TimeDto mixes the default zone and UTC. The locale is pinned so no test reads a machine's own number format.
        jvmArgs("-Duser.timezone=UTC", "-Duser.language=en", "-Duser.country=US")
        // SignatureConventionTest reads the soft dependencies' classes, which the test classpath leaves out.
        val mainCompileClasspath = sourceSets.main.get().compileClasspath
        jvmArgumentProviders.add(CommandLineArgumentProvider {
            listOf("-Dhomelandsecurity.mainCompileClasspath=${mainCompileClasspath.asPath}")
        })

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
        // Docker Engine 29 rejects API versions below `docker-api` in the catalog, and the database tests then cannot start.
        if (System.getenv("DOCKER_API_VERSION") == null) {
            val dockerApiVersion = libs.versions.docker.api.get()
            environment("DOCKER_API_VERSION", dockerApiVersion)
            systemProperty("api.version", dockerApiVersion)
        }
        testLogging {
            events("failed", "skipped")
            exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        }
    }
}
