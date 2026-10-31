package newm

import dev.caulis.log.Logger
import java.lang.foreign.Arena
import java.lang.foreign.FunctionDescriptor
import java.lang.foreign.Linker
import java.lang.foreign.MemorySegment
import java.lang.foreign.SymbolLookup
import java.lang.foreign.ValueLayout
import java.lang.invoke.MethodHandles
import java.lang.invoke.MethodType
import java.nio.file.Files
import java.nio.file.Path
import newm.bar.verbatim

// What newm asks of the system to check a password: PAM itself, and who the users are.

private val log = Logger("auth")

/** The user of a uid as the system knows them (NSS: /etc/passwd, systemd-homed, LDAP, SSSD — through libc). */
internal object Users {
    /** The login name of [uid] (getpwuid_r), or null if the system does not know it. */
    fun nameOf(uid: Int): String? = try {
        val linker = Linker.nativeLinker()
        val getpwuid = linker.downcallHandle(
            linker.defaultLookup().find("getpwuid_r").get(),
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_LONG, ValueLayout.ADDRESS),
        )
        Arena.ofConfined().use { arena ->
            // struct passwd (pw_name first), a buffer for its strings, and where the result is told.
            val pwd = arena.allocate(64)
            val buffer = arena.allocate(16_384)
            val result = arena.allocate(ValueLayout.ADDRESS)
            val rc = getpwuid.invokeExact(uid, pwd, buffer, 16_384L, result) as Int
            if (rc != 0 || result.get(ValueLayout.ADDRESS, 0).address() == 0L) null
            else pwd.get(ValueLayout.ADDRESS, 0).reinterpret(4096).getString(0)
        }
    } catch (e: Throwable) {
        log.warn("getpwuid_r failed: $e")
        null
    }

    /** True when newm runs as greetd's greeter (see [greeterMode]). */
    fun isGreeter(): Boolean = greeterMode(current(currentUid()), confGreeterUser(), System.getenv("GREETD_SOCK"))

    /**
     * newm is greetd's greeter when greetd gave it its socket (GREETD_SOCK: greetd sets it for its
     * greeter only, never for the sessions it starts), or when its [user] is [greeterUser] (the
     * greeter_user setting; distributions name that user differently: Void's is _greeter).
     */
    internal fun greeterMode(user: String?, greeterUser: String, greetdSock: String?): Boolean =
        !greetdSock.isNullOrBlank() || (user != null && user == greeterUser)

    /** This process's user id. */
    fun currentUid(): Int = Files.getAttribute(Path.of("/proc/self"), "unix:uid") as Int

    /** The login name of this process's user: libc, else what Java and the session say. */
    fun current(uid: Int): String? = nameOf(uid)
        ?: System.getProperty("user.name")?.takeIf { it.isNotBlank() && it != "?" }
        ?: System.getenv("USER")?.takeIf { it.isNotBlank() }

    /**
     * Who can log in (the greeter's list): `getent passwd` — every user NSS lists, not only
     * /etc/passwd's — less those with no login shell. (name, login shell) It may take long (an
     * LDAP or SSSD server far away or not there): ended after [timeoutSeconds], /etc/passwd then.
     * Never on the compositor's thread.
     */
    fun loginUsers(timeoutSeconds: Long = 5): List<Pair<String, String>> {
        val lines = try {
            val p = dev.caulis.ffi.Processes.start(ProcessBuilder("getent", "passwd").redirectError(ProcessBuilder.Redirect.DISCARD))
            // (Read on a thread of its own: a reading that never ends is cut by ending getent.)
            val read = java.util.concurrent.CompletableFuture.supplyAsync { p.inputStream.bufferedReader().readLines() }
            if (!p.waitFor(timeoutSeconds, java.util.concurrent.TimeUnit.SECONDS)) {
                p.descendants().forEach { it.destroyForcibly() }
                p.destroyForcibly()
                log.warn("getent passwd took more than $timeoutSeconds s: the users of /etc/passwd only")
                null
            } else read.get(timeoutSeconds, java.util.concurrent.TimeUnit.SECONDS).takeIf { p.exitValue() == 0 }
        } catch (e: Exception) {
            log.error("getent passwd failed: the users of /etc/passwd only ($e)")
            null
        } ?: runCatching { Files.readAllLines(Path.of("/etc/passwd")) }.getOrDefault(emptyList())
        return passwdUsers(lines)
    }

    /** (name, login shell) of passwd lines. */
    internal fun passwdUsers(lines: List<String>): List<Pair<String, String>> = lines.mapNotNull { line ->
        val u = line.split(":")
        if (u.size < 7) null else u[0] to u[6]
    }
}

/** Linux-PAM through the JVM's foreign function interface (python-pam's authenticate). */
internal object Pam {
    private const val PAM_SUCCESS = 0
    private const val PAM_BUF_ERR = 5
    private const val PAM_AUTH_ERR = 7
    private const val PAM_PROMPT_ECHO_OFF = 1
    private const val PAM_PROMPT_ECHO_ON = 2
    private const val PAM_ERROR_MSG = 3
    private const val PAM_TEXT_INFO = 4
    private const val PAM_REINITIALIZE_CRED = 0x0008

    private val linker = Linker.nativeLinker()
    private val pam = SymbolLookup.libraryLookup("libpam.so.0", Arena.global())
    private val libc = linker.defaultLookup()
    private val ADDRESS = ValueLayout.ADDRESS
    private val INT = ValueLayout.JAVA_INT

