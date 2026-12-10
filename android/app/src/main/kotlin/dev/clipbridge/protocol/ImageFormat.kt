package dev.clipbridge.protocol

/** The image formats the protocol accepts, recognized by their file signature. */
enum class ImageFormat(val mimeType: String, val extension: String, private val signature: ByteArray) {
    PNG("image/png", "png", byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte(), 0x0D, 0x0A, 0x1A, 0x0A)),
    JPEG("image/jpeg", "jpg", byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte())),
    ;

    companion object {
        fun detect(bytes: ByteArray): ImageFormat? = entries.firstOrNull { format ->
            bytes.size >= format.signature.size && format.signature.indices.all { bytes[it] == format.signature[it] }
        }
    }
}
