package com.heykay.snapkeymap

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Binder
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Parcel
import android.os.ParcelFileDescriptor
import java.io.Closeable
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.system.exitProcess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku

class ShizukuLogService : Binder() {
    private val processes = java.util.concurrent.ConcurrentHashMap<Int, Process>()

    init {
        Runtime.getRuntime().addShutdownHook(Thread { processes.values.forEach { it.destroy() } })
    }

    @Synchronized
    override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
        if (code == 16777115) {
            processes.values.forEach { it.destroy() }
            exitProcess(0)
        }
        if (code == ENABLE_SERVICE_TRANSACTION) {
            data.enforceInterface(DESCRIPTOR)
            val result = enableOurService(::runSettings)
            reply?.writeNoException()
            reply?.writeInt(result.exitCode)
            reply?.writeString(result.output)
            return true
        }
        if (code == GRANT_DND_TRANSACTION || code == SET_RINGER_TRANSACTION || code == SET_SWITCH_TRANSACTION) {
            data.enforceInterface(DESCRIPTOR)
            val command = when (code) {
                SET_RINGER_TRANSACTION -> {
                    val mode = when (data.readInt()) {
                        AudioManager.RINGER_MODE_NORMAL -> "NORMAL"
                        AudioManager.RINGER_MODE_SILENT -> "SILENT"
                        AudioManager.RINGER_MODE_VIBRATE -> "VIBRATE"
                        else -> throw IllegalArgumentException("Invalid ringer mode")
                    }
                    listOf("cmd", "audio", "set-ringer-mode", mode)
                }
                SET_SWITCH_TRANSACTION -> switchCommand(data.readInt(), data.readInt(), Build.VERSION.SDK_INT)
                else -> listOf("cmd", "notification", "allow_dnd", "com.heykay.snapkeymap")
            }
            val result = runCatching {
                val proc = ProcessBuilder(command)
                    .redirectErrorStream(true).start()
                try {
                    if (!proc.waitFor(10, TimeUnit.SECONDS)) throw IOException("Shizuku command timed out")
                    val output = proc.inputStream.bufferedReader().use { it.readText().take(16_384) }
                    ShizukuGrantResult(proc.exitValue(), output)
                } finally {
                    proc.destroy()
                }
            }.getOrElse { ShizukuGrantResult(-1, it.message ?: "Shizuku command failed") }
            reply?.writeNoException()
            reply?.writeInt(result.exitCode)
            reply?.writeString(result.output)
            return true
        }
        if (code != LOGCAT && code != INPUT) return super.onTransact(code, data, reply, flags)
        data.enforceInterface(DESCRIPTOR)
        processes.remove(code)?.destroy()
        val pipe = ParcelFileDescriptor.createPipe()
        try {
            val command = if (code == INPUT) listOf("getevent", "-lt")
                else listOf("logcat", "-v", "threadtime,uid", "-T", "1")
            val proc = ProcessBuilder(command)
                .redirectErrorStream(true).start()
            processes[code] = proc
            thread(isDaemon = true, name = "snapkey-shell-$code") {
                try {
                    ParcelFileDescriptor.AutoCloseOutputStream(pipe[1]).use { output ->
                        proc.inputStream.use { input ->
                            if (code == INPUT) copyInputKeyEvents(input, output)
                            else input.copyTo(output)
                        }
                    }
                } catch (_: IOException) {
                    // Closing the app's read end breaks the pipe and stops its shell reader too.
                } finally {
                    proc.destroy()
                    proc.waitFor()
                    processes.remove(code, proc)
                }
            }
            reply?.writeNoException()
            pipe[0].writeToParcel(reply ?: error("Missing reply"), 0)
        } catch (e: Exception) {
            processes.remove(code)?.destroy()
            pipe[1].close()
            throw e
        } finally {
            pipe[0].close()
        }
        return true
    }

    /** Keeps error text out of the value, because the caller writes that value back. */
    private fun runSettings(args: List<String>): ShizukuGrantResult {
        val proc = ProcessBuilder(listOf("settings", "--user", "current") + args).start()
        try {
            if (!proc.waitFor(10, TimeUnit.SECONDS)) throw IOException("Shizuku command timed out")
            val exitCode = proc.exitValue()
            val output = if (exitCode == 0) proc.inputStream else proc.errorStream
            return ShizukuGrantResult(exitCode, output.bufferedReader().use { it.readText() })
        } finally {
            proc.destroy()
        }
    }

    companion object {
        const val DESCRIPTOR = "com.heykay.snapkeymap.ShizukuLogService"
        const val LOGCAT = IBinder.FIRST_CALL_TRANSACTION
        const val INPUT = IBinder.FIRST_CALL_TRANSACTION + 1
        const val GRANT_DND_TRANSACTION = IBinder.FIRST_CALL_TRANSACTION + 2
        const val SET_RINGER_TRANSACTION = IBinder.FIRST_CALL_TRANSACTION + 3
        const val ENABLE_SERVICE_TRANSACTION = IBinder.FIRST_CALL_TRANSACTION + 4
        const val SET_SWITCH_TRANSACTION = IBinder.FIRST_CALL_TRANSACTION + 5
    }
}

