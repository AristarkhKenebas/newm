package newm

import dev.caulis.wm.Caulis
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

/** Marks newm's configuration language (so a section's names do not leak into the one inside it). */
@DslMarker
annotation class NewmConfigDsl

/**
 * A part of the configuration: its settings go into [values] under newm's own names (those
 * of config.py), so config.kts and config.py mean the same.
 */
@NewmConfigDsl
open class Section internal constructor(internal val values: MutableMap<String, Any?> = LinkedHashMap()) {

    // A setting under newm's [name]: unset (null) until the configuration gives it.
    protected fun <T> setting(name: String) = object : ReadWriteProperty<Any?, T?> {
        @Suppress("UNCHECKED_CAST")
        override fun getValue(thisRef: Any?, property: KProperty<*>): T? = values[name] as T?
        override fun setValue(thisRef: Any?, property: KProperty<*>, value: T?) {
            values[name] = value
        }
    }

    // The map under newm's [names] (one inside the other), made if not there yet.
    @Suppress("UNCHECKED_CAST")
    internal fun nested(vararg names: String): MutableMap<String, Any?> =
        names.fold(values) { map, name -> map.getOrPut(name) { LinkedHashMap<String, Any?>() } as MutableMap<String, Any?> }

    // A section inside this one, under newm's [name].
    protected fun <S : Section> section(name: String, make: (MutableMap<String, Any?>) -> S, configure: S.() -> Unit) {
        make(nested(name)).configure()
    }
}

/**
 * The configuration (config.kts): everything newm can be told, as sections. Read top to
 * bottom: settings set twice keep the last value.
 *
 * ```kotlin
 * view { cornerRadius = 20; padding = 8 }
 * focus { color = "#81A1C1AA" }
 * keys {
 *     "L-Return" { launch("alacritty") }
 *     "L-h" { move(-1, 0) }
 * }
 * ```
 */
