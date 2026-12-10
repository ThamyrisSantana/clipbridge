package dev.clipbridge.net

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.core.content.getSystemService
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.net.Inet4Address
import kotlin.coroutines.resume
import kotlin.time.Duration.Companion.seconds

/**
 * Finds the PC's current address over mDNS. The PC announces `clipbridge-<deviceId>`, so the
 * phone resolves that exact instance instead of browsing the network.
 */
class PcLocator(context: Context) {
    private val nsd = requireNotNull(context.applicationContext.getSystemService<NsdManager>())

    /** The PC's IPv4 address, or null when it does not answer in time. */
    suspend fun find(deviceId: String): String? = withTimeoutOrNull(RESOLVE_TIMEOUT) {
        val service = NsdServiceInfo().apply {
            serviceName = "clipbridge-$deviceId"
            serviceType = SERVICE_TYPE
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) resolve(service) else resolveLegacy(service)
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private suspend fun resolve(service: NsdServiceInfo): String? {
        var registered: NsdManager.ServiceInfoCallback? = null
        try {
            return suspendCancellableCoroutine { continuation ->
                val callback = object : NsdManager.ServiceInfoCallback {
                    override fun onServiceUpdated(serviceInfo: NsdServiceInfo) {
                        val address = serviceInfo.hostAddresses.firstIpv4() ?: return
                        if (continuation.isActive) continuation.resume(address)
                    }

                    override fun onServiceInfoCallbackRegistrationFailed(errorCode: Int) {
                        if (continuation.isActive) continuation.resume(null)
                    }

                    override fun onServiceLost() = Unit

                    override fun onServiceInfoCallbackUnregistered() = Unit
                }
                nsd.registerServiceInfoCallback(service, Runnable::run, callback)
                registered = callback
            }
        } finally {
            registered?.let(::unregister)
        }
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun unregister(callback: NsdManager.ServiceInfoCallback) {
        try {
            nsd.unregisterServiceInfoCallback(callback)
        } catch (_: IllegalArgumentException) {
            // Registration had failed, so there is nothing to unregister.
        }
    }

    @Suppress("DEPRECATION") // NsdManager.resolveService is the only resolver before Android 14.
    private suspend fun resolveLegacy(service: NsdServiceInfo): String? = suspendCancellableCoroutine { continuation ->
        nsd.resolveService(
            service,
            object : NsdManager.ResolveListener {
                override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                    continuation.resume(listOfNotNull(serviceInfo.host).firstIpv4())
                }

                override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                    continuation.resume(null)
                }
            },
        )
    }

    private fun List<java.net.InetAddress>.firstIpv4(): String? = firstOrNull { it is Inet4Address }?.hostAddress

    private companion object {
        const val SERVICE_TYPE = "_clipbridge._tcp"
        val RESOLVE_TIMEOUT = 3.seconds
    }
}
