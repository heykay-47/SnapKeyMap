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
private const val PROBE_TAG = "SnapKeyMap"
private const val PROBE = "log access probe"

/** The log tags the learned key's lines use, or empty to read every line. */
internal fun logTags(signature: KeySignature?, logKeyCode: String?): List<String> {
    if (signature == null || !signature.isUsable) return emptyList()
    val tags = listOfNotNull(signature.tag, KEY_CODE_TAG.takeIf { signature.hasExplicitKeyEdges && logKeyCode != null })
    return if (tags.all(LOGCAT_TAG::matches)) tags else emptyList()
}

/**
 * The tags the log reader needs: null while precise input covers the Snap Key, every line (empty)
 * during Teaching, and otherwise the learned key's tags.
 */
internal fun logcatTags(precise: Boolean, teaching: Boolean, config: Config): List<String>? = when {
    teaching -> emptyList()
    precise -> null
    else -> logTags(config.logSignature, config.logKeyCode)
}

/** The shell's logcat: only lines from [sinceMs] on, filtered to [tags] when they are all safe to pass. */
internal fun logcatCommand(tags: List<String>, sinceMs: Long): List<String> {
    val since = "${sinceMs / 1000}.${(sinceMs % 1000).toString().padStart(3, '0')}"
    val filter = if (tags.isNotEmpty() && tags.all(LOGCAT_TAG::matches)) tags.map { "$it:V" } + "*:S" else emptyList()
    return listOf("logcat", "-v", "threadtime,uid", "-T", since) + filter
}

internal data class LogLine(
    val timestamp: String, val uid: String, val pid: Int, val tid: String, val tag: String, val message: String,
)

/**
 * Decides which lines of one logcat stream reach detection. A stream started with `-T 1` first replays
 * a line from before it started: that line proves access but is never delivered.
 */
internal class LogStreamLines(private val myPid: Int, replaysLastLine: Boolean, private val tags: () -> List<String>) {
    private var replay = replaysLastLine
    /** Set by the first line from another process, which proves full access. */
    var foreignSeen = false
        private set
    var ownProbes = 0
        private set

    fun read(raw: String): LogLine? {
        // Once access is proven, only lines that can mention a learned tag are worth the regex.
        val tags = tags()
        if (foreignSeen && tags.isNotEmpty() && tags.none { raw.contains(it) }) return null
        val match = LINE.matchEntire(raw) ?: return null
        val pid = match.groupValues[3].toIntOrNull() ?: return null
        val line = LogLine(match.groupValues[1], match.groupValues[2], pid, match.groupValues[4], match.groupValues[5], match.groupValues[6])
        val replayed = replay
        replay = false
        if (pid == myPid) {
            if (line.tag == PROBE_TAG && line.message == PROBE) ownProbes++
            return null
        }
        foreignSeen = true
        return line.takeUnless { replayed }
    }

    private companion object {
        // threadtime,uid format: "10-18 04:27:44.123  1000  1234  5678 D Tag     : message"
        val LINE = Regex("""^(\d\d-\d\d\s+[\d:.]+)\s+(\S+)\s+(\d+)\s+(\d+)\s+[VDIWEFA]\s+(.*?)\s*: (.*)$""")
    }
}

/**
 * Streams `logcat` in a background thread.
 *
 * Local readers need foreground consent, so a local stream is never restarted to change its tags:
 * it reads every line and skips the rest in process. Shizuku readers run as shell, always have
 * full access, and let logcat filter by tag.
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
    @Volatile private var tags: List<String> = emptyList()
    // Finish tearing down the old process before starting its replacement.
    private val worker = Executors.newSingleThreadExecutor { task ->
        Thread(task, "snapkey-logcat").apply { isDaemon = true }
    }

    val running: Boolean get() = session?.active == true

    fun needsForegroundConsent(): Boolean = tryLocal || !canUseShizuku()

    /** Reads lines with [tags] (empty for every line). Only a Shizuku stream restarts when they change. */
    @Synchronized
    fun start(tags: List<String>, preferShizuku: Boolean = false) {
        this.tags = tags
        val current = session
        if (current?.active == true && current.shellTags.let { it == null || it == tags }) return
        current?.close()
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
        /** The tags the shell's logcat filters by; null for a local stream. */
        @Volatile var shellTags: List<String>? = null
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

        private fun open(source: LogSource): InputStream? {
            if (source == LogSource.SHIZUKU) {
                val stream = ShizukuLogStream(context)
                shell = stream
                // Captured under the reader's lock, so start() sees which tags this stream filters by.
                val filter = synchronized(this@LogReader) { tags.also { shellTags = it } }
                // Starting now never replays a press from before this session.
                return if (active) stream.open(filter, System.currentTimeMillis()) else null
            }
            val proc = ProcessBuilder("logcat", "-v", "threadtime,uid", "-T", "1")
                .redirectErrorStream(true).start()
            process = proc
            return if (active) proc.inputStream else null
        }

        fun run() {
            if (!active) return
            report(LogAccess.WAITING)
            val source = if (!tryLocal && canUseShizuku()) LogSource.SHIZUKU else LogSource.LOCAL
            tryLocal = false
            dispatchAccess { if (session === this) onSource(source) }
            val lines = LogStreamLines(android.os.Process.myPid(), replaysLastLine = source == LogSource.LOCAL) { tags }
            var result = LogAccess.OFF
            try {
                val input = open(source) ?: return
                if (source == LogSource.SHIZUKU) {
                    // The shell can always read the whole log.
                    full = true
                    report(LogAccess.FULL)
                }
                startProbe()
                input.bufferedReader().use { reader ->
                    while (active) {
                        val line = lines.read(reader.readLine() ?: break)
                        if (!full && lines.foreignSeen) {
                            full = true
                            report(LogAccess.FULL)
                        }
                        if (line != null) {
                            onLine(line.timestamp, line.uid, line.tid, line.tag, line.message, current)
                        } else if (!full && lines.ownProbes >= 2) {
                            // Our own probes arrive but nothing from other apps: access was declined.
                            result = LogAccess.LIMITED
                            break
                        }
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
                Log.i(PROBE_TAG, PROBE)
                Thread.sleep(1500)
            }
        }
    }
}
