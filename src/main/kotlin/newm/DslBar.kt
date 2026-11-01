package newm

// config.kts: newm's bar, colours and the services beside it (see NewmDsl.kt).

class NativeBarSection internal constructor(values: MutableMap<String, Any?>) : Section(values) {
    var enabled by setting<Boolean>("enabled")
    var height by setting<Int>("height")
    var fontSize by setting<Int>("font_size")

    /** A font family installed ("Inter", "JetBrains Mono"); unset: the system's sans-serif. */
    var font by setting<String>("font")

    /** Its background: "#RRGGBBAA" (see-through with the last two digits). */
    var background by setting<String>("background")

    /** Its text colour. */
    var foreground by setting<String>("foreground")

    /** What is behind it is blurred. */
    var blur by setting<Boolean>("blur")

    /** What it shows, asked every second (the classic look: spread over it; islands: the module "texts"). */
    fun texts(make: () -> List<String>) {
        values["texts"] = make
    }

    /**
     * The bar's look: "islands" (newm's own, the default), "solid" (one strip along the edge),
     * "floating" (one rounded bar in the gaps), "minimal" (the modules alone, with a soft
     * shadow), "macos" (a thin strip, 28 high, the clock at the right end), "thread" (the thinnest,
     * 26 high, see-through, its line fading out to both ends) or "classic" (the
     * original newm's strip of texts). The modules are the same in each.
     */
    var style by setting<String>("style")

    /** The islands' gap to the screen's edges, and their corners. */
    var margin by setting<Int>("margin")
    var cornerRadius by setting<Int>("corner_radius")

    /** "auto" (the light or dark scheme of programs), "light" or "dark". */
    var theme by setting<String>("theme")

    /** Your own colours for the islands, their text and the accent ("#RRGGBB" or "#RRGGBBAA"). */
    var islandColor by setting<String>("island_color")
    var textColor by setting<String>("text_color")
    var accentColor by setting<String>("accent_color")

    /**
     * What each island shows, in order: "wall" (the wall, small), "orbits" (the walls as small worlds, a moon per window), "window" (the focused
     * window), "menu" (the launcher's button), "clock", "tray" (background programs), "network", "volume", "battery",
     * "power", "texts" (those of texts { }). An empty list: no island there.
     */
    var left by setting<List<String>>("left")
    var center by setting<List<String>>("center")
    var right by setting<List<String>>("right")

    /** The clock's and the date's patterns (java.time: "HH:mm", "EEE d MMM"; "" for no date). */
    var clock by setting<String>("clock")
    var date by setting<String>("date")

    /** The size of icons, whether the volume and battery say their percent, the window title's widest. */
    var iconSize by setting<Int>("icon_size")
    var showPercent by setting<Boolean>("show_percent")
    var titleWidth by setting<Int>("title_width")

    /** Tray icons left out, by name or title (default: nm-applet and blueman, whose Wi-Fi and Bluetooth the bar shows itself). */
    var trayHide by setting<List<String>>("tray_hide")

    /** The menu's button (three lines, the launcher) first on the left (false: none; or place "menu" yourself). */
    var menuButton by setting<Boolean>("menu_button")

    /** The quick actions' button (caffeine, a screenshot, the clipboard, the scheme) before the power button (false: none; or place "quick" yourself). */
    var quickButton by setting<Boolean>("quick_button")

    /** The notifications' bell (their history, do not disturb) before the quick actions' button (false: none; or place "notifications" yourself). */
    var notificationsButton by setting<Boolean>("notifications_button")

    /**
     * What the wheel over the clock and the bar's empty space does, each way:
     * `wheel { up { move(0, -1) }; down { move(0, 1) }; left { move(-1, 0) }; right { move(1, 0) } }`
     * (the default: the focus goes to the next window that way). `wheel { off() }`: nothing.
     */
    fun wheel(configure: BarWheel.() -> Unit) {
        @Suppress("UNCHECKED_CAST")
        val now = (values["wheel"] as? Map<String, Any?>)?.let(::LinkedHashMap) ?: LinkedHashMap()
        BarWheel(now).configure()
        values["wheel"] = now
    }

