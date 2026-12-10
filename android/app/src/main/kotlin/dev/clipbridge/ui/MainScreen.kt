package dev.clipbridge.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.clipbridge.R
import dev.clipbridge.clipboard.AutoSyncStatus
import dev.clipbridge.sync.ConnectionState

/** What the screen asks the activity to do; [addQuickSettingsTile] is null before Android 13. */
class MainActions(
    val scanPairingCode: () -> Unit,
    val addQuickSettingsTile: (() -> Unit)?,
    val openOverlaySettings: () -> Unit,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(viewModel: MainViewModel, actions: MainActions) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.app_name)) }) }) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            PairingSection(state, onPair = actions.scanPairingCode, onUnpair = viewModel::unpair)
            if (state.pairedPcName != null) {
                ManualSendSection(actions.addQuickSettingsTile)
                AutoSyncSection(actions.openOverlaySettings)
            }
        }
    }
}

@Composable
private fun PairingSection(state: MainUiState, onPair: () -> Unit, onUnpair: () -> Unit) {
    Section(title = statusText(state)) {
        if (state.pairedPcName == null) {
            Text(stringResource(R.string.pairing_hint))
            Button(onClick = onPair) { Text(stringResource(R.string.pairing_scan)) }
        } else {
            if (state.connection == ConnectionState.Rejected) Text(stringResource(R.string.pairing_rejected_hint))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onPair) { Text(stringResource(R.string.pairing_scan_again)) }
                OutlinedButton(onClick = onUnpair) { Text(stringResource(R.string.pairing_unpair)) }
            }
        }
    }
}

@Composable
private fun statusText(state: MainUiState): String {
    if (state.pairedPcName == null) return stringResource(R.string.status_unpaired)
    return when (val connection = state.connection) {
        is ConnectionState.Connected -> stringResource(R.string.status_connected, connection.pcName)
        is ConnectionState.Connecting -> stringResource(R.string.status_connecting, connection.pcName)
        ConnectionState.Disconnected -> stringResource(R.string.status_disconnected)
        ConnectionState.Rejected -> stringResource(R.string.status_rejected)
    }
}

@Composable
private fun ManualSendSection(addQuickSettingsTile: (() -> Unit)?) {
    Section(title = stringResource(R.string.manual_title)) {
        Text(stringResource(R.string.manual_hint))
        addQuickSettingsTile?.let { TextButton(onClick = it) { Text(stringResource(R.string.manual_add_tile)) } }
    }
}

@Composable
private fun AutoSyncSection(openOverlaySettings: () -> Unit) {
    val context = LocalContext.current
    var status by remember { mutableStateOf(AutoSyncStatus.of(context)) }
    // Both grants change outside the app, so check again whenever the user comes back.
    LifecycleResumeEffect(Unit) {
        status = AutoSyncStatus.of(context)
        onPauseOrDispose { }
    }

    Section(title = stringResource(if (status.isActive) R.string.auto_title_on else R.string.auto_title_off)) {
        Text(stringResource(R.string.auto_hint))
        Requirement(stringResource(R.string.auto_overlay), status.canDrawOverlays) {
            TextButton(onClick = openOverlaySettings) { Text(stringResource(R.string.auto_overlay_allow)) }
        }
        Requirement(stringResource(R.string.auto_logs), status.canReadLogs) {
            Text(stringResource(R.string.auto_logs_hint))
            SelectionContainer {
                Text(AutoSyncStatus.adbGrantCommand(context), fontFamily = FontFamily.Monospace)
            }
        }
        if (status.isActive) Text(stringResource(R.string.auto_restart_hint))
    }
}

@Composable
private fun Requirement(label: String, granted: Boolean, howToGrant: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(if (granted) "✓" else "✗", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(end = 8.dp))
        Text(label, style = MaterialTheme.typography.titleSmall)
    }
    if (!granted) howToGrant()
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}
