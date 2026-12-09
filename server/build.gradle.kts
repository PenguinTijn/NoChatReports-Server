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
    // paper-api 26.3 requires a Java 25 runtime target.
}

tasks.processResources {
    filesMatching("plugin.yml") {
        expand("version" to project.version)
    }
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:26.3.build.246-stable")
    // chat components for the compact, clickable /ncr feedback; provided at
    // runtime by Spigot/Paper, kept out of the shaded jar on purpose
    compileOnly("net.md-5:bungeecord-chat:1.21-R0.3")

    implementation(project(":common"))
    implementation("com.github.retrooper:packetevents-spigot:${packetEventsVersion}") {
        exclude(module = "netty-all")
    }
    implementation("com.google.code.gson:gson:2.15.0")

    testImplementation(platform("org.junit:junit-bom:5.14.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.jar {
    enabled = false
}

tasks.shadowJar {
    archiveBaseName.set("NoChatReports-Bukkit")
    archiveClassifier.set("")
    archiveVersion.set(project.version.toString())

    // PacketEvents (all its flavors) keeps its own copies of gson and adventure,
    // relocated so they never clash with the ones provided by the host platform.
    // PacketEvents: the API lives in a shared namespace (identical bytecode across
    // platform modules, dedupes during the universal assembly step), the platform
    // implementation gets a distinct namespace so the three flavors never collide
    // inside the universal jar (bungee/velocity handlers share the same package
    // upstream; server uses injector/handlers).
    relocate("com.github.retrooper.packetevents", "nl.penguintijn.nochatreports.shaded.packetevents")
    relocate("io.github.retrooper.packetevents", "nl.penguintijn.nochatreports.shaded.pe.impl.spigot")
    relocate("net.kyori", "nl.penguintijn.nochatreports.shaded.kyori")
    relocate("com.google.gson", "nl.penguintijn.nochatreports.shaded.gson")

    // Our own plugin.yml/bungee.yml must win against any files bundled by PacketEvents.
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE

    exclude("META-INF/*.SF", "META-INF/*.DSA", "META-INF/*.RSA")
    exclude("META-INF/versions/*/module-info.class", "module-info.class")

    mergeServiceFiles()
}

tasks.build {
    dependsOn(tasks.shadowJar)
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
    testLogging {
        events("failed", "skipped")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}
