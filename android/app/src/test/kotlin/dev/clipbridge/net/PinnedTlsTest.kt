package dev.clipbridge.net

import mockwebserver3.MockResponse
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.tls.HeldCertificate
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import javax.net.ssl.SSLException

class PinnedTlsTest {
    private val pc = FakePc()

    @After
    fun tearDown() = pc.close()

    private fun get(fingerprint: String): Int {
        val client = PinnedTls.pinnedTo(OkHttpClient(), fingerprint)
        val request = Request.Builder().url(pc.server.url("/")).build()
        return client.newCall(request).execute().use { it.code }
    }

    @Test
    fun `trusts the pinned certificate whatever the host name`() {
        pc.server.enqueue(MockResponse.Builder().code(204).build())

        assertEquals(204, get(PinnedTls.fingerprint(pc.certificate.certificate)))
    }

    @Test
    fun `rejects any other certificate`() {
        val impostor = HeldCertificate.Builder().build()

        val error = assertThrows(IOException::class.java) { get(PinnedTls.fingerprint(impostor.certificate)) }
        // OkHttp may go on to the host's other addresses and report their failure, keeping this one as suppressed.
        assertTrue((listOf(error) + error.suppressed).any { it is SSLException })
        assertEquals(0, pc.server.requestCount)
    }

    @Test
    fun `fingerprint is base64url SHA-256 without padding, as the PC writes it`() {
        val fingerprint = PinnedTls.fingerprint(pc.certificate.certificate)

        assertEquals(43, fingerprint.length)
        assertTrue(fingerprint.all { it.isLetterOrDigit() || it == '-' || it == '_' })
    }
}
