package newm

// config.kts: the lock screen, the launcher and the other panels (see NewmDsl.kt).

class PanelsSection internal constructor(values: MutableMap<String, Any?>) : Section(values) {
    /** The lock screen (newm's own; a program instead with cmd). */
    fun lock(configure: LockPanelSection.() -> Unit) = section("lock", ::LockPanelSection, configure)

    /** The launcher (newm's own; a program instead with cmd). */
    fun launcher(configure: LauncherPanelSection.() -> Unit) = section("launcher", ::LauncherPanelSection, configure)

    /** A bar program of your own (waybar, ...): started and kept running, room made for it. */
    fun bar(configure: BarProgramSection.() -> Unit) = section("bar", ::BarProgramSection, configure)

    /** A bar program of the old newm's kind at the top (newm-panel-basic bar): its room is at the top. */
    fun topBarProgram(configure: BarProgramSection.() -> Unit) = section("top_bar", ::BarProgramSection, configure)

    /** The same at the bottom. */
    fun bottomBarProgram(configure: BarProgramSection.() -> Unit) = section("bottom_bar", ::BarProgramSection, configure)

    /** newm's own bar at the top. */
    fun topBar(configure: NativeBarSection.() -> Unit) = NativeBarSection(nested("top_bar", "native")).configure()

    /** newm's own bar at the bottom. */
    fun bottomBar(configure: NativeBarSection.() -> Unit) = NativeBarSection(nested("bottom_bar", "native")).configure()
}

open class PanelSection internal constructor(values: MutableMap<String, Any?>) : Section(values) {
    /** A program to show instead of newm's own panel (newm-panel-basic, ...). */
    var cmd by setting<String>("cmd")

    /** The folder that program starts in. */
    var cwd by setting<String>("cwd")

    /** lock { }: a screen locker of the session-lock kind to start instead (swaylock, gtklock, hyprlock). */
    var program by setting<String>("program")

    /** Its size: parts of the screen (0..1): the lock screen's, and a launcher program's (cmd; newm's own launcher: width, height). */
    var w by setting<Double>("w")
    var h by setting<Double>("h")
    var cornerRadius by setting<Double>("corner_radius")
}

/** lock { }: the lock screen. */
class LockPanelSection internal constructor(values: MutableMap<String, Any?>) : PanelSection(values) {
    /** newm's own lock screen's colours ("#RRGGBB" or "#RRGGBBAA"); unset: the bar's colours, light or dark as everything. */
    var background by setting<String>("background")
    var text by setting<String>("text")
    var accent by setting<String>("accent")

    /**
     * Only the lock screen's own parts (clock, password, ...) over the wallpaper, no card (false).
     * Security first: from the moment it locks, nothing of the windows, panels or programs is
     * drawn, only the wallpaper (a wallpaper program's picture neither: then the colour).
     */
    var transparent by setting<Boolean>("transparent")

    /** A ready arrangement: "card" (the usual), "plain" (no card, in the middle), "left", "bottom", "minimal" (small, clock and field alone). */
    var preset by setting<String>("preset")

    /** What is behind it: "auto" (the usual), "wallpaper" or "color" (both: nothing of the windows, as transparent). */
    var backdrop by setting<String>("backdrop")
    /** The colour of backdrop = "color" ("#RRGGBB"); unset: the bar's. */
    var backdropColor by setting<String>("backdrop_color")
    /** The wallpaper behind it blurred this far (0: not) and darkened (0..1), with a backdrop or transparent. */
    var blur by setting<Int>("blur")
    var dim by setting<Double>("dim")

    /** Where its parts are: align "left", "center", "right"; position "top", "center", "bottom". Unset: as the preset says. */
    var align by setting<String>("align")
    var position by setting<String>("position")

