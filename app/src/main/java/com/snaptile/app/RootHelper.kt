package com.snaptile.app

import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import java.io.ByteArrayOutputStream
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

object RootHelper {

    private const val EXIT_COLLAPSE_UNSUPPORTED = 42
    private val executor by lazy { Executors.newSingleThreadExecutor() }
    private val mainHandler: Handler by lazy { Handler(Looper.getMainLooper()) }

    fun formatSleepSeconds(delayMs: Long): String {
        val clamped = delayMs.coerceAtLeast(100L)
        return String.format(Locale.US, "%.2f", clamped / 1000.0)
    }

    fun requestRootAccess(callback: (Boolean) -> Unit) {
        executor.execute {
            val granted = try {
                val process = ProcessBuilder("su", "-c", "id").start()
                val out = process.inputStream.bufferedReader().use { it.readText() }
                val finished = waitForProcess(process, 5000L)
                finished && process.exitValue() == 0 && out.contains("uid=0")
            } catch (_: Exception) {
                false
            }
            mainHandler.post { callback(granted) }
        }
    }

    /**
     * Runs collapse + delay + capture in a single `su -c` invocation to minimize latency
     * and avoid multiple superuser grant toasts. Falls back to [onFallbackCollapse] if
     * `cmd statusbar collapse` exits with [EXIT_COLLAPSE_UNSUPPORTED].
     */
    fun captureFromTile(
        context: Context,
        delayMs: Long,
        onFallbackCollapse: () -> Unit
    ) {
        val appContext = context.applicationContext
        val method = Prefs.getRootMethod(appContext)
        val sleepSec = formatSleepSeconds(delayMs)
        val sleepCmd = "(sleep $sleepSec 2>/dev/null || sleep 1)"

        executor.execute {
            if (method == Prefs.ROOT_METHOD_KEYEVENT) {
                val script =
                    "cmd statusbar collapse >/dev/null 2>&1 || exit $EXIT_COLLAPSE_UNSUPPORTED; " +
                        "$sleepCmd; input keyevent ${KeyEvent.KEYCODE_SYSRQ}"
                val exit = runSuExitCode(script, 6000L)
                if (exit == EXIT_COLLAPSE_UNSUPPORTED) {
                    mainHandler.post { onFallbackCollapse() }
                    return@execute
                }
                mainHandler.post {
                    if (exit == 0) {
                        FeedbackHelper.vibrateOnCapture(appContext)
                    } else {
                        FeedbackHelper.notifyFailure(appContext, R.string.toast_root_failed)
                    }
                }
            } else {
                val script =
                    "cmd statusbar collapse >/dev/null 2>&1 || exit $EXIT_COLLAPSE_UNSUPPORTED; " +
                        "$sleepCmd; screencap -p"
                val (exit, pngBytes) = runSuCapturePng(script, 9000L)
                if (exit == EXIT_COLLAPSE_UNSUPPORTED) {
                    mainHandler.post { onFallbackCollapse() }
                    return@execute
                }
                val saved = if (exit == 0 && pngBytes != null) {
                    ScreenshotSaver.savePngBytesToGallery(appContext, pngBytes)
                } else {
                    null
                }
                mainHandler.post {
                    if (saved != null) {
                        FeedbackHelper.notifySaved(appContext, saved.uri, saved.mimeType)
                    } else {
                        FeedbackHelper.notifyFailure(appContext, R.string.toast_root_failed)
                    }
                }
            }
        }
    }

    fun captureNow(context: Context) {
        val appContext = context.applicationContext
        val method = Prefs.getRootMethod(appContext)
        executor.execute {
            if (method == Prefs.ROOT_METHOD_KEYEVENT) {
                val ok = runSuCommand("input keyevent ${KeyEvent.KEYCODE_SYSRQ}")
                mainHandler.post {
                    if (ok) {
                        FeedbackHelper.vibrateOnCapture(appContext)
                    } else {
                        FeedbackHelper.notifyFailure(appContext, R.string.toast_root_failed)
                    }
                }
            } else {
                val (exit, pngBytes) = runSuCapturePng("screencap -p", 8000L)
                val saved = if (exit == 0 && pngBytes != null) {
                    ScreenshotSaver.savePngBytesToGallery(appContext, pngBytes)
                } else {
                    null
                }
                mainHandler.post {
                    if (saved != null) {
                        FeedbackHelper.notifySaved(appContext, saved.uri, saved.mimeType)
                    } else {
                        FeedbackHelper.notifyFailure(appContext, R.string.toast_root_failed)
                    }
                }
            }
        }
    }

    fun runSuCommand(command: String): Boolean = runSuExitCode(command, 5000L) == 0

    private fun runSuExitCode(command: String, timeoutMs: Long): Int {
        return try {
            val process = ProcessBuilder("su", "-c", command).start()
            if (!waitForProcess(process, timeoutMs)) -1 else process.exitValue()
        } catch (_: Exception) {
            -1
        }
    }

    private fun runSuCapturePng(command: String, timeoutMs: Long): Pair<Int, ByteArray?> {
        return try {
            val process = ProcessBuilder("su", "-c", command).start()
            val buffer = ByteArrayOutputStream()
            process.inputStream.use { input ->
                val chunk = ByteArray(16 * 1024)
                while (true) {
                    val read = input.read(chunk)
                    if (read == -1) break
                    buffer.write(chunk, 0, read)
                }
            }
            if (!waitForProcess(process, timeoutMs)) {
                return -1 to null
            }
            val exit = process.exitValue()
            if (exit != 0) return exit to null
            val bytes = buffer.toByteArray()
            val valid = if (ScreenshotSaver.isValidPngHeader(bytes)) bytes else null
            exit to valid
        } catch (_: Exception) {
            -1 to null
        }
    }

    private fun waitForProcess(process: Process, timeoutMs: Long): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val finished = process.waitFor(timeoutMs, TimeUnit.MILLISECONDS)
            if (!finished) {
                process.destroy()
                return false
            }
            return true
        }
        val timedOut = AtomicBoolean(false)
        val killer = Runnable {
            timedOut.set(true)
            process.destroy()
        }
        mainHandler.postDelayed(killer, timeoutMs)
        return try {
            process.waitFor()
            !timedOut.get()
        } catch (_: InterruptedException) {
            false
        } finally {
            mainHandler.removeCallbacks(killer)
        }
    }
}
