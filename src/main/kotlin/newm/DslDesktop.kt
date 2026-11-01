package newm

import dev.caulis.wm.Caulis

// config.kts: the sections of the desktop and its devices (see NewmDsl.kt).

class WarmupSection internal constructor(values: MutableMap<String, Any?>) : Section(values) {
    /** Menus drawn once, off screen, a moment after the start: their first opening is quick ([menus]) (true). */
    var enabled by setting<Boolean>("enabled")

    /**
     * Which are drawn ahead: "card", "quick", "volume", "network", "bluetooth", "battery", "power",
     * "calendar", "colors", "launcher", "keys", "clipboard" (default: "card", "launcher"); the
     * others are a little slower the first time. Each one stays in memory: classes, compiled code, fonts.
     */
    var menus by setting<List<String>>("menus")

    /** Each is drawn only once the pointer rested this long, in milliseconds (800): the start's other work goes first. */
    var restMillis by setting<Int>("rest_ms")

    /** The menus (and the bars, before newm shows) are drawn ahead on a thread of their own (true); false: on the compositor's thread (it holds the pointer ~0.1-0.4 s each). */
    var ownThread by setting<Boolean>("own_thread")

    /** Compose (the bar, the menus) made ready on a thread of its own while newm starts (true). */
    var compose by setting<Boolean>("compose")

    /** Java's heap made small again after the start: one full collection while the pointer rests, some 10-50 ms (true). */
    var collect by setting<Boolean>("collect")
}

class BackgroundSection internal constructor(values: MutableMap<String, Any?>) : Section(values) {
    /** The picture ("~/Pictures/wall.jpg"; "resource:wallpaper.jpg" is newm's own). */
    var path by setting<String>("path")

    /** One colour instead of a picture ("#2e3440"): the least there is, no file at all. */
    var color by setting<String>("color")

    /** Colours running into each other instead of a picture (`listOf("#1b2330", "#3a4a63")`), at [gradientAngle]. */
    var gradient by setting<List<String>>("gradient")

    /** Which way the gradient runs, in degrees: 0 upwards, 90 to the right, 180 downwards (160). */
    var gradientAngle by setting<Double>("gradient_angle")

    /**
     * How many pixels of the picture are kept along its long side: 0 (the default) half again the
     * biggest monitor's, enough to be sharp as it moves and zooms, the rest of a big picture
     * not kept (read again when a bigger monitor comes); a number: at most that; -1: all of it.
     */
    var maxSide by setting<Int>("max_side")

    /**
     * "follow" (the default: it moves and zooms with the view, the overview shows more of it)
     * or "static" (it stands still and fills the screen, whatever the view does).
     */
    var mode by setting<String>("mode")

    /** The wallpaper moves a little with the view (parallax); false is mode = "static". */
    var anim by setting<Boolean>("anim")

    /** How quickly it follows, in seconds. */
    var timeScale by setting<Double>("time_scale")

    /**
     * A moving wallpaper drawn by the GPU instead of the picture: one of newm's own by name —
     * "dragon-eye", "ember-sky", "scales", "deep-forest", "molten", "ice-lattice" — or a GLSL file of yours
     * (`vec4 wallpaper(vec2 at)`, Caulis's wallpaper shaders; read again when saved). It moves
     * with the view as the picture does and answers the pointer and clicks. "" (the default): the picture.
     */
    var shader by setting<String>("shader")

    /** How often it is drawn anew, a second (30), and on battery (15; 0: as [fps]). */
    var fps by setting<Int>("fps")
    var fpsOnBattery by setting<Int>("fps_on_battery")

    /** It stands still after so many seconds without input (120; 0: never), and while the screen is dimmed. */
    var pauseAfter by setting<Int>("pause_after")

    /** How sharp: 1.0 every pixel, 0.5 half each way (a quarter of the work); 0 (the default): 1.0 up to 2560x1600, 0.5 above. */
    var resolution by setting<Double>("resolution")

