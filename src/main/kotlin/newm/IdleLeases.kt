package newm

internal class IdleLeases(private val lasting: Long = LASTING_MILLIS) {
    private val until = HashMap<String, Long>()

    fun take(lease: String, now: Long) {
        until[lease] = now + lasting
    }

    fun give(lease: String) {
        until.remove(lease)
    }

    fun held(now: Long): Boolean {
        until.values.removeIf { it <= now }
        return until.isNotEmpty()
    }

    companion object {
        const val RENEW_MILLIS = 10_000L
        const val LASTING_MILLIS = 30_000L
    }
}