    /** Tray icons that say they are not needed now ("Passive") shown too. */
    var showPassive by setting<Boolean>("show_passive")

    /** The keyboard layouts' labels: `mapOf("us" to "EN", "de(neo)" to "NEO")` (by the layout's name or its code; others: "us" EN, else the code's first two letters). */
    var layoutNames by setting<Map<String, String>>("layout_names")

    /** The module "media": its title at its widest (220). */
    var mediaWidth by setting<Int>("media_width")

    /** The modules "cpu", "memory", "temperature": read every so many seconds (2), only while shown. */
    var systemEverySeconds by setting<Int>("system_every_seconds")

    /** A small graph beside the number of these modules: `listOf("cpu", "memory")` (none: the readings are not kept at all); of how many readings (30), how wide (44). */
    var systemGraph by setting<List<String>>("system_graph")
    var systemGraphLength by setting<Int>("system_graph_length")
    var systemGraphWidth by setting<Int>("system_graph_width")

    /** The module "memory" as "percent" (the default) or "used" (GB). */
    var memoryAs by setting<String>("memory_as")

    /** The module "temperature": its sensor ("k10temp", "coretemp"; "": the first known) and from how many °C it is a warning (80). */
    var temperatureSensor by setting<String>("temperature_sensor")
    var temperatureWarning by setting<Int>("temperature_warning")

    /** What a click on "cpu", "memory" or "temperature" starts ("auto": btop in the terminal, else GNOME's system monitor, else htop; "": nothing). */
    var systemMonitor by setting<String>("system_monitor")

    /**
     * The module "weather" (it asks wttr.in on the internet, only when placed): the place ("",
     * the default, lets the service guess it from your address), how often in minutes (30),
     * the address asked (%s: the place).
     */
    var weatherPlace by setting<String>("weather_place")
    var weatherEveryMinutes by setting<Int>("weather_every_minutes")
    var weatherUrl by setting<String>("weather_url")

    /** The monitors with this bar (`listOf("eDP-1")`); empty, the default: all. */
    var outputs by setting<List<String>>("outputs")

    /** On several monitors: "all" (the default: the bar on each) or "primary" (on [primaryOutput] only, else the first monitor). */
    var showOn by setting<String>("show_on")
    var primaryOutput by setting<String>("primary_output")

    /**
     * A monitor's own modules, by its name: `perOutput = mapOf("HDMI-A-1" to mapOf("left" to
     * listOf("window"), "right" to listOf("clock")))`; a list not given is the bar's.
     */
    var perOutput by setting<Map<String, Map<String, List<String>>>>("per_output")

    /** The clock's hint (java.time's pattern: "EEEE, d MMMM yyyy"; "" for none). */
    var clockHint by setting<String>("clock_hint")

    /** How long the pointer stays on a part of the bar before its hint shows, in milliseconds (800). */
    var hintDelayMs by setting<Int>("hint_delay_ms")

    /**
     * A module of your own, shown where [name] is in left / center / right:
     * `module("vpn") { command("vpn-status"); everySeconds = 10; icon = "lock"; onClick { launch("vpn-toggle") } }`.
     */
    fun module(name: String, configure: BarModule.() -> Unit) {
        val modules = nested("modules")
        @Suppress("UNCHECKED_CAST") // (what config.kts and config.json put there: maps by name)
        val module = (modules[name] as? MutableMap<String, Any?>) ?: LinkedHashMap<String, Any?>().also { modules[name] = it }
        BarModule(module).configure()
    }

    /**
     * What clicks and the wheel do on a module instead of newm's: `on("window") { middle { closeFocusedView() } }`,
     * `on("volume") { middle(null) }` (nothing). Modules: "wall", "window", "clock", "layout", "bluetooth",
     * "network", "volume", "battery", "power", "menu", "quick", "notifications", and yours.
     */
    fun on(module: String, configure: BarClicks.() -> Unit) {
        val on = nested("on")
        @Suppress("UNCHECKED_CAST") // (what config.kts and config.json put there: maps by name)
        val slots = (on[module] as? MutableMap<String, Any?>) ?: LinkedHashMap<String, Any?>().also { on[module] = it }
        BarClicks(slots).configure()
    }
}

