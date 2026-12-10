package dev.clipbridge.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.clipbridge.AppContainer
import dev.clipbridge.container
import dev.clipbridge.pairing.PairingInfo
import dev.clipbridge.sync.ConnectionState
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MainUiState(
    val pairedPcName: String? = null,
    val connection: ConnectionState = ConnectionState.Disconnected,
)

class MainViewModel(private val container: AppContainer) : ViewModel() {
    val uiState: StateFlow<MainUiState> =
        combine(container.pairingStore.pairing, container.engine.state) { pairing, connection ->
            MainUiState(pairedPcName = pairing?.name, connection = connection)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), MainUiState())

    /** Saves the pairing from a scanned QR code; false when the code is not a ClipBridge code. */
    fun pair(scanned: String): Boolean {
        val pairing = PairingInfo.parse(scanned) ?: return false
        viewModelScope.launch { container.pairingStore.save(pairing) }
        return true
    }

    fun unpair() {
        viewModelScope.launch { container.pairingStore.clear() }
    }

    companion object {
        private const val STOP_TIMEOUT_MS = 5_000L

        val Factory = viewModelFactory {
            initializer { MainViewModel(this[APPLICATION_KEY]!!.container) }
        }
    }
}
