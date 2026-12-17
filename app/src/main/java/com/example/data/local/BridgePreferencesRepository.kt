package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.BridgeConfig
import com.example.domain.model.BridgeTransport
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.bridgeDataStore by preferencesDataStore(name = "bridge_settings")

class BridgePreferencesRepository(private val context: Context) {

    private object Keys {
        val TRANSPORT = stringPreferencesKey("transport")
        val HOST = stringPreferencesKey("host")
        val PORT = intPreferencesKey("port")
        val TOKEN = stringPreferencesKey("auth_token")
    }

    val configFlow: Flow<BridgeConfig> = context.bridgeDataStore.data.map { prefs ->
        val transportName = prefs[Keys.TRANSPORT] ?: BridgeTransport.USB_ADB_REVERSE.name
        val transport = runCatching { BridgeTransport.valueOf(transportName) }
            .getOrDefault(BridgeTransport.USB_ADB_REVERSE)
        BridgeConfig(
            transport = transport,
            host = prefs[Keys.HOST] ?: "192.168.1.100",
            port = prefs[Keys.PORT] ?: 8765,
            authToken = prefs[Keys.TOKEN] ?: ""
        )
    }

    suspend fun saveConfig(config: BridgeConfig) {
        context.bridgeDataStore.edit { prefs ->
            prefs[Keys.TRANSPORT] = config.transport.name
            prefs[Keys.HOST] = config.host.trim()
            prefs[Keys.PORT] = config.port.coerceIn(1024, 65535)
            prefs[Keys.TOKEN] = config.authToken.trim()
        }
    }
}
