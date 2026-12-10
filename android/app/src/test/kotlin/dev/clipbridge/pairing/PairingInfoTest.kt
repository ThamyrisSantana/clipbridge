package dev.clipbridge.pairing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PairingInfoTest {
    // The same URI the Windows tests expect PairingInfo.ToUri() to build.
    private val windowsUri =
        "clipbridge://pair?v=1&id=ab12&name=PC%20da%20Sala&port=47820&fp=f-p_&token=t%2Bk%2F&hosts=192.168.0.10%2C10.0.0.2"

    @Test
    fun `parses the URI built by the PC`() {
        assertEquals(
            PairingInfo("ab12", "PC da Sala", 47820, "f-p_", "t+k/", listOf("192.168.0.10", "10.0.0.2")),
            PairingInfo.parse(windowsUri),
        )
    }

    @Test
    fun `accepts an empty host list`() {
        assertEquals(emptyList<String>(), PairingInfo.parse(windowsUri.replaceAfter("hosts=", ""))?.hosts)
    }

    @Test
    fun `rejects other schemes, versions and incomplete codes`() {
        assertNull(PairingInfo.parse("https://example.com/pair?v=1"))
        assertNull(PairingInfo.parse(windowsUri.replace("v=1", "v=2")))
        assertNull(PairingInfo.parse(windowsUri.replace("&token=t%2Bk%2F", "")))
        assertNull(PairingInfo.parse(windowsUri.replace("port=47820", "port=99999")))
        assertNull(PairingInfo.parse("not a uri at all {}"))
    }
}