internal fun canUseShizuku(): Boolean = runCatching {
    Shizuku.pingBinder() && !Shizuku.isPreV11() &&
        Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
}.getOrDefault(false)

/**
 * Describes a helper process that Shizuku runs. Every helper starts here. Shizuku keeps an old process until the version
 * is a different one, so the version is the time this app was installed or updated. An update then always replaces it.
 */
internal fun shizukuHelper(context: Context, helper: Class<out Binder>, name: String): Shizuku.UserServiceArgs {
    val updatedAtMs = context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime
    return Shizuku.UserServiceArgs(ComponentName(context, helper))
        .tag(name)
        .processNameSuffix(name)
        .version((updatedAtMs / 1000).toInt())
        .daemon(false)
}

internal data class ShizukuGrantResult(val exitCode: Int, val output: String)

internal suspend fun grantDndAccessWithShizuku(context: Context): ShizukuGrantResult =
    ShizukuCommands.run(context, ShizukuLogService.GRANT_DND_TRANSACTION)

// A press waits this long for a stuck user service before the AudioManager fallback.
internal suspend fun setRingerWithShizuku(context: Context, mode: Int): ShizukuGrantResult =
    ShizukuCommands.run(context, ShizukuLogService.SET_RINGER_TRANSACTION, mode, connectTimeoutMs = 5_000)

/** Sends only which switch and which way. The Shizuku process picks the command. */
internal suspend fun setSwitchWithShizuku(context: Context, switch: PhoneSwitch, on: Boolean): ShizukuGrantResult =
    ShizukuCommands.run(
        context, ShizukuLogService.SET_SWITCH_TRANSACTION, switch.ordinal, if (on) 1 else 0, connectTimeoutMs = 5_000,
    )

internal suspend fun enableServiceWithShizuku(context: Context): ShizukuGrantResult =
    ShizukuCommands.run(context, ShizukuLogService.ENABLE_SERVICE_TRANSACTION, connectTimeoutMs = 5_000)

/**
 * Waits for [connected] and calls [bind] first if it has no answer yet. A timeout keeps the connection, so the next
 * command can still use a slow start. That command binds again, because Shizuku doesn't tell the app when its server
 * stops or gives up before the helper process connects. Shizuku ignores a second bind while the first is starting.
 */
internal suspend fun <T : Any> awaitOrBind(
    connected: Deferred<T>,
    timeoutMs: Long,
    bind: () -> Unit,
    disconnect: () -> Unit,
): T {
    if (!connected.isCompleted) {
        try {
            bind()
        } catch (e: Exception) {
            disconnect()
            throw e
        }
    }
    return withTimeoutOrNull(timeoutMs) { connected.await() } ?: throw IOException("Shizuku connection timed out")
}

private object ShizukuCommands {
    private val main = Handler(Looper.getMainLooper())
    private val mutex = Mutex()
    private var connection: Connection? = null

    private class Connection(context: Context) : ServiceConnection {
        // A distinct tag keeps command reconnection from stopping either key reader.
        val args = shizukuHelper(context, ShizukuLogService::class.java, "commands")
        val connected = CompletableDeferred<IBinder>()
        var binder: IBinder? = null
        val death = IBinder.DeathRecipient { main.post { disconnect(this) } }

        override fun onServiceConnected(name: ComponentName, service: IBinder) {
            if (connection !== this) return
            try {
                service.linkToDeath(death, 0)
            } catch (e: Exception) {
                connected.completeExceptionally(e)
                disconnect(this)
                return
            }
            binder = service
            connected.complete(service)
        }

