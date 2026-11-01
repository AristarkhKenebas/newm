package newm

import dev.caulis.wm.Caulis

// config.kts: the sections about windows and how they move (see NewmDsl.kt).

/** What a rule says about a window (see [ViewSection.rules]). */
class Rule internal constructor(internal val values: Map<String, Any?>)

class ViewSection internal constructor(values: MutableMap<String, Any?>) : Section(values) {
    /** A window made floating is at most this share of the screen, so it stays in sight (0.8; 1.0: as large as it was). */
    var floatShrink by setting<Double>("float_shrink")

    /** How opaque windows without the focus are (1.0: as they are; 0.85: a little see-through). */
    var unfocusedOpacity by setting<Double>("unfocused_opacity")

    /** A window being resized is drawn at its own size, not stretched: no flicker when its new picture comes (true). */
    var crispResize by setting<Boolean>("crisp_resize")

    /** Gone (the screen split into finer tiles is gone): it does nothing. */
    @Deprecated("Does nothing any more: windows are drawn as newm drew them (see fitDrawnSize)")
    var minSizeKeepsShape: Boolean? = null

    /** Gone with [minSizeKeepsShape]: it does nothing. */
    @Deprecated("Does nothing any more")
    var minSizeShrink: Double? = null

    /**
     * A program that drew another size than it was asked is drawn in its own shape inside its
     * place, made smaller to fit (true); false (the default, as newm): stretched to its place.
     */
    var fitDrawnSize by setting<Boolean>("fit_drawn_size")

    /** A window made wider or taller by keys pushes its neighbours aside (true); false (the default, as newm): it goes over them. */
    var resizePushes by setting<Boolean>("resize_pushes")

    /** The first window of an empty workspace takes the whole screen (true); false (the default, as newm): a quarter, zoomed out. */
    var fillFirst by setting<Boolean>("fill_first")

    /** Windows fade in when they open and out when they close. */
    var fade by setting<Boolean>("fade")

    /** Before windows { newPlacement }: true is "beside-focused", false "original". */
    @Deprecated("windows { newPlacement = \"beside-focused\" } (true) or \"original\" (false)")
    var placeBesideFocused by setting<Boolean>("place_beside_focused")

    /** Windows' corners rounded, in pixels. */
    var cornerRadius by setting<Double>("corner_radius")

    /** The gap around each window, in pixels. */
    var padding by setting<Double>("padding")

    /** The gap around a fullscreen window. */
    var fullscreenPadding by setting<Double>("fullscreen_padding")

    /** Programs are told when they are fullscreen. */
    var sendFullscreen by setting<Boolean>("send_fullscreen")

    /** Programs may ask to be fullscreen (a video's button). */
    var acceptFullscreen by setting<Boolean>("accept_fullscreen")

    /** A floating window that chooses no size of its own opens at its smallest (one that does keeps its own). */
    var floatingMinSize by setting<Boolean>("floating_min_size")

    /** How far past a workspace's edge a window may be dragged before it moves to the next. */
    var borderWsSwitch by setting<Double>("border_ws_switch")

    /** A fullscreen window stays fullscreen when the view moves or zooms away from it (false: it leaves fullscreen then). */
    var stickyFullscreen by setting<Boolean>("sticky_fullscreen")

    /**
     * Rules for some windows, decided when they open:
     *
     * ```kotlin
     * rules { view ->
     *     when (view.appId) {
     *         "mpv", "pavucontrol" -> rule(float = true)
     *         "Alacritty", "foot" -> rule(blur = Blur(radius = 6, passes = 4))
     *         else -> null
     *     }
     * }
     * ```
     */
    fun rules(decide: (View) -> Rule?) {
        values["rules"] = { view: View -> decide(view)?.values }
    }