    /** The font of all its text; the clock's, the date's and the messages' own font, size and weight ("thin", "light", "normal", "medium", "semibold", "bold"). */
    var font by setting<String>("font")
    var clockFont by setting<String>("clock_font")
    var clockSize by setting<Double>("clock_size")
    var clockWeight by setting<String>("clock_weight")
    var dateFont by setting<String>("date_font")
    var dateSize by setting<Double>("date_size")
    var dateWeight by setting<String>("date_weight")
    var messageFont by setting<String>("message_font")
    var messageSize by setting<Double>("message_size")
    var messageWeight by setting<String>("message_weight")

    /** The password's field: its shape ("rounded", "pill", "square", "underline"), width, fill and border colours, border width, the words in it while empty. */
    var fieldShape by setting<String>("field_shape")
    var fieldWidth by setting<Double>("field_width")
    var fieldFill by setting<String>("field_fill")
    var fieldBorder by setting<String>("field_border")
    var fieldBorderWidth by setting<Double>("field_border_width")
    var placeholder by setting<String>("placeholder")
    /** How the password shows as you type: "dots", "stars", or "none" (nothing at all). */
    var mask by setting<String>("mask")

    /** The user's name shown (true), the words instead of it, the picture shown (false; lock { avatar }, else ~/.face). */
    var showUser by setting<Boolean>("show_user")
    var displayName by setting<String>("display_name")
    var showAvatar by setting<Boolean>("show_avatar")
    var avatar by setting<String>("avatar")

    /** The clock's and the date's patterns (java.time); unset: the top-level timeFormat ("HH:mm"), and "EEEE, d MMMM". "" for none. */
    var clock by setting<String>("clock")
    var date by setting<String>("date")

    /** The PAM service the password is checked with ("login": /etc/pam.d/login). */
    var pamService by setting<String>("pam_service")

    /** Seconds a password check may take before the lock screen asks again (60: longer than pam_fprintd waits for a finger). */
    var checkTimeout by setting<Int>("check_timeout")

    /** Seconds sleep waits for the lock screen to show before it goes on anyway (3; 0..30). */
    var sleepWait by setting<Double>("sleep_wait")

    /**
     * What newm's lock screen shows besides the password: "clock" (with the date) and
     * "battery" (the default); an empty list: nothing. The bar, its popups, the tray and
     * notifications never show over the lock screen, and nothing but it takes input.
     */
    var showOnLock by setting<List<String>>("show_on_lock")

    /** preset = "spread": how far its parts keep from the screen's edges (72). */
    var spreadMargin by setting<Double>("spread_margin")

    /**
     * The keyboard layout when the screen locks: "keep" (the default: the one in use, shown
     * beside the password — a click switches it) or "first" (the first of keyboard { layouts },
     * "us" of "us,ru", and back to the one before after unlocking).
     */
    var layoutOnLock by setting<String>("layout_on_lock")

    /**
     * Programs' panels (a waybar, mako's pop-ups), menus and X11's unmanaged windows stay drawn
     * behind newm's own lock screen (false: hidden, as the windows are — what they show may be private).
     */
    var showPanels by setting<Boolean>("show_panels")

    /** An eye beside the password shows it while held (true). */
    var revealButton by setting<Boolean>("reveal_button")

    /** A small keyboard on the lock screen, following the layout in use (false): for touch screens and broken keyboards. */
    var onScreenKeyboard by setting<Boolean>("on_screen_keyboard")

    /**
     * pam_faillock's state is read (true): after too many wrong passwords the lock screen counts
     * down until the account unlocks instead of taking passwords that would make it longer.
     */
    var faillock by setting<Boolean>("faillock")

    /** Where pam_faillock's settings are ("/etc/security/faillock.conf"). */
    var faillockConf by setting<String>("faillock_conf")
}

/** launcher { }: newm's launcher (Logo+D, five fingers). */
/** launcher { graphs { } }: the small graphing calculator in the launcher. */
class LauncherGraphsSection internal constructor(values: MutableMap<String, Any?>) : Section(values) {
    /** Graphs at all (true). Off, the launcher's scene is only as big as the launcher. */
    var enabled by setting<Boolean>("enabled")

