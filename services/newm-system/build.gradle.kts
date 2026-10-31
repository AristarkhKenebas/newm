// The computer's state as the bars show it: battery, network, Wi-Fi, Bluetooth and its agent, sound,
// power profiles, media, over D-Bus and system files. Services: no views, nothing of the window
// manager; what they hold is Compose state, which the views read.
plugins {
    alias(libs.plugins.kotlin.jvm)
}

dependencies {
    api(project(":newm-util"))
    api(libs.caulis.wm)
    api(libs.caulis.compose)
}