class NewmConfig(
    /** The compositor underneath: everything Caulis can do (for what newm itself does not have). */
    val caulis: Caulis,
) : Section() {

    /**
     * How long animations take, in seconds (moving, zooming, opening) — config.py's way;
     * `animations { millis }` says the same. Animations run only when turned on: [animations].
     */
    var animTime by setting<Double>("anim_time")

    /** How long newm takes to fade in at the start and out at the end, in seconds (the animations "startup" and "quit"). */
    var blendTime by setting<Double>("blend_time")

    /**
     * Animations, Hyprland-like: off unless turned on, all at once or each by name with its
     * time, curve and look — `animations { preset = "newm" }` is newm's look as it always was
     * (see the guide's animations page and [NewmAnimations.TREE] for every name).
     */
    fun animations(configure: AnimationsSection.() -> Unit) = section("animations", ::AnimationsSection, configure)

    /** The focus timer (the module "focus", the action "focus-timer"). */
    fun focusTimer(configure: FocusTimerSection.() -> Unit) = section("focus_timer", ::FocusTimerSection, configure)

    /** The keys' help (Logo+/): its size, what Enter does in it, lines of your own. */
    fun keysHelp(configure: KeyHelpSection.() -> Unit) = section("keys_help", ::KeyHelpSection, configure)

    /**
     * A look of newm's own, all of it at once: "jadefire" (jade and amber on near-black green,
     * ember for what is urgent) sets the colours of the bar, the menus, the cards and the lock
     * screen, the focus border's shader and a moving wallpaper — what the configuration sets
     * itself wins (a picture of your own keeps its place). "glacier" does the same in glacier blue
     * and pale ice on a deep night blue. Unset: none.
     */
    var theme by setting<String>("theme")

    /** The screen's own corners rounded off, in pixels (0: square). */
    var cornerRadius by setting<Int>("corner_radius")

    /** Lock the screen when the computer wakes up. */
    var lockOnWakeup by setting<Boolean>("lock_on_wakeup")

    /**
     * Light or dark, for newm and the programs: "auto" (the default: what the quick settings
     * chose last, else dark), "dark" or "light".
     */
    var colorScheme by setting<String>("color_scheme")

    /** The language of newm's menus: "auto" (the system's), "en" or "ru". */
    var language by setting<String>("language")

    /**
     * The user of greetd's greeter (newm as the login screen). Started by greetd, newm knows it is
     * the greeter by greetd's socket (GREETD_SOCK) whatever the user is called; this is for the rest.
     */
    var greeterUser by setting<String>("greeter_user")

    /** What greetd starts once the greeter let a user in ("newm", a script of your own); unset: this newm. */
    var greeterCommand by setting<String>("greeter_command")

    /**
     * `newm cmd unlock` unlocks without the password (off: any program of yours could do it
     * over the session bus). For a test setup only.
     */
    var enableUnlockCommand by setting<Boolean>("enable_unlock_command")

    /** How a time of day is written ("HH:mm", java.time's pattern; "h:mm a" for 3:45 PM): the notifications' history, the lock screen, the clipboard. */
    var timeFormat by setting<String>("time_format")

    /** The bar's power menu: its entries, which ask once more, what each runs. */
    fun power(configure: PowerSection.() -> Unit) = section("power", ::PowerSection, configure)

    /** The screen's brightness from the bar: the wheel's step, the lowest, the device and the commands. */
    fun brightness(configure: BrightnessSection.() -> Unit) = section("brightness", ::BrightnessSection, configure)

    /** The battery at the bar: when it is low or critical, and what runs then. */
    fun battery(configure: BatterySection.() -> Unit) = section("battery", ::BatterySection, configure)

    /** The clock's calendar: the weekend, the first day, the weeks' numbers. */
    fun calendar(configure: CalendarSection.() -> Unit) = section("calendar", ::CalendarSection, configure)

    /** The quick settings' tiles (the bar's grid button), and tiles of your own. */
    fun quickSettings(configure: QuickSettingsSection.() -> Unit) = section("quick_settings", ::QuickSettingsSection, configure)

    /** The caffeine tile's times. */
    fun caffeine(configure: CaffeineSection.() -> Unit) = section("caffeine", ::CaffeineSection, configure)

    /** The network at the bar (the Wi-Fi's name). */
    fun network(configure: NetworkSection.() -> Unit) = section("network", ::NetworkSection, configure)

    /** The tray: how many icons a program may show, how big a picture it may send. */
    fun tray(configure: TraySection.() -> Unit) = section("tray", ::TraySection, configure)

    /** The wallpaper. */
    fun background(configure: BackgroundSection.() -> Unit) = section("background", ::BackgroundSection, configure)

    /** The start's work done ahead (menus drawn, Compose made ready) and the memory given back after it. */
    fun warmup(configure: WarmupSection.() -> Unit) = section("warmup", ::WarmupSection, configure)

    /** A monitor by its connector ("eDP-1", "HDMI-A-1"): its size, rate, scale, place. */
    fun output(name: String, configure: OutputSection.() -> Unit) {
        @Suppress("UNCHECKED_CAST")
        val list = values.getOrPut("outputs") { ArrayList<Map<String, Any?>>() } as MutableList<Map<String, Any?>>
        val section = OutputSection(linkedMapOf("name" to name)).apply(configure)
        list.removeAll { it["name"] == name }
        list += section.values
    }

    /** The keyboard: layouts, options. */
    fun keyboard(configure: KeyboardSection.() -> Unit) = section("pywm", ::KeyboardSection, configure)

    /** The compositor underneath: quitting while locked, a lock that fails, programs on quit. */
    fun compositor(configure: CompositorSection.() -> Unit) = section("pywm", ::CompositorSection, configure)

    /** The mouse cursor. */
    fun cursor(configure: CursorSection.() -> Unit) = section("pywm", ::CursorSection, configure)

    /** Touchpads and mice. */
    fun input(configure: InputSection.() -> Unit) = section("pywm", ::InputSection, configure)

    /** How windows look and where they go. */
    fun view(configure: ViewSection.() -> Unit) = section("view", ::ViewSection, configure)

    /** Where new windows and a program's child windows (dialogs, viewers) open, and where the focus goes when they close. */
    fun windows(configure: WindowsSection.() -> Unit) = section("windows", ::WindowsSection, configure)

    /**
     * The wall in whole screens: how many windows a screen holds and how they are tiled there
     * (`screens { windowsPerScreen = 4; layout = "grid" }`); the next window opens on the next screen.
     */
    fun screens(configure: ScreensSection.() -> Unit) = section("screens", ::ScreensSection, configure)

    /**
     * How newm behaves and which keys it has as a whole: "newm" (the default) or "niri"
     * (scrolling columns, a stack of walls per monitor, niri's keys and animations). A default
     * only: everything else in this file goes over it, a key of your own too.
     */
    var preset by setting<String>("preset")

    /** The wall as niri's strip of columns (preset = "niri" turns it on): `columns { gaps = 8.0 }`. */
    fun columns(configure: ColumnsSection.() -> Unit) = section("columns", ::ColumnsSection, configure)

    /** What to take from niri's configuration, with preset = "niri": `niri { configKdl = "~/.config/niri/config.kdl" }`. */
    fun niri(configure: NiriSection.() -> Unit) = section("niri", ::NiriSection, configure)

    /** What Super+digit is, and how walls come and go (`walls { digits = "screens" }`). */
    fun walls(configure: WallsSection.() -> Unit) = section("walls", ::WallsSection, configure)

    /**
     * Resizing windows on screens: by the quarter grabbed (as Hyprland), at their borders,
     * within their screen (`resize { quarters = true; onBorder = true; clampToScreen = true }`).
     */
    fun resize(configure: ResizeSection.() -> Unit) = section("resize", ::ResizeSection, configure)

    /** The line around the focused window. */
    fun focus(configure: FocusSection.() -> Unit) = section("focus", ::FocusSection, configure)

    /**
     * Special workspaces (Hyprland's `special`): shown above the wall with
     * `toggleSpecialWorkspace("name")`, windows moved in with `moveToSpecialWorkspace("name")`.
     */
    fun specialWorkspace(configure: SpecialWorkspaceSection.() -> Unit) = section("special_workspace", ::SpecialWorkspaceSection, configure)

    /** The lock screen, the launcher and the bars. */
    fun panels(configure: PanelsSection.() -> Unit) = section("panels", ::PanelsSection, configure)

    /** newm's launcher: the same as panels { launcher { } }. */
    fun launcher(configure: LauncherPanelSection.() -> Unit) = LauncherPanelSection(nested("panels", "launcher")).configure()

    /** newm's lock screen: the same as panels { lock { } }. */
    fun lock(configure: LockPanelSection.() -> Unit) = LockPanelSection(nested("panels", "lock")).configure()

    /** The windows opened again after `newm cmd restart keep` (and, if asked, after logging in). */
    fun session(configure: SessionSection.() -> Unit) = section("session", ::SessionSection, configure)

    /**
     * Programs started with the session, one after another once newm is shown — once per
     * session (a reload starts only what it adds). Caulis's own autostart:
     *
     * ```kotlin
     * autostart {
     *     stagger = 400.milliseconds
     *     app("waybar")
     *     app("nm-applet", "--indicator") { delay = 2.seconds; ifNotRunning = true; restart = OnCrash(maxTimes = 3, within = 1.minutes) }
     *     shell("sleep 1; notify-send hi")
     *     desktopEntries = false   // true: also the .desktop files of ~/.config/autostart
     * }
     * ```
     */
    fun autostart(configure: dev.caulis.wm.Autostart.() -> Unit) {
        (values.getOrPut("autostart") { dev.caulis.wm.Autostart() } as dev.caulis.wm.Autostart).configure()
    }

    /** The start: dark until newm is ready, then it fades in (on by default). */
    fun reveal(configure: RevealSection.() -> Unit) = section("reveal", ::RevealSection, configure)

    /** Plugins: where they are, which stay off, what each is told. See the documentation of plugins. */
    fun plugins(configure: PluginsSection.() -> Unit) = section("plugins", ::PluginsSection, configure)

    /** The sound when newm starts (on by default: "airy"). */
    fun startupSound(configure: StartupSoundSection.() -> Unit) = section("startup_sound", ::StartupSoundSection, configure)

    /**
     * The terminal newm opens ("foot", "kitty -1"): the "terminal" action, programs that run in
     * one (Terminal=true), defaultTerminal(). Unset: \$TERMINAL, else the first installed.
     */
    var terminal by setting<String>("terminal")

    /**
     * An environment variable for every program newm starts, also handed to the session's
     * services (portals, systemd's user programs) — Hyprland's `env = XCURSOR_SIZE,24`:
     * `env("XCURSOR_SIZE", "24")`. Programs started already keep theirs.
     */
    fun env(name: String, value: String) {
        require(name.isNotEmpty() && '=' !in name) { "env: \"$name\" is not a variable's name" }
        nested("env")[name] = value
    }

    /**
     * Which programs may take pictures of the screen, see the window list, read the clipboard,
     * show panels, lock the screen, arrange monitors, press keys for you — Hyprland's permissions:
     * `permissions { rule("/usr/bin/grim", "screencopy", "allow") }`. Nothing said: all may,
     * and pressing keys for you is asked about.
     */
    fun permissions(configure: PermissionsSection.() -> Unit) = section("permissions", ::PermissionsSection, configure)

    /** Settings of Hyprland's misc { }: window swallowing, focus on activation, waking the screens, VRR, middle-click paste. */
    fun misc(configure: MiscSection.() -> Unit) = section("misc", ::MiscSection, configure)

    /** The log and the crash reports: how much is said, how big the file may get, what a report takes along. */
    fun log(configure: LogSection.() -> Unit) = section("log", ::LogSection, configure)

    /**
     * A Caulis rule for some windows: how they behave (Hyprland's window rules newm's
     * view { rules } has not) — `windowRule { appId("mpv"); keepAwake = true }`,
     * `windowRule { appId(Regex("firefox|chromium")); ignore(WindowRequest.MAXIMIZE) }`
     * (suppress_event), `windowRule { title("Sharing indicator"); hiddenFromCapture = true }`,
     * minSize, maxSize, takesFocus, specialWorkspace (`windowRule { appId("spotify"); specialWorkspace = "music" }`:
     * it opens hidden in that special workspace). Where on the wall windows go is newm's: view { rules }.
     */
    fun windowRule(configure: dev.caulis.wm.WindowRule.() -> Unit) {
        @Suppress("UNCHECKED_CAST")
        (values.getOrPut("window_rules") { ArrayList<Any?>() } as MutableList<Any?>) += configure
    }

    /** A Caulis rule for some panels (Hyprland's layer rules): `layerRule { namespace("fuzzel"); blur = true; dimAround = 0.4f }`. */
    fun layerRule(configure: dev.caulis.wm.PanelRule.() -> Unit) {
        @Suppress("UNCHECKED_CAST")
        (values.getOrPut("layer_rules") { ArrayList<Any?>() } as MutableList<Any?>) += configure
    }

    /** Where the colours of the bar, menus and borders come from (unset: the colours menu's choice, else the wallpaper). */
    fun colors(configure: ColorsSection.() -> Unit) = section("colors", ::ColorsSection, configure)

    /** The screenshots' settings (the keys: screenshot(), screenshotScreen(), screenshotWindow() in keys { }). */
    fun screenshots(configure: ScreenshotsSection.() -> Unit) = section("screenshots", ::ScreenshotsSection, configure)

    /** What shows on the screen by itself (a card when Wi-Fi, a cable or Bluetooth comes or goes). */
    fun osd(configure: OsdSection.() -> Unit) = section("osd", ::OsdSection, configure)

    /** newm's notifications (Telegram's messages, a download done): cards at the top right, a history behind the bar's bell. */
    fun notifications(configure: NotificationsSection.() -> Unit) = section("notifications", ::NotificationsSection, configure)

    /** The volume's slider. */
    fun sound(configure: SoundSection.() -> Unit) = section("sound", ::SoundSection, configure)

    /** The overview (Super alone): clicks there. */
    fun overview(configure: OverviewSection.() -> Unit) = section("overview", ::OverviewSection, configure)

    /** ui { cornerScale = 0.5 }: newm's design tokens, changed everywhere at once. */
    fun ui(configure: UiSection.() -> Unit) = section("ui", ::UiSection, configure)

    /** minimap { enabled = true }: the wall's map in a corner of each monitor (off by default). */
    fun minimap(configure: MinimapSection.() -> Unit) = section("minimap", ::MinimapSection, configure)

    /** The mouse with Super: moving and resizing windows. */
    fun mouse(configure: MouseSection.() -> Unit) = section("mouse", ::MouseSection, configure)

    /** The radial menu (the action "radial-menu"): its items, how it opens and acts. */
    fun radial(configure: RadialSection.() -> Unit) = section("radial", ::RadialSection, configure)

    /** The clipboard's history (its key: toggleClipboard() in keys { }). */
    fun clipboard(configure: ClipboardSection.() -> Unit) = section("clipboard", ::ClipboardSection, configure)

    /** The task manager (`task manager` in the launcher, the action "task-manager"): processes, end task, graphs. */
    fun taskManager(configure: TaskManagerSection.() -> Unit) = section("task_manager", ::TaskManagerSection, configure)

    /** The Dock: running and pinned programs with icons at an edge of the screen. */
    fun dock(configure: DockSection.() -> Unit) = section("dock", ::DockSection, configure)

    /** Idle times, what happens then, suspending. */
    fun energy(configure: EnergySection.() -> Unit) = section("energy", ::EnergySection, configure)

    /** Touchpad gestures: which fingers do what, and how they feel. */
    fun gestures(configure: GesturesSection.() -> Unit) = GesturesSection(nested("gestures"), nested("gesture_bindings")).configure()

    /** Finer feel of moving around (swipes, zoom, snapping): see the guide. */
    fun tuning(configure: TuningSection.() -> Unit) = TuningSection(values).configure()

    /**
     * The keys: newm's notation — "L-h" is Logo (Super)+h, "L-S-h" with Shift, "L-C-h" with
     * Ctrl, "A-..." Alt; "L-H" is the same as "L-S-h"; "L-" is the Logo key tapped alone;
     * "XF86AudioMute" and the like work on the lock screen too; "L-a L-b" is a sequence.
     */
    fun keys(configure: KeysSection.() -> Unit) {
        keySection.configure()
        val keys = keySection
        val now = keys.bindings.toList()
        values["key_bindings"] = { layout: Layout -> now.map { (combo, action) -> combo to { action.invoke(layout) } } }
        values["key_help"] = now.map { (combo, _) -> combo to keys.descriptions[combo].orEmpty() }
        values["key_actions"] = now.mapNotNull { (combo, _) -> keys.actions[combo]?.let { combo to it } }.toMap()
    }

    // The keys of every keys { } (a later one adds to and changes an earlier one).
    private val keySection = KeysSection()

    /**
     * A key and an action by its name, outside keys { } too: `bind("Super+Backspace", "close-window")`,
     * with words of your own for the keys' help: `bind("Super+E", "launch", "thunar", description = "Files")`.
     */
    fun bind(combination: String, action: String, vararg args: String, description: String? = null) = keys { bind(combination, action, *args, description = description) }

    /** The key does nothing any more: `unbind("Super+Q")`. */
    fun unbind(combination: String) = keys { unbind(combination) }

    /** Runs once newm has started (start programs here). */
    fun onStartup(action: () -> Unit) {
        values["on_startup"] = action
    }

    /** Runs after the configuration was loaded again (it is, whenever config.kts is saved). */
    fun onReconfigure(action: () -> Unit) {
        values["on_reconfigure"] = action
    }

    /** Runs about 30 times a second (kept short: newm waits for it). */
    fun everyFrame(action: () -> Unit) {
        values["synchronous_update"] = action
    }

    /** Starts [command] inside newm (as in a shell: "firefox --private-window"). */
    fun launch(command: String) = caulis.launch(command)

    /** The terminal: [terminal] if set above, else \$TERMINAL, else alacritty, foot, kitty, ... (the first there is). */
    fun defaultTerminal(): String = terminal?.takeIf { it.isNotBlank() } ?: newm.defaultTerminal()
}
