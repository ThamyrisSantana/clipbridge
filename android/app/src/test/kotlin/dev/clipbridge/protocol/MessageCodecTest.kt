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
}