/** colors { }: where newm's colours come from. */
class ColorsSection internal constructor(values: MutableMap<String, Any?>) : Section(values) {
    /** "wallpaper" (made from it, as phones do), "nord" (the classic ones), "jadefire", "glacier" (newm's own looks), or a colour of yours ("#5b8cc8"). */
    var source by setting<String>("source")

    /** "tonal", "vibrant", "expressive", "neutral" or "monochrome". */
    var style by setting<String>("style")
}

/** screenshots { }: the screenshot chooser's settings (its keys are in keys { }). */
class ScreenshotsSection internal constructor(values: MutableMap<String, Any?>) : Section(values) {
    /** Screenshots at all (false: the keys do nothing). */
    var enabled by setting<Boolean>("enabled")

    /** Where they are saved ("~/Pictures/Screenshots" by default). */
    var folder by setting<String>("folder")

    /** Saved as files, put on the clipboard, with the pointer in them. */
    var save by setting<Boolean>("save")
    var copy by setting<Boolean>("copy")
    var pointer by setting<Boolean>("pointer")

    /** A toast when one is taken (true). */
    var toast by setting<Boolean>("toast")

    /** What the chooser starts with: "region" (the default), "window" or "screen". */
    var start by setting<String>("start")

    /** The chooser starts with the kind used last (true: a window after a window); false (the default): with [start] each time. */
    var rememberKind by setting<Boolean>("remember_kind")

    /** A click (not a drag) while choosing a part takes the window under the pointer (true); false (the default): a window by its key, W, or button. */
    var clickPicksWindow by setting<Boolean>("click_picks_window")

    /**
     * The part chosen last is there again when the chooser opens (true, the default; Enter takes
     * it at once); dropped when the monitors change. False: none each time.
     */
    var rememberSelection by setting<Boolean>("remember_selection")

    /** That part is kept across restarts too (false by default: for this session only). */
    var rememberAcrossRestarts by setting<Boolean>("remember_across_restarts")

    /** The first Escape clears a part shown, a second closes (true, the default); false: Escape closes and forgets the part. */
    var escapeClearsSelection by setting<Boolean>("escape_clears_selection")

    /** Seconds to wait before taking it (0). */
    var delay by setting<Int>("delay")

    /** How a part is chosen: "adjust" (the default: dragged and resized after) or "new" (each drag a new part). */
    var selection by setting<String>("selection")

    /** What the chooser starts with over the overview: "windows" (the default: several, whole), "region", "window", "screen", or "" (the one used last). */
    var overviewStart by setting<String>("overview_start")

    /** A part of the overview (windows drawn small) is put together from the windows at their own size: sharp (true). */
    var sharpWindows by setting<Boolean>("sharp_windows")

    /** Behind the windows of such a picture: "wallpaper" (the default: what was behind them), "none" (see-through), "#RRGGBB", or "theme" (the bar's colour). */
    var sharpBackground by setting<String>("sharp_background")

    /** The file's name: {date}, {time}, {kind} ("Screenshot from {date} {time}"). */
    var fileName by setting<String>("file_name")

    /** "png" (the default) or "jpg"; the JPEG's quality 0..100 (92). */
    var format by setting<String>("format")
    var quality by setting<Int>("quality")

    /** A command run with each file saved, {file} being it (an editor: "satty --filename {file}"). */
    var then by setting<String>("then")
}

/** sound { }: the volume's slider. */
class SoundSection internal constructor(values: MutableMap<String, Any?>) : Section(values) {
    /** How loud it goes, in percent (150; past 100 the sound is amplified, as Linux can). */
    var maxVolume by setting<Int>("max_volume")

    /** Percent a notch of the wheel over the bar's volume (2). */
    var wheelStep by setting<Int>("wheel_step")

    /** A command setting the volume from the bar ({percent}); unset: wpctl, else pactl. */
    var setVolume by setting<String>("set_volume")

