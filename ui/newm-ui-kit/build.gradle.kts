// What newm's views and services share for pictures: icons from themes and files, made off the
// compositor's thread. (More of the kit comes here as the views become modules of their own.)
plugins {
    alias(libs.plugins.kotlin.jvm)
}

dependencies {
    api(project(":newm-util"))
    api(libs.caulis.compose)
}
