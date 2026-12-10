package dev.clipbridge.net

import android.annotation.SuppressLint
import okhttp3.OkHttpClient
import java.security.MessageDigest
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import java.util.Base64
import javax.net.ssl.SSLContext
import javax.net.ssl.X509TrustManager

/**
 * TLS that trusts exactly one certificate: the PC's, identified by the SHA-256 fingerprint from
 * its QR code. The PC's certificate is self-signed, so neither the system CAs nor the host name
 * (an IP address that changes) can vouch for it; the pin is the whole trust decision.
 */
object PinnedTls {
    // The host name is not checked: the pinned fingerprint already identifies the PC.
    @SuppressLint("BadHostnameVerifier")
    fun pinnedTo(client: OkHttpClient, fingerprint: String): OkHttpClient {
        val trustManager = FingerprintTrustManager(fingerprint)
        val context = SSLContext.getInstance("TLS").apply { init(null, arrayOf(trustManager), null) }
        return client.newBuilder()
            .sslSocketFactory(context.socketFactory, trustManager)
            .hostnameVerifier { _, _ -> true }
            .build()
    }

    /** SHA-256 of the certificate's DER encoding, base64url without padding (as the PC computes it). */
    fun fingerprint(certificate: X509Certificate): String =
        Base64.getUrlEncoder().withoutPadding()
            .encodeToString(MessageDigest.getInstance("SHA-256").digest(certificate.encoded))

    @SuppressLint("CustomX509TrustManager")
    private class FingerprintTrustManager(private val expected: String) : X509TrustManager {
        override fun checkServerTrusted(chain: Array<out X509Certificate>, authType: String) {
            val actual = chain.firstOrNull()?.let(::fingerprint)
                ?: throw CertificateException("The PC sent no certificate")
            if (!MessageDigest.isEqual(actual.toByteArray(), expected.toByteArray())) {
                throw CertificateException("The certificate does not belong to the paired PC")
            }
        }

        override fun checkClientTrusted(chain: Array<out X509Certificate>, authType: String): Unit =
            throw CertificateException("Client certificates are not used")

        override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
    }
}
