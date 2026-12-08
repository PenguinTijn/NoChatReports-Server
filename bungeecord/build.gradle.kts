plugins {
    java
    id("com.gradleup.shadow") version "9.6.1"
}

val packetEventsVersion = "2.15.0"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    // Ship Java 21 bytecode so the jar also runs on older Java 21+ hosts.
    options.release = 21
}

tasks.processResources {
    filesMatching("bungee.yml") {
        expand("version" to project.version)
    }
}

dependencies {
    compileOnly("net.md-5:bungeecord-api:1.21-R0.3")
    // native chat components for the clickable /ncrp feedback
    compileOnly("net.md-5:bungeecord-chat:1.21-R0.3")

    implementation(project(":common"))
    implementation("com.github.retrooper:packetevents-bungeecord:${packetEventsVersion}") {
        exclude(module = "netty-all")
    }
    implementation("com.google.code.gson:gson:2.15.0")
}

tasks.jar {
    enabled = false
}

tasks.shadowJar {
    archiveBaseName.set("NoChatReports-Bungee")
    archiveClassifier.set("")
    archiveVersion.set(project.version.toString())

    // PacketEvents keeps its own copies of gson and adventure, relocated so they
    // never clash with the ones provided by the proxy.
    relocate("com.github.retrooper.packetevents", "nl.penguintijn.nochatreports.shaded.packetevents")
    relocate("io.github.retrooper.packetevents", "nl.penguintijn.nochatreports.shaded.packetevents.impl")
    relocate("net.kyori", "nl.penguintijn.nochatreports.shaded.kyori")
    relocate("com.google.gson", "nl.penguintijn.nochatreports.shaded.gson")

    duplicatesStrategy = DuplicatesStrategy.EXCLUDE

    // We ship bungee.yml; drop the plugin.yml bundled by PacketEvents so no
    // stale descriptor (pointing at relocated classes) remains in the jar.
    exclude("plugin.yml")

    exclude("META-INF/*.SF", "META-INF/*.DSA", "META-INF/*.RSA")
    exclude("META-INF/versions/*/module-info.class", "module-info.class")

    mergeServiceFiles()
}

tasks.build {
    dependsOn(tasks.shadowJar)
}
