// A jar plugin of newm. newm brings Caulis, Kotlin and Compose: nothing of them goes into the jar.
// To build against newm itself: the jar build/install/newm/lib/newm-*.jar of your checkout
// (./gradlew installDist in newm), or NEWM_LIB pointing at newm's lib folder.
plugins {
    kotlin("jvm") version "2.4.21"
}

// (Kotlin cannot write JDK 27's bytecode yet: both at 26, which newer JDKs run.)
java { targetCompatibility = JavaVersion.VERSION_26 }

val newmLib = providers.environmentVariable("NEWM_LIB").orElse("../../../build/install/newm/lib")

dependencies {
    compileOnly(fileTree(newmLib) { include("*.jar") })
}
