package com.snaptile.app

import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.widget.Toast
import java.io.ByteArrayOutputStream
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

object RootHelper {

    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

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
     * Collapses Quick Settings via `cmd statusbar collapse` (no Activity focus change)
     * and triggers root capture after [delayMs]. Calls [onFallbackCollapse] on the main
     * thread if shell statusbar collapse is unsupported on the device ROM.
     */
    fun captureFromTile(
        context: Context,
        delayMs: Long,
        onFallbackCollapse: () -> Unit
    ) {
        val appContext = context.applicationContext
        executor.execute {
            val collapsed = runSuCommand("cmd statusbar collapse")
            if (!collapsed) {
                mainHandler.post { onFallbackCollapse() }
                return@execute
            }
            mainHandler.postDelayed({
                captureNow(appContext)
            }, delayMs.coerceAtLeast(100L))
        }
    }

    fun captureNow(context: Context) {
        val appContext = context.applicationContext
        val method = Prefs.getRootMethod(appContext)
        executor.execute {
            if (method == Prefs.ROOT_METHOD_KEYEVENT) {
                val ok = runSuCommand("input keyevent ${KeyEvent.KEYCODE_SYSRQ}")
                if (!ok) {
                    showToast(appContext, R.string.toast_root_failed)
                }
            } else {
                val pngBytes = runSuCapturePng()
                val uri = if (pngBytes != null) {
                    ScreenshotSaver.savePngBytesToGallery(appContext, pngBytes)
                } else {
                    null
                }
                mainHandler.post {
                    if (uri != null) {
                        NotificationHelper.showSavedNotification(appContext, uri)
                        Toast.makeText(appContext, R.string.toast_saved, Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(appContext, R.string.toast_root_failed, Toast.LENGTH_SHORT)
                            .show()
                    }
                }
            }
        }
    }

    private fun runSuCommand(command: String): Boolean {
        return try {
            val process = ProcessBuilder("su", "-c", command).start()
            waitForProcess(process, 5000L) && process.exitValue() == 0
        } catch (_: Exception) {
            false
        }
    }

    private fun runSuCapturePng(): ByteArray? {
        return try {
            val process = ProcessBuilder("su", "-c", "screencap -p").start()
            val buffer = ByteArrayOutputStream()
            process.inputStream.use { input ->
                val chunk = ByteArray(16 * 1024)
                while (true) {
                    val read = input.read(chunk)
                    if (read == -1) break
                    buffer.write(chunk, 0, read)
                }
            }
            if (!waitForProcess(process, 8000L) || process.exitValue() != 0) {
                return null
            }
            val bytes = buffer.toByteArray()
            if (ScreenshotSaver.isValidPngHeader(bytes)) bytes else null
        } catch (_: Exception) {
            null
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

    private fun showToast(context: Context, resId: Int) {
        mainHandler.post {
            Toast.makeText(context, resId, Toast.LENGTH_SHORT).show()
        }
    }
}