    /** Words that start a graph in the search ("plot", "graph", "график"). */
    var prefixes by setting<List<String>>("prefixes")

    /** A bare expression opens a graph too: `cos(2x)`, `x^2+1` (true; false: only after a word of prefixes or with `y =`, `r =`). */
    var bare by setting<Boolean>("bare")

    /** How long after the last key typed the launcher grows, ms (250). */
    var openDelay by setting<Int>("open_delay")

    /** The size it grows to, pixels at most (1180 x 760; never above 90 % of the screen). */
    var width by setting<Int>("width")
    var height by setting<Int>("height")

    /** Samples of y(x) for each pixel column (2; 1..8): the work of a curve is bounded by this. */
    var samplesPerColumn by setting<Int>("samples_per_column")

    /** Points of a parametric or polar curve (4096; at most 32768). */
    var points by setting<Int>("points")

    /** Curves at most (8; 1..16). */
    var maxCurves by setting<Int>("max_curves")

    /** How far the x axis goes each way when it opens (10). */
    var range by setting<Double>("range")

    /** The sliders' ends (-10, 10); a new variable starts at 1. */
    var sliderMin by setting<Double>("slider_min")
    var sliderMax by setting<Double>("slider_max")

    /** How much a wheel notch zooms (0.18: about a fifth). */
    var zoomSpeed by setting<Double>("zoom_speed")

    /** What t and the polar angle run over (0 .. 2π). */
    var tMin by setting<Double>("t_min")
    var tMax by setting<Double>("t_max")

    /** The grid's lines stand at least this many pixels apart (70). */
    var gridSpacing by setting<Int>("grid_spacing")

    /** The curves' colours, "#RRGGBB", in turn (none: newm's accent first, then five of its own). */
    var colors by setting<List<String>>("colors")
}

class LauncherPanelSection internal constructor(values: MutableMap<String, Any?>) : PanelSection(values) {
    /** newm's own launcher's size in pixels (720 x 560 at most, smaller on a small screen) and its top, a part of the screen's height (0.16). */
    var width by setting<Int>("width")
    var height by setting<Int>("height")
    var top by setting<Double>("top")

    /** How many of the programs started most come first (6; 0: none). */
    var frequent by setting<Int>("frequent")

    /** Which programs were started is kept, in ~/.local/state/newm/launcher.json (true; false: nothing is written, nothing comes first). */
    var remember by setting<Boolean>("remember")

    /** Programs left out, by name or .desktop id ("htop", "org.gnome.Extensions"). */
    var hide by setting<List<String>>("hide")

    /** Enter with nothing found runs what was typed as a command (false: nothing happens). */
    var runTyped by setting<Boolean>("run_typed")

    /**
     * How many letters of a word typed may be wrong (changed, missing, extra, two swapped) and it
     * still finds the program: "fierfox" finds Firefox (1; 2: two in words of 8 letters or more;
     * 0: only what is typed exactly). Words under 4 letters always match exactly.
     */
    var typos by setting<Int>("typos")

    /**
     * What the search finds: "programs" (and your entries), "actions" (newm's: "Lock the screen",
     * "Screenshot of the window", "Reload this configuration"), "files" (those used lately, by
     * any program: recently-used.xbel), "calculator" (a sum typed: "2+2*3", Enter copies the
     * result), "command" (typed after [commandPrefix]: "> htop" runs it), "units" ("10 km to mi"),
     * "windows" (those open, by title), "emoji", "find" and "settings" (after their prefixes). All of them by default.
     */
    var search by setting<List<String>>("search")

    /** Searches turned off by name: newm's ("units", "windows", "emoji", "find", "settings") or a plugin's. */
    var searchOff by setting<List<String>>("search_off")

    /** With nothing typed, a line at the bottom says what the search can do (true). */
    var hints by setting<Boolean>("hints")

