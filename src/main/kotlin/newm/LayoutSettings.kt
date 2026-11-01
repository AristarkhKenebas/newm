package newm

// Layout's settings, all together: read once when the layout starts, whichever part uses them.

// newm's own wallpaper unless another is named; "" for none (a wallpaper program instead, swaybg).
internal val confScreensOffAfter = configuredValue("energy.screens_off_after", 0)
// windows { newPlacement }: where a new window opens — "compact" (the free place next to the
// focused one keeping the wall compact, see Placement), "right-of-focused" (others move right),
// "beside-focused" (the first free tile right of it in its row), "end" (right of all), "original" (newm's).
internal val confNewPlacement = configuredValue("windows.new_placement", Placement.COMPACT)
// (Before windows { newPlacement }: view { placeBesideFocused }, true "beside-focused", false "original".)
internal val confPlaceBesideFocused = configuredValue<Boolean?>("view.place_beside_focused", null)
// windows { returnFocusToParent = true }: a child window closing gives the focus back to its parent
// (or to the window focused when it came); false: newm's nearest window.
internal val confReturnFocusToParent = configuredValue("windows.return_focus_to_parent", true)
// view { fitDrawnSize = false }: a program that drew another size than asked is drawn at its own
// shape inside its place (true), not stretched to it (false, as newm).
internal val confFitDrawnSize = configuredValue("view.fit_drawn_size", false)
// What a gesture does, shown at the bottom while it runs.
internal val confGestureHints = configuredValue("gestures.hints", true)
internal val confWallSwipe = configuredValue("gestures.wall_swipe", "swipe-4")
internal val confLockProgram = configuredValue<String?>("panels.lock.program", null)
internal val confBackgroundPath = configuredValue<String?>("background.path", "resource:wallpaper.jpg")
internal val confBackgroundMaxSide = configuredValue("background.max_side", 0)
internal val confSendFullscreenToViews = configuredValue("view.send_fullscreen", true)
internal val confKeyBindings = configuredValue<(Layout) -> List<Pair<String, () -> Unit>>>("key_bindings") { emptyList() }
// newm fading in at the start and out at the end: the usual time of "startup" and "quit".
internal val confBlendT = configuredValue("blend_time", 1.0)
internal val confIdleTimes = configuredValue("energy.idle_times", listOf(120, 300, 600))
internal val confSuspendCommand = configuredValue("energy.suspend_command", "systemctl suspend")
// energy { dimAfter; lockAfter; suspendAfter } (seconds, 0: never; unset: idle_times'), and after(seconds) { } of your own.
internal val confDimAfter = configuredValue<Any?>("energy.dim_after", null)
internal val confLockAfter = configuredValue<Any?>("energy.lock_after", null)
internal val confSuspendAfter = configuredValue<Any?>("energy.suspend_after", null)
internal val confIdleActions = configuredValue("energy.after", emptyList<Map<String, Any?>>())

/**
 * code "lock": on lock (dim the screen now); "idle": idle_times[0] passed; "idle-lock":
 * idle_times[1] passed, locked too; "idle-presuspend": 5 s before idle_times[2]; "idle-suspend":
 * idle_times[2] passed, suspended too; "active": activity after idle; "sleep", "wakeup".
 */
internal val confIdleCallback = configuredValue<(String) -> Unit>("energy.idle_callback") { }
internal val confOnStartup = configuredValue<() -> Unit>("on_startup") { }
internal val confOnReconfigure = configuredValue<() -> Unit>("on_reconfigure") { }
internal val confLockOnWakeup = configuredValue("lock_on_wakeup", true)
// lock { sleepWait = 3 }: seconds sleep waits for the lock screen to show (0..30).
internal val confSleepWait = configuredValue<Number>("panels.lock.sleep_wait", 3.0)
// Frames held on longer than this (seconds) are told in the log (something forgot to let go).
internal const val FRAMES_HELD_WARN_SECONDS = 10

// (Its default does nothing: then the layout's queue sleeps while nothing is queued.)
internal val noSynchronousUpdate: () -> Unit = { }
internal val confSynchronousUpdate = configuredValue("synchronous_update", noSynchronousUpdate)
internal val confEnableCGestures = configuredValue("gestures.c.enabled", true)
internal val confEnableDBusGestures = configuredValue("gestures.dbus.enabled", true)
// (Off unless asked for: any program of the user's could unlock over the session bus without the password.)
internal val confEnableUnlockCommand = configuredValue("enable_unlock_command", false)
internal val confGestureBindingSwipeToZoom = configuredValue<List<String?>>("gesture_bindings.swipe_to_zoom", listOf(null, "swipe-4"))
internal val confGestureBindingSwipe = configuredValue<List<String?>>("gesture_bindings.swipe", listOf(null, "swipe-3"))
// A window made wider or taller by keys pushes its neighbours aside (false, as newm: it stacks on them).
internal val confResizePushes = configuredValue("view.resize_pushes", false)
// overview { input = false: windows take no clicks there; choose = true: a click chooses one (and leaves) }
internal val confOverviewInput = configuredValue("overview.input", false)
internal val confOverviewChoose = configuredValue("overview.choose", true)
internal val confOverviewFollow = configuredValue("overview.follow_pointer", true)
// overview { drag }: a window pressed on in the overview and dragged moves (onto another monitor's overview too), no Super needed.
internal val confOverviewDrag = configuredValue("overview.drag", true)
// overview { dragThreshold }: how far (desktop units) the pointer goes with the button held before it is a drag, not a click.
internal val confOverviewDragThreshold = configuredValue("overview.drag_threshold", 8.0)
internal val confGestureBindingMoveResize = configuredValue<List<String?>>("gesture_bindings.move_resize", listOf("L", "move-1", "swipe-2"))
internal val confGestureBindingLauncher = configuredValue<List<String?>>("gesture_bindings.launcher", listOf(null, "swipe-5"))
// gestures { on("swipe-4", "down") { } }: kind, direction, modifier, description, action.
internal val confGestureOn = configuredValue("gestures.on", emptyList<Map<String, Any?>>())

// A locker program started is given this long to lock before it is started again (milliseconds).
internal const val LOCK_PROGRAM_PATIENCE_MS = 10_000L

internal fun Double.toMillis(): Int = (this * 1000).toLong().toInt()

// Commands whose launcher or popup would show over the lock screen (refused while locked).
internal val SHOWN_ABOVE_THE_LOCK = setOf("open-launcher", "bar")