    /**
     * A rule: floating (with a size and a place: 0..1 of the screen), how opaque, blur behind
     * it, no focus border (focus = false), or the special workspace it opens in, hidden there
     * until shown (specialWorkspace = "music": `special-workspace music` shows it).
     */
    fun rule(
        float: Boolean? = null,
        floatSize: Pair<Int, Int>? = null,
        floatPos: Pair<Double, Double>? = null,
        opacity: Double? = null,
        blur: Blur? = null,
        focus: Boolean? = null,
        specialWorkspace: String? = null,
    ): Rule = Rule(
        buildMap {
            specialWorkspace?.let { put("special_workspace", it) }
            float?.let { put("float", it) }
            floatSize?.let { put("float_size", listOf(it.first, it.second)) }
            floatPos?.let { put("float_pos", listOf(it.first, it.second)) }
            opacity?.let { put("opacity", it) }
            blur?.let { put("blur", mapOf("radius" to it.radius, "passes" to it.passes)) }
            focus?.let { put("focus", it) }
        },
    )
}

/** Blur behind a window: how far it spreads, and how smooth (passes). */
data class Blur(val radius: Int = 6, val passes: Int = 4)

/**
 * Where windows open: `windows { newPlacement = "compact"; childPlacement = "below" }`.
 */
class WindowsSection internal constructor(values: MutableMap<String, Any?>) : Section(values) {
    /**
     * Where a new window opens: "compact" (the default: the free place next to the focused
     * window that keeps all windows close together and near a square, with the smallest move
     * of the view — nothing moves aside unless no place next to it is free; on screens: the
     * focused screen, else a neighbouring screen with room, else a new screen right after it),
     * "right-of-focused" (right of the focused window, the windows right of it move on),
     * "beside-focused" (the first free tile right of it in its row, nothing moves), "end" (right
     * of all windows, in the focused one's row), "original" (newm's: the first free tile in
     * view, row by row).
     */
    var newPlacement by setting<String>("new_placement")

    /**
     * Where a program's child window opens: "auto" (the default: a real dialog, with a parent of
     * its own, floats over it; a window of the same program without one, a photo viewer, goes as
     * "below"), "below" (tiled below its parent — in free room there, else what is below moves down), "right"
     * (tiled right of it, likewise), "over" (floating over its middle, as newm). On screens: right
     * after its window on its screen; a full screen: the next one if it has room, else a new one.
     */
    var childPlacement by setting<String>("child_placement")

    /** A child window closing gives the focus back to its parent, or to the window focused when it came (true); false: newm's nearest window. */
    var returnFocusToParent by setting<Boolean>("return_focus_to_parent")

    /** The focused window closing: "recent" (the default: the window of its screen focused last; none: the nearest) or "nearest" (as newm). */
    var focusAfterClose by setting<String>("focus_after_close")

    /** A key going to one of several windows that way goes to the one focused last (true); false: the first of them. */
    var focusRemembers by setting<Boolean>("focus_remembers")

    /**
     * A window without a parent counts as the child of the focused window when the same program
     * (connection and app id) opened it (Telegram's photo viewer): true by default.
     */
    var childBySameApp by setting<Boolean>("child_by_same_app")

    /** Programs whose new windows are windows of their own even then (app ids: terminals, browsers by default). */
    var childBySameAppExcept by setting<List<String>>("child_by_same_app_except")
}

/**
 * The wall in whole screens: `screens { windowsPerScreen = 4; layout = "grid" }`. A screen is
 * exactly the monitor's room left by the bars; it holds up to [windowsPerScreen] windows, tiled
 * by [layout]; the next window opens on a screen near the focused one, the screens growing into
 * a near-square grid ([overflow]). Windows go across them every way: by keys, dragged with the mouse.
 * Moving between windows of one screen leaves the view; to another screen it moves one screen.
 */
class ScreensSection internal constructor(values: MutableMap<String, Any?>) : Section(values) {
    /** Screens (true, the default); false: newm's free wall of tiles, as the original. */
    var enabled by setting<Boolean>("enabled")

    /** How many windows a screen holds (4 by default); the next one opens on the next screen. */
    var windowsPerScreen by setting<Int>("windows_per_screen")

