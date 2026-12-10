package dev.clipbridge.pairing

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

private val Context.pairingDataStore by preferencesDataStore(name = "pairing")

/** The paired PC. The app data is excluded from backups, so the token never leaves the phone. */
class PairingStore(context: Context) {
    private val store = context.applicationContext.pairingDataStore

    val pairing: Flow<PairingInfo?> = store.data
        .map { preferences -> preferences[KEY]?.let(::decode) }
        .distinctUntilChanged()

    suspend fun save(pairing: PairingInfo) {
        store.edit { it[KEY] = Json.encodeToString(PairingInfo.serializer(), pairing) }
    }

    suspend fun clear() {
        store.edit { it.remove(KEY) }
    }

    private fun decode(json: String): PairingInfo? = try {
        Json.decodeFromString(PairingInfo.serializer(), json)
    } catch (_: IllegalArgumentException) {
        null
    }

    private companion object {
        val KEY = stringPreferencesKey("pc")
    }
}
