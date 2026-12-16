plugins {
    `maven-publish`
    `java-library`
}

java {
    withSourcesJar()
    withJavadocJar()
}

tasks.javadoc {
    // About a thousand members have no comment yet, so only a missing one is let through.
    (options as StandardJavadocDocletOptions).addBooleanOption("Xdoclint:all,-missing", true)
}

publishing {
    repositories {
        // The deploy workflow passes the full URL, including /snapshots or /releases. Without one there
        // is nowhere to publish but the local repository.
        providers.gradleProperty("deployUrl").orNull?.let { deployUrl ->
            maven {
                name = "deploy"
                url = uri(deployUrl)
                credentials {
                    username = providers.gradleProperty("deployUsername").orNull
                    password = providers.gradleProperty("deployPassword").orNull
                }
            }
        }
    }
    publications.withType<MavenPublication>().configureEach {
        pom {
            url.set("https://github.com/MCCitiesNetwork/homeland-security")
            licenses {
                license {
                    name.set("MIT License")
                    url.set("https://opensource.org/licenses/MIT")
                    distribution.set("repo")
                }
            }
            developers {
                developer {
                    id.set("MCCitiesNetwork")
                    name.set("MC Cities Network")
                }
            }
            scm {
                connection.set("scm:git:git://github.com/MCCitiesNetwork/homeland-security.git")
                developerConnection.set("scm:git:ssh://git@github.com/MCCitiesNetwork/homeland-security.git")
                url.set("https://github.com/MCCitiesNetwork/homeland-security")
            }
        }
    }
}
