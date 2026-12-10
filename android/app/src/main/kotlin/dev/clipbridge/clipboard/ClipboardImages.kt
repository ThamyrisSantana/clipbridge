package dev.clipbridge.clipboard

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.core.content.FileProvider
import dev.clipbridge.protocol.ImageMessage
import dev.clipbridge.protocol.MessageCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import kotlin.math.roundToInt

/** Turns image URIs into the PNG or JPEG bytes the protocol carries, and back. */
class ClipboardImages(context: Context) {
    private val context = context.applicationContext
    private val folder = File(this.context.cacheDir, FOLDER)

    /**
     * Reads an image. PNG and JPEG within the limit are sent as they are; other formats (WebP,
     * HEIC…) and larger images are re-encoded, scaled down if needed. Null when it cannot be read.
     */
    suspend fun read(uri: Uri): ImageMessage? = withContext(Dispatchers.IO) {
        try {
            val original = context.contentResolver.openInputStream(uri)?.use { it.readUpTo(MessageCodec.MAX_IMAGE_BYTES + 1) }
                ?: return@withContext null
            ImageMessage(original).takeIf { it.isSyncable() } ?: reencode(uri)
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            // The URI permission was not granted, or no longer is.
            null
        }
    }

    /** Stores the image in this app's cache and returns a URI the apps that paste it may read. */
    suspend fun save(image: ImageMessage): Uri? = withContext(Dispatchers.IO) {
        val format = image.format ?: return@withContext null
        folder.mkdirs()
        // Only the image on the clipboard is still needed.
        folder.listFiles()?.forEach(File::delete)
        // A new name each time, so apps that cache by URI do not show the previous image.
        val file = File(folder, "clip-${System.currentTimeMillis()}.${format.extension}")
        file.writeBytes(image.bytes)
        FileProvider.getUriForFile(context, "${context.packageName}$AUTHORITY_SUFFIX", file)
    }

    private fun reencode(uri: Uri): ImageMessage? {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            // Hardware bitmaps cannot be compressed.
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val scale = MAX_SIDE.toFloat() / maxOf(info.size.width, info.size.height)
            if (scale < 1) {
                decoder.setTargetSize((info.size.width * scale).roundToInt(), (info.size.height * scale).roundToInt())
            }
        }
        val encoded = ByteArrayOutputStream()
        // PNG keeps transparency; JPEG keeps photos small.
        val format = if (bitmap.hasAlpha()) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
        bitmap.compress(format, JPEG_QUALITY, encoded)
        bitmap.recycle()
        return ImageMessage(encoded.toByteArray()).takeIf { it.isSyncable() }
    }

    private fun InputStream.readUpTo(limit: Int): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(BUFFER_BYTES)
        while (output.size() < limit) {
            val read = read(buffer, 0, minOf(buffer.size, limit - output.size()))
            if (read < 0) break
            output.write(buffer, 0, read)
        }
        return output.toByteArray()
    }

    companion object {
        /** Matches the provider authority in AndroidManifest.xml. */
        const val AUTHORITY_SUFFIX = ".clips"

        private const val FOLDER = "clips"
        private const val MAX_SIDE = 4096
        private const val JPEG_QUALITY = 90
        private const val BUFFER_BYTES = 64 * 1024
    }
}
