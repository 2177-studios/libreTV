package com.example.data.repository

import com.example.data.local.TvDao
import com.example.data.local.UserPreferences
import com.example.data.model.CategorySummary
import com.example.data.model.ChannelEntity
import com.example.data.model.CountrySummary
import com.example.data.model.EpgChannelAliasEntity
import com.example.data.model.EpgProgramEntity
import com.example.data.model.EpgSourceEntity
import com.example.data.model.EpgSyncStatus
import com.example.data.model.NetworkSettings
import com.example.data.model.PlaylistSourceEntity
import com.example.data.model.SyncStatus
import com.example.data.model.ThemeMode
import com.example.data.parser.CountryMapper
import com.example.data.parser.M3uParser
import com.example.data.parser.XmltvParser
import com.example.network.ChannelMatcher
import com.example.network.StreamNetworkClientFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayInputStream
import java.util.UUID

data class PresetPlaylist(
    val id: String,
    val name: String,
    val url: String,
    val description: String
)

data class PresetEpgSource(
    val id: String,
    val name: String,
    val url: String,
    val description: String
)

class TvRepository(
    private val tvDao: TvDao,
    private val preferences: UserPreferences,
    @Volatile var okHttpClient: OkHttpClient = defaultOkHttpClient()
) {
    private val _syncStatus = MutableStateFlow<SyncStatus>(SyncStatus.Idle)
    val syncStatus: StateFlow<SyncStatus> = _syncStatus.asStateFlow()

    private val _epgSyncStatus = MutableStateFlow<EpgSyncStatus>(EpgSyncStatus.Idle)
    val epgSyncStatus: StateFlow<EpgSyncStatus> = _epgSyncStatus.asStateFlow()

    val themeMode: Flow<ThemeMode> = preferences.themeMode
    val hideAdultContent: Flow<Boolean> = preferences.hideAdultContent
    val lastChannelId: Flow<String?> = preferences.lastChannelId
    val audioSyncOffsetMs: Flow<Int> = preferences.audioSyncOffsetMs
    val networkSettings: Flow<NetworkSettings> = preferences.networkSettings

    fun observePlaylistSources(): Flow<List<PlaylistSourceEntity>> = tvDao.observePlaylistSources()

    fun observeEpgSources(): Flow<List<EpgSourceEntity>> = tvDao.observeEpgSources()

    fun observeActiveEpgPrograms(nowMs: Long, horizonMs: Long): Flow<List<EpgProgramEntity>> =
        tvDao.observeActiveEpgPrograms(nowMs, horizonMs)

    fun observeEnabledEpgAliases(): Flow<List<EpgChannelAliasEntity>> =
        tvDao.observeEnabledEpgAliases()

    fun observeScheduleForChannelKeys(keys: List<String>, fromMs: Long): Flow<List<EpgProgramEntity>> =
        tvDao.observeScheduleForChannelKeys(keys, fromMs)

    fun observeTotalEnabledChannelCount(hideAdult: Boolean): Flow<Int> =
        tvDao.observeTotalEnabledChannelCount(hideAdult)

    fun observeFilteredChannels(
        query: String,
        category: String?,
        country: String?,
        hideAdult: Boolean,
        limit: Int
    ): Flow<List<ChannelEntity>> =
        tvDao.observeFilteredChannels(query, category, country, hideAdult, limit)

    fun observeFrancophoneChannels(hideAdult: Boolean, limit: Int = 40): Flow<List<ChannelEntity>> =
        tvDao.observeFrancophoneChannels(hideAdult, limit)

    fun observeFavoriteChannels(hideAdult: Boolean): Flow<List<ChannelEntity>> =
        tvDao.observeFavoriteChannels(hideAdult)

    fun observeRecentChannels(hideAdult: Boolean, limit: Int = 20): Flow<List<ChannelEntity>> =
        tvDao.observeRecentChannels(hideAdult, limit)

    fun observeCategorySummaries(hideAdult: Boolean): Flow<List<CategorySummary>> =
        tvDao.observeCategorySummaries(hideAdult)

    fun observeCountrySummaries(hideAdult: Boolean): Flow<List<CountrySummary>> =
        tvDao.observeCountrySummaries(hideAdult)

    suspend fun getChannelById(channelId: String): ChannelEntity? =
        tvDao.getChannelById(channelId)

    suspend fun getRandomChannel(hideAdult: Boolean): ChannelEntity? =
        tvDao.getRandomChannel(hideAdult)

    suspend fun setFavorite(channelId: String, isFavorite: Boolean) {
        tvDao.setFavorite(channelId, isFavorite)
    }

    suspend fun markWatched(channelId: String) {
        val now = System.currentTimeMillis()
        tvDao.markWatched(channelId, now)
        preferences.setLastChannelId(channelId)
    }

    suspend fun setThemeMode(mode: ThemeMode) = preferences.setThemeMode(mode)

    suspend fun setHideAdultContent(hide: Boolean) = preferences.setHideAdultContent(hide)

    suspend fun setAudioSyncOffsetMs(offsetMs: Int) = preferences.setAudioSyncOffsetMs(offsetMs)

    suspend fun setNetworkSettings(settings: NetworkSettings) {
        okHttpClient = StreamNetworkClientFactory.createClient(settings)
        preferences.setNetworkSettings(settings)
    }

    suspend fun findAlternativeMirrors(channel: ChannelEntity, hideAdult: Boolean): List<ChannelEntity> =
        withContext(Dispatchers.IO) {
            val prefix = ChannelMatcher.searchPrefix(channel.name)
            val rawCandidates = tvDao.findMirrorCandidates(
                tvgId = channel.tvgId,
                namePrefix = prefix,
                excludeUrl = channel.streamUrl,
                hideAdult = hideAdult
            )
            rawCandidates.filter { candidate ->
                ChannelMatcher.isEquivalentChannel(channel, candidate)
            }
        }

    suspend fun ensureDefaultSources() {
        val defaults = listOf(
            PlaylistSourceEntity(
                id = SOURCE_FR,
                name = "France — Chaînes gratuites",
                url = "https://iptv-org.github.io/iptv/countries/fr.m3u",
                description = "Chaînes françaises publiques, locales et WebTV gratuites (iptv-org)",
                isEnabled = true,
                isBuiltIn = true
            ),
            PlaylistSourceEntity(
                id = SOURCE_FRA,
                name = "Francophonie — Monde",
                url = "https://iptv-org.github.io/iptv/languages/fra.m3u",
                description = "Chaînes francophones internationales (Belgique, Suisse, Canada, Afrique)",
                isEnabled = true,
                isBuiltIn = true
            ),
            PlaylistSourceEntity(
                id = SOURCE_GLOBAL,
                name = "Catalogue Mondial (iptv-org)",
                url = "https://iptv-org.github.io/iptv/index.category.m3u",
                description = "Plus de 10 000 chaînes TV gratuites du monde entier classées par pays et catégorie",
                isEnabled = true,
                isBuiltIn = true
            )
        )
        tvDao.insertPlaylistSourcesIfAbsent(defaults)
    }

    suspend fun syncAllEnabledSources(forceRefresh: Boolean = false) = withContext(Dispatchers.IO) {
        ensureDefaultSources()
        val sources = tvDao.getAllPlaylistSourcesOnce()
            .filter { it.isEnabled && it.id != SOURCE_CUSTOM_DIRECT }
            .sortedBy { sourcePriority(it.id) }

        if (sources.isEmpty()) {
            _syncStatus.value = SyncStatus.Idle
            return@withContext
        }

        val needsSync = if (forceRefresh) {
            sources
        } else {
            val staleThreshold = System.currentTimeMillis() - 12 * 60 * 60 * 1000L
            sources.filter { it.channelCount == 0 || it.lastSyncedAt < staleThreshold }
        }

        if (needsSync.isEmpty()) {
            _syncStatus.value = SyncStatus.Idle
            return@withContext
        }

        var totalSynced = 0
        var lastErrorMsg: String? = null

        val userStates = tvDao.getUserChannelStates()
            .associate { it.id to (it.isFavorite to it.lastWatchedAt) }

        // Track IDs inserted by higher-priority regional feeds so global feed does not overwrite their richer tags
        val prioritizedIds = HashSet<String>()

        for (source in needsSync) {
            _syncStatus.value = SyncStatus.Syncing(
                sourceName = source.name,
                progressText = "Téléchargement de ${source.name}..."
            )
            try {
                val parsedChannels = fetchAndParseSource(source, userStates)
                val filteredChannels = if (source.id == SOURCE_GLOBAL && prioritizedIds.isNotEmpty()) {
                    parsedChannels.filterNot { prioritizedIds.contains(it.id) }
                } else {
                    if (source.id == SOURCE_FR || source.id == SOURCE_FRA) {
                        parsedChannels.forEach { prioritizedIds.add(it.id) }
                    }
                    parsedChannels
                }

                tvDao.replaceChannelsForPlaylist(source.id, filteredChannels)
                val now = System.currentTimeMillis()
                tvDao.updatePlaylistSyncResult(
                    id = source.id,
                    count = filteredChannels.size,
                    syncedAt = now,
                    error = null
                )
                totalSynced += filteredChannels.size
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "Erreur réseau lors du chargement"
                lastErrorMsg = msg
                tvDao.updatePlaylistSyncResult(
                    id = source.id,
                    count = source.channelCount,
                    syncedAt = source.lastSyncedAt,
                    error = msg
                )
            }
        }

        _syncStatus.value = if (lastErrorMsg != null && totalSynced == 0) {
            SyncStatus.Error(lastErrorMsg)
        } else {
            SyncStatus.Success(totalSynced)
        }
    }

    suspend fun syncSingleSource(sourceId: String) = withContext(Dispatchers.IO) {
        val source = tvDao.getPlaylistSourceById(sourceId) ?: return@withContext
        if (source.id == SOURCE_CUSTOM_DIRECT) return@withContext

        _syncStatus.value = SyncStatus.Syncing(
            sourceName = source.name,
            progressText = "Mise à jour de ${source.name}..."
        )
        try {
            val userStates = tvDao.getUserChannelStates()
                .associate { it.id to (it.isFavorite to it.lastWatchedAt) }
            val channels = fetchAndParseSource(source, userStates)
            tvDao.replaceChannelsForPlaylist(source.id, channels)
            tvDao.updatePlaylistSyncResult(
                id = source.id,
                count = channels.size,
                syncedAt = System.currentTimeMillis(),
                error = null
            )
            _syncStatus.value = SyncStatus.Success(channels.size)
        } catch (e: Exception) {
            val msg = e.localizedMessage ?: "Impossible de charger la playlist"
            tvDao.updatePlaylistSyncResult(
                id = source.id,
                count = source.channelCount,
                syncedAt = source.lastSyncedAt,
                error = msg
            )
            _syncStatus.value = SyncStatus.Error(msg)
        }
    }

    suspend fun addAndSyncPlaylist(name: String, url: String, description: String = "Playlist M3U personnalisée"): Result<Int> =
        withContext(Dispatchers.IO) {
            val trimmedUrl = url.trim()
            if (!trimmedUrl.startsWith("http://") && !trimmedUrl.startsWith("https://")) {
                return@withContext Result.failure(IllegalArgumentException("L'URL doit commencer par http:// ou https://"))
            }
            val id = "custom-${UUID.randomUUID().toString().take(8)}"
            val source = PlaylistSourceEntity(
                id = id,
                name = name.trim().ifBlank { "Playlist TV" },
                url = trimmedUrl,
                description = description,
                isEnabled = true,
                isBuiltIn = false
            )
            tvDao.upsertPlaylistSource(source)

            _syncStatus.value = SyncStatus.Syncing(source.name, "Importation de ${source.name}...")
            return@withContext try {
                val userStates = tvDao.getUserChannelStates()
                    .associate { it.id to (it.isFavorite to it.lastWatchedAt) }
                val channels = fetchAndParseSource(source, userStates)
                if (channels.isEmpty()) {
                    tvDao.deletePlaylistAndChannels(id)
                    _syncStatus.value = SyncStatus.Error("Aucune chaîne valide trouvée dans ce fichier M3U.")
                    Result.failure(IllegalStateException("Aucune chaîne valide trouvée dans cette playlist."))
                } else {
                    tvDao.replaceChannelsForPlaylist(id, channels)
                    tvDao.updatePlaylistSyncResult(
                        id = id,
                        count = channels.size,
                        syncedAt = System.currentTimeMillis(),
                        error = null
                    )
                    _syncStatus.value = SyncStatus.Success(channels.size)
                    Result.success(channels.size)
                }
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "Erreur lors du téléchargement"
                tvDao.updatePlaylistSyncResult(id, 0, 0L, msg)
                _syncStatus.value = SyncStatus.Error(msg)
                Result.failure(e)
            }
        }

    suspend fun addDirectChannel(
        name: String,
        streamUrl: String,
        category: String,
        country: String
    ): Result<ChannelEntity> = withContext(Dispatchers.IO) {
        val cleanUrl = streamUrl.trim()
        if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) {
            return@withContext Result.failure(IllegalArgumentException("L'URL du flux doit commencer par http:// ou https://"))
        }
        val existingSource = tvDao.getPlaylistSourceById(SOURCE_CUSTOM_DIRECT)
        if (existingSource == null) {
            tvDao.upsertPlaylistSource(
                PlaylistSourceEntity(
                    id = SOURCE_CUSTOM_DIRECT,
                    name = "Mes flux directs",
                    url = "local://direct",
                    description = "Chaînes ajoutées manuellement par URL",
                    isEnabled = true,
                    isBuiltIn = false,
                    channelCount = 1,
                    lastSyncedAt = System.currentTimeMillis()
                )
            )
        } else {
            tvDao.updatePlaylistSyncResult(
                id = SOURCE_CUSTOM_DIRECT,
                count = existingSource.channelCount + 1,
                syncedAt = System.currentTimeMillis(),
                error = null
            )
        }

        val (mappedCountry, flag) = CountryMapper.mapCountry(country.ifBlank { "France" })
        val channel = ChannelEntity(
            id = M3uParser.deterministicId(cleanUrl),
            name = name.trim().ifBlank { "Chaîne directe" },
            streamUrl = cleanUrl,
            category = category.ifBlank { "Généraliste" },
            country = mappedCountry,
            countryFlag = flag,
            playlistId = SOURCE_CUSTOM_DIRECT,
            isFavorite = true
        )
        tvDao.insertSingleChannel(channel)
        Result.success(channel)
    }

    suspend fun togglePlaylistEnabled(source: PlaylistSourceEntity) {
        val newEnabled = !source.isEnabled
        tvDao.setPlaylistEnabled(source.id, newEnabled)
        if (newEnabled && source.channelCount == 0 && source.id != SOURCE_CUSTOM_DIRECT) {
            syncSingleSource(source.id)
        }
    }

    suspend fun deleteCustomPlaylist(sourceId: String) {
        tvDao.deletePlaylistAndChannels(sourceId)
    }

    fun clearSyncBanner() {
        _syncStatus.value = SyncStatus.Idle
    }

    fun clearEpgSyncBanner() {
        _epgSyncStatus.value = EpgSyncStatus.Idle
    }

    suspend fun ensureDefaultEpgSources() {
        val defaults = listOf(
            EpgSourceEntity(
                id = EPG_SOURCE_FR_TNT,
                name = "Guide TV — France TNT (xmltvfr)",
                url = "https://xmltvfr.fr/xmltv/xmltv_tnt.xml.gz",
                description = "Programmes officiels des chaînes TNT françaises (XMLTV compressé)",
                isEnabled = true,
                isBuiltIn = true
            ),
            EpgSourceEntity(
                id = EPG_SOURCE_FR_SHARE,
                name = "Guide TV — France Étendu (epgshare)",
                url = "https://epgshare01.online/epgshare01/epg_ripper_FR1.xml.gz",
                description = "Grille étendue pour chaînes françaises câble et thématiques",
                isEnabled = false,
                isBuiltIn = true
            )
        )
        tvDao.insertEpgSourcesIfAbsent(defaults)
    }

    suspend fun syncAllEnabledEpgSources(forceRefresh: Boolean = false) = withContext(Dispatchers.IO) {
        ensureDefaultEpgSources()
        val now = System.currentTimeMillis()
        runCatching { tvDao.pruneExpiredEpgPrograms(now - 2 * 60 * 60 * 1000L) }

        val sources = tvDao.getAllEpgSourcesOnce().filter { it.isEnabled }
        if (sources.isEmpty()) {
            _epgSyncStatus.value = EpgSyncStatus.Idle
            return@withContext
        }

        val staleThreshold = now - 6 * 60 * 60 * 1000L
        val needsSync = if (forceRefresh) {
            sources
        } else {
            sources.filter { it.programCount == 0 || it.lastSyncedAt < staleThreshold }
        }

        if (needsSync.isEmpty()) {
            _epgSyncStatus.value = EpgSyncStatus.Idle
            return@withContext
        }

        var totalPrograms = 0
        var lastErrorMsg: String? = null

        for (source in needsSync) {
            _epgSyncStatus.value = EpgSyncStatus.Syncing(
                sourceName = source.name,
                progressText = "Récupération du guide TV (${source.name})..."
            )
            try {
                val parsed = fetchAndParseEpgSource(source)
                tvDao.replaceEpgDataForSource(
                    sourceId = source.id,
                    programs = parsed.programs,
                    aliases = parsed.aliases
                )
                tvDao.updateEpgSyncResult(
                    id = source.id,
                    count = parsed.programs.size,
                    syncedAt = System.currentTimeMillis(),
                    error = null
                )
                totalPrograms += parsed.programs.size
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "Erreur lors du téléchargement EPG"
                lastErrorMsg = msg
                tvDao.updateEpgSyncResult(
                    id = source.id,
                    count = source.programCount,
                    syncedAt = source.lastSyncedAt,
                    error = msg
                )
            }
        }

        _epgSyncStatus.value = if (lastErrorMsg != null && totalPrograms == 0) {
            EpgSyncStatus.Error(lastErrorMsg)
        } else {
            EpgSyncStatus.Success(totalPrograms)
        }
    }

    suspend fun syncSingleEpgSource(sourceId: String) = withContext(Dispatchers.IO) {
        val source = tvDao.getEpgSourceById(sourceId) ?: return@withContext
        _epgSyncStatus.value = EpgSyncStatus.Syncing(
            sourceName = source.name,
            progressText = "Actualisation du guide (${source.name})..."
        )
        try {
            val parsed = fetchAndParseEpgSource(source)
            tvDao.replaceEpgDataForSource(
                sourceId = source.id,
                programs = parsed.programs,
                aliases = parsed.aliases
            )
            tvDao.updateEpgSyncResult(
                id = source.id,
                count = parsed.programs.size,
                syncedAt = System.currentTimeMillis(),
                error = null
            )
            _epgSyncStatus.value = EpgSyncStatus.Success(parsed.programs.size)
        } catch (e: Exception) {
            val msg = e.localizedMessage ?: "Impossible de lire ce fichier XMLTV"
            tvDao.updateEpgSyncResult(
                id = source.id,
                count = source.programCount,
                syncedAt = source.lastSyncedAt,
                error = msg
            )
            _epgSyncStatus.value = EpgSyncStatus.Error(msg)
        }
    }

    suspend fun addAndSyncEpgSource(
        name: String,
        url: String,
        description: String = "Guide TV XMLTV personnalisé"
    ): Result<Int> = withContext(Dispatchers.IO) {
        val trimmedUrl = url.trim()
        if (!trimmedUrl.startsWith("http://") && !trimmedUrl.startsWith("https://")) {
            return@withContext Result.failure(IllegalArgumentException("L'URL XMLTV doit commencer par http:// ou https://"))
        }

        val existing = tvDao.getEpgSourceByUrl(trimmedUrl)
        val id = existing?.id ?: "epg-${UUID.randomUUID().toString().take(8)}"
        val source = EpgSourceEntity(
            id = id,
            name = name.trim().ifBlank { existing?.name ?: "Guide XMLTV" },
            url = trimmedUrl,
            description = description,
            isEnabled = true,
            isBuiltIn = existing?.isBuiltIn ?: false
        )
        tvDao.upsertEpgSource(source)

        _epgSyncStatus.value = EpgSyncStatus.Syncing(source.name, "Analyse XMLTV (${source.name})...")
        return@withContext try {
            val parsed = fetchAndParseEpgSource(source)
            if (parsed.programs.isEmpty()) {
                if (existing == null) {
                    tvDao.deleteEpgSourceAndData(id)
                }
                _epgSyncStatus.value = EpgSyncStatus.Error("Aucun programme valide trouvé dans ce XMLTV.")
                Result.failure(IllegalStateException("Aucun programme valide trouvé dans ce XMLTV."))
            } else {
                tvDao.replaceEpgDataForSource(id, parsed.programs, parsed.aliases)
                tvDao.updateEpgSyncResult(
                    id = id,
                    count = parsed.programs.size,
                    syncedAt = System.currentTimeMillis(),
                    error = null
                )
                _epgSyncStatus.value = EpgSyncStatus.Success(parsed.programs.size)
                Result.success(parsed.programs.size)
            }
        } catch (e: Exception) {
            val msg = e.localizedMessage ?: "Erreur lors du téléchargement XMLTV"
            tvDao.updateEpgSyncResult(id, existing?.programCount ?: 0, existing?.lastSyncedAt ?: 0L, msg)
            _epgSyncStatus.value = EpgSyncStatus.Error(msg)
            Result.failure(e)
        }
    }

    suspend fun toggleEpgSourceEnabled(source: EpgSourceEntity) {
        val nextEnabled = !source.isEnabled
        tvDao.setEpgSourceEnabled(source.id, nextEnabled)
        if (nextEnabled && source.programCount == 0) {
            syncSingleEpgSource(source.id)
        }
    }

    suspend fun deleteCustomEpgSource(sourceId: String) {
        tvDao.deleteEpgSourceAndData(sourceId)
    }

    private suspend fun fetchAndParseEpgSource(source: EpgSourceEntity) = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(source.url)
            .header("User-Agent", "LibreTV/1.0 (Android)")
            .build()
        okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("HTTP ${response.code} pour ${source.url}")
            }
            val body = response.body ?: throw IllegalStateException("Réponse XMLTV vide")
            XmltvParser.parse(
                inputStream = body.byteStream(),
                sourceId = source.id
            )
        }
    }

    private suspend fun fetchAndParseSource(
        source: PlaylistSourceEntity,
        userStates: Map<String, Pair<Boolean, Long>>
    ): List<ChannelEntity> {
        val countryIndex: Map<String, Pair<String, String>> = if (source.id == SOURCE_GLOBAL) {
            try {
                downloadBytes("https://iptv-org.github.io/iptv/index.country.m3u").let { bytes ->
                    M3uParser.parseCountryIndex(ByteArrayInputStream(bytes))
                }
            } catch (_: Exception) {
                emptyMap()
            }
        } else {
            emptyMap()
        }

        val mainBytes = downloadBytes(source.url)

        // Auto-discover embedded XMLTV EPG URLs (url-tvg / x-tvg-url) inside M3U header
        val discoveredEpgUrls = runCatching {
            M3uParser.extractEpgUrls(ByteArrayInputStream(mainBytes))
        }.getOrDefault(emptyList())
        for (epgUrl in discoveredEpgUrls) {
            if (tvDao.getEpgSourceByUrl(epgUrl) == null) {
                val autoId = "epg-m3u-${M3uParser.deterministicId(epgUrl).take(8)}"
                tvDao.insertEpgSourcesIfAbsent(
                    listOf(
                        EpgSourceEntity(
                            id = autoId,
                            name = "Guide TV (${source.name})",
                            url = epgUrl,
                            description = "Guide XMLTV détecté dans la playlist ${source.name}",
                            isEnabled = true,
                            isBuiltIn = false
                        )
                    )
                )
            }
        }

        val defaultCountry = when (source.id) {
            SOURCE_FR -> "France"
            else -> null
        }
        return M3uParser.parse(
            inputStream = ByteArrayInputStream(mainBytes),
            playlistId = source.id,
            defaultCountry = defaultCountry,
            countryByStreamUrl = countryIndex,
            existingStates = userStates
        )
    }

    private fun downloadBytes(url: String): ByteArray {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "LibreTV/1.0 (Android)")
            .build()
        okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("HTTP ${response.code} pour $url")
            }
            return response.body?.bytes() ?: ByteArray(0)
        }
    }

    private fun sourcePriority(id: String): Int = when (id) {
        SOURCE_FR -> 0
        SOURCE_FRA -> 1
        SOURCE_GLOBAL -> 2
        else -> 3
    }

    companion object {
        const val SOURCE_FR = "iptv-org-fr"
        const val SOURCE_FRA = "iptv-org-fra"
        const val SOURCE_GLOBAL = "iptv-org-global"
        const val SOURCE_CUSTOM_DIRECT = "custom-direct"

        const val EPG_SOURCE_FR_TNT = "epg-xmltvfr-tnt"
        const val EPG_SOURCE_FR_SHARE = "epg-epgshare-fr"

        val PRESET_EPG_SOURCES = listOf(
            PresetEpgSource(
                id = "epg-preset-fr-full",
                name = "France Complet (xmltvfr)",
                url = "https://xmltvfr.fr/xmltv/xmltv_fr.xml.gz",
                description = "Toutes les chaînes françaises TNT, câble et satellite"
            ),
            PresetEpgSource(
                id = "epg-preset-be",
                name = "Belgique (epgshare)",
                url = "https://epgshare01.online/epgshare01/epg_ripper_BE1.xml.gz",
                description = "Programmes des chaînes belges francophones & néerlandophones"
            ),
            PresetEpgSource(
                id = "epg-preset-ch",
                name = "Suisse (epgshare)",
                url = "https://epgshare01.online/epgshare01/epg_ripper_CH1.xml.gz",
                description = "Programmes TV des chaînes suisses (RTS, SRF, RSI)"
            ),
            PresetEpgSource(
                id = "epg-preset-ca",
                name = "Canada (epgshare)",
                url = "https://epgshare01.online/epgshare01/epg_ripper_CA2.xml.gz",
                description = "Programmes TV canadiens et québécois"
            )
        )

        val PRESET_SOURCES = listOf(
            PresetPlaylist(
                id = "preset-free-tv",
                name = "Free-TV (Flux ouverts & miroirs)",
                url = "https://raw.githubusercontent.com/Free-TV/IPTV/master/playlist.m3u8",
                description = "Sélection internationale de chaînes publiques gratuites et miroirs non restreints"
            ),
            PresetPlaylist(
                id = "preset-be",
                name = "Belgique (iptv-org)",
                url = "https://iptv-org.github.io/iptv/countries/be.m3u",
                description = "Chaînes belges gratuites"
            ),
            PresetPlaylist(
                id = "preset-ch",
                name = "Suisse (iptv-org)",
                url = "https://iptv-org.github.io/iptv/countries/ch.m3u",
                description = "Chaînes suisses gratuites"
            ),
            PresetPlaylist(
                id = "preset-ca",
                name = "Canada (iptv-org)",
                url = "https://iptv-org.github.io/iptv/countries/ca.m3u",
                description = "Chaînes canadiennes et québécoises"
            ),
            PresetPlaylist(
                id = "preset-ma",
                name = "Maroc (iptv-org)",
                url = "https://iptv-org.github.io/iptv/countries/ma.m3u",
                description = "Chaînes marocaines en direct"
            ),
            PresetPlaylist(
                id = "preset-sports",
                name = "Sport Mondial (iptv-org)",
                url = "https://iptv-org.github.io/iptv/categories/sports.m3u",
                description = "Chaînes sportives gratuites du monde"
            ),
            PresetPlaylist(
                id = "preset-news",
                name = "Info & Actualités (iptv-org)",
                url = "https://iptv-org.github.io/iptv/categories/news.m3u",
                description = "Chaînes d'information internationale 24/7"
            ),
            PresetPlaylist(
                id = "preset-movies",
                name = "Cinéma & Classiques (iptv-org)",
                url = "https://iptv-org.github.io/iptv/categories/movies.m3u",
                description = "Chaînes cinéma et films gratuits"
            ),
            PresetPlaylist(
                id = "preset-music",
                name = "Musique TV (iptv-org)",
                url = "https://iptv-org.github.io/iptv/categories/music.m3u",
                description = "Clips musicaux et concerts en continu"
            )
        )

        fun defaultOkHttpClient(): OkHttpClient =
            StreamNetworkClientFactory.createClient(NetworkSettings())
    }
}