        override fun onServiceDisconnected(name: ComponentName) = disconnect(this)
    }

    private fun disconnect(old: Connection) {
        if (connection !== old) return
        connection = null
        old.connected.completeExceptionally(IOException("Shizuku disconnected"))
        runCatching { old.binder?.unlinkToDeath(old.death, 0) }
        runCatching { Shizuku.unbindUserService(old.args, old, true) }
        runCatching { Shizuku.unbindUserService(old.args, old, false) }
    }

    suspend fun run(
        context: Context,
        transaction: Int,
        vararg args: Int,
        connectTimeoutMs: Long = 15_000,
    ): ShizukuGrantResult = mutex.withLock {
        withContext(Dispatchers.Main) { runCommand(context, transaction, args, connectTimeoutMs) }
    }

    private suspend fun runCommand(context: Context, transaction: Int, args: IntArray, connectTimeoutMs: Long): ShizukuGrantResult {
        check(canUseShizuku()) { "Shizuku isn't running or SnapKey Map isn't allowed in it" }
        val active = connection ?: Connection(context.applicationContext).also { connection = it }
        val service = awaitOrBind(
            active.connected, connectTimeoutMs,
            bind = { Shizuku.bindUserService(active.args, active) },
            disconnect = { disconnect(active) },
        )
        return try {
            withContext(Dispatchers.IO) {
                val data = Parcel.obtain()
                val reply = Parcel.obtain()
                try {
                    data.writeInterfaceToken(ShizukuLogService.DESCRIPTOR)
                    args.forEach(data::writeInt)
                    if (!service.transact(transaction, data, reply, 0)) throw IOException("Shizuku command unavailable")
                    reply.readException()
                    ShizukuGrantResult(reply.readInt(), reply.readString().orEmpty())
                } finally {
                    data.recycle()
                    reply.recycle()
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            disconnect(active)
            throw e
        }
    }
}

internal class ShizukuLogStream(
    context: Context,
    private val transaction: Int = ShizukuLogService.LOGCAT,
) : Closeable {
    private val main = Handler(Looper.getMainLooper())
    // Removing one user service must not kill the other reader.
    private val args = shizukuHelper(
        context, ShizukuLogService::class.java,
        if (transaction == ShizukuLogService.INPUT) "input-reader" else "log-reader",
    )
    private val connected = CountDownLatch(1)
    @Volatile private var closed = false
    private var binder: IBinder? = null
    private var input: InputStream? = null
    private val death = IBinder.DeathRecipient { close() }
    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, service: IBinder) {
            synchronized(this@ShizukuLogStream) {
                if (!closed) binder = service
                connected.countDown()
            }
        }

        override fun onServiceDisconnected(name: ComponentName) = close()
    }

    fun open(): InputStream {
        main.post {
            synchronized(this) {
                if (!closed) {
                    try {
                        Shizuku.bindUserService(args, connection)
                    } catch (_: Exception) {
                        connected.countDown()
                    }
                }
            }
        }
        if (!connected.await(15, TimeUnit.SECONDS)) throw IOException("Shizuku log reader timed out")
        val service = synchronized(this) {
            if (closed) throw IOException("Shizuku disconnected")
            (binder ?: throw IOException("Shizuku log reader unavailable")).also { it.linkToDeath(death, 0) }
        }
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        try {
            data.writeInterfaceToken(ShizukuLogService.DESCRIPTOR)
            if (!service.transact(transaction, data, reply, 0)) {
                throw IOException("Shizuku couldn't start reader")
            }
            reply.readException()
            val stream = ParcelFileDescriptor.AutoCloseInputStream(
                ParcelFileDescriptor.CREATOR.createFromParcel(reply),
            )
            synchronized(this) {
                if (closed) {
                    stream.close()
                    throw IOException("Shizuku disconnected")
                }
                input = stream
            }
            return stream
        } finally {
            data.recycle()
            reply.recycle()
        }
    }

    @Synchronized
    override fun close() {
        if (closed) return
        closed = true
        connected.countDown()
        runCatching { binder?.unlinkToDeath(death, 0) }
        // Shizuku's connection collection is main-thread-owned, including failed/pending binds.
        main.post {
            runCatching { Shizuku.unbindUserService(args, connection, true) }
            runCatching { Shizuku.unbindUserService(args, connection, false) }
        }
        runCatching { input?.close() }
        input = null
        binder = null
    }
}
