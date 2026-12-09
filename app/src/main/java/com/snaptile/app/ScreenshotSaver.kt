package com.snaptile.app

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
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

    private val PNG_MAGIC = byteArrayOf(
        0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
    )

    fun buildFileName(timestampMs: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)
        return "Screenshot_${sdf.format(Date(timestampMs))}.png"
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

    fun saveBitmapToGallery(context: Context, bitmap: Bitmap): Uri? {
        return saveToGallery(context) { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
    }

    fun savePngBytesToGallery(context: Context, pngBytes: ByteArray): Uri? {
        if (!isValidPngHeader(pngBytes)) return null
        return saveToGallery(context) { out ->
            out.write(pngBytes)
            out.flush()
            true
        }
    }

    private fun saveToGallery(
        context: Context,
        writer: (OutputStream) -> Boolean
    ): Uri? {
        val fileName = buildFileName()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            saveViaMediaStore(context, fileName, writer)
        } else {
            saveViaLegacyStorage(context, fileName, writer)
        }
    }

    private fun saveViaMediaStore(
        context: Context,
        fileName: String,
        writer: (OutputStream) -> Boolean
    ): Uri? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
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
                    throw IllegalStateException("PNG write failed")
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
        writer: (OutputStream) -> Boolean
    ): Uri? {
        val picturesDir =
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
        val screenshotsDir = File(picturesDir, "Screenshots")
        if (!screenshotsDir.exists() && !screenshotsDir.mkdirs()) {
            return null
        }

        val outFile = File(screenshotsDir, fileName)
        try {
            FileOutputStream(outFile).use { out ->
                if (!writer(out)) {
                    return null
                }
            }
        } catch (_: Exception) {
            return null
        }

        var scannedUri: Uri? = null
        val latch = CountDownLatch(1)
        MediaScannerConnection.scanFile(
            context,
            arrayOf(outFile.absolutePath),
            arrayOf("image/png")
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
}
