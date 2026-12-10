package dev.clipbridge.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.clipbridge.R
import dev.clipbridge.clipboard.AutoSyncStatus
import dev.clipbridge.sync.ConnectionState
import dev.clipbridge.ui.components.GroupedActionRow
import dev.clipbridge.ui.components.GroupedDivider
import dev.clipbridge.ui.components.GroupedRow
import dev.clipbridge.ui.components.GroupedSection
import dev.clipbridge.ui.components.StatusDot
import dev.clipbridge.ui.theme.LocalStatusColors

/** What the screen asks the activity to do; [addQuickSettingsTile] is null before Android 13. */
class MainActions(
    val scanPairingCode: () -> Unit,
    val addQuickSettingsTile: (() -> Unit)?,
    val openOverlaySettings: () -> Unit,
)

@Composable
fun MainScreen(viewModel: MainViewModel, actions: MainActions) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(28.dp),
    ) {
        Text(
            stringResource(R.string.app_name),
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(start = 20.dp, top = 16.dp),
        )
        PcSection(state, onPair = actions.scanPairingCode, onUnpair = viewModel::unpair)
        if (state.pairedPcName != null) {
            ManualSendSection(actions.addQuickSettingsTile)
            AutoSyncSection(actions.openOverlaySettings)
        }
    }
}

@Composable
private fun PcSection(state: MainUiState, onPair: () -> Unit, onUnpair: () -> Unit) {
    val paired = state.pairedPcName != null
    val footer = when {
        !paired -> stringResource(R.string.pairing_hint)
        state.connection == ConnectionState.Rejected -> stringResource(R.string.pairing_rejected_hint)
        else -> null
    }
    GroupedSection(header = stringResource(R.string.section_pc), footer = footer) {
        GroupedRow {
            StatusDot(statusColor(state))
            Column(modifier = Modifier.padding(start = 12.dp)) {
                Text(state.pairedPcName ?: stringResource(R.string.status_unpaired), style = MaterialTheme.typography.bodyLarge)
                if (paired) {
                    Text(
                        statusText(state.connection),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        GroupedDivider()
        GroupedActionRow(stringResource(if (paired) R.string.pairing_scan_again else R.string.pairing_scan), onClick = onPair)
        if (paired) {
            GroupedDivider()
            GroupedActionRow(stringResource(R.string.pairing_unpair), destructive = true, onClick = onUnpair)
        }
    }
}

@Composable
private fun statusColor(state: MainUiState): Color {
    val colors = LocalStatusColors.current
    if (state.pairedPcName == null) return colors.neutral
    return when (state.connection) {
        is ConnectionState.Connected -> colors.success
        is ConnectionState.Connecting -> colors.warning
        ConnectionState.Disconnected -> colors.neutral
        ConnectionState.Rejected -> MaterialTheme.colorScheme.error
    }
}

@Composable
private fun statusText(connection: ConnectionState): String = when (connection) {
    is ConnectionState.Connected -> stringResource(R.string.status_connected, connection.pcName)
    is ConnectionState.Connecting -> stringResource(R.string.status_connecting, connection.pcName)
    ConnectionState.Disconnected -> stringResource(R.string.status_disconnected)
    ConnectionState.Rejected -> stringResource(R.string.status_rejected)
}

@Composable
private fun ManualSendSection(addQuickSettingsTile: (() -> Unit)?) {
    GroupedSection(header = stringResource(R.string.manual_title), footer = stringResource(R.string.manual_hint)) {
        if (addQuickSettingsTile != null) {
            GroupedActionRow(stringResource(R.string.manual_add_tile), onClick = addQuickSettingsTile)
        } else {
            GroupedRow { Text(stringResource(R.string.manual_tile_hint), style = MaterialTheme.typography.bodyLarge) }
        }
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

    GroupedSection(
        header = stringResource(R.string.auto_title),
        footer = stringResource(if (status.isActive) R.string.auto_restart_hint else R.string.auto_hint),
    ) {
        RequirementRow(stringResource(R.string.auto_overlay), status.canDrawOverlays, onGrant = openOverlaySettings)
        GroupedDivider()
        RequirementRow(stringResource(R.string.auto_logs), status.canReadLogs, onGrant = null)
        if (!status.canReadLogs) {
            GroupedDivider()
            GroupedRow {
                Column {
                    Text(
                        stringResource(R.string.auto_logs_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    SelectionContainer {
                        Text(
                            AutoSyncStatus.adbGrantCommand(context),
                            style = MaterialTheme.typography.bodyMedium,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier
                                .padding(top = 8.dp)
                                .background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.small)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

/** A requirement with its state at the right: "Permitido", a "Permitir" link, or "Pendente". */
@Composable
private fun RequirementRow(label: String, granted: Boolean, onGrant: (() -> Unit)?) {
    val trailing = when {
        granted -> stringResource(R.string.auto_granted)
        onGrant != null -> stringResource(R.string.auto_overlay_allow)
        else -> stringResource(R.string.auto_pending)
    }
    val trailingColor = when {
        granted -> LocalStatusColors.current.success
        onGrant != null -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    GroupedRow(
        onClick = onGrant.takeUnless { granted },
        trailing = { Text(trailing, style = MaterialTheme.typography.bodyLarge, color = trailingColor) },
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}