    /** A command saying the volume ("45%", or wpctl's "Volume: 0.45 [MUTED]"); unset: wpctl, else pactl. */
    var getVolume by setting<String>("get_volume")

    /** How often the bar asks the volume, in seconds (10; a program run each time — with followVolume, six times rarer). */
    var volumeEverySeconds by setting<Int>("volume_every_seconds")

    /** The sound server's news of each change is followed (`pactl subscribe`): the bar's volume changes at once, without asking every few seconds (true). */
    var followVolume by setting<Boolean>("follow_volume")
}

/** notifications { }: newm's own notification server (org.freedesktop.Notifications). */
class NotificationsSection internal constructor(values: MutableMap<String, Any?>) : Section(values) {
    /** newm shows notifications (true; false: it leaves them to another daemon, mako or dunst). */
    var enabled by setting<Boolean>("enabled")

    /** How long a card stays when the program does not say, in seconds (6; critical ones stay until closed). */
    var seconds by setting<Int>("seconds")

    /** No cards at all, the history only (false; the bell's switch changes it while newm runs). */
    var doNotDisturb by setting<Boolean>("do_not_disturb")

    /**
     * Quiet hours: do not disturb by itself every day from [quietFrom] to [quietUntil] ("22:00" and
     * "07:00": past midnight; "HH:mm"). Both "" (the default): none. Turned off at the bell, it
     * stays off until they end.
     */
    var quietFrom by setting<String>("quiet_from")
    var quietUntil by setting<String>("quiet_until")

    /** Behind the bell a program's notifications are shown up to this many, the rest behind "N more" (3; 0: all). Each program's heading says how many it has. */
    var groupAfter by setting<Int>("group_after")

    /** A program's window focused this long (seconds, 3), its notifications are read: out of the history. A glance is not reading. */
    var readAfterFocusSeconds by setting<Int>("read_after_focus_seconds")

    /** The history keeps notifications this many hours (24), and this many at most (100). */
    var keepHours by setting<Int>("keep_hours")
    var keep by setting<Int>("keep")

    /** The history kept across restarts (true), in ~/.local/state/newm/notifications.json, readable by you alone. */
    var remember by setting<Boolean>("remember")

    /**
     * Another notification daemon holding the name: "stale" (the default: one left from another
     * session — started before newm, or on another display — is closed), "always", "never".
     */
    var takeOver by setting<String>("take_over")

    /** Where the cards are (and the compositor's notices): "top_right" (the default), "top_left", "top", "bottom_right", "bottom_left", "bottom". */
    var corner by setting<String>("corner")

    /** The cards' width (380), the gap between them and to the screen's edge (10), the most at once (3). */
    var width by setting<Int>("width")
    var gap by setting<Int>("gap")
    var maxCards by setting<Int>("max_cards")

    /** The monitor of the cards: "focused" (the default), "pointer", "first", or a name ("eDP-1"). */
    var monitor by setting<String>("monitor")

    /** How long a critical one's card stays, in seconds (0, the default: until closed). */
    var criticalSeconds by setting<Int>("critical_seconds")

    /** Cards over a fullscreen window too (false: they wait in the history). */
    var showInFullscreen by setting<Boolean>("show_in_fullscreen")

    /**
     * A rule for notifications as they come (several: each in turn):
     * `rule { n -> if (n.app == "Spotify") mute() }` — mute() no card, the history only;
     * hide() not kept at all; urgency(0..2); seconds(n) how long its card stays.
     */
    fun rule(decide: newm.bar.NotificationRule.(newm.bar.Notification) -> Unit) = addNotificationRule(decide)

    /** Told of each notification that comes, after the rules (n.app, n.summary, n.body, n.urgency). */
    fun onNotification(hook: (newm.bar.Notification) -> Unit) {
        values["on_notification"] = hook
    }
}

/**
 * ui { }: the design tokens every menu, card, the lock screen, the launcher and the screenshot
 * tool are drawn from. Unset: as the look (theme) has them.
 */
