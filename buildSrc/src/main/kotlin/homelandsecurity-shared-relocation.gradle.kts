import java.util.zip.ZipFile

plugins {
    id("com.gradleup.shadow")
}

// Shadow rewrites matching string constants too, so each entry is the library's exact package:
// a bare com.minecraftcitiesnetwork would catch the name IntegrationResolver looks Namebook up by,
// and this plugin's own classes, which are under com.minecraftcitiesnetwork.homelandsecurity.
val base = "com.minecraftcitiesnetwork.homelandsecurity"
val prefix = "$base.libraries"
val relocated = listOf(
    "org.spongepowered.configurate",
    "io.leangen.geantyref",
    "org.apache.ibatis",
    "de.bsommerfeld.pathetic",
    "com.minecraftcitiesnetwork.pluginInfrastructure",
)

val shadowJar = tasks.named<com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar>("shadowJar") {
    relocated.forEach {
        relocate(it, "$prefix.$it")
    }
}

// A relocation that misses, or one that catches the plugin's own classes, loads fine in a build and
// fails on a server. A task of its own, with no outputs, so it reads the jar on every build.
val checkShadedJar = tasks.register("checkShadedJar") {
    description = "Fails when the shaded jar holds a class outside the plugin's package, or a library left unrelocated."
    group = "verification"
    val jar = shadowJar.flatMap { it.archiveFile }
    val descriptor = layout.projectDirectory.file("src/main/resources/paper-plugin.yml")
    inputs.file(jar)
    inputs.file(descriptor)
    doLast {
        val names = ZipFile(jar.get().asFile).use { zip -> zip.entries().asSequence().map { it.name }.toList() }
        val main = descriptor.asFile.readLines().first { it.startsWith("main:") }.substringAfter(":").trim()
        val pluginClass = main.replace('.', '/') + ".class"
        check(pluginClass in names) { "The shaded jar has no $pluginClass, which paper-plugin.yml names as main." }
        // Every class is the plugin's or a relocated library's. A library missing from the list
        // above lands outside the plugin's package, and so does one a dependency brings along.
        val own = base.replace('.', '/') + "/"
        val outside = names.filter { it.endsWith(".class") }
            .map { it.replace(Regex("^META-INF/versions/\\d+/"), "") }
            .filter { !it.startsWith(own) && it != "module-info.class" }
        check(outside.isEmpty()) {
            "The shaded jar holds ${outside.size} class(es) outside $own, such as ${outside.take(5)}. Relocate their library above."
        }
        val missing = relocated.map { prefix.replace('.', '/') + "/" + it.replace('.', '/') + "/" }
            .filter { folder -> names.none { it.startsWith(folder) } }
        check(missing.isEmpty()) { "The shaded jar has nothing under $missing, so those libraries were not relocated there." }
    }
}

tasks.named("build") {
    dependsOn(checkShadedJar)
}
