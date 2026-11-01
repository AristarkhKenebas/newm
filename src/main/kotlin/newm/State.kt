package newm

import dev.caulis.log.Logger

// newm's state.py: the layout as values (copied, changed, compared), never as live objects.

private val log = Logger("state")

private val confTopBarVn = configuredValue<Boolean?>("panels.top_bar.visible_normal", null)
private val confTopBarVf = configuredValue<Boolean?>("panels.top_bar.visible_fullscreen", null)
private val confBottomBarVn = configuredValue<Boolean?>("panels.bottom_bar.visible_normal", null)
private val confBottomBarVf = configuredValue<Boolean?>("panels.bottom_bar.visible_fullscreen", null)
private val confBarVn = configuredValue<Boolean?>("panels.bar.visible_normal", null)
private val confBarVf = configuredValue<Boolean?>("panels.bar.visible_fullscreen", null)

internal val confNativeTopBarEnabled = configuredValue("panels.top_bar.native.enabled", false)
internal val confNativeBottomBarEnabled = configuredValue("panels.bottom_bar.native.enabled", false)

internal val confDontValidateFullscreen = configuredValue("view.sticky_fullscreen", false)

fun topBarVn(): Boolean = confTopBarVn() ?: confBarVn() ?: true
fun bottomBarVn(): Boolean = confBottomBarVn() ?: confBarVn() ?: true
fun topBarVf(): Boolean = confTopBarVf() ?: confBarVf() ?: false
fun bottomBarVf(): Boolean = confBottomBarVf() ?: confBarVf() ?: false

