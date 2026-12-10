package dev.clipbridge.ui

import android.Manifest
import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.annotation.RequiresApi
import androidx.core.content.getSystemService
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import dev.clipbridge.R
import dev.clipbridge.send.SendClipboardTileService
import dev.clipbridge.service.SyncService
import dev.clipbridge.ui.theme.ClipBridgeTheme

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels { MainViewModel.Factory }

    private val requestPermissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        // Denials are fine: without notifications the service still runs; without local network
        // access the status shows that the PC is unreachable.
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestRuntimePermissions()
        SyncService.start(this)

        setContent {
            ClipBridgeTheme {
                MainScreen(
                    viewModel = viewModel,
                    actions = MainActions(
                        scanPairingCode = ::scanPairingCode,
                        addQuickSettingsTile = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            ::addQuickSettingsTile
                        } else {
                            null
                        },
                        openOverlaySettings = ::openOverlaySettings,
                    ),
                )
            }
        }
    }

    private fun requestRuntimePermissions() {
        val permissions = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
            if (Build.VERSION.SDK_INT >= ANDROID_17) add(Manifest.permission.ACCESS_LOCAL_NETWORK)
        }
        if (permissions.isNotEmpty()) requestPermissions.launch(permissions.toTypedArray())
    }

    private fun scanPairingCode() {
        val options = GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()
        GmsBarcodeScanning.getClient(this, options).startScan().addOnSuccessListener { barcode ->
            if (barcode.rawValue?.let(viewModel::pair) == true) {
                SyncService.start(this)
            } else {
                Toast.makeText(this, R.string.pairing_invalid_code, Toast.LENGTH_LONG).show()
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun addQuickSettingsTile() {
        getSystemService<StatusBarManager>()?.requestAddTileService(
            ComponentName(this, SendClipboardTileService::class.java),
            getString(R.string.tile_label),
            Icon.createWithResource(this, R.drawable.ic_paste),
            mainExecutor,
        ) { }
    }

    private fun openOverlaySettings() {
        startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.fromParts("package", packageName, null)))
    }

    private companion object {
        const val ANDROID_17 = 37
    }
}
