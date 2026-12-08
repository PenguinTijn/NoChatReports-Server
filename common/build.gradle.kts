plugins {
    `java-library`
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release = 21
}

dependencies {
    // PacketEvents API + gson are provided by every host platform, but they are also
    // shaded (and relocated) into the final platform jars by the platform modules.
    api("com.github.retrooper:packetevents-api:2.15.0") {
        exclude(module = "netty-all")
    }
    api("com.google.code.gson:gson:2.15.0")

    api("net.kyori:adventure-api:4.26.1")
    api("net.kyori:adventure-nbt:4.26.1")

    testImplementation(platform("org.junit:junit-bom:5.14.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
    testLogging {
        events("failed", "skipped")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}