    /**
     * What stands still is drawn once and kept, and only the part that moves is drawn anew: `true`, the
     * default (one screen-sized picture on the GPU, half again each way with `mode = "follow"`: 9 to
     * 21 MB at 1920x1200); `false`: every pixel for every frame. Only for shaders with a moving part:
     * newm's dragon-eye, or yours with [movingArea].
     */
    var keepStill by setting<Boolean>("keep_still")

    /**
     * The part that moves: x, y, width, height, 0..1 of the picture, e.g. `listOf(0.2, 0.2, 0.6, 0.6)`.
     * Unset: the shader's own (dragon-eye's is worked out from `eyeSize`; a file of yours has none, and is
     * drawn whole). Your shader must stand still outside it: multiply what moves by `movingFade(at, width)`.
     */
    var movingArea by setting<List<Double>>("moving_area")

    /**
     * What makes another picture of the same shader (the code's `float seed`, newm's own "orrery" chooses
     * all it shows from it): "random" (the default: another each time newm starts; saving the
     * configuration keeps it) or a number (always the same picture).
     */
    var seed by setting<Any>("seed")

    /**
     * Small things moving over a picture drawn once and kept: the shader runs only over their own pixels.
     * "orbits" (planets, moons, stars; "orrery" has it by itself; its numbers are in [shaderValues]), "none",
     * or places that stay: `listOf(listOf(x, y, width, height), ...)`, 0..1. Your shader draws each alone
     * with `movingPart` its number and `movingData.x` its time.
     */
    var movingParts by setting<Any>("moving_parts")

    /** With moving parts: frames a second (12; on battery at most [fpsOnBattery]). [fps] does not count for them. */
    var movingPartsFps by setting<Int>("moving_parts_fps")

    /** With places that stay: one part in so many changes per frame (1: all). */
    var movingPartsEvery by setting<Int>("moving_parts_every")

    /** With a moving part, while the pointer rests: frames a second (10; 0: as [fps]). The pointer moving or a burst: [fps]. */
    var restFps by setting<Int>("rest_fps")

    /** Full pace for a moment: `listOf(every, seconds)` of its own time. Unset: dragon-eye's blinks; a file of yours none. */
    var movingBurst by setting<List<Double>>("moving_burst")

    /** All that moves outside bursts, inside [movingArea]: `listOf(x, y, width, height)`. Unset: the shader's own; a file of yours none. */
    var movingQuietArea by setting<List<Double>>("moving_quiet_area")

    /** With a moving part: how long what is kept stays while nothing draws it, seconds (600; at least 1). Drawing it again costs one full frame. */
    var keptSeconds by setting<Double>("kept_seconds")

    /** With a moving part: how long a new size stands still before it is drawn again, seconds (0.3). A zooming view stretches the old one meanwhile. */
    var settleSeconds by setting<Double>("settle_seconds")

    /** With a moving part: the most it is, times the monitor's pixels each way (2.0; 4 bytes a pixel). Further in it is stretched. */
    var maxKeptSize by setting<Double>("max_kept_size")

    /** Its pace and its strength (1.0 each). */
    var speed by setting<Double>("speed")
    var intensity by setting<Double>("intensity")

    /**
     * Its own settings by name: `shaderValues = mapOf("eyeSize" to 0.6, "blink" to 0.0)` — dragon-eye:
     * eyeSize (0.38), blink (1: on); ember-sky: embers (1); scales: scaleSize (1); deep-forest:
     * spores (1); molten: blobs (7); ice-lattice: cellSize (1), sparkle (1). A file of yours reads each as a `float` of its name.
     */
    var shaderValues by setting<Map<String, Double>>("shader_values")

    /** Its colours: jade, amber, ember, the dark (`listOf("#3ddc97", "#f2b33d", "#e8552d", "#060908")`); unset: the shader's own. */
    var shaderColors by setting<List<String>>("shader_colors")
}

class OutputSection internal constructor(values: MutableMap<String, Any?>) : Section(values) {
    var scale by setting<Double>("scale")
    var width by setting<Int>("width")
    var height by setting<Int>("height")

