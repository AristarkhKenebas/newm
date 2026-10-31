// Small helpers everything uses: Python's rounding, the words in your language, the template's
// text, running a command for its output. No window manager, no bars.
plugins {
    alias(libs.plugins.kotlin.jvm)
}

dependencies {
    api(project(":newm-config"))
    // (Processes, to start commands.)
    implementation(libs.caulis.wm)
}
