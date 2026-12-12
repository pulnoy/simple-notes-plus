package dev.dettmer.simplenotes.images

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.util.Base64
import android.webkit.MimeTypeMap
import dev.dettmer.simplenotes.storage.AssetStore
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import com.caverock.androidsvg.SVG
import java.io.ByteArrayOutputStream
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** Copies web clipboard images into the same offline/synchronised asset store as picked images. */
class ClipboardImageImporter(private val context: Context) {
    companion object {
        private const val MAX_IMAGE_BYTES = 20 * 1024 * 1024
        private const val TIMEOUT_MS = 10_000
        private const val BUFFER_SIZE = 8192
        private const val SVG_HEADER_BYTES = 512
    }

    suspend fun importImage(source: String, mode: ImageCompressionMode): String = withContext(Dispatchers.IO) {
        ensureActive()
        val downloaded = if (source.startsWith("data:image/", true)) {
            val separator = source.indexOf(',')
            if (separator < 0 || !source.substring(0, separator).endsWith(";base64", true)) {
                throw IOException("Unsupported inline image")
            }
            if (source.length > MAX_IMAGE_BYTES * 4 / 3 + 1024) throw IOException("Image too large")
            Base64.decode(source.substring(separator + 1), Base64.DEFAULT)
        } else {
            download(source)
        }
        ensureActive()
        val bytes = if (isSvg(downloaded, source)) renderSvg(downloaded) else downloaded
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw IOException("Unsupported image format")
        if (mode == ImageCompressionMode.ORIGINAL) {
            val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(bounds.outMimeType)
                ?: throw IOException("Unsupported image MIME type")
            return@withContext AssetStore(context).saveAsset(bytes, ext)
        }
        val temp = File.createTempFile("clipboard-image-", ".tmp", context.cacheDir)
        try {
            temp.writeBytes(bytes)
            val processed = ImageProcessor(context).process(Uri.fromFile(temp), mode)
            AssetStore(context).saveAsset(processed.bytes, processed.ext)
        } finally {
            temp.delete()
        }
    }

    private fun isSvg(bytes: ByteArray, source: String): Boolean =
        source.startsWith("data:image/svg+xml", true) ||
            source.substringBefore('?').endsWith(".svg", true) ||
            bytes.take(SVG_HEADER_BYTES).toByteArray().toString(Charsets.UTF_8).contains("<svg", true)

    private fun renderSvg(bytes: ByteArray): ByteArray {
        val svg = SVG.getFromInputStream(bytes.inputStream())
        val aspect = svg.documentAspectRatio.takeIf { it.isFinite() && it > 0f } ?: 1f
        val width = if (aspect >= 1f) 1024 else (1024 * aspect).toInt().coerceAtLeast(1)
        val height = if (aspect >= 1f) (1024 / aspect).toInt().coerceAtLeast(1) else 1024
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        try {
            Canvas(bitmap).drawPicture(svg.renderToPicture(width, height))
            return ByteArrayOutputStream().use { output ->
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) throw IOException("SVG conversion failed")
                output.toByteArray()
            }
        } finally {
            bitmap.recycle()
        }
    }

    private suspend fun download(source: String): ByteArray {
        val url = URL(source)
        if (url.protocol != "https" && url.protocol != "http") throw IOException("Unsupported image URL")
        val connection = url.openConnection() as HttpURLConnection
        connection.connectTimeout = TIMEOUT_MS
        connection.readTimeout = TIMEOUT_MS
        connection.setRequestProperty("User-Agent", "SimpleNotesPlus/1.0 (clipboard image import)")
        try {
            if (connection.responseCode !in 200..299) throw IOException("Image download failed: ${connection.responseCode}")
            validateSize(connection.contentLengthLong)
            return connection.inputStream.use { input ->
                val output = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(BUFFER_SIZE)
                var count = input.read(buffer)
                while (count != -1) {
                    coroutineContext.ensureActive()
                    validateSize(output.size().toLong() + count)
                    output.write(buffer, 0, count)
                    count = input.read(buffer)
                }
                output.toByteArray()
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun validateSize(size: Long) {
        if (size > MAX_IMAGE_BYTES) throw IOException("Image too large")
    }
}
