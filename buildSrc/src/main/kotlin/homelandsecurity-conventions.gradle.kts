import net.ltgt.gradle.errorprone.errorprone

plugins {
    java
    checkstyle
    id("net.ltgt.errorprone")
}

// A precompiled script plugin cannot use the generated `libs` accessors.
val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")

group = "com.minecraftcitiesnetwork"

val targetJavaVersion = libs.findVersion("java").get().requiredVersion.toInt()

java.toolchain.languageVersion.set(JavaLanguageVersion.of(targetJavaVersion))

// Every module resolves from the same places: the api hands out types from several of them.
repositories {
    mavenCentral()
    maven {
        name = "papermc-repo"
        url = uri("https://repo.papermc.io/repository/maven-public/")
    }

    maven("https://repo.essentialsx.net/releases/")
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
    compileOnly(libs.findLibrary("annotations").get())
    compileOnly(libs.findLibrary("jspecify").get())
    errorprone(libs.findLibrary("error-prone-core").get())
    errorprone(libs.findLibrary("nullaway").get())
    testCompileOnly(libs.findLibrary("annotations").get())
    testImplementation(platform(libs.findLibrary("junit-bom").get()))
    testImplementation(libs.findLibrary("junit-jupiter").get())
    testRuntimeOnly(libs.findLibrary("junit-platform-launcher").get())
}

checkstyle {
    toolVersion = libs.findVersion("checkstyle").get().requiredVersion
    configDirectory.set(rootProject.layout.projectDirectory.dir("config/checkstyle"))
}

tasks {
    test {
        useJUnitPlatform()
    }

    withType(JavaCompile::class) {
        options.release.set(targetJavaVersion)
        options.encoding = "UTF-8"
        // A {@link} or @see to a type that is gone fails the compile, in every module and the tests.
        options.compilerArgs.add("-Xdoclint:reference/private")
        options.errorprone {
            enabled.set(name == "compileJava")
            disableAllChecks.set(true)
            error("NullAway")
            option("NullAway:AnnotatedPackages", "com.minecraftcitiesnetwork.homelandsecurity")
            option("NullAway:CustomNullableAnnotations", "org.jetbrains.annotations.Nullable")
            option("NullAway:CustomNonnullAnnotations", "org.jetbrains.annotations.NotNull")
            option("NullAway:AcknowledgeRestrictiveAnnotations", "true")
            option("NullAway:CheckOptionalEmptiness", "true")
            option("NullAway:CheckContracts", "true")
        }
    }
    // -classfile: JOML, from paper-api, warns once per class read.
    named<JavaCompile>("compileJava") {
        options.compilerArgs.addAll(listOf("-Xlint:all,-classfile", "-Xmaxerrs", "500"))
    }
    named<JavaCompile>("compileTestJava") {
        options.compilerArgs.addAll(listOf("-Xlint:all,-serial", "-Xmaxerrs", "500"))
    }
}