    /** What starts a search of emoji (":smile"), of files by name ("/report") and of settings ("?blur"). */
    var emojiPrefix by setting<String>("emoji_prefix")
    var findPrefix by setting<String>("find_prefix")
    var settingsPrefix by setting<String>("settings_prefix")

    /** A file of more emoji, a line each: the emoji, then its words. */
    var emojiFile by setting<String>("emoji_file")

    /** Enter on an emoji pastes it into the window too, not only copies it (false). */
    var emojiPaste by setting<Boolean>("emoji_paste")

    /** The file search: where it looks (listOf("~")), folders it does not enter (hidden ones never), how many names it looks at, at most (40000). */
    var findRoots by setting<List<String>>("find_roots")
    var findSkip by setting<List<String>>("find_skip")
    var findMost by setting<Int>("find_most")

    /** How many files one search by name finds at most (200). */
    var findFound by setting<Int>("find_found")

    /** How many emoji one search shows at most (60). */
    var emojiMost by setting<Int>("emoji_most")

    /** How many settings one search shows at most (30). */
    var settingsMost by setting<Int>("settings_most")

    /** Milliseconds typed text rests before the slow searches (files) start (150). */
    var slowAfterMillis by setting<Long>("slow_after_ms")

    /** What starts a command in the search ("> htop"); "" for none. */
    var commandPrefix by setting<String>("command_prefix")

    /** How many of the files used lately are searched (200; 0: none). Only their names are searched, only when something is typed. */
    var recentFiles by setting<Int>("recent_files")

    /** The program a file found opens with ("xdg-open"). */
    var openWith by setting<String>("open_with")

    /** At most this many actions, and files, are shown (6). */
    var perKind by setting<Int>("per_kind")

    /** Programs always shown first with nothing typed, in this order, by .desktop id or name: `listOf("firefox", "foot")` (none). */
    var pinned by setting<List<String>>("pinned")

    /** How many of the programs started last are shown first with nothing typed, after the pinned ones (0, the default: none; at most 24). Needs remember. */
    var recent by setting<Int>("recent")

    /**
     * How the programs are shown: "list" (newm's, the default), "grid" (pages of big icons as
     * Launchpad: the arrows go across and down, Page Up/Down and the wheel turn the pages) or
     * "categories" (the XDG categories beside the list: left and right go through them).
     * Typing searches everything in each view.
     */
    var view by setting<String>("view")

    /** Smaller rows in the list (and the categories): no comment under the name (false). */
    var compact by setting<Boolean>("compact")

    /** The grid's programs across and down on a page (6, 4). */
    var gridColumns by setting<Int>("grid_columns")
    var gridRows by setting<Int>("grid_rows")

    /**
     * The categories' headings and the XDG categories under each, in order:
     * `mapOf("Internet" to listOf("Network", "WebBrowser"), "Games" to listOf("Game"))` (newm's
     * nine by default; a program in none of them is under "Other").
     */
    var categories by setting<Map<String, List<String>>>("categories")

    /**
     * Right on a result opens its detail panel beside the list instead of starting it (Left or
     * Escape go back, Enter still starts it, Tab goes through the panel's actions): a photo's
     * quick look and the file's facts, "open with", a program's own actions (true; false: Right
     * does nothing new). In the grid and the categories Ctrl+Right opens it.
     */
    var details by setting<Boolean>("details")

    /** Which kinds of result have newm's panel ("app", "file"; both by default). */
    var detailKinds by setting<List<String>>("detail_kinds")

    /** A panel of your own for a kind of result ("file", "app", "action", "entry", ...), tried before newm's; returning null falls back to it. Called away from the compositor's thread. */
    fun detail(kind: String, provider: LauncherDetailProvider) {
        @Suppress("UNCHECKED_CAST")
        val own = (values["detail_providers"] as? MutableMap<String, Any?>) ?: LinkedHashMap<String, Any?>().also { values["detail_providers"] = it }
        own[kind] = provider
    }

