package newm

import dev.caulis.render.gles.GlesRenderer
import org.junit.jupiter.api.Assumptions

/**
 * Skips the calling test (a JUnit assumption) unless this machine has a GPU Caulis can draw on;
 * the reason shows in the test report. Every test running a compositor calls this first.
 *
 * The check really makes a renderer, the way Caulis does, once per test run: a /dev/dri directory
 * alone says little (GitHub's runners have one, with only a virtual display card, and their
 * compositors then never start: every test timed out). Where a renderer can be made the tests
 * run, and a later failure is a real one. (The same as Caulis' own, which is a test fixture of
 * caulis-render and not published.)
 */
internal fun assumeGpu() {
    GpuCheck.problem?.let { Assumptions.abort<Unit>("no usable GPU: $it") }
}

private object GpuCheck {
    /** Why no renderer could be made, or null if one could. */
    val problem: String? = try {
        GlesRenderer.create().use { renderer ->
            // (Windows share GPU buffers with clients: that needs the driver's render node.)
            checkNotNull(renderer.renderNode) { "the GPU driver (${renderer.description}) has no render node" }
            println("GPU tests run on: ${renderer.description}")
        }
        null
    } catch (e: Throwable) {
        // (Throwable: a missing C library shows up as a linkage error.)
        val reason = "${e.javaClass.simpleName}: ${e.message}"
        println("GPU tests are skipped, no usable GPU: $reason")
        reason
    }
}
