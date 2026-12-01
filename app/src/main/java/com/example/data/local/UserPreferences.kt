package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.NetworkSettings
import com.example.data.model.ProxyMode
import com.example.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "libretv_prefs")

class UserPreferences(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val HIDE_ADULT = booleanPreferencesKey("hide_adult")
        val LAST_CHANNEL_ID = stringPreferencesKey("last_channel_id")
        val AUDIO_SYNC_OFFSET_MS = intPreferencesKey("audio_sync_offset_ms")
        val USE_SECURE_DNS = booleanPreferencesKey("use_secure_dns")
        val PREFER_IPV4 = booleanPreferencesKey("prefer_ipv4")
        val PROXY_MODE = stringPreferencesKey("proxy_mode")
        val PROXY_HOST = stringPreferencesKey("proxy_host")
        val PROXY_PORT = intPreferencesKey("proxy_port")
    }

    val themeMode: Flow<ThemeMode> = context.dataStore.data.map { prefs ->
        when (prefs[Keys.THEME_MODE]) {
            ThemeMode.LIGHT.name -> ThemeMode.LIGHT
            ThemeMode.SYSTEM.name -> ThemeMode.SYSTEM
            else -> ThemeMode.DARK
        }
    }

    val hideAdultContent: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.HIDE_ADULT] ?: true
    }

    val lastChannelId: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[Keys.LAST_CHANNEL_ID]
    }

    val audioSyncOffsetMs: Flow<Int> = context.dataStore.data.map { prefs ->
        (prefs[Keys.AUDIO_SYNC_OFFSET_MS] ?: 0).coerceIn(-500, 500)
    }

    val networkSettings: Flow<NetworkSettings> = context.dataStore.data.map { prefs ->
        val mode = when (prefs[Keys.PROXY_MODE]) {
            ProxyMode.HTTP.name -> ProxyMode.HTTP
            ProxyMode.SOCKS.name -> ProxyMode.SOCKS
            else -> ProxyMode.NONE
        }
        NetworkSettings(
            useSecureDns = prefs[Keys.USE_SECURE_DNS] ?: true,
            preferIpv4 = prefs[Keys.PREFER_IPV4] ?: true,
            proxyMode = mode,
            proxyHost = prefs[Keys.PROXY_HOST].orEmpty(),
            proxyPort = (prefs[Keys.PROXY_PORT] ?: 8080).coerceIn(1, 65535)
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun setHideAdultContent(hide: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.HIDE_ADULT] = hide
        }
    }

    suspend fun setLastChannelId(channelId: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_CHANNEL_ID] = channelId
        }
    }

    suspend fun setAudioSyncOffsetMs(offsetMs: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.AUDIO_SYNC_OFFSET_MS] = offsetMs.coerceIn(-500, 500)
        }
    }

    suspend fun setNetworkSettings(settings: NetworkSettings) {
        context.dataStore.edit { prefs ->
            prefs[Keys.USE_SECURE_DNS] = settings.useSecureDns
            prefs[Keys.PREFER_IPV4] = settings.preferIpv4
            prefs[Keys.PROXY_MODE] = settings.proxyMode.name
            prefs[Keys.PROXY_HOST] = settings.proxyHost.trim()
            prefs[Keys.PROXY_PORT] = settings.proxyPort.coerceIn(1, 65535)
        }
    }
}
