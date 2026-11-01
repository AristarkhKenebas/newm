package newm

import dev.caulis.wm.Caulis

// config.kts: energy, gestures, keys, tuning (see NewmDsl.kt).

class EnergySection internal constructor(values: MutableMap<String, Any?>) : Section(values) {
    /** Seconds without input until: dimmed ("idle", told to onIdle), locked, suspended (dimAfter, lockAfter, suspendAfter say the same one by one). */
    var idleTimes by setting<List<Int>>("idle_times")
    var suspendCommand by setting<String>("suspend_command")

    /** Seconds without input until "idle" is told to onIdle (dimming); until the screen locks; until the computer is suspended. 0: never. Unset: idleTimes'. */
    var dimAfter by setting<Int>("dim_after")
    var lockAfter by setting<Int>("lock_after")
    var suspendAfter by setting<Int>("suspend_after")

    /** Something of your own after [seconds] without input (once, until someone is back): `after(900) { launch("playerctl pause") }`. */
    fun after(seconds: Int, action: Layout.() -> Unit) {
        @Suppress("UNCHECKED_CAST")
        val list = (values["after"] as? MutableList<Map<String, Any?>>) ?: ArrayList<Map<String, Any?>>().also { values["after"] = it }
        list += mapOf("seconds" to seconds, "action" to { layout: Layout -> layout.action() })
    }

    /** Seconds without input until the screens go dark (they come back with a key or the mouse; newm issue 159). */
    var screensOffAfter by setting<Int>("screens_off_after")

    /**
     * What keeps the computer awake (no dimming, locking, sleeping): "wayland" (a program's
     * idle-inhibit: mpv), "dbus" (org.freedesktop.ScreenSaver and PowerManagement.Inhibit: Firefox,
     * Chromium, Telegram playing a video), "logind" (systemd-inhibit --what=idle), "mpris" (a media
     * player playing while a window of its own shows). All four by default.
     */
    var inhibitFrom by setting<List<String>>("inhibit_from")

    /** Media players whose playing keeps nothing awake (music: nothing to watch), by bus name or name, any case: spotify, rhythmbox, ... */
    var mprisIgnore by setting<List<String>>("mpris_ignore")

    /** How often logind is asked for its idle inhibitors, in seconds (10). */
    var logindCheckSeconds by setting<Int>("logind_check_seconds")

    /**
     * Told what happens: "idle", "idle-lock", "idle-presuspend", "idle-suspend", "active",
     * "lock", "sleep", "wakeup".
     */
    fun onIdle(action: (String) -> Unit) {
        values["idle_callback"] = action
    }
}

class GesturesSection internal constructor(values: MutableMap<String, Any?>, private val bindings: MutableMap<String, Any?>) : Section(values) {
    /** How smooth gestures feel (0..1: more is smoother and slower). */
    var lpInertia by setting<Double>("lp_inertia")

    /** How often a gesture is looked at, per second. */
    var lpFreq by setting<Double>("lp_freq")

    /** What a gesture does, said in a small pill while it runs (true). */
    var hints by setting<Boolean>("hints")

    /** The fingers ("swipe-3", "swipe-4", "swipe-5"; "": none) that go along the walls when moved sideways ("swipe-4"). */
    var wallSwipe by setting<String>("wall_swipe")

    /** Touchpad gestures from libinput (Caulis). */
    var enabled: Boolean?
        get() = nested("c")["enabled"] as Boolean?
        set(value) {
            nested("c")["enabled"] = value
        }

    /** How many pixels of finger movement are one screen. */
    var scalePx: Double?
        get() = nested("c")["scale_px"] as Double?
        set(value) {
            nested("c")["scale_px"] = value
        }

    /**
     * Which gesture does what: a modifier letter ("L") or null, and the gesture ("swipe-3";
     * move and resize take two: the one-finger move and the two-finger resize).
     */
    fun bind(what: GestureAction, modifier: String?, vararg kinds: String) {
        bindings[what.key] = listOf(modifier, *kinds)
    }

    /** Gestures sent by another program over D-Bus (newm's org.newm.gestures; true). */
    var dbusEnabled: Boolean?
        get() = nested("dbus")["enabled"] as Boolean?
        set(value) {
            nested("dbus")["enabled"] = value
        }

