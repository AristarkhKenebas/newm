package newm

// Layout's part: keys, pointer and scrolling, passed on to overlays and gestures.

import dev.caulis.log.Logger
import dev.caulis.wm.Caulis
import dev.caulis.wm.KeyInput

private val log = Logger("layout")

/** True if the modifier of a binding's letter is held ("L", "A", "C", "S"; null: none needed). */
fun Layout.hasModifier(letter: String?): Boolean = when (letter) {
    null -> true
    "L" -> modifiers and Mod.LOGO != 0
    "A" -> modifiers and Mod.ALT != 0
    "C" -> modifiers and Mod.CTRL != 0
    "S" -> modifiers and Mod.SHIFT != 0
    else -> false
}

// pywm's on_modifiers and on_key, from Caulis's raw keys.
internal fun Layout.onKeyInput(key: KeyInput): Boolean {
    modifiers = key.modifiers
    mouse.watch?.let { w -> if (!isLocked() && !key.isModifier) w.key(key.evdevCode, key.pressed) }
    if (key.isModifier && key.modifiers != key.modifiersBefore) onModifiers(key.modifiers, key.modifiersBefore)
    // (Single letters as pywm gives them: without Shift's capital.)
    fun pywm(keysym: String) = if (keysym.length == 1) keysym.lowercase() else keysym
    // keyboard { shortcutsOnLatinLayout } (default true): "d" for the key of "в" on the Russian
    // layout, as the first Latin layout has it; false: the layout in use's own (pywm's way).
    val own = pywm(key.layoutKeysym)
    val keysym = if (caulis.bindingsUseFirstLatinLayout) pywm(key.keysym) else own
    return onKey(key.timeMillis, key.evdevCode, key.pressed, keysym, own)
}

fun Layout.onKey(timeMillis: Int, keycode: Int, pressed: Boolean, keysyms: String, layoutKeysyms: String = keysyms): Boolean {
    mouse.radial?.takeIf { it.isOpen }?.let { if (it.onKey(pressed, keysyms)) return true }
    // These are processed via onModifiers.
    if (keysyms in listOf("Super_L", "Super_R", "Alt_L", "Alt_R", "Logo_L", "Logo_R")) return false
    // The keys' help open: typing goes to its search (it has the keyboard), a laptop's keys
    // still work; another key with Super finds its line and does nothing else (keysHelp { pressToFind };
    // false: closes it. Its own, Super+/, closes it either way).
    if (keyHelpShown && !keysyms.startsWith("XF86")) {
        val logo = modifiers and Mod.LOGO != 0
        if (!logo) return false
        if (keysyms != "slash") {
            if (pressed) {
                if (confKeyHelpPressToFind()) keyHelpComboOf(keysyms, modifiers)?.let { keyHelpPressed = it } else keyHelpShown = false
            }
            return true
        }
    }
    overlay?.takeIf { it.ready }?.let { o ->
        log.trace { "...passing to overlay $o" }
        if (o.onKey(timeMillis, keycode, pressed, keysyms)) return true
    }
    return keyProcessor.onKey(pressed, keysyms, modifiers, isLocked(), layoutKeysyms)
}

fun Layout.onModifiers(modifiers: Int, lastModifiers: Int): Boolean {
    focusHistory.modifiers(modifiers)
    if (Mod.pressed(modifiers, lastModifiers) != 0) {
        // A move gesture started before the modifier is allowed to start again (with it).
        log.trace { "Resetting gesture" }
        resetGesture()
    }
    if (isLocked()) return false
    // (Super held to find a key in the help, and let go: no "Super alone" behind it.)
    if (keyHelpShown) return false
    overlay?.takeIf { it.ready }?.let { if (it.onModifiers(modifiers, lastModifiers)) return false }
    keyProcessor.onModifiers(modifiers, lastModifiers, isLocked())
    // Never taken: modifiers always reach programs.
    return false
}

fun Layout.onMotion(timeMillis: Int, dx: Double, dy: Double): Boolean {
    updateActiveWorkspace()
    if (isLocked()) return false
    if (mouse.motion(dx, dy)) return true
    // In the overview the window under the pointer is the chosen one: its border, and what
    // Super+drag moves (else it stayed the window one came from).
    if (overlay == null && confOverviewFollow() && overviewShown()) {
        // (A window whose modal dialog has the focus already: its dialog keeps it.)
        viewUnderPointer(dx, dy)?.takeIf { v ->
            !v.isFocused() && v.window.mapped && caulis.desktop.modalDialogOf(v.window)?.let { it === caulis.desktop.focusedWindow } != true
        }?.let { v ->
            log.trace { "Overview: $v under the pointer, focused" }
            v.focus()
        }
    }
    overviewPress?.let { (x0, y0) ->
        val d = caulis.desktop
        if (overlay != null || !overviewShown()) {
            overviewPress = null
        } else if (Math.hypot(d.pointerX + dx - x0, d.pointerY + dy - y0) >= confOverviewDragThreshold() && confOverviewDrag()) {
            overviewPress = null
            overviewDragging = true
            val started = try { cGestures?.startDrag(272) == true } finally { overviewDragging = false }
            if (started) log.info { "Overview: a window dragged" }
        }
    }
    for (g in gestureProviders) {
        val res = g.onMotion(timeMillis, dx, dy)
        if (res == 2) return true
        if (res == 1) break
    }
    overlay?.takeIf { it.ready }?.let { return it.onMotion(timeMillis, dx, dy) }
    return false
}

