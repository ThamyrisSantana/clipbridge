package dev.clipbridge.pairing

import kotlinx.serialization.Serializable
import java.net.URI
import java.net.URISyntaxException
import java.net.URLDecoder

/** Everything needed to find and trust the PC, read from its QR code (see docs/protocol.md). */
@Serializable
data class PairingInfo(
    val deviceId: String,
    val name: String,
    val port: Int,
    val fingerprint: String,
    val token: String,
    val hosts: List<String>,
) {
    companion object {
        private const val SCHEME = "clipbridge"
        private const val ACTION = "pair"
        private const val SUPPORTED_VERSION = "1"
        private val PORT_RANGE = 1..65_535

        /** Parses a pairing URI; returns null for anything that is not a complete v1 pairing code. */
        fun parse(uri: String): PairingInfo? {
            val parsed = try {
                URI(uri)
            } catch (_: URISyntaxException) {
                return null
            }
            if (parsed.scheme != SCHEME || parsed.host != ACTION) return null

            val query = parsed.rawQuery.orEmpty()
                .split('&')
                .associate { it.substringBefore('=') to URLDecoder.decode(it.substringAfter('=', ""), "UTF-8") }
            fun required(key: String) = query[key]?.takeIf(String::isNotEmpty)

            if (query["v"] != SUPPORTED_VERSION) return null
            return PairingInfo(
                deviceId = required("id") ?: return null,
                name = required("name") ?: return null,
                port = required("port")?.toIntOrNull()?.takeIf { it in PORT_RANGE } ?: return null,
                fingerprint = required("fp") ?: return null,
                token = required("token") ?: return null,
                hosts = query["hosts"].orEmpty().split(',').filter(String::isNotBlank),
            )
        }
    }
}