    /**
     * A gesture of your own: [kind] ("swipe-3", "swipe-4", "swipe-5"; with [modifier] "L" held:
     * "move-1", "swipe-2" too) towards [direction] ("up", "down", "left", "right"; null: any)
     * runs [action] once: `on("swipe-4", "down") { toggleOverview() }`. It wins over bind()'s
     * for that way; the other ways keep theirs. [description] is said in the keys' help.
     */
    fun on(kind: String, direction: String? = null, description: String = "", modifier: String? = null, action: Layout.() -> Unit) {
        @Suppress("UNCHECKED_CAST")
        val list = (values["on"] as? MutableList<Map<String, Any?>>) ?: ArrayList<Map<String, Any?>>().also { values["on"] = it }
        list.removeAll { it["kind"] == kind && it["direction"] == direction && it["modifier"] == modifier }
        list += mapOf("kind" to kind, "direction" to direction, "modifier" to modifier, "description" to description, "action" to { layout: Layout -> layout.action() })
    }
}

/** What a gesture can do. */
enum class GestureAction(internal val key: String) {
    /** Move the view over the workspace's tiles (default: three fingers). */
    SWIPE("swipe"),

    /** Show more or fewer tiles (default: four fingers up and down). */
    SWIPE_TO_ZOOM("swipe_to_zoom"),

    /** Move and resize the focused window (default: Logo with one or two fingers). */
    MOVE_RESIZE("move_resize"),

    /** The launcher (default: five fingers). */
    LAUNCHER("launcher"),
}

class TuningSection internal constructor(values: MutableMap<String, Any?>) : Section(values) {
    fun swipe(configure: Tuning.() -> Unit) = section("swipe", ::Tuning, configure)
    fun swipeZoom(configure: Tuning.() -> Unit) = section("swipe_zoom", ::Tuning, configure)
    fun move(configure: Tuning.() -> Unit) = section("move", ::Tuning, configure)
    fun resize(configure: Tuning.() -> Unit) = section("resize", ::Tuning, configure)
    fun moveResize(configure: Tuning.() -> Unit) = section("move_resize", ::Tuning, configure)
    fun grid(configure: Tuning.() -> Unit) = section("grid", ::Tuning, configure)
    fun interpolation(configure: Tuning.() -> Unit) = section("interpolation", ::Tuning, configure)

    /** Any of newm's tuning values by name (see the guide). */
    class Tuning internal constructor(values: MutableMap<String, Any?>) : Section(values) {
        var gestureFactor by setting<Double>("gesture_factor")
        var gridM by setting<Double>("grid_m")
        var gridOvr by setting<Double>("grid_ovr")
        var lockDist by setting<Double>("lock_dist")
        var hyst by setting<Double>("hyst")
        var minDist by setting<Double>("min_dist")
        var timeScale by setting<Double>("time_scale")
        var sizeAdjustment by setting<Double>("size_adjustment")

        /** grid { debug = true }: each step of the snapping in the log (area "grid", for tuning). */
        var debug by setting<Boolean>("debug")
    }
}

/** The keys: `"L-h" { move(-1, 0) }` — the action runs with the layout as `this`. */
@NewmConfigDsl
class KeysSection internal constructor() {
    // In newm's notation ("L-S-q"), the last binding of a key winning; with their words.
    internal val bindings = LinkedHashMap<String, Layout.() -> Unit>()
    internal val descriptions = LinkedHashMap<String, String>()
    // The named action of a key bound with bind() ("close-window"): its group in the keys' help.
    internal val actions = LinkedHashMap<String, String>()

    private fun put(combination: String, description: String?, action: Layout.() -> Unit, named: String? = null) {
        val key = KeyNotation.toNewm(combination)
        bindings.remove(key)
        bindings[key] = action
        if (description != null) descriptions[key] = description else descriptions.remove(key)
        if (named != null) actions[key] = named else actions.remove(key)
    }

    /** A key and what it does: `"Super+Backspace" { closeFocusedView() }` (or newm's "L-BackSpace"). */
    operator fun String.invoke(action: Layout.() -> Unit) = put(this, null, action)

    /** A key with what it does in words: shown in the keys' help (Logo+/). */
    operator fun String.invoke(description: String, action: Layout.() -> Unit) = put(this, description, action)

    /**
     * A key and an action by its name, in one line: `bind("Super+Backspace", "close-window")`,
     * `bind("Super+Return", "launch", "foot")`, `bind("Super+1", "go-to-window", "1")`. Every
     * name: the guide's keys page ([KeyActions.ALL]). A name not known says so on screen.
     */
    fun bind(combination: String, action: String, vararg args: String, description: String? = null) {
        val named = KeyActions.byName(action) ?: throw IllegalArgumentException(
            "bind(\"$combination\", \"$action\"): there is no action \"$action\" (there are: ${KeyActions.names()})",
        )
        val list = args.toList()
        put(combination, description ?: named.description, { named.run(this, list) }, named.name)
    }

    /** The key does nothing any more (a binding of the template you do not want). */
    fun unbind(combination: String) {
        val key = KeyNotation.toNewm(combination)
        bindings.remove(key)
        descriptions.remove(key)
        actions.remove(key)
    }
}
