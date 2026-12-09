package com.snaptile.app

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.Image
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

object ScreenshotSaver {

    data class SaveResult(val uri: Uri, val mimeType: String)

    data class FormatSpec(val extension: String, val mimeType: String)

    private val PNG_MAGIC = byteArrayOf(
        0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
    )

    fun formatSpec(format: String): FormatSpec {
        return when (format) {
            Prefs.FORMAT_JPEG -> FormatSpec("jpg", "image/jpeg")
            Prefs.FORMAT_WEBP -> FormatSpec("webp", "image/webp")
            else -> FormatSpec("png", "image/png")
        }
    }

    fun buildFileName(
        timestampMs: Long = System.currentTimeMillis(),
        format: String = Prefs.FORMAT_PNG
    ): String {
        val sdf = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)
        val ext = formatSpec(format).extension
        return "Screenshot_${sdf.format(Date(timestampMs))}.$ext"
    }

    fun isValidPngHeader(bytes: ByteArray): Boolean {
        if (bytes.size < PNG_MAGIC.size) return false
        for (i in PNG_MAGIC.indices) {
            if (bytes[i] != PNG_MAGIC[i]) return false
        }
        return true
    }

    /**
     * Converts an RGBA_8888 Image from ImageReader into an exact width x height Bitmap,
     * trimming any row-stride padding bytes.
     */
    fun bitmapFromImage(image: Image, width: Int, height: Int): Bitmap {
        val plane = image.planes[0]
        val buffer = plane.buffer
        val pixelStride = plane.pixelStride
        val rowStride = plane.rowStride
        val rowPadding = rowStride - pixelStride * width
        val paddedWidth = width + rowPadding / pixelStride

        val rawBitmap = Bitmap.createBitmap(paddedWidth, height, Bitmap.Config.ARGB_8888)
        rawBitmap.copyPixelsFromBuffer(buffer)

        if (paddedWidth == width) {
            return rawBitmap
        }
        val cropped = Bitmap.createBitmap(rawBitmap, 0, 0, width, height)
        rawBitmap.recycle()
        return cropped
    }

    fun saveBitmapToGallery(context: Context, bitmap: Bitmap): SaveResult? {
        val format = Prefs.getImageFormat(context)
        return saveToGallery(context, format) { out ->
            compressBitmap(bitmap, format, out)
        }
    }

    fun savePngBytesToGallery(context: Context, pngBytes: ByteArray): SaveResult? {
        if (!isValidPngHeader(pngBytes)) return null
        val format = Prefs.getImageFormat(context)
        if (format == Prefs.FORMAT_PNG) {
            return saveToGallery(context, format) { out ->
                out.write(pngBytes)
                out.flush()
                true
            }
        }
        val bitmap = BitmapFactory.decodeByteArray(pngBytes, 0, pngBytes.size) ?: return null
        return try {
            saveToGallery(context, format) { out ->
                compressBitmap(bitmap, format, out)
            }
        } finally {
            bitmap.recycle()
        }
    }

    private fun compressBitmap(bitmap: Bitmap, format: String, out: OutputStream): Boolean {
        return when (format) {
            Prefs.FORMAT_JPEG -> bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
            Prefs.FORMAT_WEBP -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    bitmap.compress(Bitmap.CompressFormat.WEBP_LOSSY, 92, out)
                } else {
                    @Suppress("DEPRECATION")
                    bitmap.compress(Bitmap.CompressFormat.WEBP, 92, out)
                }
            }
            else -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
    }

    private fun saveToGallery(
        context: Context,
        format: String,
        writer: (OutputStream) -> Boolean
    ): SaveResult? {
        val fileName = buildFileName(format = format)
        val mimeType = formatSpec(format).mimeType
        val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            saveViaMediaStore(context, fileName, mimeType, writer)
        } else {
            saveViaLegacyStorage(context, fileName, mimeType, writer)
        }
        return uri?.let { SaveResult(it, mimeType) }
    }

    private fun saveViaMediaStore(
        context: Context,
        fileName: String,
        mimeType: String,
        writer: (OutputStream) -> Boolean
    ): Uri? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, mimeType)
            put(
                MediaStore.Images.Media.RELATIVE_PATH,
                "${Environment.DIRECTORY_PICTURES}/Screenshots"
            )
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }

        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
        return try {
            resolver.openOutputStream(uri)?.use { out ->
                if (!writer(out)) {
                    throw IllegalStateException("Image write failed")
                }
            } ?: throw IllegalStateException("Could not open output stream")

            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            uri
        } catch (_: Exception) {
            resolver.delete(uri, null, null)
            null
        }
    }

    @Suppress("DEPRECATION")
    private fun saveViaLegacyStorage(
        context: Context,
        fileName: String,
        mimeType: String,
        writer: (OutputStream) -> Boolean
    ): Uri? {
        val picturesDir =
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
        val screenshotsDir = File(picturesDir, "Screenshots")
        val outFile = File(screenshotsDir, fileName)

        var wroteDirectly = false
        if (screenshotsDir.exists() || screenshotsDir.mkdirs()) {
            wroteDirectly = try {
                FileOutputStream(outFile).use { out -> writer(out) }
            } catch (_: Exception) {
                false
            }
        }

        if (!wroteDirectly) {
            if (!Prefs.isRootEnabled(context)) return null
            val copiedViaRoot = writeViaRootCache(context, screenshotsDir, outFile, writer)
            if (!copiedViaRoot) return null
        }

        var scannedUri: Uri? = null
        val latch = CountDownLatch(1)
        MediaScannerConnection.scanFile(
            context,
            arrayOf(outFile.absolutePath),
            arrayOf(mimeType)
        ) { _, uri ->
            scannedUri = uri
            latch.countDown()
        }
        latch.await(2, TimeUnit.SECONDS)

        return scannedUri ?: FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            outFile
        )
    }

    private fun writeViaRootCache(
        context: Context,
        destDir: File,
        destFile: File,
        writer: (OutputStream) -> Boolean
    ): Boolean {
        val tempFile = File(context.cacheDir, destFile.name)
        return try {
            val wroteTemp = FileOutputStream(tempFile).use { out -> writer(out) }
            if (!wroteTemp) return false
            val dirEsc = shellQuote(destDir.absolutePath)
            val tmpEsc = shellQuote(tempFile.absolutePath)
            val dstEsc = shellQuote(destFile.absolutePath)
            RootHelper.runSuCommand("mkdir -p $dirEsc && cp $tmpEsc $dstEsc && chmod 0644 $dstEsc")
        } catch (_: Exception) {
            false
        } finally {
            tempFile.delete()
        }
    }

    private fun shellQuote(path: String): String =
        "'" + path.replace("'", "'\\''") + "'"
}