    /** The refresh rate in hertz (60.0). */
    var refreshHz: Double?
        get() = (values["mHz"] as Number?)?.toDouble()?.div(1000)
        set(value) {
            values["mHz"] = value?.times(1000)
        }

    /** Where it is, left edge and top edge. */
    var x by setting<Int>("pos_x")
    var y by setting<Int>("pos_y")

    /** Turned: 0 normal, 1 by 90°, 2 by 180°, 3 by 270° (4 to 7: mirrored). */
    var transform by setting<Int>("transform")

    /** False: its wallpaper stands still. */
    var anim by setting<Boolean>("anim")
}

class KeyboardSection internal constructor(values: MutableMap<String, Any?>) : Section(values) {
    /** "us", "us,ru". */
    var layouts by setting<String>("xkb_layout")
    var variants by setting<String>("xkb_variant")

    /** "grp:alt_shift_toggle,caps:escape". */
    var options by setting<String>("xkb_options")
    var model by setting<String>("xkb_model")

    /** Num Lock on from the start (newm issue 168). */
    var numLock by setting<Boolean>("numlock")

    /**
     * Which keys are modifiers in key bindings: "xkb" (the default: as the layout and its
     * options say — caps:super makes Caps Lock a Super) or "physical" (the printed keys).
     */
    var bindingModifiers by setting<String>("binding_modifiers")

    /**
     * True (the default): key bindings work on every layout by the key they have in the first
     * Latin layout — with "us,ru", Super+D is the key of "в", Super+Shift+M that of "Ь" (as in
     * GNOME and KDE); a binding on the layout's own symbol ("L-Cyrillic_ve") still wins on it.
     * False: the layout in use's symbols only (pywm's way: on Russian, Super+D does nothing).
     */
    var shortcutsOnLatinLayout by setting<Boolean>("shortcuts_on_latin_layout")

    /** Keys held down repeat this many times a second (Hyprland's repeat_rate; 25 by default). */
    var repeatRate by setting<Int>("repeat_rate")

    /** ... after being held this long, milliseconds (Hyprland's repeat_delay; 600 by default). */
    var repeatDelay by setting<Int>("repeat_delay")
}

/** The compositor underneath: quitting, locking, the programs it started. */
class CompositorSection internal constructor(values: MutableMap<String, Any?>) : Section(values) {
    /** Ctrl+Alt+BackSpace quits on a locked screen too (default false: it would get round the lock). */
    var quitWhileLocked by setting<Boolean>("quit_while_locked")

    /**
     * When a lock does not show in [lockShowMillis] (the locker failed): "own-lock" (the
     * default: Caulis's own plain lock screen until a locker unlocks) or "notice" (only said).
     */
    var lockFailure by setting<String>("lock_failure")

    /** How long a lock may take to show before it counts as failed, in milliseconds (default 3000). */
    var lockShowMillis by setting<Int>("lock_show_millis")

    /** Programs started inside are asked to end when newm quits (default true). */
    var stopProgramsOnQuit by setting<Boolean>("stop_programs_on_quit")

    /**
     * How programs are started: "native" (the default: posix_spawn, still working after the
     * system updated Java while newm runs) or "java" (Java's own way; natively after it failed).
     */
    var processStart by setting<String>("process_start")

    /** Said once when Java was updated under the running newm ("": not said, only logged). */
    var javaUpdatedNotice by setting<String>("java_updated_notice")

    /**
     * The Java options of the short-lived Java that compiles config.kts (default
     * "-XX:+UseSerialGC -XX:TieredStopAtLevel=1 -Xss4m -Djava.awt.headless=true"; for the next
     * compilation — the first one of a start takes NEWM_CONFIG_COMPILER_OPTS).
     */
    var configCompilerJvmOptions by setting<String>("config_compiler_jvm_options")

    /** At most this many seconds for compiling config.kts (180), then it is stopped and said (the start's first: NEWM_CONFIG_COMPILER_TIMEOUT). */
    var configCompilerTimeoutSeconds by setting<Int>("config_compiler_timeout_seconds")