    private val pamStart = linker.downcallHandle(pam.find("pam_start").get(), FunctionDescriptor.of(INT, ADDRESS, ADDRESS, ADDRESS, ADDRESS))
    private val pamAuthenticate = linker.downcallHandle(pam.find("pam_authenticate").get(), FunctionDescriptor.of(INT, ADDRESS, INT))
    private val pamSetcred = linker.downcallHandle(pam.find("pam_setcred").get(), FunctionDescriptor.of(INT, ADDRESS, INT))
    private val pamEnd = linker.downcallHandle(pam.find("pam_end").get(), FunctionDescriptor.of(INT, ADDRESS, INT))
    private val pamStrerror = linker.downcallHandle(pam.find("pam_strerror").get(), FunctionDescriptor.of(ADDRESS, ADDRESS, INT))
    private val calloc = linker.downcallHandle(libc.find("calloc").get(), FunctionDescriptor.of(ADDRESS, ValueLayout.JAVA_LONG, ValueLayout.JAVA_LONG))
    private val strdup = linker.downcallHandle(libc.find("strdup").get(), FunctionDescriptor.of(ADDRESS, ADDRESS))

    // The password of the authentication running on this thread (the conversation reads it),
    // and what PAM said meanwhile ("The account is locked": shown on the lock screen).
    private val password = ThreadLocal<String>()
    private val said = ThreadLocal<MutableList<String>>()

    private val conversation: MemorySegment = linker.upcallStub(
        MethodHandles.lookup().findStatic(
            Pam::class.java, "converse",
            MethodType.methodType(Int::class.javaPrimitiveType, Int::class.javaPrimitiveType, MemorySegment::class.java, MemorySegment::class.java, MemorySegment::class.java),
        ),
        FunctionDescriptor.of(INT, INT, ADDRESS, ADDRESS, ADDRESS),
        Arena.global(),
    )

    // PAM asks: each prompt for a secret or a text gets the password (PAM frees what it is given);
    // its messages and notes are kept to be shown (a few, not long).
    @JvmStatic
    fun converse(count: Int, messages: MemorySegment, responsesOut: MemorySegment, @Suppress("UNUSED_PARAMETER") data: MemorySegment): Int {
        if (count <= 0 || count > 32) return PAM_BUF_ERR
        val responses = (calloc.invokeExact(count.toLong(), 16L) as MemorySegment).reinterpret(16L * count)
        if (responses.address() == 0L) return PAM_BUF_ERR
        val list = messages.reinterpret(8L * count)
        Arena.ofConfined().use { arena ->
            for (n in 0 until count) {
                val message = list.getAtIndex(ADDRESS, n.toLong()).reinterpret(16)
                val style = message.get(INT, 0)
                if (style == PAM_PROMPT_ECHO_OFF || style == PAM_PROMPT_ECHO_ON) {
                    val copy = strdup.invokeExact(arena.allocateFrom(password.get() ?: "")) as MemorySegment
                    responses.set(ADDRESS, 16L * n, copy)
                } else if (style == PAM_ERROR_MSG || style == PAM_TEXT_INFO) {
                    val text = message.get(ADDRESS, 8).takeIf { it.address() != 0L }?.reinterpret(1024)?.let { runCatching { it.getString(0) }.getOrNull() }
                    if (!text.isNullOrBlank()) said.get()?.takeIf { it.size < 4 }?.add(text.take(200))
                }
            }
        }
        responsesOut.reinterpret(8).set(ADDRESS, 0, responses)
        return PAM_SUCCESS
    }

    private fun describe(handle: MemorySegment, rc: Int): String =
        runCatching { (pamStrerror.invokeExact(handle, rc) as MemorySegment).reinterpret(256).getString(0) }.getOrDefault("PAM error $rc")

    /**
     * Checks [password] for [user] with PAM's [service]: right, or not and why (a wrong
     * password: no words, the lock screen says its own; anything else: PAM's words).
     */
    fun authenticate(service: String, user: String, password: String): AuthOutcome = try {
        this.password.set(password)
        val messages = ArrayList<String>()
        said.set(messages)
        Arena.ofConfined().use { arena ->
            val conv = arena.allocate(16)
            conv.set(ADDRESS, 0, conversation)
            conv.set(ADDRESS, 8, MemorySegment.NULL)
            val handleOut = arena.allocate(ADDRESS)
            var rc = pamStart.invokeExact(arena.allocateFrom(service), arena.allocateFrom(user), conv, handleOut) as Int
            if (rc != PAM_SUCCESS) {
                log.error("pam_start($service) failed: $rc")
                return AuthOutcome(false, "PAM cannot start (service ${verbatim(service)}, error ${verbatim("$rc")}). See newm's log.")
            }
            val handle = handleOut.get(ADDRESS, 0)
            rc = pamAuthenticate.invokeExact(handle, 0) as Int
            if (rc == PAM_SUCCESS) pamSetcred.invokeExact(handle, PAM_REINITIALIZE_CRED) as Int
            val why = if (rc == PAM_SUCCESS || rc == PAM_AUTH_ERR) null else describe(handle, rc)
            pamEnd.invokeExact(handle, rc) as Int
            if (why != null) log.warn("PAM: $why ($rc)")
            // (PAM's own words: shown as they are, never taken for newm's to translate.)
            val shown = (messages + listOfNotNull(why)).joinToString("\n") { verbatim(it) }.ifEmpty { null }
            AuthOutcome(rc == PAM_SUCCESS, shown)
        }
    } catch (e: Throwable) {
        log.error("PAM failed", e)
        AuthOutcome(false, "The password cannot be checked (PAM failed). See newm's log.")
    } finally {
        this.password.remove()
        said.remove()
    }
}
