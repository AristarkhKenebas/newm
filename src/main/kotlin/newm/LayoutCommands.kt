package newm

// Layout's part: newm cmd.

import dev.caulis.log.Logger
import dev.caulis.wm.Caulis
import newm.bar.connectionChanged
import newm.bar.showLevel

private val log = Logger("layout")

/** newm's commands (newm-cmd): restart (newm's own), lock, config, update-config, debug, inhibit-idle, finish-inhibit-idle, close-launcher, clean, unlock. */
internal fun Layout.runCommand(cmd: String, arg: String?): String? {
    if (cmd == "niri-import") return niriImportReport(arg)
    log.trace { "Received command $cmd" }
    // (Drawn above the lock screen, though they get no input: not while it is locked.)
    if (cmd in SHOWN_ABOVE_THE_LOCK && (isLocked() || desktopOrNull()?.locked == true)) {
        log.info { "newm cmd $cmd while the screen is locked: refused" }
        return "The screen is locked"
    }
    return when (cmd) {
        "lock" -> {
            ensureLocked(anim = arg?.contains("anim") == true, dim = arg?.contains("dim") == true)
            null
        }
        "config" -> Config.printConfig()
        "update-config" -> {
            updateConfig()
            null
        }
        "debug" -> debugStr()
        // input watch: which mouse button is which (see InputWatch; `newm cmd input watch` asks on and on).
        "input" -> inputCommand(arg)
        // Every key as the help (Super+/) has it, by group ("Super+Shift+H  Move the window left").
        // `newm cmd plugin list|enable <id>|disable <id>|reload [id]`: not while locked (a plugin's code runs).
        "plugin" -> if (isLocked() || desktopOrNull()?.locked == true) "The screen is locked" else caulis.pluginCommand(arg.orEmpty()).ifEmpty { null }
        "keys" -> keyHelpEntries().let { all ->
            val width = all.maxOfOrNull { e -> e.keys.joinToString(" / ") { keyHelpKeyText(it) }.length } ?: 0
            all.groupBy { it.sectionTitle }.entries.joinToString("\n\n") { (title, lines) ->
                newm.bar.tr(title) + "\n" + lines.joinToString("\n") { e -> "  " + e.keys.joinToString(" / ") { keyHelpKeyText(it) }.padEnd(width + 2) + newm.bar.tr(e.what) }
            }.ifEmpty { "no keys" }
        }
        "inhibit-idle" -> {
            idleInhibitUser = true
            null
        }
        // `newm cmd displays extend|mirror|laptop|other`: how the laptop's screen and a monitor are used (newm issue 169).
        "displays" -> {
            val word = arg?.trim()?.lowercase().orEmpty().let { if (it == "other") "external" else it }
            val mode = dev.caulis.wm.DisplayMode.of(word) ?: return "displays extend | mirror | laptop | other"
            caulis.useDisplays(mode)
            null
        }
        // `newm cmd special [name]`: shows or hides a special workspace (Hyprland's togglespecialworkspace).
        "special" -> {
            toggleSpecialWorkspace(arg?.trim()?.takeIf { it.isNotEmpty() } ?: "special")
            null
        }
        // `newm cmd scratchpad <name>`: shows or hides one of caulis.scratchpad(...).
        "scratchpad" -> {
            arg?.trim()?.takeIf { it.isNotEmpty() }?.let(::scratchpad)
            null
        }
        // full-redraw [on | off]: every frame drawn whole (to find out whether a flicker
        // comes from drawing only what changed).
        // log <area> <0..3> | log <area> reset: one area of the log in more detail, now (render, input, ...).
        "log" -> {
            val w = arg.orEmpty().trim().split(Regex("\\s+"))
            // (Caulis' areas, and newm's own: bar, sound, network, bluetooth, screenshot, auth, ...)
            val area = w.getOrNull(0)?.takeIf { it.matches(Regex("[a-z][a-z-]*")) }
                ?: return "log <area> <0..3>; Caulis' areas: ${dev.caulis.log.Log.AREAS.keys.joinToString()}; newm's: layout, view, state, gestures, keys, bar, tray, sound, network, bluetooth, power, screenshot, clipboard, launcher, panels, auth, session, config"
            when (val level = w.getOrNull(1)) {
                "reset" -> dev.caulis.log.Log.clearLevel(area)
                else -> dev.caulis.log.Log.setLevel(area, level?.toIntOrNull()?.coerceIn(0, 3) ?: return "a level is 0, 1, 2 or 3")
            }
            log.info { "The log of $area: ${w.getOrNull(1)}" }
            null
        }
        "full-redraw" -> desktopOrNull()?.let { d ->
            d.fullRedraw = when (arg?.trim()) { "on" -> true; "off" -> false; else -> !d.fullRedraw }
            if (d.fullRedraw) "on" else "off"
        }
        "caffeine" -> {
            // caffeine [minutes | on | off]
            when (val a = arg?.trim()?.ifEmpty { null }) {
                null -> caffeine(if (caffeineOn) null else 0)
                "off" -> caffeine(null)
                "on" -> caffeine(0)
                else -> a.toIntOrNull()?.let { caffeine(it) }
            }
            null
        }
        // focus-timer [minutes | stop]
        "focus-timer" -> {
            when (val a = arg?.trim()?.ifEmpty { null }) {
                null -> barModel.focusTimer.toggle()
                "stop" -> barModel.focusTimer.stop()
                else -> a.toIntOrNull()?.let { barModel.focusTimer.start(it) }
            }
            null
        }
        "finish-inhibit-idle" -> {
            idleInhibitUser = false
            null
        }
        "open-launcher" -> {
            enterLauncherOverlay()
            null
        }
        // The programs of autostart { } and how each is.
        "autostart" -> caulis.autostartStatus().joinToString("\n").ifEmpty { "no program started with the session" }
        // The startup sound now (to try it), or one of the presets: `newm cmd play-startup-sound glass`.
        "play-startup-sound" -> try {
            caulis.playStartupSound(arg?.trim()?.lowercase()?.ifEmpty { null })
            null
        } catch (e: IllegalArgumentException) {
            e.message
        }
        // The windows left out when the session came back (more than session.max_windows).
        "restore-rest" -> {
            val n = session.restLeft()
            restoreRest()
            if (n == 0) "nothing left" else "$n programs"
        }
        "close-launcher" -> {
            if (overlay is LauncherOverlay) exitOverlay()
            null
        }
        "bar" -> barCommand(arg.orEmpty())
        // `newm cmd colors [wallpaper[:style] | nord | #RRGGBB[:style] | caulis-palette:…]`: the colours, or what they are now.
        "colors" -> {
            val choice = arg?.trim().orEmpty()
            if (choice.isNotEmpty()) {
                newm.bar.NewmColors.choose(choice)
                barModel.refreshPalette()
            }
            barModel.palette?.code ?: barModel.theme?.let { "${it.name} (newm's own look)" } ?: "nord (the classic colours)"
        }
        // For newm's own tests only (NEWM_TEST_INPUT=1): the pointer moved, clicked, scrolled.
        "test-pointer" -> if (System.getenv("NEWM_TEST_INPUT") == "1") testPointer(arg.orEmpty()) else "Disabled"
        // "56+42" presses Alt and Shift together, then lets them go (evdev codes).
        "test-card" -> if (System.getenv("NEWM_TEST_INPUT") == "1") {
            // test-card wifi|wired|bluetooth on|off [name]
            val w = arg.orEmpty().trim().split(Regex("\\s+"), limit = 3)
            val kind = newm.bar.ConnectionEvent.Kind.valueOf(w.getOrElse(0) { "wifi" }.uppercase())
            barModel.connectionChanged(newm.bar.ConnectionEvent(kind, w.getOrNull(1) != "off", w.getOrNull(2), "audio-headphones"))
            null
        } else "NEWM_TEST_INPUT=1 only"
        // test-osd <0..1>: the volume's level shown (tests and pictures only: nothing is changed).
        "test-osd" -> if (System.getenv("NEWM_TEST_INPUT") == "1") {
            barModel.showLevel(newm.bar.Glyph.SPEAKER, "Volume", arg?.trim()?.toDoubleOrNull() ?: 0.5)
            null
        } else "NEWM_TEST_INPUT=1 only"
        "test-ask-password" -> if (System.getenv("NEWM_TEST_INPUT") == "1") {
            barModel.askPassword(newm.bar.WifiNetwork(arg ?: "Test", 70, true, "/", false, false))
            null
        } else "NEWM_TEST_INPUT=1 only"
        // `newm cmd test-key-raw <evdev code> down|up`: one key, held or let go (tests only).
        "test-key-raw" -> if (System.getenv("NEWM_TEST_INPUT") == "1") {
            val w = arg.orEmpty().trim().split(Regex("\\s+"))
            w.getOrNull(0)?.toIntOrNull()?.let { caulis.simulateKey(it, w.getOrNull(1) != "up") }
            null
        } else "Disabled"
        "test-keys" -> if (System.getenv("NEWM_TEST_INPUT") == "1") {
            val codes = arg.orEmpty().trim().split('+').mapNotNull { it.trim().toIntOrNull() }
            codes.forEach { caulis.simulateKey(it, true) }
            codes.reversed().forEach { caulis.simulateKey(it, false) }
            null
        } else "Disabled"
        "restart" -> if (isLocked() || desktopOrNull()?.locked == true) {
            // (The start script starts newm again, and the new newm is not locked: a restart
            // now would unlock the screen without a password — any program could ask for it.)
            log.warn("newm cmd restart while the screen is locked: refused (unlock first)")
            "The screen is locked: unlock it first, then restart"
        } else {
            // `restart keep`: the windows open now open again after it, each in its place.
            val keep = arg?.trim()?.removePrefix("--") in setOf("keep", "restore", "windows", "session")
            if (keep) session.save() else session.forgetForRestart()
            // For dev/newm-dev: newm ends, and the script starts it again (a new build).
            restartRequested = true
            terminate()
            null
        }
        "clean" -> {
            animateTo({ s -> null to s.copy().clean(views.keys.toList()) }, "windowsMove")
            null
        }
        "unlock" -> if (confEnableUnlockCommand()) {
            trustedUnlock()
            null
        } else {
            "Disabled"
        }
        // A command of a plugin (not while locked), or none.
        else -> if (cmd in caulis.pluginCommands && !isLocked() && desktopOrNull()?.locked != true) caulis.pluginCommand("cmd $cmd ${arg.orEmpty()}").ifEmpty { null } else "Unknown command $cmd"
    }
}

