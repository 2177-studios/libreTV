package com.example.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class ThemeMode {
    DARK,
    LIGHT,
    SYSTEM
}

enum class ProxyMode {
    NONE,
    HTTP,
    SOCKS
}

data class NetworkSettings(
    val useSecureDns: Boolean = true,
    val preferIpv4: Boolean = true,
    val proxyMode: ProxyMode = ProxyMode.NONE,
    val proxyHost: String = "",
    val proxyPort: Int = 8080
) {
    val isProxyActive: Boolean
        get() = proxyMode != ProxyMode.NONE && proxyHost.isNotBlank() && proxyPort in 1..65535
}

@Entity(
    tableName = "channels",
    indices = [
        Index(value = ["playlistId"]),
        Index(value = ["category"]),
        Index(value = ["country"]),
        Index(value = ["isFavorite"]),
        Index(value = ["streamUrl"]),
        Index(value = ["tvgId"])
    ]
)
data class ChannelEntity(
    @PrimaryKey val id: String,
    val name: String,
    val streamUrl: String,
    val logoUrl: String? = null,
    val tvgId: String? = null,
    val category: String = "Généraliste",
    val rawCategory: String = "",
    val country: String = "International",
    val countryFlag: String = "🌐",
    val language: String = "",
    val playlistId: String,
    val userAgent: String? = null,
    val referrer: String? = null,
    val isFavorite: Boolean = false,
    val lastWatchedAt: Long = 0L,
    val isNsfw: Boolean = false,
    val isGeoBlocked: Boolean = false
)

@Entity(tableName = "playlist_sources")
data class PlaylistSourceEntity(
    @PrimaryKey val id: String,
    val name: String,
    val url: String,
    val description: String = "",
    val isEnabled: Boolean = true,
    val isBuiltIn: Boolean = false,
    val channelCount: Int = 0,
    val lastSyncedAt: Long = 0L,
    val lastError: String? = null
)

@Entity(tableName = "epg_sources")
data class EpgSourceEntity(
    @PrimaryKey val id: String,
    val name: String,
    val url: String,
    val description: String = "",
    val isEnabled: Boolean = true,
    val isBuiltIn: Boolean = false,
    val programCount: Int = 0,
    val lastSyncedAt: Long = 0L,
    val lastError: String? = null
)

@Entity(
    tableName = "epg_programs",
    indices = [
        Index(value = ["sourceId"]),
        Index(value = ["channelKey", "startTimeMs", "stopTimeMs"]),
        Index(value = ["stopTimeMs"])
    ]
)
data class EpgProgramEntity(
    @PrimaryKey val id: String,
    val sourceId: String,
    val epgChannelId: String,
    val channelKey: String,
    val title: String,
    val subtitle: String? = null,
    val description: String? = null,
    val category: String? = null,
    val iconUrl: String? = null,
    val startTimeMs: Long,
    val stopTimeMs: Long
)

@Entity(
    tableName = "epg_channel_aliases",
    primaryKeys = ["sourceId", "aliasKey", "channelKey"],
    indices = [
        Index(value = ["sourceId"]),
        Index(value = ["aliasKey"])
    ]
)
data class EpgChannelAliasEntity(
    val sourceId: String,
    val aliasKey: String,
    val channelKey: String
)

data class ChannelEpgSummary(
    val current: EpgProgramEntity? = null,
    val next: EpgProgramEntity? = null
) {
    fun progressFraction(nowMs: Long): Float {
        val prog = current ?: return 0f
        val duration = (prog.stopTimeMs - prog.startTimeMs).coerceAtLeast(1L)
        return ((nowMs - prog.startTimeMs).toFloat() / duration.toFloat()).coerceIn(0f, 1f)
    }
}

data class CategorySummary(
    val category: String,
    val count: Int
)

data class CountrySummary(
    val country: String,
    val countryFlag: String,
    val count: Int
)

sealed interface SyncStatus {
    data object Idle : SyncStatus
    data class Syncing(val sourceName: String, val progressText: String) : SyncStatus
    data class Success(val totalChannels: Int) : SyncStatus
    data class Error(val message: String) : SyncStatus
}

sealed interface EpgSyncStatus {
    data object Idle : EpgSyncStatus
    data class Syncing(val sourceName: String, val progressText: String) : EpgSyncStatus
    data class Success(val totalPrograms: Int) : EpgSyncStatus
    data class Error(val message: String) : EpgSyncStatus
}
