package com.heykay.snapkeymap

import android.content.Context
import android.util.Log
import java.io.InputStream
import java.util.concurrent.Executors
import kotlin.concurrent.thread

enum class LogAccess {
    /** Not reading the log. */
    OFF,
    /** Started; Android is showing (or about to show) its "Allow access to all device logs?" pop-up. */
    WAITING,
    /** Android only lets us see our own log lines: the pop-up was declined. */
    LIMITED,
    /** We can see the whole system log, so Snap Key presses can be detected. */
    FULL,
}

enum class LogSource { LOCAL, SHIZUKU }

/** The Find X9 logs the key code of each key in this tag; [loggedKeyCode] reads it. */
private const val KEY_CODE_TAG = "KEYLOG_PhoneWindowManagerExtImpl"
// Never a logcat option, a filter separator or a wildcard.
private val LOGCAT_TAG = Regex("""[^\s,:*-][^\s,:*]*""")
private val LOGCAT_FILTER = Regex("""${LOGCAT_TAG.pattern}:V|\*:S""")

/** Logcat filterspecs for the tags the learned key's log line needs, or empty to read every line. */
internal fun logcatFilterSpecs(signature: KeySignature?, logKeyCode: String?): List<String> {
    if (signature == null || !signature.isUsable) return emptyList()
    val tags = listOfNotNull(signature.tag, KEY_CODE_TAG.takeIf { signature.hasExplicitKeyEdges && logKeyCode != null })
    if (!tags.all(LOGCAT_TAG::matches)) return emptyList()
    return tags.map { "$it:V" } + "*:S"
}

/**
 * What the log reader streams: null while precise input covers the Snap Key, every line (empty)
 * during Teaching, and otherwise only the learned key's tags.
 */
internal fun logcatFilter(precise: Boolean, teaching: Boolean, config: Config): List<String>? = when {
    teaching -> emptyList()
    precise -> null
    else -> logcatFilterSpecs(config.logSignature, config.logKeyCode)
}

/** A filtered stream starts at [sinceMs]; an unfiltered one replays only the last line. */
internal fun logcatCommand(filter: List<String>, sinceMs: Long): List<String> {
    val base = listOf("logcat", "-v", "threadtime,uid", "-T")
    if (filter.isEmpty() || !filter.all(LOGCAT_FILTER::matches)) return base + "1"
    return base + "${sinceMs / 1000}.${(sinceMs % 1000).toString().padStart(3, '0')}" + filter
}

/**
 * Streams `logcat` in a background thread.
 *
 * Local readers need foreground consent; Shizuku readers run as shell without that prompt.
 * Only lines from other processes prove full access, so a filtered session reads every line
 * until the first one arrives, then restarts with its filter from that moment.
 */
