plugins {
    `java-library`
    id("homelandsecurity-conventions")
    id("homelandsecurity-publish")
}

// What another plugin compiles against, and the one module that is published. Its contracts hand
// out Bukkit, Adventure, packetevents and WorldGuard types, so it cannot be compiled without them.
dependencies {
    compileOnlyApi(libs.paper.api)
    compileOnlyApi(libs.worldguard)
    compileOnlyApi(libs.packetevents)
    compileOnlyApi(libs.annotations)
}

publishing {
    publications {
        create<MavenPublication>("maven") {
            // Prefixed: a bare "api" would claim a generic coordinate in a shared repository.
            artifactId = "homelandsecurity-api"
            from(components["java"])
            pom {
                name.set("HomelandSecurity API")
                description.set("Public API for the HomelandSecurity plugin")
            }
        }
    }
}