    /** How many programs "open with" lists at most (6). */
    var openWithMost by setting<Int>("open_with_most")

    /** The endings of files shown with a picture (jpg, jpeg, png, webp, gif, bmp). */
    var photoTypes by setting<List<String>>("photo_types")

    /** The quick look's long side in pixels (768, sharp up to scale 2; 64..4096): what it costs in memory, about 4 bytes a pixel, while it shows. */
    var previewSize by setting<Int>("preview_size")

    /** After a picture or graphs were shown the launcher's scene goes this many seconds after it closed, and the memory is given back (3; 0: as any menu, keepHiddenMenusSeconds). */
    var releaseSeconds by setting<Int>("release_seconds")

    /** A picture file bigger than this many MB gets no quick look (256). */
    var previewMaxMegabytes by setting<Int>("preview_max_megabytes")

    /** Pictures that are not JPEG or PNG are decoded whole for a moment: not above this many pixels (40 million). */
    var previewMaxPixels by setting<Long>("preview_max_pixels")

    /** The panel's width, a part of the launcher's (0.56; 0.3..0.75). */
    var detailWidth by setting<Double>("detail_width")

    /** Graphs in the launcher: `plot cos(x)`, `y = sin(a*x)`, `cos(2x)` make it grow, the expressions and sliders on the left, the graph on the right. */
    fun graphs(configure: LauncherGraphsSection.() -> Unit) = section("graphs", ::LauncherGraphsSection, configure)

    /** Entries of your own, with what they do: `entries { "Lock"("Lock the screen") { ensureLocked() } }`. */
    fun entries(configure: LauncherEntries.() -> Unit) {
        @Suppress("UNCHECKED_CAST")
        val list = (values["entries"] as? MutableList<Map<String, Any?>>) ?: ArrayList<Map<String, Any?>>().also { values["entries"] = it }
        LauncherEntries(list).configure()
    }

    /**
     * Keys of your own in the launcher: `keys { "C-n" { next() }; "C-Return" { runTyped() } }`
     * (next, previous, first, last, start, runTyped, close). Ctrl+N/P, Ctrl+J/K, Tab and
     * Shift+Tab, the arrows, Enter and Escape work without it.
     */
    fun keys(configure: LauncherKeys.() -> Unit) {
        @Suppress("UNCHECKED_CAST")
        val map = (values["keys"] as? MutableMap<String, Any?>) ?: LinkedHashMap<String, Any?>().also { values["keys"] = it }
        LauncherKeys(map).configure()
    }
}

/** launcher { entries { } }: an entry is a name (and words under it) and what it does. */
@NewmConfigDsl
class LauncherEntries internal constructor(private val list: MutableList<Map<String, Any?>>) {
    operator fun String.invoke(action: Layout.() -> Unit) = add(this, "", action)
    operator fun String.invoke(comment: String, action: Layout.() -> Unit) = add(this, comment, action)

    private fun add(name: String, comment: String, action: Layout.() -> Unit) {
        list.removeAll { it["name"] == name }
        list += mapOf("name" to name, "comment" to comment, "action" to { layout: Layout -> layout.action() })
    }
}

/** launcher { keys { } }: a key ("C-n", "A-j", "Tab") and what it does in the launcher. */
@NewmConfigDsl
class LauncherKeys internal constructor(private val map: MutableMap<String, Any?>) {
    operator fun String.invoke(action: LauncherControl.() -> Unit) {
        map[this] = { c: LauncherControl -> c.action() }
    }
}

class BarProgramSection internal constructor(values: MutableMap<String, Any?>) : Section(values) {
    var cmd by setting<String>("cmd")

    /** The folder the program starts in. */
    var cwd by setting<String>("cwd")
    var visibleNormal by setting<Boolean>("visible_normal")
    var visibleFullscreen by setting<Boolean>("visible_fullscreen")
}