    /**
     * How a screen's windows are tiled: "grid" (the default: one whole, halves, then quarters, as Hyprland's),
     * "columns" (side by side), "rows" (one above the other), "grid-rows" (that grid filling its rows first: halves one above the other), "dwindle" (each new one takes
     * half of the last one's room), "spiral", "master" (one big window and strips beside it,
     * as i3 and xmonad), "centered-master", "monocle" (one window a screen, as the original
     * newm), or the name of one of [customLayouts].
     */
    var layout by setting<String>("layout")

    /** Super+arrow with no window that way takes one step onto the empty place there; a new window makes its screen there (true). */
    var walkOntoEmpty by setting<Boolean>("walk_onto_empty")

    /** A short line says the view stands on an empty place (true). */
    var walkHint by setting<Boolean>("walk_hint")

    /** A screen's new layout is named for a moment (true). */
    var layoutHint by setting<Boolean>("layout_hint")

    /** A neighbour on its screen getting the focus sends a window made whole (Super+Z) back to its part (true). */
    var maximizeEndsOnFocus by setting<Boolean>("maximize_ends_on_focus")

    /** The master's share of the screen ("master", "centered-master"): 0.6 by default. */
    var masterRatio by setting<Double>("master_ratio")

    /** Where the master is: "left" (the default), "right", "top" or "bottom". */
    var masterSide by setting<String>("master_side")

    /** Room between the windows and around them, in pixels (0 by default: view { padding } is there anyway). */
    var gaps by setting<Int>("gaps")

    /**
     * How the screens lie: "grid" (the default: in rows and columns, new ones next to the focused
     * screen where the whole stays nearest a square, windows dragged or moved onto any side) or
     * one line of them, "right" or "down" (a new one right after the focused one).
     */
    var overflow by setting<String>("overflow")

    /**
     * On a "grid" screen, a window let go with its middle this far down the screen (0.5 to 1; 0.6
     * by default; more than 1: never) goes below the others: side by side as they were, the grid
     * then fills its rows first (the layout "grid-rows", until one window is left).
     */
    var dropBelowFrom by setting<Double>("drop_below_from")

    /** A window closing closes the gap it leaves (true, the default), as [pullBackMode] says; false: screens stay as they are. */
    var pullBack by setting<Boolean>("pull_back")

    /**
     * How [pullBack] closes the gap: "compact" (the default: a neighbouring screen whose windows
     * all fit into the room left moves in, one screen fewer; nothing else moves) or "shift" (the
     * windows of every screen after it move up one place until its screen is full again).
     */
    var pullBackMode by setting<String>("pull_back_mode")

    /** Windows go on under the bars, as newm's wall (true); false (the default): under a bar only the bar shows. */
    var windowsUnderBar by setting<Boolean>("windows_under_bar")

    /** The layouts Super+Space goes through: "columns", "rows", "grid", "master", "monocle" by default. */
    var cycle by setting<List<String>>("cycle")

    /**
     * Layouts of your own by name (any of Caulis' tiling layouts, or your own
     * dev.caulis.tiling.Layout), to use in [layout] and [cycle]:
     * `customLayout("wide-master", dev.caulis.tiling.MasterStack(ratio = 0.7))`.
     */
    fun customLayout(name: String, layout: dev.caulis.tiling.Layout) {
        @Suppress("UNCHECKED_CAST")
        val map = values.getOrPut("custom_layouts") { LinkedHashMap<String, Any?>() } as MutableMap<String, Any?>
        map[name] = layout
    }
}

/** The wall as a strip of columns (see `preset = "niri"`). */
class ColumnsSection internal constructor(values: MutableMap<String, Any?>) : Section(values) {
    /** On (preset = "niri" turns it on), else screens { } or newm's free wall. */
    var enabled by setting<Boolean>("enabled")

