package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.TvDatabase
import com.example.data.local.UserPreferences
import com.example.data.model.CategorySummary
import com.example.data.model.ChannelEntity
import com.example.data.model.ChannelEpgSummary
import com.example.data.model.CountrySummary
import com.example.data.model.EpgChannelAliasEntity
import com.example.data.model.EpgProgramEntity
import com.example.data.model.EpgSourceEntity
import com.example.data.model.EpgSyncStatus
import com.example.data.model.NetworkSettings
import com.example.data.model.PlaylistSourceEntity
import com.example.data.model.SyncStatus
import com.example.data.model.ThemeMode
import com.example.data.parser.XmltvParser
import com.example.data.repository.TvRepository
import com.example.network.StreamNetworkClientFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient

data class CatalogFilters(
    val query: String = "",
    val selectedCategory: String? = null,
    val selectedCountry: String? = null,
    val pageLimit: Int = 600
)

@OptIn(ExperimentalCoroutinesApi::class)
class TvViewModel(application: Application) : AndroidViewModel(application) {

    private val database = TvDatabase.getInstance(application)
    private val preferences = UserPreferences(application)
    val repository = TvRepository(database.tvDao(), preferences)

    private val _filters = MutableStateFlow(CatalogFilters())
    val filters: StateFlow<CatalogFilters> = _filters.asStateFlow()

    private val _homeSelectedCategory = MutableStateFlow<String?>(null)
    val homeSelectedCategory: StateFlow<String?> = _homeSelectedCategory.asStateFlow()

