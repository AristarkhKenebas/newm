// The tray: the StatusNotifier watcher and its items over D-Bus. A service: no views, nothing of the
// window manager; its items are Compose state, which the bar reads.
plugins {
    alias(libs.plugins.kotlin.jvm)
}

dependencies {
    api(project(":newm-ui-kit"))
    api(libs.caulis.wm)
}