    /** Room between windows and around them, in pixels (16); keep view { padding } at half of it. */
    var gaps by setting<Double>("gaps")

    /** A new column's width: a part of the room (0.5), more than 1: pixels. */
    var defaultWidth by setting<Double>("default_width")

    /** The widths next-column-width goes through. */
    var presetWidths by setting<List<Double>>("preset_widths")

    /** The heights next-window-height goes through. */
    var presetHeights by setting<List<Double>>("preset_heights")

    /** "never" (the default: the view moves as little as it can), "always", "on-overflow". */
    var centerFocused by setting<String>("center_focused")

    /** A column alone on its wall stands in the middle (false). */
    var alwaysCenterSingle by setting<Boolean>("always_center_single")
}

/** niri's own configuration, for preset = "niri". */
class NiriSection internal constructor(values: MutableMap<String, Any?>) : Section(values) {
    /** The main settings of this config.kdl are taken (layout, binds, animations, input, output, spawn-at-startup); what this file sets goes over them. */
    var configKdl by setting<String>("config_kdl")
}

/**
 * What Super+1..9,0 are and how walls come and go: `walls { digits = "walls"; style = "slide" }`.
 * A wall is a whole set of screens (Hyprland's workspace): each number has its own, each monitor
 * shows one. Hidden walls are not drawn and keep nothing but where their windows are.
 */
class WallsSection internal constructor(values: MutableMap<String, Any?>) : Section(values) {
    /**
     * What the digits go to: "walls" (the default: a separate wall per digit, as Hyprland's
     * workspaces; Super+Shift+digit takes the window along) or "screens" (a screen of the wall
     * you are on, in reading order).
     */
    var digits by setting<String>("digits")

    /** A wall a monitor already shows or holds, asked for on another: "focus-monitor" (the default, as Hyprland: the focus goes there), "bring-here" (it comes here, the other shows an empty one), "swap" (the two monitors change walls). */
    var onOtherMonitor by setting<String>("on_other_monitor")

    /** The number of the wall you are on goes back to the wall before (true by default: a look and back; Hyprland's workspace_back_and_forth). */
    var backAndForth by setting<Boolean>("back_and_forth")

    /** Super+Shift+digit goes along with the window (true, the default); false: the window goes, you stay. */
    var followWindow by setting<Boolean>("follow_window")

    /** A wall left with nothing on it is forgotten (true, the default), its number free again. */
    var forgetEmpty by setting<Boolean>("forget_empty")

    /** The numbers of walls never forgotten, even empty. */
    var keep by setting<List<Int>>("keep")

    /** How walls change: "slide" (the default: sideways, by number), "slide-vertical", "fade", "slide-fade", "none". How long and along what: animations { walls }. */
    var style by setting<String>("style")

    /** Room between two walls while they slide, in pixels (0 by default). */
    var gap by setting<Int>("gap")

    /** How strong a wall is at the far end of "fade" and "slide-fade" (0..1, 0 by default). */
    var slideFade by setting<Double>("slide_fade")

    /** Programs on a hidden wall hear nobody sees them this many seconds after it was left (1 by default; less than 0: never), so they may stop drawing. */
    var suspendAfter by setting<Double>("suspend_after")

    /** A monitor unplugged: "keep-wall" (the default: its wall lies hidden, shown again when the monitor returns) or "merge" (its windows join the first monitor's wall). */
    var onMonitorGone by setting<String>("on_monitor_gone")

    /** Changing walls also hides a special workspace shown there (false by default; Hyprland's hide_special_on_workspace_change). */
    var hideSpecial by setting<Boolean>("hide_special")

    /** "numbers" (the default) or "stack" (niri's: each monitor its own list, a digit its place there, an empty wall below the last). */
    var order by setting<String>("order")

    /** A stack keeps an empty wall below its last (true, the default). */
    var emptyBelow by setting<Boolean>("empty_below")

    /** What the bar's "wall" module shows: "both" (the default: the numbers and the small map), "numbers", "map". */
    var barShows by setting<String>("bar_shows")