    /** The main loop busy this long (ms) with one thing is logged with what it was (log area native, level 2); 0: not watched (50). */
    var stallReportMillis by setting<Int>("stall_report_ms")

    /** The loop busy this long (ms) with one thing is logged as a problem, with what it was (1000 by default; 0: never). */
    var stallWarnMillis by setting<Int>("stall_warn_ms")

    /** Memory the C library freed (Skia, the GPU driver) given back after the start and every [trimMemoryEveryMinutes] (true). */
    var trimMemory by setting<Boolean>("trim_memory")

    /** How often [trimMemory] gives memory back after the start, minutes; 0: only after the start (2). */
    var trimMemoryEveryMinutes by setting<Int>("trim_memory_every_minutes")

    /** At most this many of glibc's malloc pools for newm itself; 0: glibc's own (2; only at the start). */
    var mallocPools by setting<Int>("malloc_pools")

    /** The cursor (on the monitor's cursor plane) moves the moment the pointer does, not with the next frame (true). */
    var quickCursor by setting<Boolean>("quick_cursor")

    /** Threads the bar and the menus are drawn into pixels on (composed on newm's own); 0: all on newm's own (2). */
    var widgetThreads by setting<Int>("widget_threads")

    /** Memory blocks of this many kB or more go back to the system the moment they are freed (256; 0: glibc's own; only at the start). */
    var mallocMapAboveKb by setting<Int>("malloc_map_above_kb")

    /** Keyboards, mice and touchpads read on a thread of their own: the cursor keeps moving while newm is busy (true; on screens, not nested). */
    var inputThread by setting<Boolean>("input_thread")

    /** Only the EGL driver for the GPU in use is loaded, not every one installed (true; only at the start). */
    var glVendorByDriver by setting<Boolean>("gl_vendor_by_driver")

    /** A menu, the launcher or cards not shown for this many seconds give their memory back; made anew when shown (60; 0: kept). */
    var keepHiddenMenusSeconds by setting<Int>("keep_hidden_menus_seconds")

    /** Frames are begun this long before the next refresh: up to a refresh less delay; a frame taking longer shows a refresh later (0: as soon as the last was shown). */
    var maxRenderMillis by setting<Int>("max_render_ms")

    /** A program's picture its GPU still draws waits for it, the one before stays: one slow program does not make all windows miss a refresh (false; Linux 6.0). */
    var waitForClientGpu by setting<Boolean>("wait_for_client_gpu")

    /** Bars, menus and cards at rest keep their picture on the GPU only after this many seconds (2; 0: also in memory). */
    var keepPixelsSeconds by setting<Int>("keep_pixels_seconds")
}

class CursorSection internal constructor(values: MutableMap<String, Any?>) : Section(values) {
    /** An installed cursor theme ("Adwaita", "Bibata-Modern-Ice"); unset: Caulis's own. */
    var theme by setting<String>("xcursor_theme")
    var size by setting<Int>("xcursor_size")

    /** Hide the cursor after the mouse was still this many seconds (0: never; newm issue 74). */
    var hideAfter by setting<Int>("hide_cursor_after")
}

class InputSection internal constructor(values: MutableMap<String, Any?>) : Section(values) {
    /**
     * Drawing tablets and their pens: `tablet { monitor = "eDP-1"; leftHanded = true; lowerButton = "right" }`.
     * Out of the box the pen is the pointer everywhere, and programs that know tablets (Krita,
     * GIMP) get its pressure and tilt too.
     */
    fun tablet(configure: TabletSection.() -> Unit) {
        @Suppress("UNCHECKED_CAST")
        val now = (values["tablet"] as? MutableMap<String, Any?>) ?: LinkedHashMap<String, Any?>().also { values["tablet"] = it }
        TabletSection(now).configure()
    }

    var tapToClick by setting<Boolean>("tap_to_click")
    var naturalScroll by setting<Boolean>("natural_scroll")

    /** The window under the mouse gets the keyboard. */
    var focusFollowsMouse by setting<Boolean>("focus_follows_mouse")

