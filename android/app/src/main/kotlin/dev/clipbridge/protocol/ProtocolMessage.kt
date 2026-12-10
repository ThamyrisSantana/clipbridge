package dev.clipbridge.protocol

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.security.MessageDigest

/** A JSON protocol message, with a `type` discriminator (see docs/protocol.md). */
@Serializable
sealed interface ProtocolMessage

/** Something a clipboard holds that is synced, in either direction. */
sealed interface ClipboardContent {
    /** Whether it is non-empty and within the protocol limits. */
    fun isSyncable(): Boolean

    /** Identifies the content cheaply, to recognize it when it comes back. */
    fun fingerprint(): String
}

/** First message after connecting; names the phone on the PC. */
@Serializable
@SerialName("hello")
data class HelloMessage(val name: String) : ProtocolMessage

/** New clipboard text. */
@Serializable
@SerialName("clip")
data class ClipMessage(val text: String) : ProtocolMessage, ClipboardContent {
    override fun isSyncable() = text.isNotEmpty() && text.encodeToByteArray().size <= MessageCodec.MAX_TEXT_BYTES

    override fun fingerprint() = "text:$text"
}

/** A new clipboard image: the bytes of a PNG or JPEG file. Travels as a binary frame, not as JSON. */
class ImageMessage(val bytes: ByteArray) : ClipboardContent {
    val format: ImageFormat? get() = ImageFormat.detect(bytes)

    override fun isSyncable() = format != null && bytes.size <= MessageCodec.MAX_IMAGE_BYTES

    override fun fingerprint() = "image:" + MessageDigest.getInstance("SHA-256").digest(bytes).toHexString()
}

object MessageCodec {
    /** Largest clipboard text that is synced, in UTF-8 bytes. */
    const val MAX_TEXT_BYTES = 1024 * 1024

    /** Largest clipboard image that is synced. OkHttp queues at most 16 MiB per socket. */
    const val MAX_IMAGE_BYTES = 10 * 1024 * 1024

    private val json = Json { ignoreUnknownKeys = true }

    fun encode(message: ProtocolMessage): String = json.encodeToString(ProtocolMessage.serializer(), message)

    /** Decodes a text frame, or returns null for malformed JSON and unknown message types. */
    fun decode(frame: String): ProtocolMessage? = try {
        json.decodeFromString(ProtocolMessage.serializer(), frame)
    } catch (_: IllegalArgumentException) {
        null
    }

    /** Decodes a binary frame, or returns null when it is not a supported image. */
    fun decodeImage(frame: ByteArray): ImageMessage? = ImageMessage(frame).takeIf { it.isSyncable() }
}
