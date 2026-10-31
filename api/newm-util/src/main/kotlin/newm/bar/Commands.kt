package newm.bar

import dev.caulis.log.Logger
import java.util.concurrent.TimeUnit

// Running a command for its output, with a time limit.

private val log = Logger("bar")

/**
 * [command]'s output, run by sh (a pipe and the like work); null when it failed or did not end
 * within [seconds] (then it is stopped, with what it started). Not on the compositor's thread: it waits.
 */
fun commandOutput(command: String, seconds: Long = 5, needSuccess: Boolean = true): String? = try {
    val p = dev.caulis.ffi.Processes.start(ProcessBuilder("sh", "-c", command).redirectErrorStream(true))
    p.outputStream.close()
    val out = outputOf(p, seconds)
    if (out == null) {
        p.descendants().forEach { it.destroyForcibly() }
        p.destroyForcibly()
        log.warn("\"$command\" took longer than $seconds s and was stopped")
        null
    } else if (needSuccess && p.exitValue() != 0) {
        log.trace { "\"$command\" ended with ${p.exitValue()}" }
        null
    } else out
} catch (e: Exception) {
    log.trace { "\"$command\" cannot run: $e" }
    null
}

// The most of a command's output read (bytes); the rest is not.
const val MAX_OUTPUT = 1_000_000

/**
 * What [p] writes until it ends (null: it did not within [seconds]). Read as it comes, never
 * waiting on the pipe itself: a program it started in the background ("cmd &") may keep the
 * pipe open long after, and a thread waiting there would wait for ever (one more each time).
 */
fun outputOf(p: Process, seconds: Long): String? {
    val input = p.inputStream
    val out = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(seconds)
    try {
        while (true) {
            val ready = input.available()
            if (ready > 0) {
                val n = input.read(buffer, 0, minOf(ready, buffer.size))
                if (n < 0) break
                if (out.size() < MAX_OUTPUT) out.write(buffer, 0, minOf(n, MAX_OUTPUT - out.size()))
                continue
            }
            // (Ended, and all it wrote before it ended read.)
            if (!p.isAlive && input.available() == 0) break
            if (System.nanoTime() > deadline) return null
            Thread.sleep(10)
        }
    } finally {
        runCatching { input.close() }
    }
    return out.toString(Charsets.UTF_8)
}