    /** X11 programs (through Xwayland). */
    var xwayland by setting<Boolean>("enable_xwayland")

    /** Programs draw their own title bars (true), or windows have none (false, newm's look). */
    var titleBars by setting<Boolean>("encourage_csd")

    /** Every mouse and touchpad: how fast the pointer goes, -1.0 to 1.0 (Hyprland's sensitivity; 0: as it is). */
    var pointerSpeed by setting<Double>("pointer_speed")

    /** "adaptive" (faster when moved fast) or "flat" (Hyprland's accel_profile). */
    var accelProfile by setting<String>("accel_profile")

    /** Buttons swapped for the left hand. */
    var leftHanded by setting<Boolean>("left_handed")

    /** Scrolling this many times faster (1.0: as it is). */
    var scrollFactor by setting<Double>("scroll_factor")

    /** How touchpads and mice scroll: "two-finger", "edge", "button" (with [scrollButton] held) or "none". */
    var scrollMethod by setting<String>("scroll_method")

    /** The button held to scroll by moving ("button"): a Linux button code, 274 the middle one. */
    var scrollButton by setting<Int>("scroll_button")

    /** Left and right pressed together are the middle button. */
    var middleButtonEmulation by setting<Boolean>("middle_button_emulation")

    /** Touchpads only (Hyprland's input:touchpad): `touchpad { disableWhileTyping = true; clickFinger = true }`. */
    fun touchpad(configure: TouchpadSection.() -> Unit) = section("touchpad", ::TouchpadSection, configure)

    /** One device by its name (`newm cmd debug` lists them; * matches anything) — Hyprland's device { }: `device("epic-mouse-v1") { pointerSpeed = -0.5 }`. */
    fun device(name: String, configure: DeviceSection.() -> Unit) = DeviceSection(nested("devices", name)).configure()
}

/** A touchpad's own settings (unset: those of input { }, then the touchpad's own). */
class TouchpadSection internal constructor(values: MutableMap<String, Any?>) : Section(values) {
    var naturalScroll by setting<Boolean>("natural_scroll")
    var scrollFactor by setting<Double>("scroll_factor")
    var pointerSpeed by setting<Double>("pointer_speed")

    /** Not used while typing (and a moment after). */
    var disableWhileTyping by setting<Boolean>("disable_while_typing")

    /** A tap, then a drag drags. */
    var tapAndDrag by setting<Boolean>("tap_and_drag")

    /** Lifting the finger in a drag does not end it at once. */
    var dragLock by setting<Boolean>("drag_lock")

    /** A click by the number of fingers (two: right, three: middle) instead of where it is pressed (Hyprland's clickfinger_behavior). */
    var clickFinger by setting<Boolean>("click_finger")

    /** Two and three fingers tapped: "lrm" (right, middle) or "lmr" (middle, right), Hyprland's tap_button_map. */
    var tapButtons by setting<String>("tap_buttons")

    /** Off while a mouse is plugged in. */
    var offWithMouse by setting<Boolean>("off_with_mouse")
}

/** One input device's own settings (see [InputSection.device]). */
class DeviceSection internal constructor(values: MutableMap<String, Any?>) : Section(values) {
    /** False: not used at all (a keyboard you do not trust: Hyprland's keyboard permission). */
    var enabled by setting<Boolean>("enabled")
    var pointerSpeed by setting<Double>("pointer_speed")
    var accelProfile by setting<String>("accel_profile")
    var naturalScroll by setting<Boolean>("natural_scroll")
    var leftHanded by setting<Boolean>("left_handed")
    var scrollFactor by setting<Double>("scroll_factor")
    var middleButtonEmulation by setting<Boolean>("middle_button_emulation")
    var tapToClick by setting<Boolean>("tap_to_click")
    var disableWhileTyping by setting<Boolean>("disable_while_typing")
}

/** session { }: windows opened again. */
/** plugins { }: where plugins are, which stay off, what each is told. */
class PluginsSection internal constructor(values: MutableMap<String, Any?>) : Section(values) {
    /** False: no plugin runs, no folder is followed (true; a restart). */
    var enabled by setting<Boolean>("enabled")