class UiSection internal constructor(values: MutableMap<String, Any?>) : Section(values) {
    /** All corners made rounder or squarer at once (1: as they are; 0: square). */
    var cornerScale by setting<Double>("corner_scale")
    /** All text bigger or smaller at once (1: as it is). */
    var fontScale by setting<Double>("font_scale")
    /** All room around things at once (1: as it is). */
    var spaceScale by setting<Double>("space_scale")
    /** All shadows stronger or weaker at once (1: as they are; 0: none). */
    var shadowScale by setting<Double>("shadow_scale")
    /** The corners' radii, smallest (a key's cap) to largest (a dialog). */
    var radiusXs by setting<Double>("radius_xs")
    var radiusSm by setting<Double>("radius_sm")
    var radiusMd by setting<Double>("radius_md")
    var radiusLg by setting<Double>("radius_lg")
    var radiusXl by setting<Double>("radius_xl")
    /** The type sizes: small notes, labels, text, titles, big titles. */
    var captionSize by setting<Double>("caption_size")
    var labelSize by setting<Double>("label_size")
    var bodySize by setting<Double>("body_size")
    var titleSize by setting<Double>("title_size")
    var headlineSize by setting<Double>("headline_size")
    /** How strong faint fills are, those under the pointer, and the tint of what is chosen (0..1). */
    var fill by setting<Double>("fill")
    var fillHover by setting<Double>("fill_hover")
    var selected by setting<Double>("selected")
    /** How opaque menus and cards are (0..1). */
    var surfaceOpacity by setting<Double>("surface_opacity")
    /** A thin line of the accent marks what is chosen; levels fill into the highlight; edges lit from above. */
    var marker by setting<Boolean>("marker")
    var gradientLevels by setting<Boolean>("gradient_levels")
    var litEdges by setting<Boolean>("lit_edges")
}

/** osd { }: what shows on the screen by itself. */
class OsdSection internal constructor(values: MutableMap<String, Any?>) : Section(values) {
    /** Wi-Fi, a cable or a Bluetooth device came or went: "cards" (in the middle, the default), "text" (a short line), "off". */
    var connections by setting<String>("connections")

    /** How long a level (volume, brightness) shows, in seconds (1.3), and where: "bottom" (the default), "top", "center", this far from that edge (130 pixels). */
    var seconds by setting<Number>("seconds")
    var position by setting<String>("position")
    var distance by setting<Int>("distance")

    /** How long a toast (words in the middle) and a connection's card show, in seconds (1.6, 2.8). */
    var toastSeconds by setting<Number>("toast_seconds")
    var cardSeconds by setting<Number>("card_seconds")

    /** Connections shown over a fullscreen window too (false). */
    var inFullscreen by setting<Boolean>("in_fullscreen")

    /** Told of each connection that comes or goes (e.kind, e.connected, e.name), whatever is shown. */
    fun onConnection(hook: (newm.bar.ConnectionEvent) -> Unit) = setConnectionHook(hook)
}

/** clipboard { }: the clipboard's history (kept in memory only, never on disk). */
/** taskManager { }: newm's task manager, a panel that floats above the windows. */
class TaskManagerSection internal constructor(values: MutableMap<String, Any?>) : Section(values) {
    /** It can be opened at all (true). */
    var enabled by setting<Boolean>("enabled")

    /** Its size at first, pixels (860 x 600), and as far as its corner can drag it (1280 x 900: what its picture holds in memory while open). */
    var width by setting<Int>("width")
    var height by setting<Int>("height")
    var maxWidth by setting<Int>("max_width")
    var maxHeight by setting<Int>("max_height")

    /** Seconds between looks at the processes (2.0; 0.25..60). Only while it is open. */
    var refresh by setting<Double>("refresh")

    /** How many looks the graphs show (60; 2..600). */
    var history by setting<Int>("history")

    /** A process's processor share counts one core as 100 % (false: all cores together are 100 %, as Windows). */
    var perCore by setting<Boolean>("per_core")

    /** Processes read at most (4000). */
    var maxProcesses by setting<Int>("max_processes")

    /** The column sorted by at first: "cpu", "memory", "name" or "pid". */
    var sort by setting<String>("sort")

