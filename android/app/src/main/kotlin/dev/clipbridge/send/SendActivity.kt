package dev.clipbridge.send

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.annotation.StringRes
import androidx.lifecycle.lifecycleScope
import dev.clipbridge.R
import dev.clipbridge.container
import dev.clipbridge.service.SyncService
import dev.clipbridge.sync.SendResult
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Invisible activity that sends text to the PC and closes. It is the one entry point for every way
 * of sending: the share menu (text in the intent), and the Quick Settings tile, launcher shortcut,
 * notification action and background watcher (text read from the clipboard). Android lets an app
 * read the clipboard only while it has focus, which is why this is an activity.
 */
class SendActivity : ComponentActivity() {
    private var handled = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent.action == Intent.ACTION_SEND) {
            send(intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString())
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && intent.action != Intent.ACTION_SEND) send(container.clipboard.readText())
    }

    private fun send(text: String?) {
        if (handled) return
        handled = true
        lifecycleScope.launch {
            val message = when {
                container.pairingStore.pairing.first() == null -> R.string.send_not_paired
                text == null -> R.string.send_nothing
                else -> {
                    SyncService.start(this@SendActivity)
                    container.engine.sendLocalText(text).message()
                }
            }
            if (!intent.getBooleanExtra(EXTRA_SILENT, false)) {
                Toast.makeText(applicationContext, message, Toast.LENGTH_SHORT).show()
            }
            finish()
        }
    }

    @StringRes
    private fun SendResult.message(): Int = when (this) {
        SendResult.SENT -> R.string.send_sent
        SendResult.QUEUED -> R.string.send_queued
        SendResult.ALREADY_SYNCED -> R.string.send_already_synced
    }

    companion object {
        private const val EXTRA_SILENT = "dev.clipbridge.extra.SILENT"

        /** Sends the current clipboard text. */
        fun clipboardIntent(context: Context) = Intent(context, SendActivity::class.java)

        /** Same, started by the background watcher: a new task and no toast on every copy. */
        fun backgroundIntent(context: Context) = clipboardIntent(context)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .putExtra(EXTRA_SILENT, true)
    }
}
