plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "NoChatReports-Server"

include("common", "server", "bungeecord", "velocity", "universal")