    /** The pointer goes to the middle of the wall changed to (false by default). */
    var warpPointer by setting<Boolean>("warp_pointer")

    /** A moving wallpaper waits while walls change, so the change gets every frame (true). */
    var holdWallpaper by setting<Boolean>("hold_wallpaper")
}

/**
 * Resizing windows on screens (screens { }): `resize { quarters = true; clampToScreen = true }`.
 * A window grows only within its screen — its neighbours there make way; to give one more room,
 * zoom out and resize there (it still stays within its screen). In the overview nothing is resized.
 */
class ResizeSection internal constructor(values: MutableMap<String, Any?>) : Section(values) {
    /** The button that resizes with Super held ("right"; unset: mouse { resizeButton }). */
    var mouseButton by setting<String>("mouse_button")

    /** The quarter of the window grabbed decides the corner that moves (true, as Hyprland); false: always the bottom right one. */
    var quarters by setting<Boolean>("quarters")

    /** The room right beside a window, dragged without Super, resizes it (true). */
    var onBorder by setting<Boolean>("on_border")

    /** How far from a window its border can be grabbed, in pixels (10). */
    var borderGrabSize by setting<Int>("border_grab_size")

    /** The button that drags a border ("left"). */
    var borderButton by setting<String>("border_button")

    /** Nothing grows past its screen's edges (true); false: a window at a screen's edge may grow over the next screen. */
    var clampToScreen by setting<Boolean>("clamp_to_screen")

    /** A corner dragged keeps the window's shape (false). */
    var keepAspect by setting<Boolean>("keep_aspect")

    /** The smallest a window gets, as a part of its screen (0.1). */
    var minSize by setting<Double>("min_size")

    /** How far a resizing key moves an edge, as a part of the screen (0.1). */
    var keyStep by setting<Double>("key_step")
}

/**
 * newm's animations (see [NewmAnimations]): on or off, the global time and curve, curves of your
 * own and each animation by name.
 *
 * ```kotlin
 * animations {
 *     preset = "newm"                                  // newm's usual animations, all on
 *     millis = 300                                     // the global time
 *     curve("snappy", 0.05, 0.9, 0.1, 1.05)            // a Bézier curve, as Hyprland's
 *     animation("windows", millis = 250, curve = "snappy")
 *     animation("popupsIn", style = "popin 90%")
 *     off("gestureSmoothing")                          // right under the fingers
 * }
 * ```
 */
class AnimationsSection internal constructor(values: MutableMap<String, Any?>) : Section(values) {
    /** "newm": all of newm's usual animations on (as it always looked); "none": all off (the default). */
    var preset by setting<String>("preset")

    /** All on (unless one says otherwise) or off; wins over [preset]. */
    var enabled by setting<Boolean>("enabled")

    /** The global time in milliseconds, for those without their own (else anim_time's, 300). */
    var millis by setting<Int>("millis")

    /** A new animation takes over at once, from where things are on the screen (true); false: it waits for the one running to end. */
    var retarget by setting<Boolean>("retarget")

    /** A new animation goes on at the speed things had, softly (true); false: from where they are, from rest. */
    var keepSpeed by setting<Boolean>("keep_speed")

    /** Every animation this many times as long (to look at them closely; 1, the usual: as they are). */
    var slowdown by setting<Double>("slowdown")

    /** The global curve by name: "settle" (the usual: a spring without a bounce, in the time given), "linear" (as newm once was), "ease-out", "ease-in-out", "smooth", "overshoot" or one of yours. */
    var curve by setting<String>("curve")

    /** A Bézier curve of your own called [name] (the numbers of Hyprland's bezier, CSS's cubic-bezier). */
    fun curve(name: String, x1: Double, y1: Double, x2: Double, y2: Double) {
        nested("curves")[name] = dev.caulis.core.Curve.bezier(x1, y1, x2, y2)
    }