class LayoutState(
    private val wm: Layout,
    var launcherPerc: Double = 0.0,
    var lockPerc: Double = 0.0,
    var final: Boolean = false,
    var backgroundOpacity: Double = 0.0,
) {
    internal var workspaceStates: MutableMap<Int, WorkspaceState> = LinkedHashMap()

    // --- Register / Unregister

    fun withWorkspaces(layout: Layout): LayoutState {
        // A kept state gets the workspace made anew (its size and monitors now), never the old one.
        val walls = layout.walls.all()
        for (w in walls) {
            val old = workspaceStates[w.handle]
            workspaceStates[w.handle] = when {
                old == null -> freshWallState(w)
                old.ws !== w -> old.copy(ws = w)
                else -> old
            }
        }

        val orphans = ArrayList<Pair<Int, ViewState>>()
        val handles = walls.map { it.handle }.toSet()
        val orphanWs = workspaceStates.getValue(layout.workspaces[0].handle)
        for (k in workspaceStates.keys.toList()) {
            if (k !in handles) {
                workspaceStates.getValue(k).viewStates.forEach { (l, s) -> orphans += l to s.copy() }
                workspaceStates.remove(k)
            }
        }
        for ((k, o) in orphans) orphanWs.viewStates[k] = o

        validateStackIndices()
        return this
    }

    fun withoutViewState(view: View): LayoutState {
        for ((_, s) in workspaceStates) s.withoutViewState(view)
        return this
    }

    // --- Copy / Update

    fun copy(
        launcherPerc: Double = this.launcherPerc, lockPerc: Double = this.lockPerc,
        final: Boolean = this.final, backgroundOpacity: Double = this.backgroundOpacity,
    ): LayoutState {
        val res = LayoutState(wm, launcherPerc, lockPerc, final, backgroundOpacity)
        res.workspaceStates = workspaceStates.mapValuesTo(LinkedHashMap()) { it.value.copy() }
        return res
    }

    fun replacingWorkspaceState(workspace: Workspace, change: WorkspaceState.() -> WorkspaceState): LayoutState {
        val res = LayoutState(wm, launcherPerc, lockPerc, final, backgroundOpacity)
        res.workspaceStates = workspaceStates.mapValuesTo(LinkedHashMap()) { (h, s) -> if (h == workspace.handle) s.copy().change() else s.copy() }
        return res
    }

    fun settingWorkspaceState(workspace: Workspace, state: WorkspaceState): LayoutState {
        val res = LayoutState(wm, launcherPerc, lockPerc, final, backgroundOpacity)
        res.workspaceStates = workspaceStates.mapValuesTo(LinkedHashMap()) { (h, s) -> if (h != workspace.handle) s.copy() else state }
        return res
    }

    fun updateViewState(view: View, change: ViewState.() -> Unit) {
        val s = findViewOrNull(view)?.first
        if (s == null) log.warn("Unexpected: Unable to update view $view state") else s.change()
    }

    fun moveViewState(view: View, fromWs: Workspace, toWs: Workspace) {
        val from = workspaceStates.getValue(fromWs.handle)
        val to = workspaceStates.getValue(toWs.handle)
        val viewState = from.viewState(view)
        from.withoutViewState(view)
        to.viewStates[view.handle] = viewState
    }

    fun validateFullscreen() = workspaceStates.values.forEach { it.validateFullscreen() }

    fun validateBars() = workspaceStates.values.forEach { it.validateBars(wm, this) }

    fun validateStackIndices(movedView: View? = null) = workspaceStates.values.forEach { it.validateStackIndices(movedView) }

    fun constrain(): LayoutState {
        workspaceStates.values.forEach { it.constrain() }
        return this
    }

    fun clean(viewHandles: Collection<Int>): LayoutState {
        workspaceStates.values.forEach { it.clean(viewHandles) }
        constrain()
        validateFullscreen()
        validateStackIndices()
        validateBars()
        return this
    }

    fun constrainAndValidate(): LayoutState {
        constrain()
        validateFullscreen()
        validateStackIndices()
        validateBars()
        return this
    }

    // --- Reducers

    fun withOverviewSet(overview: Boolean, onlyWorkspace: Workspace? = null, view: View? = null): LayoutState {
        val res = copy()
        for ((h, s) in workspaceStates) {
            if (onlyWorkspace != null && h != onlyWorkspace.handle) continue
            // (Only the walls in sight; a hidden one is as it was left.)
            if (h in wm.walls.hidden) continue
            res.workspaceStates[h] = s.withOverviewSet(overview, view)
        }
        return res
    }

    fun focusingView(view: View): LayoutState {
        val res = copy()
        for ((h, s) in workspaceStates) res.workspaceStates[h] = s.focusingView(view)
        return res
    }

    fun unswallowing(view: View): LayoutState {
        val res = copy()
        for ((_, s) in res.workspaceStates) for ((_, vs) in s.viewStates) if (vs.swallowed == view.handle) vs.swallowed = null
        return res
    }

    // --- Access information

    fun workspaceState(workspace: Workspace): WorkspaceState = workspaceStates.getValue(workspace.handle)

    fun viewState(view: View): ViewState = findView(view).first

    fun findView(view: View): Triple<ViewState, WorkspaceState, Int> =
        findViewOrNull(view) ?: throw NoSuchElementException("Could not find view ${view.handle} state")

    fun findViewOrNull(view: View): Triple<ViewState, WorkspaceState, Int>? {
        for ((h, s) in workspaceStates) s.viewStateOrNull(view)?.let { return Triple(it, s, h) }
        return null
    }

    fun allInOverview(): Boolean = workspaceStates.all { (h, s) -> h in wm.walls.hidden || s.isInOverview() }

    override fun toString() = "<LayoutState launcher=$launcherPerc lock=$lockPerc final=$final background=$backgroundOpacity>"

    override fun equals(other: Any?): Boolean = other is LayoutState && launcherPerc == other.launcherPerc && lockPerc == other.lockPerc &&
        final == other.final && backgroundOpacity == other.backgroundOpacity && workspaceStates == other.workspaceStates

    override fun hashCode() = java.util.Objects.hash(launcherPerc, lockPerc, final)
}
