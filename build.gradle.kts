allprojects {
    group = "nl.penguintijn"
    version = "0.1.1"
    description = "Strip chat signatures and advertise a report-safe server for No-Chat-Reports clients."
}

subprojects {
    repositories {
        mavenCentral()
        maven("https://repo.papermc.io/repository/maven-public/")
        maven("https://repo.codemc.io/repository/maven-releases/")
    }
}