    /** The folders plugins are in (~/.config/newm/plugins; a restart). */
    var directories by setting<List<String>>("directories")

    /** Plugins that stay off, by id. */
    var disabled by setting<List<String>>("disabled")

    /** A jar replaced is hot-reloaded, a Lua file reloads on save (true; a restart). */
    var watch by setting<Boolean>("watch")

    /** A changed file must be quiet this long before it is read (300 ms). */
    var settleMillis by setting<Int>("settle_ms")

    /** How many failures before a plugin is disabled (1). */
    var failuresBeforeDisable by setting<Int>("failures_before_disable")

    /** A call into a plugin longer than this is reported, with its stack (2000 ms; 0: never; a restart). */
    var hangReportMillis by setting<Int>("hang_report_ms")

    /** A call this long has its thread interrupted (5000 ms; 0: never; a restart). */
    var hangInterruptMillis by setting<Int>("hang_interrupt_ms")

    /** A call this long leaves the plugin off at the next start (10000 ms; 0: never; a restart). */
    var hangQuarantineMillis by setting<Int>("hang_quarantine_ms")

    /** A plugin that held up the desktop is disabled once its call returns (true). */
    var disableAfterHang by setting<Boolean>("disable_after_hang")

    /** After an unload: when to look whether its classes went from memory (30000 ms; 0: never). */
    var leakCheckMillis by setting<Int>("leak_check_ms")

    /** With this many left in memory, hot reloads wait for a restart (8). */
    var maxLeakedGenerations by setting<Int>("max_leaked_generations")

    /** Run also what others can write to (false: that would run their code as you). */
    var allowUnsafePermissions by setting<Boolean>("allow_unsafe_permissions")

    /** Where what `plugin disable` and a hang said is kept (~/.local/state/newm/plugins.properties). */
    var stateFile by setting<String>("state_file")

    /** What the plugin [id] is told: `settings("clock", "format" to "HH:mm")`. */
    fun settings(id: String, vararg values: Pair<String, Any?>) {
        nested("settings")[id] = values.toMap()
    }

    /** What the Lua plugin [id] may do beyond its sandbox: `allow("my-plugin", "exec")` (start programs). */
    fun allow(id: String, vararg rights: String) {
        nested("allow")[id] = rights.toList()
    }
}

class RevealSection internal constructor(values: MutableMap<String, Any?>) : Section(values) {
    /** Dark until ready, then the fade (true, the default); false: newm shows as soon as it draws. */
    var enabled by setting<Boolean>("enabled")

    /** How long the fade takes, in milliseconds (600). */
    var fadeMillis by setting<Int>("fade_ms")

    /** The longest the screen stays dark, in milliseconds (4000). */
    var maxWaitMillis by setting<Int>("max_wait_ms")

    /** The colour until then ("#000000"). */
    var color by setting<String>("color")
}

class StartupSoundSection internal constructor(values: MutableMap<String, Any?>) : Section(values) {
    /** Played at all (true, the default). */
    var enabled by setting<Boolean>("enabled")

    /** One of the sounds made by Caulis itself: "airy" (the default), "classic", "glass", "soft". */
    var preset by setting<String>("preset")

    /** A sound file of yours instead ("~/sounds/hello.ogg": ogg, wav, flac — what the player plays). */
    var file by setting<String>("file")

    /** How loud, 0 to 1 (0.8). */
    var volume by setting<Double>("volume")

    /** Waits this long more before it plays, in milliseconds (0). */
    var delayMillis by setting<Int>("delay_ms")

    /** "reveal" (the default: as newm fades in) or "start" (right away, while still dark). */
    var at by setting<String>("at")

    /** Your player's command, its words: listOf("mpv", "--no-video", "{file}"); unset: pw-play, paplay or aplay. */
    var player by setting<List<String>>("player")
}

class SessionSection internal constructor(values: MutableMap<String, Any?>) : Section(values) {
    /** The windows open when you logged out (or the computer went off) open again when you log in (false: only after `newm cmd restart keep`). */
    var restoreAtLogin by setting<Boolean>("restore_at_login")

