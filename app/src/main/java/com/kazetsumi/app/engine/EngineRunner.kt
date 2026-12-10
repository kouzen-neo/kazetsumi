package com.kazetsumi.app.engine

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import java.io.File
import java.io.IOException
import java.io.InputStream

/**
 * Runs `python -m kazetsumi_engine <args>` as a separate process and streams its events.
 *
 * The flow always ends with an [EngineEvent.Result]. Cancelling the collector kills the
 * process; gallery-dl skips finished pages on the next run, so downloads resume.
 */
class EngineRunner(
    private val context: Context,
    private val installer: EngineInstaller,
    /** A newer gallery-dl from [EngineUpdater], placed before the bundled one. */
    private val updateOverlay: () -> File?,
) {
    fun run(args: List<String>): Flow<EngineEvent> =
        callbackFlow {
            val home =
                try {
                    installer.ensureInstalled()
                } catch (e: IOException) {
                    Log.e(TAG, "Engine install failed", e)
                    send(EngineEvent.Result(EngineFailure(ErrorKind.ENGINE, e.message.orEmpty())))
                    close()
                    return@callbackFlow
                }
            val process =
                try {
                    start(home, args)
                } catch (e: IOException) {
                    Log.e(TAG, "Engine start failed", e)
                    send(EngineEvent.Result(EngineFailure(ErrorKind.ENGINE, e.message.orEmpty())))
                    close()
                    return@callbackFlow
                }
            val stderrTail = ArrayDeque<String>()
            launch(Dispatchers.IO) {
                readLines(process.errorStream) { line ->
                    Log.d(TAG, line)
                    synchronized(stderrTail) {
                        stderrTail.addLast(line)
                        if (stderrTail.size > STDERR_TAIL_LINES) stderrTail.removeFirst()
                    }
                }
            }
            launch(Dispatchers.IO) {
                var finished = false
                val readError =
                    readLines(process.inputStream) { line ->
                        val event = EngineProtocol.parse(line)
                        if (event == null) {
                            Log.w(TAG, "Not a protocol line: $line")
                        } else {
                            if (event is EngineEvent.Result) finished = true
                            trySend(event)
                        }
                    }
                val exitCode = process.waitFor()
                if (!finished) {
                    val tail = synchronized(stderrTail) { stderrTail.joinToString("\n") }
                    val cause = readError?.let { "Lost the engine's output: ${it.message}\n" }.orEmpty()
                    val message = "${cause}Engine exited with code $exitCode\n$tail".trim()
                    trySend(EngineEvent.Result(EngineFailure(ErrorKind.ENGINE, message)))
                }
                close()
            }
            awaitClose { if (process.isAlive) process.destroy() }
        }.flowOn(Dispatchers.IO)

    /**
     * Reads [stream] line by line until it ends. Killing the process (cancelled collector)
     * closes the stream under the reader, which is expected: the error is returned, not thrown,
     * so it can never crash the app from a background coroutine.
     */
    private fun readLines(
        stream: InputStream,
        onLine: (String) -> Unit,
    ): IOException? =
        try {
            stream.bufferedReader().forEachLine(onLine)
            null
        } catch (e: IOException) {
            Log.d(TAG, "Engine stream closed: ${e.message}")
            e
        }

    private fun start(
        home: EngineHome,
        args: List<String>,
    ): Process {
        val builder = ProcessBuilder(listOf(home.launcher.path, "-m", ENGINE_MODULE) + args)
        builder.directory(context.filesDir)
        builder.environment().apply {
            put("PYTHONHOME", home.dir.path)
            val site = File(home.dir, "site.zip").path
            put("PYTHONPATH", updateOverlay()?.let { "${it.path}:$site" } ?: site)
            put("LD_LIBRARY_PATH", home.nativeLibDir.path)
            put("TMPDIR", context.cacheDir.path)
            put("HOME", context.filesDir.path)
            put("PYTHONUNBUFFERED", "1")
            put("PYTHONUTF8", "1")
            put("PYTHONDONTWRITEBYTECODE", "1")
        }
        return builder.start()
    }

    private companion object {
        const val TAG = "EngineRunner"
        const val ENGINE_MODULE = "kazetsumi_engine"
        const val STDERR_TAIL_LINES = 20
    }
}