    /** Pinned when it opens: a click elsewhere leaves it open (false: a click elsewhere closes it; its pin button changes this). */
    var pinned by setting<Boolean>("pinned")

    /** Ask before ending a process (true). */
    var confirm by setting<Boolean>("confirm")
}

class ClipboardSection internal constructor(values: MutableMap<String, Any?>) : Section(values) {
    /** The history at all (false: nothing is kept, the key does nothing). */
    var enabled by setting<Boolean>("enabled")

    /** How many things are kept (50 by default; pinned ones on top of them). */
    var size by setting<Int>("size")

    /** Pictures kept too (true), and copied files (true). */
    var pictures by setting<Boolean>("pictures")
    var files by setting<Boolean>("files")

    /** Pinned texts kept after a restart (true; false: in memory only, as everything else). */
    var keepPins by setting<Boolean>("keep_pins")

    /** Programs whose copies are never kept, by name or app id ("keepassxc", "bitwarden"). */
    var ignore by setting<List<String>>("ignore")

    /** The biggest picture kept (megabytes, 16) and the longest text (characters, 200000). */
    var maxPictureMb by setting<Int>("max_picture_mb")
    var maxText by setting<Int>("max_text")

    /** All pictures kept, in all (megabytes, 64; at most 256): the oldest unpinned ones go first. */
    var picturesTotalMb by setting<Int>("pictures_total_mb")

    /** "Clear" clears at once (true, the default; false: it asks first, "Clear" again clears). */
    var clearAtOnce by setting<Boolean>("clear_at_once")

    /** What choosing an entry does: "copy" (the default: it is on the clipboard again) or "paste" (copied, then pasted into the focused window with Ctrl+V; Ctrl+Shift+V in a terminal). */
    var onChoose by setting<String>("on_choose")

    /** The keys "paste" sends ("C-v"), and those sent to a terminal ("C-S-v"). */
    var pasteKey by setting<String>("paste_key")
    var terminalPasteKey by setting<String>("terminal_paste_key")

    /**
     * The paste keys go in the first Latin layout while the layout in use is another script's
     * (true, the default; the layout comes back right after): programs that match Ctrl+V in the
     * layout in use only (Alacritty) paste on the Russian layout too. False: the layout in use.
     */
    var pasteOnLatinLayout by setting<Boolean>("paste_on_latin_layout")

    /** The window's size in pixels (980 x 620 at most, smaller on a small screen) and its top, a part of the screen's height (0.13). */
    var width by setting<Int>("width")
    var height by setting<Int>("height")
    var top by setting<Double>("top")

    /** The key that pins the chosen entry ("C-p"). */
    var pinKey by setting<String>("pin_key")
}

/** topBar { wheel { } }: an action for each way the wheel turns over the bar. */
class BarWheel internal constructor(private val ways: MutableMap<String, Any?>) {
    fun up(action: Layout.() -> Unit) { ways["up"] = action }
    fun down(action: Layout.() -> Unit) { ways["down"] = action }
    fun left(action: Layout.() -> Unit) { ways["left"] = action }
    fun right(action: Layout.() -> Unit) { ways["right"] = action }

    /** The wheel over the bar does nothing (each way). */
    fun off() {
        for (way in listOf("up", "down", "left", "right")) ways[way] = null
    }
}

/**
 * focusTimer { }: the module "focus" and the action "focus-timer": time to work with do not
 * disturb on, then a break. Nothing runs unless it is started.
 */
class FocusTimerSection internal constructor(values: MutableMap<String, Any?>) : Section(values) {
    /** Minutes of work (25), of the break after it (5; 0: none); how much a notch of the wheel over the module changes the minutes (5). */
    var minutes by setting<Int>("minutes")
    var breakMinutes by setting<Int>("break_minutes")
    var wheelStep by setting<Int>("wheel_step")

    /** Do not disturb while working (true); as it was again after. */
    var quiet by setting<Boolean>("quiet")

    /** What runs when work starts, and when its time is up. */
    fun onStart(action: Layout.() -> Unit) { values["on_start"] = action }
    fun onEnd(action: Layout.() -> Unit) { values["on_end"] = action }
}
