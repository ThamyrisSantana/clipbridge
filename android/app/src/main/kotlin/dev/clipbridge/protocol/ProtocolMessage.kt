package dev.clipbridge.protocol

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** A protocol message; serialized as JSON with a `type` discriminator (see docs/protocol.md). */
@Serializable
sealed interface ProtocolMessage

/** First message after connecting; names the phone on the PC. */
@Serializable
@SerialName("hello")
data class HelloMessage(val name: String) : ProtocolMessage

/** New clipboard text, in either direction. */
@Serializable
@SerialName("clip")
data class ClipMessage(val text: String) : ProtocolMessage

object MessageCodec {
    /** Largest clipboard text that is synced, in UTF-8 bytes. */
    const val MAX_TEXT_BYTES = 1024 * 1024

    private val json = Json { ignoreUnknownKeys = true }

    fun encode(message: ProtocolMessage): String = json.encodeToString(ProtocolMessage.serializer(), message)

    /** Decodes a frame, or returns null for malformed JSON and unknown message types. */
    fun decode(frame: String): ProtocolMessage? = try {
        json.decodeFromString(ProtocolMessage.serializer(), frame)
    } catch (_: IllegalArgumentException) {
        null
    }
}
