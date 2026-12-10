package dev.clipbridge

import android.app.Application
import android.content.Context
import android.os.Build
import android.provider.Settings
import dev.clipbridge.clipboard.AndroidClipboard
import dev.clipbridge.clipboard.BackgroundClipboardWatcher
import dev.clipbridge.net.PcLocator
import dev.clipbridge.pairing.PairingStore
import dev.clipbridge.sync.SyncEngine

/** The app's singletons, built once per process. */
class AppContainer(context: Context) {
    val pairingStore = PairingStore(context)
    val clipboard = AndroidClipboard(context)
    val engine = SyncEngine(clipboard, PcLocator(context), deviceName(context))
    val clipboardWatcher = BackgroundClipboardWatcher(context, clipboard) { engine.sendLocalText(it) }

    private companion object {
        fun deviceName(context: Context): String =
            Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME) ?: Build.MODEL
    }
}

class ClipBridgeApp : Application() {
    val container by lazy { AppContainer(this) }
}

val Context.container: AppContainer get() = (applicationContext as ClipBridgeApp).container
