// The settings by dotted path and the small formats they are written in: what everything in newm
// reads its settings through. No window manager, no bars.
plugins {
    alias(libs.plugins.kotlin.jvm)
}

dependencies {
    // (Its log.)
    api(libs.caulis.log)
}
