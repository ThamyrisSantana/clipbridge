package dev.clipbridge.protocol

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MessageCodecTest {
    @Test
    fun `encodes with type discriminator`() {
        assertEquals("""{"type":"clip","text":"oi"}""", MessageCodec.encode(ClipMessage("oi")))
        assertEquals("""{"type":"hello","name":"Pixel"}""", MessageCodec.encode(HelloMessage("Pixel")))
    }

    @Test
    fun `decodes clip regardless of field order`() {
        assertEquals(ClipMessage("olá"), MessageCodec.decode("""{"text":"olá","type":"clip"}"""))
    }

    @Test
    fun `ignores unknown fields`() {
        assertEquals(ClipMessage("a"), MessageCodec.decode("""{"type":"clip","text":"a","extra":1}"""))
    }

    @Test
    fun `returns null for unknown types and malformed frames`() {
        assertNull(MessageCodec.decode("""{"type":"files","count":2}"""))
        assertNull(MessageCodec.decode("""{"text":"no type"}"""))
        assertNull(MessageCodec.decode("not json"))
    }

    @Test
    fun `decodes png and jpeg images`() {
        val png = byteArrayOf(0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte(), 0x0D, 0x0A, 0x1A, 0x0A, 1)
        val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 1)

        assertEquals(ImageFormat.PNG, MessageCodec.decodeImage(png)?.format)
        assertEquals(ImageFormat.JPEG, MessageCodec.decodeImage(jpeg)?.format)
    }

    @Test
    fun `returns null for other binary frames`() {
        assertNull(MessageCodec.decodeImage("GIF89a".encodeToByteArray()))
        assertNull(MessageCodec.decodeImage(ByteArray(0)))
    }
}