    /** Windows kept for `restart keep` longer ago than this are not opened again (10 minutes; 0: no limit). */
    var maxAgeMinutes by setting<Int>("max_age_minutes")

    /** At most this many programs are started again (20); a notice offers the rest. */
    var maxWindows by setting<Int>("max_windows")

    /** Programs never opened again, by app id or command ("steam", "org.telegram.desktop"). */
    var exclude by setting<List<String>>("exclude")

    /** The programs start one after another, this many milliseconds apart (300; 0: all at once). */
    var staggerMs by setting<Int>("stagger_ms")

    /**
     * What of a program's command line is kept: "options" (the default: its options, no files,
     * addresses or what looks like a password), "all", or "none" (the program alone). A
     * terminal always comes back alone, in its folder (never what ran in it).
     */
    var arguments by setting<String>("arguments")

    /**
     * Programs that run another one (python3 app.py, electron app.asar, wine game.exe): with
     * arguments = "options" their program (the first argument that is not an option) is kept too.
     * By name, the version digits at the end aside ("python3.12", "electron43").
     */
    var interpreters by setting<List<String>>("interpreters")

    /** Options whose value, written after them, is kept with them: "-P work", "--user-data-dir /x". */
    var keepValues by setting<List<String>>("keep_values")

    /** An option with one of these words in its name is left out, its value too ("--api-key", "--password"). */
    var secretWords by setting<List<String>>("secret_words")

    /** Options whose value is written right after them ("-phunter2"): left out with it. */
    var secretShortOptions by setting<List<String>>("secret_short_options")
}

/** mouse { }: the mouse with Super. */
class MouseSection internal constructor(values: MutableMap<String, Any?>) : Section(values) {
    /**
     * "button" (the default, as Hyprland): Super + left drag moves a window, Super + right
     * drag resizes it. "motion": Super and the mouse moved alone move it (as newm had it).
     */
    var superMove by setting<String>("super_move")

    /** The button that moves a window with Super held: "left" (the default), "right", "middle", "side", "extra", or "none". */
    var moveButton by setting<String>("move_button")

    /** The button that resizes it: "right" (the default), ..., or "none". */
    var resizeButton by setting<String>("resize_button")

    /** Lines of the wheel that make one step on the bar (1.0; more: a touchpad has to move further). */
    var barWheelLines by setting<Double>("bar_wheel_lines")

    /** newm's usual mouse bindings (the side wheel and the thumb buttons with Super; true). More: DslMouse.kt, the guide's Mouse page. */
    var defaults by setting<Boolean>("defaults")
}

/** input { tablet { } }: a drawing tablet's place on the screens, its pen's buttons. */
class TabletSection internal constructor(values: MutableMap<String, Any?>) : Section(values) {
    /** The monitor the tablet covers ("eDP-1"); unset: a pen screen its own monitor, other tablets all monitors as one. */
    var monitor by setting<String>("monitor")

    /** The monitor's shape kept: a strip of the tablet goes unused, nothing is stretched (true). */
    var keepAspect by setting<Boolean>("keep_aspect")

    /** Turned around for the left hand (false). */
    var leftHanded by setting<Boolean>("left_handed")

    /** The pen is only ever the pointer: no pressure or tilt for programs (false). */
    var pointerOnly by setting<Boolean>("pointer_only")

    /** How hard (0.01..1) the pen presses for a touch; unset: as libinput decides. */
    var tipPressure by setting<Double>("tip_pressure")

    /** What the pen's buttons are: "left", "right", "middle", "side", "extra" or "none" (lower: right, upper: middle, third: side). */
    var lowerButton by setting<String>("lower_button")
    var upperButton by setting<String>("upper_button")
    var thirdButton by setting<String>("third_button")

    /** Only a part of the tablet used: fractions of it, from its top left (0, 0, 1, 1: all). */
    fun area(x: Double, y: Double, width: Double, height: Double) {
        values["area"] = listOf(x, y, width, height)
    }
}
