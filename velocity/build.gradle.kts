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
    // velocity-api 4.3 requires a Java 25 runtime target.
}

dependencies {
    compileOnly("com.velocitypowered:velocity-api:4.3.1")
    compileOnly("org.slf4j:slf4j-api:2.0.17")
    compileOnly("com.google.inject:guice:7.0.0")

    testImplementation("com.velocitypowered:velocity-api:4.3.1")

    implementation(project(":common"))
    implementation("com.github.retrooper:packetevents-velocity:${packetEventsVersion}") {
        exclude(module = "netty-all")
    }
    implementation("com.google.code.gson:gson:2.15.0")

    annotationProcessor("com.velocitypowered:velocity-api:4.3.1")

    testImplementation(platform("org.junit:junit-bom:5.14.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.jar {
    enabled = false
}

tasks.shadowJar {
    archiveBaseName.set("NoChatReports-Velocity")
    archiveClassifier.set("")
    archiveVersion.set(project.version.toString())

    // PacketEvents keeps its own copies of gson and adventure, relocated so they
    // never clash with the ones provided by the proxy. Platform-facing code in
    // this module deliberately avoids those packages and talks to the proxy
    // libraries through the host classes instead.
    relocate("com.github.retrooper.packetevents", "nl.penguintijn.nochatreports.shaded.packetevents")
    relocate("io.github.retrooper.packetevents", "nl.penguintijn.nochatreports.shaded.packetevents.impl")
    relocate("net.kyori", "nl.penguintijn.nochatreports.shaded.kyori")
    relocate("com.google.gson", "nl.penguintijn.nochatreports.shaded.gson")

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