// resize { onBorder }: on screens, a press in the room right beside a window (no window
// under the pointer, within borderGrabSize of it) drags that window's border.
internal fun Layout.resizeAtBorder(button: Int): Boolean {
    if (!Screens.on() || !ScreenResize.onBorder() || button != ScreenResize.borderButton() || overviewShown()) return false
    val d = caulis.desktop
    val x = d.pointerX
    val y = d.pointerY
    if (d.windowAt(x, y) != null) return false
    val g = ScreenResize.borderGrab()
    for (v in tiles(activeWorkspace())) {
        val r = shownArea(v) ?: continue
        if (x < r.x - g || x > r.x + r.width + g || y < r.y - g || y > r.y + r.height + g) continue
        val ex = when { x < r.x -> -1; x > r.x + r.width -> 1; else -> 0 }
        val ey = when { y < r.y -> -1; y > r.y + r.height -> 1; else -> 0 }
        if (ex == 0 && ey == 0) continue
        log.info { "Border of ${v.appId} grabbed" }
        if (!v.isFocused()) v.focus()
        enterOverlay(ScreenResizeOverlay(this, v, ex, ey, button))
        return true
    }
    return false
}

/** The window drawn under the pointer now (also where windows take no clicks: the overview). */
fun Layout.viewUnderPointer(dx: Double = 0.0, dy: Double = 0.0): View? {
    val d = caulis.desktop
    // (A motion is heard before the pointer moves: [dx], [dy] say where it goes.)
    val x = d.pointerX + dx
    val y = d.pointerY + dy
    return views.values.lastOrNull { v ->
        d.drawnNow(v.window) && d.shownRect(v.window)?.let { r -> x >= r.x && x < r.right && y >= r.y && y < r.bottom } == true
    }
}

/** The active workspace is seen from afar (the overview). */
fun Layout.overviewShown(): Boolean = runCatching { state.workspaceState(activeWorkspace()).isInOverview() }.getOrDefault(false)

// In the overview a click on a window chooses it: the overview ends there (newm let it
// click inside the window, small as it is). overview { choose = false }: not.
internal fun Layout.chooseInOverview(button: Int, pressed: Boolean): Boolean {
    if (confOverviewInput() || !overviewShown() || overlay != null) return false
    if (button != 272) return true // (no other button inside the windows either)
    if (pressed) {
        // (On a window: it may become a drag of it.)
        overviewPress = caulis.desktop.takeIf { viewUnderPointer() != null }?.let { it.pointerX to it.pointerY }
        return true
    }
    overviewPress = null
    if (!confOverviewChoose()) return true
    val d = caulis.desktop
    val view = views.values.lastOrNull { v ->
        d.drawnNow(v.window) && d.shownRect(v.window)?.let { r -> d.pointerX >= r.x && d.pointerX < r.right && d.pointerY >= r.y && d.pointerY < r.bottom } == true
    } ?: return true
    log.info { "Chosen in the overview: $view" }
    animateTo({ s ->
        view.focus()
        null to s.withOverviewSet(false, activeWorkspace(), view)
    }, "overview")
    return true
}

fun Layout.onButton(timeMillis: Int, button: Int, pressed: Boolean): Boolean {
    if (mouse.button(button, pressed)) return true
    if (isLocked()) return false
    // A click while Super is held: no "Super alone" (the overview) when it is let go.
    if (pressed) keyProcessor.onOtherAction()
    // A click on the minimap: there, and nothing else gets it.
    if (!pressed && button == minimapButton) {
        minimapButton = null
        return true
    }
    if (pressed && button == 272 && overlay == null && minimap.click(caulis.desktop.pointerX, caulis.desktop.pointerY)) {
        minimapButton = button
        return true
    }
    for (g in gestureProviders) {
        val res = g.onButton(timeMillis, button, pressed)
        if (res == 2) return true
        if (res == 1) break
    }
    if (overlay == null && chooseInOverview(button, pressed)) return true
    if (overlay == null && pressed && resizeAtBorder(button)) return true
    overlay?.takeIf { it.ready }?.let { return it.onButton(timeMillis, button, pressed) }
    return false
}

fun Layout.onAxis(timeMillis: Int, vertical: Boolean, delta: Double): Boolean {
    if (isLocked()) return false
    for (g in gestureProviders) {
        val res = g.onAxis(timeMillis, vertical, delta)
        if (res == 2) return true
        if (res == 1) break
    }
    overlay?.takeIf { it.ready }?.let { return it.onAxis(timeMillis, vertical, delta, 0.0) }
    return false
}