    /** A spring of your own called [name]: it takes as long as it needs to rest (less [damping] bounces). */
    fun spring(name: String, stiffness: Double = 200.0, damping: Double = 20.0, mass: Double = 1.0) {
        nested("curves")[name] = dev.caulis.core.Curve.spring(stiffness, damping, mass)
    }

    /** Any curve of your own called [name]: `curve("square") { t -> t * t }`. */
    fun curve(name: String, curve: dev.caulis.core.Curve) {
        nested("curves")[name] = curve
    }

    /**
     * The animation [name] (and those under it): on or off, its time ([millis], or [speed] in
     * Hyprland's tenths of a second), its curve by name, its look ([style], for those that have looks).
     */
    fun animation(name: String, enabled: Boolean? = null, millis: Int? = null, curve: String? = null, style: String? = null, speed: Double? = null) {
        require(name in NewmAnimations.TREE) { NewmAnimations.TREE.unknown(name) }
        val entry = nested(name)
        enabled?.let { entry["enabled"] = it }
        millis?.let { entry["millis"] = it }
        speed?.let { entry["speed"] = it }
        curve?.let { entry["curve"] = it }
        style?.let { entry["style"] = it }
    }

    /** Just [name] (and those under it) on, even while the rest is off. */
    fun on(name: String) = animation(name, enabled = true)

    /** [name] (and those under it) off. */
    fun off(name: String) = animation(name, enabled = false)
}

class FocusSection internal constructor(values: MutableMap<String, Any?>) : Section(values) {
    var enabled by setting<Boolean>("enabled")

    /** "#RRGGBB" or "#RRGGBBAA". */
    var color by setting<String>("color")

    /** How far outside the window, in pixels. */
    var distance by setting<Double>("distance")
    var width by setting<Double>("width")

    /** How long its own glide takes, seconds (the animation "border"; runs when that is on). */
    var animTime by setting<Double>("anim_time")

    /** The line glides to the next window when the focus changes. */
    var animateOnChange by setting<Boolean>("animate_on_change")

    /**
     * A window wanting attention: a colour or Hyprland's text. Around a window that has not the
     * focus (focusing it takes the wish away), as Hyprland; "" or unset: no such border.
     */
    var urgentColor by setting<String>("urgent_color")

    /**
     * A GLSL file of one's own, `vec4 paint(vec2 at)`, read again when saved (see Caulis's
     * border shaders: time, progress, focused, urgent, colors[0] = color, colors[1] = urgentColor);
     * or one of newm's by name: "jadefire" (jade flowing into amber, a spark going round, an
     * urgent window pulsing ember), "glacier" (blue flowing into pale ice, a glint going round).
     */
    var shader by setting<String>("shader")

    /** False: a shader's own time (and a turning gradient) stands still. */
    var animate by setting<Boolean>("animate")

    /** A moving border is drawn anew at most this many times a second (0, the default: every frame; 30 is half the work at 60 Hz). */
    var fps by setting<Int>("fps")

    /**
     * A living glow outward from the focused window's border: how far it reaches, pixels (0, the
     * default: none; Jadefire: 16). Keep it near `view { padding }` twice less the border's
     * distance, so that it barely reaches the neighbours. It moves as often as the border ([fps]).
     */
    var glowSize by setting<Double>("glow_size")

    /** How strong the glow is, 0..2 (0.8). */
    var glowIntensity by setting<Double>("glow_intensity")

    /** The glow's colour: "auto" (the colours' accent; a look's waves turn to its highlight) or "#RRGGBB". */
    var glowColor by setting<String>("glow_color")

    /** Zoomed out (the overview), the border's distance and width and the glow's reach shrink with the windows (true). */
    var scaleWithZoom by setting<Boolean>("scale_with_zoom")

    /** The smallest share of them that leaves, 0..1 (0.4); the border stays at least 1 pixel wide. */
    var minZoomScale by setting<Double>("min_zoom_scale")

