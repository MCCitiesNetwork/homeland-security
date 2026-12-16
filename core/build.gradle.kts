plugins {
    `java-library`
    id("homelandsecurity-conventions")
}

// Not published: a bare "core" artifactId would claim a generic coordinate, so it would need a prefixed one first.

// Persistence and rules: the mappers, the stores, and what decides blame, records and debts. It
// names nothing in the plugin module. Its rules are written against Bukkit's events and items, as
// the api's contracts are, so it compiles against Paper.
dependencies {
    api(projects.api)

    // packetevents is declared again in the plugin module, since compileOnly does not pass on.
    compileOnlyApi(libs.paper.api)
    compileOnly(libs.packetevents)
    compileOnly(libs.floodgate)

    // Shaded into the plugin jar, and relocated there.
    api(libs.plugin.infrastructure)
    api(libs.configurate.yaml)
    api(libs.mybatis)
}
