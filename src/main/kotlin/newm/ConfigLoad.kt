package newm

/**
 * Takes [settings] (nested maps, newm's names) as the configuration; every value follows.
 * (theme = "jadefire": the look's settings underneath, the configuration's own win.)
 */
fun Config.loadConfig(settings: Map<String, Any?>) = take(NiriPreset.underlay(newm.bar.NewmThemes.underlay(settings)))