    /** No border while a window is moved or resized (false: the border goes along). */
    var hideWhileMoving by setting<Boolean>("hide_while_moving")
}

class SpecialWorkspaceSection internal constructor(values: MutableMap<String, Any?>) : Section(values) {
    /** How much darker the wall behind a shown one is, 0..1 (0.4). */
    var dim by setting<Double>("dim")

    /** The wall behind it blurred this far (0: not, the default) and this smooth. */
    var blurRadius by setting<Int>("blur_radius")
    var blurPasses by setting<Int>("blur_passes")

    /** Space between it and the screen's edges, pixels (40). */
    var gap by setting<Int>("gap")

    /** How much of the screen it takes, 0.2..1 (1.0). */
    var size by setting<Double>("size")

    /** The animation its windows come and go with, by name ("scratchpads"; off unless animations are on). */
    var animation by setting<String>("animation")

    /** It hides when its last window closes or leaves (true). */
    var hideWhenEmpty by setting<Boolean>("hide_when_empty")

    /** Windows opening while it is shown go into it (true). */
    var newWindowsJoin by setting<Boolean>("new_windows_join")

    /** A click on the dimmed wall hides it (true). */
    var clickOutsideHides by setting<Boolean>("click_outside_hides")

    /** The overview hides it (true): the overview shows the wall's windows only. */
    var hideInOverview by setting<Boolean>("hide_in_overview")

    /** How round its windows' corners are, pixels (-1, the default: as view { cornerRadius }). */
    var cornerRadius by setting<Double>("corner_radius")

    /** Room around each of its windows, pixels: twice it between two (-1, the default: as view { padding }). */
    var padding by setting<Double>("padding")

    /**
     * The glow around its focused window, pixels: how far it reaches (0, the default: as
     * focus { glowSize }; -1: nearly to the screen's edge, worked out from the room there; Jadefire: -1).
     * It moves as often as the border (focus { fps }), only its ring drawn anew.
     */
    var glowSize by setting<Double>("glow_size")

    /** How strong that glow is, 0..2 (1.0; Jadefire: 1.4). */
    var glowIntensity by setting<Double>("glow_intensity")

    /** Its colour: "auto" (the colours' accent; a look's waves turn to its highlight) or "#RRGGBB". */
    var glowColor by setting<String>("glow_color")
}

/** minimap { }: a small map of the wall in a corner of each monitor; a click on it goes there. */
class MinimapSection internal constructor(values: MutableMap<String, Any?>) : Section(values) {
    /** Shown (false, the default). */
    var enabled by setting<Boolean>("enabled")

    /** Which corner: "top-left", "top-right", "bottom-left", "bottom-right" (the default). */
    var corner by setting<String>("corner")

    /** How wide it is at most, in desktop units (240); its height follows the wall's shape. */
    var width by setting<Double>("width")

    /** How far from the monitor's edges, within the room the bars leave (16). */
    var margin by setting<Double>("margin")

    /** Seconds it shows after the view or a window moved (2.0); 0: always. */
    var showFor by setting<Double>("show_for")

    /** How strong its background is, 0..1 (0.85). */
    var opacity by setting<Double>("opacity")
}

/** overview { }: the windows seen from afar (Super alone). */
class OverviewSection internal constructor(values: MutableMap<String, Any?>) : Section(values) {
    /** The windows take clicks there (false, the default: they are only looked at). */
    var input by setting<Boolean>("input")

    /** A click on a window chooses it: the overview ends there, the window focused (true). */
    var choose by setting<Boolean>("choose")

    /** The window under the pointer is the chosen one there: its border, and Super+drag moves it (true). */
    var followPointer by setting<Boolean>("follow_pointer")

    /** A window pressed on and dragged there moves, onto another monitor's overview too, without Super (true). */
    var drag by setting<Boolean>("drag")

    /** How far the pointer goes with the button held before it is a drag, not a click (desktop units, 8). */
    var dragThreshold by setting<Double>("drag_threshold")
}