// `newm cmd bar calendar|volume|network|battery|power|tray <n>|close`: a popup of the bar opened (or closed).
internal fun Layout.barCommand(arg: String): String? {
    val words = arg.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    val bar = (topBars + bottomBars).firstOrNull { it.islands && it.monitor === activeMonitor() } ?: (topBars + bottomBars).firstOrNull { it.islands }
        ?: return "newm's islands bar is off"
    val x = bar.originX + bar.monitor.area.width / 2.0
    when (val what = words.firstOrNull() ?: "close") {
        "close" -> barModel.close()
        "tray" -> {
            val item = barModel.tray.items.getOrNull(words.getOrNull(1)?.toIntOrNull() ?: 0) ?: return "No such tray icon"
            barModel.toggle(newm.bar.PopupKind.TRAY_MENU, bar, x, item)
        }
        else -> {
            val kind = newm.bar.PopupKind.entries.firstOrNull { it.name.equals(what, ignoreCase = true) } ?: return "Unknown popup $what"
            barModel.toggle(kind, bar, x)
        }
    }
    return null
}

// "x y" moves the pointer there; "x y left|right|middle" clicks there too; "x y scroll N" scrolls.
internal fun Layout.testPointer(arg: String): String? {
    val w = arg.trim().split(Regex("\\s+"))
    val x = w.getOrNull(0)?.toDoubleOrNull() ?: return "x y [left|right|middle|scroll n]"
    val y = w.getOrNull(1)?.toDoubleOrNull() ?: return "x y [left|right|middle|scroll n]"
    when (w.getOrNull(2)) {
        null -> caulis.simulatePointer(x, y)
        // (As a mouse moves: by steps, through onPointerMotion.)
        "move" -> caulis.desktop.let { d -> caulis.simulateMotion(x - d.pointerX, y - d.pointerY) }
        "scroll" -> {
            caulis.simulatePointer(x, y)
            caulis.simulateScroll(w.getOrNull(3)?.toIntOrNull() ?: 1)
        }
        // "x y button 275 down|up": any button; "x y side N": the side wheel.
        "button" -> caulis.simulateButton(w.getOrNull(3)?.toIntOrNull() ?: 272, w.getOrNull(4) != "up")
        "side" -> caulis.simulateSideScroll(w.getOrNull(3)?.toIntOrNull() ?: 1)
        // (Held and let go apart: a drag.)
        "left-down", "left-up", "right-down", "right-up", "middle-down", "middle-up" -> {
            caulis.simulatePointer(x, y)
            val button = when (w[2].substringBefore('-')) { "right" -> 273; "middle" -> 274; else -> 272 }
            caulis.simulateButton(button, w[2].endsWith("-down"))
        }
        else -> caulis.simulatePointer(x, y, when (w[2]) { "right" -> 273; "middle" -> 274; else -> 272 })
    }
    return null
}

// `newm cmd niri-import [file]`: what would be taken of a config.kdl, changing nothing.
internal fun Layout.niriImportReport(arg: String?): String {
    val file = NiriImport.expand(arg?.trim()?.ifEmpty { null } ?: "~/.config/niri/config.kdl")
    return try {
        val r = NiriImport.read(java.nio.file.Files.readString(file), file.parent)
        "Taken from $file:\n  " + r.taken.distinct().joinToString(", ") + "\nLeft out:\n  " + r.left.joinToString("\n  ")
    } catch (e: Exception) {
        "$file: ${e.message}"
    }
}
