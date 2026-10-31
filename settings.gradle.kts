rootProject.name = "newm"

plugins {
    // Downloads the right JDK automatically if it is not installed.
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

// newm's modules besides this project (the compositor itself): see docs/en/development.md.
include(":newm-config")
project(":newm-config").projectDir = file("api/newm-config")
include(":newm-util")
project(":newm-util").projectDir = file("api/newm-util")
include(":newm-ui-kit")
project(":newm-ui-kit").projectDir = file("ui/newm-ui-kit")
include(":newm-tray")
project(":newm-tray").projectDir = file("services/newm-tray")
include(":newm-system")
project(":newm-system").projectDir = file("services/newm-system")

dependencyResolutionManagement {
    repositories {
        mavenCentral()
        // Caulis' own Maven repository on GitHub Pages: the same releases (same coordinates and
        // signatures), for a version not on Central yet (Central's free monthly limit). Only
        // Caulis is looked up there; Central stays first, so a version on either works.
        maven("https://aristarkhkenebas.github.io/caulis/maven") {
            content { includeGroup("io.github.aristarkhkenebas") }
        }
        google()
    }
}

// Caulis comes from Maven Central or its GitHub Pages mirror (the version in
// gradle/libs.versions.toml). To build
// against its sources next to this folder (~/projects/caulis) instead — trying a change
// before it is released — run with -Pcaulis.local=true: Gradle then swaps
// io.github.aristarkhkenebas:* for those projects.
val caulisSources = file("../caulis")
if (providers.gradleProperty("caulis.local").orNull == "true" && caulisSources.resolve("caulis-core").isDirectory) {
    includeBuild(caulisSources)
}
