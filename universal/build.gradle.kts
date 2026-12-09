// Assembles the single deliverable jar that installs on every platform
// (Bukkit/Spigot/Paper/Purpur/Folia, BungeeCord/Waterfall, Velocity) by merging
// the three platform shadow jars.
//
// Each platform module relocates its PacketEvents implementation into a distinct
// namespace (`.shaded.pe.impl.spigot` / `.bungee` / `.velocity`) while the API,
// gson and kyori namespaces are shared and identical across the three jars — so
// the merge only ever deduplicates identical files. The host reads its own
// platform descriptor (plugin.yml / bungee.yml / velocity-plugin.json) and
// lazy-loads only "its" classes; the other platforms' classes are never touched.

plugins {
    base
}

val universalJar = tasks.register<Jar>("universalJar") {
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    destinationDirectory.set(layout.buildDirectory.dir("libs"))
    archiveBaseName.set("NoChatReports")
    archiveClassifier.set("")
    archiveVersion.set(rootProject.version.toString())

    dependsOn(":server:shadowJar", ":bungeecord:shadowJar", ":velocity:shadowJar")
    from({ zipTree(rootProject.project(":server").layout.buildDirectory.file("libs/NoChatReports-Bukkit-${rootProject.version}.jar").get().asFile) })
    from({ zipTree(rootProject.project(":bungeecord").layout.buildDirectory.file("libs/NoChatReports-Bungee-${rootProject.version}.jar").get().asFile) })
    from({ zipTree(rootProject.project(":velocity").layout.buildDirectory.file("libs/NoChatReports-Velocity-${rootProject.version}.jar").get().asFile) })

    // the three platform jars each already carry their own descriptor
    // (plugin.yml / bungee.yml / velocity-plugin.json) - keep all three, dedupe
    // everything else, and drop packaging metadata we do not want in a plugin jar
    exclude("META-INF/maven/**", "META-INF/DEPENDENCIES", "META-INF/LICENSE*", "META-INF/NOTICE*")
    exclude("META-INF/*.SF", "META-INF/*.DSA", "META-INF/*.RSA")
    exclude("module-info.class", "META-INF/versions/*/module-info.class")
}

tasks.named("assemble") {
    dependsOn(universalJar)
}
