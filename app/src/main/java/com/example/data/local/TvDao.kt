package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.example.data.model.CategorySummary
import com.example.data.model.ChannelEntity
import com.example.data.model.CountrySummary
import com.example.data.model.EpgChannelAliasEntity
import com.example.data.model.EpgProgramEntity
import com.example.data.model.EpgSourceEntity
import com.example.data.model.PlaylistSourceEntity
import kotlinx.coroutines.flow.Flow

data class ChannelUserState(
    val id: String,
    val isFavorite: Boolean,
    val lastWatchedAt: Long
)

@Dao
interface TvDao {

    @Query("SELECT * FROM playlist_sources ORDER BY isBuiltIn DESC, name COLLATE NOCASE ASC")
    fun observePlaylistSources(): Flow<List<PlaylistSourceEntity>>

    @Query("SELECT * FROM playlist_sources")
    suspend fun getAllPlaylistSourcesOnce(): List<PlaylistSourceEntity>

    @Query("SELECT * FROM playlist_sources WHERE id = :id LIMIT 1")
    suspend fun getPlaylistSourceById(id: String): PlaylistSourceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlaylistSource(source: PlaylistSourceEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPlaylistSourcesIfAbsent(sources: List<PlaylistSourceEntity>)

    @Query("UPDATE playlist_sources SET isEnabled = :enabled WHERE id = :id")
    suspend fun setPlaylistEnabled(id: String, enabled: Boolean)

    @Query(
        "UPDATE playlist_sources SET channelCount = :count, lastSyncedAt = :syncedAt, lastError = :error WHERE id = :id"
    )
    suspend fun updatePlaylistSyncResult(
        id: String,
        count: Int,
        syncedAt: Long,
        error: String?
    )

    @Query(
        """
        SELECT COUNT(*) FROM channels c
        INNER JOIN playlist_sources p ON c.playlistId = p.id
        WHERE p.isEnabled = 1 AND (:hideAdult = 0 OR c.isNsfw = 0)
        """
    )
    fun observeTotalEnabledChannelCount(hideAdult: Boolean): Flow<Int>

    @Query(
        """
        SELECT c.* FROM channels c
        INNER JOIN playlist_sources p ON c.playlistId = p.id
        WHERE p.isEnabled = 1
          AND (:hideAdult = 0 OR c.isNsfw = 0)
          AND (:category IS NULL OR c.category = :category)
          AND (:country IS NULL OR c.country = :country)
          AND (:query = '' OR c.name LIKE '%' || :query || '%' OR c.country LIKE '%' || :query || '%' OR c.category LIKE '%' || :query || '%')
        ORDER BY c.isFavorite DESC, c.isGeoBlocked ASC, c.name COLLATE NOCASE ASC
        LIMIT :limit
        """
    )
    fun observeFilteredChannels(
        query: String,
        category: String?,
        country: String?,
        hideAdult: Boolean,
        limit: Int
    ): Flow<List<ChannelEntity>>

    @Query(
        """
        SELECT c.* FROM channels c
        INNER JOIN playlist_sources p ON c.playlistId = p.id
        WHERE p.isEnabled = 1
          AND (:hideAdult = 0 OR c.isNsfw = 0)
          AND (c.country = 'France' OR c.country = 'Belgique' OR c.country = 'Suisse' OR c.country = 'Canada' OR c.language LIKE '%French%' OR c.language LIKE '%Français%' OR c.playlistId IN ('iptv-org-fr', 'iptv-org-fra'))
        ORDER BY CASE WHEN c.country = 'France' THEN 0 ELSE 1 END, c.isFavorite DESC, c.isGeoBlocked ASC, c.name COLLATE NOCASE ASC
        LIMIT :limit
        """
    )
    fun observeFrancophoneChannels(hideAdult: Boolean, limit: Int): Flow<List<ChannelEntity>>

    @Query(
        """
        SELECT c.* FROM channels c
        INNER JOIN playlist_sources p ON c.playlistId = p.id
        WHERE p.isEnabled = 1 AND c.isFavorite = 1 AND (:hideAdult = 0 OR c.isNsfw = 0)
        ORDER BY c.name COLLATE NOCASE ASC
        """
    )
    fun observeFavoriteChannels(hideAdult: Boolean): Flow<List<ChannelEntity>>

    @Query(
        """
        SELECT c.* FROM channels c
        INNER JOIN playlist_sources p ON c.playlistId = p.id
        WHERE p.isEnabled = 1 AND c.lastWatchedAt > 0 AND (:hideAdult = 0 OR c.isNsfw = 0)
        ORDER BY c.lastWatchedAt DESC
        LIMIT :limit
        """
    )
    fun observeRecentChannels(hideAdult: Boolean, limit: Int): Flow<List<ChannelEntity>>

    @Query(
        """
        SELECT c.category AS category, COUNT(*) AS count
        FROM channels c
        INNER JOIN playlist_sources p ON c.playlistId = p.id
        WHERE p.isEnabled = 1 AND (:hideAdult = 0 OR c.isNsfw = 0)
        GROUP BY c.category
        ORDER BY count DESC
        """
    )
    fun observeCategorySummaries(hideAdult: Boolean): Flow<List<CategorySummary>>

    @Query(
        """
        SELECT c.country AS country, c.countryFlag AS countryFlag, COUNT(*) AS count
        FROM channels c
        INNER JOIN playlist_sources p ON c.playlistId = p.id
        WHERE p.isEnabled = 1 AND (:hideAdult = 0 OR c.isNsfw = 0)
        GROUP BY c.country
        ORDER BY CASE WHEN c.country IN ('France', 'Belgique', 'Suisse', 'Canada') THEN 0 ELSE 1 END, count DESC
        """
    )
    fun observeCountrySummaries(hideAdult: Boolean): Flow<List<CountrySummary>>

    @Query("SELECT * FROM channels WHERE id = :channelId LIMIT 1")
    suspend fun getChannelById(channelId: String): ChannelEntity?

    @Query(
        """
        SELECT c.* FROM channels c
        INNER JOIN playlist_sources p ON c.playlistId = p.id
        WHERE p.isEnabled = 1
          AND c.streamUrl != :excludeUrl
          AND (:hideAdult = 0 OR c.isNsfw = 0)
          AND (
              (:tvgId IS NOT NULL AND :tvgId != '' AND LOWER(c.tvgId) = LOWER(:tvgId))
              OR LOWER(c.name) LIKE LOWER(:namePrefix) || '%'
          )
        ORDER BY c.isGeoBlocked ASC, c.isFavorite DESC, CASE WHEN c.tvgId = :tvgId THEN 0 ELSE 1 END
        LIMIT 25
        """
    )
    suspend fun findMirrorCandidates(
        tvgId: String?,
        namePrefix: String,
        excludeUrl: String,
        hideAdult: Boolean
    ): List<ChannelEntity>

    @Query(
        """
        SELECT c.* FROM channels c
        INNER JOIN playlist_sources p ON c.playlistId = p.id
        WHERE p.isEnabled = 1 AND (:hideAdult = 0 OR c.isNsfw = 0)
        ORDER BY RANDOM()
        LIMIT 1
        """
    )
    suspend fun getRandomChannel(hideAdult: Boolean): ChannelEntity?

    @Query("SELECT id, isFavorite, lastWatchedAt FROM channels WHERE isFavorite = 1 OR lastWatchedAt > 0")
    suspend fun getUserChannelStates(): List<ChannelUserState>

    @Query("UPDATE channels SET isFavorite = :isFavorite WHERE id = :channelId")
    suspend fun setFavorite(channelId: String, isFavorite: Boolean)

    @Query("UPDATE channels SET lastWatchedAt = :timestamp WHERE id = :channelId")
    suspend fun markWatched(channelId: String, timestamp: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChannels(channels: List<ChannelEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSingleChannel(channel: ChannelEntity)

    @Query("DELETE FROM channels WHERE playlistId = :playlistId")
    suspend fun deleteChannelsByPlaylist(playlistId: String)

    @Query("DELETE FROM playlist_sources WHERE id = :playlistId")
    suspend fun deletePlaylistSource(playlistId: String)

    @Transaction
    suspend fun replaceChannelsForPlaylist(playlistId: String, channels: List<ChannelEntity>) {
        deleteChannelsByPlaylist(playlistId)
        channels.chunked(500).forEach { batch ->
            insertChannels(batch)
        }
    }

    @Transaction
    suspend fun deletePlaylistAndChannels(playlistId: String) {
        deleteChannelsByPlaylist(playlistId)
        deletePlaylistSource(playlistId)
    }

    // ==================== EPG (Electronic Program Guide) ====================

    @Query("SELECT * FROM epg_sources ORDER BY isBuiltIn DESC, name COLLATE NOCASE ASC")
    fun observeEpgSources(): Flow<List<EpgSourceEntity>>

    @Query("SELECT * FROM epg_sources")
    suspend fun getAllEpgSourcesOnce(): List<EpgSourceEntity>

    @Query("SELECT * FROM epg_sources WHERE id = :id LIMIT 1")
    suspend fun getEpgSourceById(id: String): EpgSourceEntity?

    @Query("SELECT * FROM epg_sources WHERE url = :url LIMIT 1")
    suspend fun getEpgSourceByUrl(url: String): EpgSourceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEpgSource(source: EpgSourceEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertEpgSourcesIfAbsent(sources: List<EpgSourceEntity>)

    @Query("UPDATE epg_sources SET isEnabled = :enabled WHERE id = :id")
    suspend fun setEpgSourceEnabled(id: String, enabled: Boolean)

    @Query(
        "UPDATE epg_sources SET programCount = :count, lastSyncedAt = :syncedAt, lastError = :error WHERE id = :id"
    )
    suspend fun updateEpgSyncResult(
        id: String,
        count: Int,
        syncedAt: Long,
        error: String?
    )

    @Query("DELETE FROM epg_programs WHERE sourceId = :sourceId")
    suspend fun deleteEpgProgramsBySource(sourceId: String)

    @Query("DELETE FROM epg_channel_aliases WHERE sourceId = :sourceId")
    suspend fun deleteEpgAliasesBySource(sourceId: String)

    @Query("DELETE FROM epg_sources WHERE id = :sourceId")
    suspend fun deleteEpgSource(sourceId: String)

    @Query("DELETE FROM epg_programs WHERE stopTimeMs < :cutoffMs")
    suspend fun pruneExpiredEpgPrograms(cutoffMs: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEpgPrograms(programs: List<EpgProgramEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertEpgAliases(aliases: List<EpgChannelAliasEntity>)

    @Transaction
    suspend fun replaceEpgDataForSource(
        sourceId: String,
        programs: List<EpgProgramEntity>,
        aliases: List<EpgChannelAliasEntity>
    ) {
        deleteEpgProgramsBySource(sourceId)
        deleteEpgAliasesBySource(sourceId)
        programs.chunked(500).forEach { batch ->
            insertEpgPrograms(batch)
        }
        aliases.chunked(500).forEach { batch ->
            insertEpgAliases(batch)
        }
    }

    @Transaction
    suspend fun deleteEpgSourceAndData(sourceId: String) {
        deleteEpgProgramsBySource(sourceId)
        deleteEpgAliasesBySource(sourceId)
        deleteEpgSource(sourceId)
    }

    @Query(
        """
        SELECT p.* FROM epg_programs p
        INNER JOIN epg_sources s ON p.sourceId = s.id
        WHERE s.isEnabled = 1
          AND p.stopTimeMs > :nowMs
          AND p.startTimeMs <= :horizonMs
        ORDER BY p.startTimeMs ASC
        """
    )
    fun observeActiveEpgPrograms(nowMs: Long, horizonMs: Long): Flow<List<EpgProgramEntity>>

    @Query(
        """
        SELECT a.* FROM epg_channel_aliases a
        INNER JOIN epg_sources s ON a.sourceId = s.id
        WHERE s.isEnabled = 1
        """
    )
    fun observeEnabledEpgAliases(): Flow<List<EpgChannelAliasEntity>>

    @Query(
        """
        SELECT p.* FROM epg_programs p
        INNER JOIN epg_sources s ON p.sourceId = s.id
        WHERE s.isEnabled = 1
          AND p.channelKey IN (:channelKeys)
          AND p.stopTimeMs > :fromMs
        ORDER BY p.startTimeMs ASC
        LIMIT :limit
        """
    )
    fun observeScheduleForChannelKeys(
        channelKeys: List<String>,
        fromMs: Long,
        limit: Int = 60
    ): Flow<List<EpgProgramEntity>>
}