    private val _activeChannel = MutableStateFlow<ChannelEntity?>(null)
    val activeChannel: StateFlow<ChannelEntity?> = _activeChannel.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    val themeMode: StateFlow<ThemeMode> = repository.themeMode.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        ThemeMode.DARK
    )

    val hideAdultContent: StateFlow<Boolean> = repository.hideAdultContent.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        true
    )

    val audioSyncOffsetMs: StateFlow<Int> = repository.audioSyncOffsetMs.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        0
    )

    val networkSettings: StateFlow<NetworkSettings> = repository.networkSettings.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        NetworkSettings()
    )

    val okHttpClient: StateFlow<OkHttpClient> = repository.networkSettings
        .map { settings ->
            StreamNetworkClientFactory.createClient(settings).also { client ->
                repository.okHttpClient = client
            }
        }
        .stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            repository.okHttpClient
        )

    val syncStatus: StateFlow<SyncStatus> = repository.syncStatus
    val epgSyncStatus: StateFlow<EpgSyncStatus> = repository.epgSyncStatus

    val playlistSources: StateFlow<List<PlaylistSourceEntity>> =
        repository.observePlaylistSources().stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            emptyList()
        )

    val epgSources: StateFlow<List<EpgSourceEntity>> =
        repository.observeEpgSources().stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            emptyList()
        )

    val totalChannelCount: StateFlow<Int> = hideAdultContent
        .flatMapLatest { hide -> repository.observeTotalEnabledChannelCount(hide) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val francophoneChannels: StateFlow<List<ChannelEntity>> = hideAdultContent
        .flatMapLatest { hide -> repository.observeFrancophoneChannels(hide, 50) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentChannels: StateFlow<List<ChannelEntity>> = hideAdultContent
        .flatMapLatest { hide -> repository.observeRecentChannels(hide, 20) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoriteChannels: StateFlow<List<ChannelEntity>> = hideAdultContent
        .flatMapLatest { hide -> repository.observeFavoriteChannels(hide) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val categorySummaries: StateFlow<List<CategorySummary>> = hideAdultContent
        .flatMapLatest { hide -> repository.observeCategorySummaries(hide) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val countrySummaries: StateFlow<List<CountrySummary>> = hideAdultContent
        .flatMapLatest { hide -> repository.observeCountrySummaries(hide) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val homeCategoryChannels: StateFlow<List<ChannelEntity>> = combine(
        _homeSelectedCategory,
        hideAdultContent
    ) { category, hide -> category to hide }
        .flatMapLatest { (category, hide) ->
            repository.observeFilteredChannels(
                query = "",
                category = category,
                country = null,
                hideAdult = hide,
                limit = 24
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredChannels: StateFlow<List<ChannelEntity>> = combine(
        _filters,
        hideAdultContent
    ) { f, hide -> f to hide }
        .flatMapLatest { (f, hide) ->
            val effectiveLimit = if (
                f.query.isNotBlank() || f.selectedCategory != null || f.selectedCountry != null
            ) {
                maxOf(f.pageLimit, 2000)
            } else {
                f.pageLimit
            }
            repository.observeFilteredChannels(
                query = f.query.trim(),
                category = f.selectedCategory,
                country = f.selectedCountry,
                hideAdult = hide,
                limit = effectiveLimit
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val epgTickerFlow: Flow<Long> = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(30_000L)
        }
    }

    val currentTimeMs: StateFlow<Long> = epgTickerFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        System.currentTimeMillis()
    )

    private val enabledEpgAliases: StateFlow<List<EpgChannelAliasEntity>> =
        repository.observeEnabledEpgAliases()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val activeEpgPrograms: StateFlow<List<EpgProgramEntity>> =
        currentTimeMs
            .map { now -> (now / 300_000L) * 300_000L } // Re-query Room at 5-minute buckets
            .flatMapLatest { bucketMs ->
                repository.observeActiveEpgPrograms(
                    nowMs = bucketMs - 5 * 60_000L,
                    horizonMs = bucketMs + 8 * 60 * 60_000L
                )
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val visibleChannelPool: Flow<List<ChannelEntity>> = combine(
        francophoneChannels,
        recentChannels,
        favoriteChannels,
        homeCategoryChannels,
        filteredChannels
    ) { fr, rec, fav, homeCat, filtered ->
        val map = LinkedHashMap<String, ChannelEntity>(fr.size + filtered.size)
        fr.forEach { map[it.id] = it }
        rec.forEach { map[it.id] = it }
        fav.forEach { map[it.id] = it }
        homeCat.forEach { map[it.id] = it }
        filtered.forEach { map[it.id] = it }
        map.values.toList()
    }

    val epgNowNextByChannelId: StateFlow<Map<String, ChannelEpgSummary>> = combine(
        visibleChannelPool,
        activeEpgPrograms,
        enabledEpgAliases,
        currentTimeMs
    ) { channels, programs, aliases, now ->
        XmltvParser.buildNowNextMap(channels, programs, aliases, now)
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val activeChannelEpg: StateFlow<ChannelEpgSummary?> = combine(
        _activeChannel,
        activeEpgPrograms,
        enabledEpgAliases,
        currentTimeMs
    ) { channel, programs, aliases, now ->
        if (channel == null) null
        else XmltvParser.buildNowNextMap(listOf(channel), programs, aliases, now)[channel.id]
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val activeChannelSchedule: StateFlow<List<EpgProgramEntity>> = combine(
        _activeChannel,
        enabledEpgAliases,
        currentTimeMs.map { now -> (now / 300_000L) * 300_000L }
    ) { channel, aliases, bucketMs ->
        Triple(channel, aliases, bucketMs)
    }
        .flatMapLatest { (channel, aliases, bucketMs) ->
            if (channel == null) {
                flowOf(emptyList())
            } else {
                val aliasMap = HashMap<String, MutableSet<String>>(aliases.size)
                for (a in aliases) {
                    aliasMap.getOrPut(a.aliasKey) { HashSet() }.add(a.channelKey)
                }
                val keys = XmltvParser.resolveCandidateKeys(channel, aliasMap)
                if (keys.isEmpty()) {
                    flowOf(emptyList())
                } else {
                    repository.observeScheduleForChannelKeys(keys, bucketMs - 30 * 60_000L)
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            repository.syncAllEnabledSources(forceRefresh = false)
            repository.syncAllEnabledEpgSources(forceRefresh = false)
        }
    }

    fun refreshAllSources() {
        viewModelScope.launch {
            repository.syncAllEnabledSources(forceRefresh = true)
            repository.syncAllEnabledEpgSources(forceRefresh = true)
        }
    }

    fun refreshSource(sourceId: String) {
        viewModelScope.launch {
            repository.syncSingleSource(sourceId)
            repository.syncAllEnabledEpgSources(forceRefresh = false)
        }
    }

    fun refreshAllEpg() {
        viewModelScope.launch {
            repository.syncAllEnabledEpgSources(forceRefresh = true)
        }
    }

    fun refreshEpgSource(sourceId: String) {
        viewModelScope.launch {
            repository.syncSingleEpgSource(sourceId)
        }
    }

    fun addCustomEpgSource(name: String, url: String) {
        viewModelScope.launch {
            val result = repository.addAndSyncEpgSource(name, url)
            result.onSuccess { count ->
                _actionMessage.value = "$count programmes TV chargés depuis « ${name.ifBlank { "Guide XMLTV" }} »"
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Échec du chargement XMLTV"
            }
        }
    }

    fun toggleEpgSource(source: EpgSourceEntity) {
        viewModelScope.launch {
            repository.toggleEpgSourceEnabled(source)
        }
    }

    fun deleteCustomEpgSource(sourceId: String) {
        viewModelScope.launch {
            repository.deleteCustomEpgSource(sourceId)
            _actionMessage.value = "Source EPG supprimée"
        }
    }

    fun setSearchQuery(query: String) {
        _filters.value = _filters.value.copy(query = query)
    }

    fun selectCategory(category: String?) {
        if (category == null) {
            _filters.value = _filters.value.copy(selectedCategory = null)
        } else {
            val current = _filters.value.selectedCategory
            _filters.value = _filters.value.copy(
                selectedCategory = if (current == category) null else category
            )
        }
    }

    fun selectHomeCategory(category: String?) {
        _homeSelectedCategory.value = category
    }

    fun applyCategoryAndResetSearch(category: String) {
        _filters.value = CatalogFilters(selectedCategory = category)
    }

    fun selectCountry(country: String?) {
        _filters.value = _filters.value.copy(selectedCountry = country)
    }

    fun applyCountryAndReset(country: String) {
        _filters.value = CatalogFilters(selectedCountry = country)
    }

    fun clearAllFilters() {
        _filters.value = CatalogFilters()
    }

    fun loadMoreChannels() {
        _filters.value = _filters.value.copy(pageLimit = _filters.value.pageLimit + 600)
    }

    fun openChannel(channel: ChannelEntity) {
        _activeChannel.value = channel
        viewModelScope.launch {
            repository.markWatched(channel.id)
        }
    }

    fun openChannelById(channelId: String) {
        viewModelScope.launch {
            val channel = repository.getChannelById(channelId)
            if (channel != null) {
                _activeChannel.value = channel
                repository.markWatched(channel.id)
            }
        }
    }

    fun zapRandomChannel(onFound: (ChannelEntity) -> Unit) {
        viewModelScope.launch {
            val random = repository.getRandomChannel(hideAdultContent.value)
            if (random != null) {
                openChannel(random)
                onFound(random)
            } else {
                _actionMessage.value = "Aucune chaîne disponible pour le zapping."
            }
        }
    }

    fun getAdjacentChannel(offset: Int): ChannelEntity? {
        val current = _activeChannel.value ?: return null
        val pool = filteredChannels.value.ifEmpty { francophoneChannels.value }
        if (pool.isEmpty()) return null
        val index = pool.indexOfFirst { it.id == current.id }
        val nextIndex = if (index < 0) 0 else (index + offset + pool.size) % pool.size
        return pool[nextIndex]
    }

    fun toggleFavorite(channel: ChannelEntity) {
        val nextFav = !channel.isFavorite
        if (_activeChannel.value?.id == channel.id) {
            _activeChannel.value = channel.copy(isFavorite = nextFav)
        }
        viewModelScope.launch {
            repository.setFavorite(channel.id, nextFav)
        }
    }

    fun addCustomPlaylist(name: String, url: String) {
        viewModelScope.launch {
            val result = repository.addAndSyncPlaylist(name, url)
            result.onSuccess { count ->
                _actionMessage.value = "$count chaînes importées depuis « $name »"
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Échec de l'importation M3U"
            }
        }
    }

    fun addDirectChannel(
        name: String,
        url: String,
        category: String,
        country: String,
        onAdded: (ChannelEntity) -> Unit
    ) {
        viewModelScope.launch {
            val result = repository.addDirectChannel(name, url, category, country)
            result.onSuccess { channel ->
                _actionMessage.value = "Chaîne « ${channel.name} » ajoutée aux favoris"
                onAdded(channel)
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "URL invalide"
            }
        }
    }

    fun togglePlaylistEnabled(source: PlaylistSourceEntity) {
        viewModelScope.launch {
            repository.togglePlaylistEnabled(source)
        }
    }

    fun deleteCustomPlaylist(sourceId: String) {
        viewModelScope.launch {
            repository.deleteCustomPlaylist(sourceId)
            _actionMessage.value = "Source supprimée"
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            repository.setThemeMode(mode)
        }
    }

    fun setHideAdultContent(hide: Boolean) {
        viewModelScope.launch {
            repository.setHideAdultContent(hide)
        }
    }

    fun setAudioSyncOffsetMs(offsetMs: Int) {
        viewModelScope.launch {
            repository.setAudioSyncOffsetMs(offsetMs.coerceIn(-500, 500))
        }
    }

    fun updateNetworkSettings(settings: NetworkSettings) {
        viewModelScope.launch {
            repository.setNetworkSettings(settings)
            _actionMessage.value = "Paramètres réseau appliqués"
        }
    }

    suspend fun findAlternativeMirrors(channel: ChannelEntity): List<ChannelEntity> =
        repository.findAlternativeMirrors(channel, hideAdultContent.value)

    fun dismissActionMessage() {
        _actionMessage.value = null
    }

    fun dismissSyncBanner() {
        repository.clearSyncBanner()
    }
}