class LogReader(
    private val context: Context,
    /** Runs on the logcat thread. [current] turns false once this session stops; check it on the main thread. */
    private val onLine: (timestamp: String, uid: String, tid: String, tag: String, message: String, current: () -> Boolean) -> Unit,
    private val onAccess: (LogAccess) -> Unit,
    private val onSource: (LogSource) -> Unit,
    private val dispatchAccess: (() -> Unit) -> Unit = { it() },
    private val onStart: () -> Unit = {},
) {
    @Volatile private var session: Session? = null
    @Volatile private var tryLocal = false
    // Finish tearing down the old process before starting its replacement.
    private val worker = Executors.newSingleThreadExecutor { task ->
        Thread(task, "snapkey-logcat").apply { isDaemon = true }
    }

    /** The running session's filter, or null when none runs. */
    val filter: List<String>? get() = session?.takeIf { it.active }?.filter

    fun needsForegroundConsent(): Boolean = tryLocal || !canUseShizuku()

    /** Starts a session with [filter], replacing a running one that uses another filter. */
    @Synchronized
    fun start(filter: List<String>, preferShizuku: Boolean = false) {
        val current = session
        if (current?.active == true && current.filter == filter) return
        current?.close()
        if (preferShizuku) tryLocal = false
        val next = Session(filter)
        session = next
        onStart()
        worker.execute { next.run() }
    }

    @Synchronized
    fun stop() {
        session?.close()
        session = null
    }

    private inner class Session(val filter: List<String>) {
        @Volatile var active = true
            private set
        @Volatile private var process: Process? = null
        @Volatile private var shell: ShizukuLogStream? = null
        @Volatile private var full = false
        private val current = { session === this && active }

        fun close() {
            active = false
            process?.destroy()
            shell?.close()
        }

        private fun report(access: LogAccess) {
            dispatchAccess {
                if (session === this) onAccess(access)
            }
        }

        private fun open(source: LogSource, filter: List<String>, sinceMs: Long): InputStream? {
            if (source == LogSource.SHIZUKU) {
                val stream = shell ?: ShizukuLogStream(context).also { shell = it }
                return if (active) stream.open(filter, sinceMs) else null
            }
            process?.run {
                destroy()
                waitFor()
            }
            val proc = ProcessBuilder(logcatCommand(filter, sinceMs)).redirectErrorStream(true).start()
            process = proc
            return if (active) proc.inputStream else null
        }

        fun run() {
            if (!active) return
            report(LogAccess.WAITING)
            val source = if (!tryLocal && canUseShizuku()) LogSource.SHIZUKU else LogSource.LOCAL
            tryLocal = false
            dispatchAccess { if (session === this) onSource(source) }
            val myPid = android.os.Process.myPid()
            var ownProbes = 0
            var result = LogAccess.OFF
            try {
                var streamFilter = emptyList<String>()
                var input = open(source, streamFilter, 0L) ?: return
                startProbe()
                while (true) {
                    var narrow = false
                    input.bufferedReader().use { reader ->
                        while (active) {
                            val line = reader.readLine() ?: break
                            val match = LINE.matchEntire(line) ?: continue
                            val timestamp = match.groupValues[1]
                            val uid = match.groupValues[2]
                            val pid = match.groupValues[3].toIntOrNull() ?: continue
                            val tid = match.groupValues[4]
                            val tag = match.groupValues[5]
                            val message = match.groupValues[6]
                            if (pid != myPid) {
                                if (!full) {
                                    full = true
                                    report(LogAccess.FULL)
                                }
                                onLine(timestamp, uid, tid, tag, message, current)
                                if (streamFilter != filter) {
                                    narrow = true
                                    break
                                }
                            } else if (source == LogSource.LOCAL && !full && tag == TAG && message == PROBE && ++ownProbes >= 2) {
                                // Our own probes arrive but nothing from other apps: access was declined.
                                result = LogAccess.LIMITED
                                break
                            }
                        }
                    }
                    if (!narrow) break
                    streamFilter = filter
                    // Starting at this moment neither replays a stale press nor repeats the line just delivered.
                    input = open(source, filter, System.currentTimeMillis()) ?: return
                }
            } catch (_: Exception) {
                // Failed binds and broken streams end the session; explicit stops suppress the report.
            } finally {
                shell?.close()
                process?.destroy()
                process?.waitFor()
                if (active && source == LogSource.SHIZUKU) tryLocal = true
                val endedOnItsOwn = active
                active = false
                if (endedOnItsOwn) report(result)
            }
        }

        /** Writes marker lines so we can tell "declined" (we see only these) from "still asking" (we see nothing). */
        private fun startProbe() = thread(isDaemon = true, name = "snapkey-logcat-probe") {
            repeat(40) {
                if (!active || full) return@thread
                Log.i(TAG, PROBE)
                Thread.sleep(1500)
            }
        }
    }

    private companion object {
        const val TAG = "SnapKeyMap"
        const val PROBE = "log access probe"

        // threadtime,uid format: "10-18 04:27:44.123  1000  1234  5678 D Tag     : message"
        val LINE = Regex("""^(\d\d-\d\d\s+[\d:.]+)\s+(\S+)\s+(\d+)\s+(\d+)\s+[VDIWEFA]\s+(.*?)\s*: (.*)$""")
    }
}
