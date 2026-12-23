package com.heykay.snapkeymap

import android.content.Context
import android.util.Log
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

/**
 * Streams `logcat` in a background thread.
 *
 * Local readers need foreground consent; Shizuku readers run as shell without that prompt.
 */
class LogReader(
    private val context: Context,
    private val hasLogPermission: () -> Boolean,
    private val onLine: (generation: Int, timestamp: String, uid: String, tid: String, tag: String, message: String) -> Unit,
    private val onAccess: (LogAccess) -> Unit,
    private val onSource: (LogSource) -> Unit,
    private val dispatchAccess: (() -> Unit) -> Unit = { it() },
    private val generation: () -> Int = { 0 },
    /** Asked for each raw line once access is full; false skips the line before it is parsed. */
    private val shouldParse: (line: String) -> Boolean = { true },
    private val onStart: () -> Unit = {},
) {
    @Volatile private var session: Session? = null
    @Volatile private var tryLocal = false
    // Finish tearing down the old process before starting its replacement.
    private val worker = Executors.newSingleThreadExecutor { task ->
        Thread(task, "snapkey-logcat").apply { isDaemon = true }
    }

    fun needsForegroundConsent(): Boolean = nextSource() == LogSource.LOCAL

    private fun nextSource() = nextLogSource(hasLogPermission(), canUseShizuku(), localTurn = tryLocal)

    @Synchronized
    fun start(preferShizuku: Boolean = false) {
        if (session?.active == true) return
        if (preferShizuku) tryLocal = false
        val next = Session()
        session = next
        onStart()
        worker.execute { next.run() }
    }

    @Synchronized
    fun stop() {
        session?.close()
        session = null
    }

    private inner class Session {
        @Volatile var active = true
            private set
        @Volatile private var process: Process? = null
        @Volatile private var shell: ShizukuLogStream? = null
        @Volatile private var full = false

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

        fun run() {
            if (!active) return
            val source = nextSource()
            tryLocal = false
            if (source == null) {
                active = false
                report(LogAccess.OFF)
                return
            }
            dispatchAccess { if (session === this) onSource(source) }
            // After the source, because what the user is told to do while waiting depends on it.
            report(LogAccess.WAITING)
            val myPid = android.os.Process.myPid()
            var result = LogAccess.OFF
            try {
                val input = if (source == LogSource.SHIZUKU) {
                    val stream = ShizukuLogStream(context)
                    shell = stream
                    if (!active) return
                    stream.open()
                } else {
                    val proc = ProcessBuilder("logcat", "-v", "threadtime,uid", "-T", "1")
                        .redirectErrorStream(true).start()
                    process = proc
                    if (!active) return
                    proc.inputStream
                }
                startProbe()
                input.bufferedReader().use { reader ->
                    result = readLogSession(
                        nextLine = { if (active) reader.readLine() else null },
                        ownPid = myPid,
                        canBeDeclined = source == LogSource.LOCAL,
                        shouldParse = shouldParse,
                        onFull = {
                            full = true
                            report(LogAccess.FULL)
                        },
                    ) { line ->
                        // Read the generation before checking active. A line from a session stopped after
                        // this check then carries the old generation, and the receiver drops it.
                        val current = generation()
                        if (active) onLine(current, line.timestamp, line.uid, line.tid, line.tag, line.message)
                    }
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
}

private const val TAG = "SnapKeyMap"
private const val PROBE = "log access probe"

/**
 * Passes on what other processes log until the lines end. Returns the access the session ended with.
 *
 * `logcat -T 1` first prints the newest line from before the session. That line can be an old Snap Key press, so it
 * only proves access. Its place marks it as old, not its timestamp, because the phone's clock can change.
 */
internal fun readLogSession(
    nextLine: () -> String?,
    ownPid: Int,
    canBeDeclined: Boolean,
    shouldParse: (line: String) -> Boolean,
    onFull: () -> Unit,
    onLine: (LogLine) -> Unit,
): LogAccess {
    var full = false
    var ownProbes = 0
    var beforeSession = true
    while (true) {
        val line = nextLine() ?: return LogAccess.OFF
        if (full && !shouldParse(line)) continue
        val parsed = parseLogLine(line) ?: continue
        val old = beforeSession
        beforeSession = false
        if (parsed.pid != ownPid) {
            if (!full) {
                full = true
                onFull()
            }
            if (!old) onLine(parsed)
        } else if (canBeDeclined && !full && parsed.tag == TAG && parsed.message == PROBE && ++ownProbes >= 2) {
            // Our own probes arrive but nothing from other apps: access was declined.
            return LogAccess.LIMITED
        }
    }
}

internal class LogLine(
    val timestamp: String, val uid: String, val pid: Int, val tid: String, val tag: String, val message: String,
)

// threadtime,uid format: "10-18 04:27:44.123  1000  1234  5678 D Tag     : message"
private val LINE = Regex("""^(\d\d-\d\d\s+[\d:.]+)\s+(\S+)\s+(\d+)\s+(\d+)\s+[VDIWEFA]\s+(.*?)\s*: (.*)$""")

internal fun parseLogLine(line: String): LogLine? {
    val (timestamp, uid, pid, tid, tag, message) = LINE.matchEntire(line)?.destructured ?: return null
    return LogLine(timestamp, uid, pid.toIntOrNull() ?: return null, tid, tag, message)
}
