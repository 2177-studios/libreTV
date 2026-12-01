package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CategorySummary
import com.example.data.model.ChannelEntity
import com.example.data.model.ChannelEpgSummary
import com.example.data.model.CountrySummary
import com.example.data.model.SyncStatus
import com.example.data.model.ThemeMode
import com.example.ui.components.ChannelGridCard
import com.example.ui.components.EmptyTvState
import com.example.ui.components.LivePulseBadge

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    totalChannelCount: Int,
    francophoneChannels: List<ChannelEntity>,
    recentChannels: List<ChannelEntity>,
    categories: List<CategorySummary>,
    selectedHomeCategory: String?,
    homeCategoryChannels: List<ChannelEntity>,
    countries: List<CountrySummary>,
    syncStatus: SyncStatus,
    themeMode: ThemeMode,
    epgNowNextMap: Map<String, ChannelEpgSummary> = emptyMap(),
    nowMs: Long = System.currentTimeMillis(),
    onThemeModeChange: (ThemeMode) -> Unit,
    onPlayChannel: (ChannelEntity) -> Unit,
    onToggleFavorite: (ChannelEntity) -> Unit,
    onZapRandom: () -> Unit,
    onRefreshSources: () -> Unit,
    onOpenCatalog: () -> Unit,
    onSelectHomeCategory: (String?) -> Unit,
    onOpenCategoryInCatalog: (String) -> Unit,
    onSelectCountry: (String) -> Unit,
    onOpenSources: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showAppearanceSheet by remember { mutableStateOf(false) }
    val isDarkActive = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 1040.dp),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            item {
                HeroBroadcastBanner(
                    totalChannelCount = totalChannelCount,
                    syncStatus = syncStatus,
                    isDarkActive = isDarkActive,
                    onZapRandom = onZapRandom,
                    onOpenCatalog = onOpenCatalog,
                    onRefreshSources = onRefreshSources,
                    onOpenAppearance = { showAppearanceSheet = true }
                )
            }

            if (syncStatus is SyncStatus.Syncing) {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        ),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                                Text(
                                    text = syncStatus.progressText,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            }

            if (recentChannels.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = "Récemment regardées",
                        actionLabel = "Tout voir",
                        onActionClick = onOpenCatalog
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(recentChannels, key = { "recent_${it.id}" }) { channel ->
                            ChannelGridCard(
                                channel = channel,
                                epgSummary = epgNowNextMap[channel.id],
                                nowMs = nowMs,
                                onPlayClick = { onPlayChannel(channel) },
                                onToggleFavorite = { onToggleFavorite(channel) },
                                modifier = Modifier.width(166.dp)
                            )
                        }
                    }
                }
            }

            item {
                SectionHeader(
                    title = "Chaînes Francophones",
                    actionLabel = "Explorer",
                    onActionClick = { onSelectCountry("France") }
                )
                Spacer(modifier = Modifier.height(10.dp))
                if (francophoneChannels.isEmpty()) {
                    if (syncStatus is SyncStatus.Syncing) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Chargement des chaînes françaises et francophones...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        EmptyTvState(
                            title = "Aucune chaîne chargée",
                            subtitle = "Appuyez sur Actualiser pour récupérer les flux TV gratuits publics.",
                            actionButton = {
                                Button(
                                    onClick = onRefreshSources,
                                    modifier = Modifier.testTag("empty_home_refresh_button")
                                ) {
                                    Icon(Icons.Filled.Refresh, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Charger les chaînes")
                                }
                            }
                        )
                    }
                } else {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(francophoneChannels.take(20), key = { "fr_${it.id}" }) { channel ->
                            ChannelGridCard(
                                channel = channel,
                                epgSummary = epgNowNextMap[channel.id],
                                nowMs = nowMs,
                                onPlayClick = { onPlayChannel(channel) },
                                onToggleFavorite = { onToggleFavorite(channel) },
                                modifier = Modifier.width(166.dp)
                            )
                        }
                    }
                }
            }

            if (categories.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = "Par genre",
                        actionLabel = if (selectedHomeCategory != null) "Tout voir" else "Catalogue",
                        onActionClick = {
                            if (selectedHomeCategory != null) {
                                onOpenCategoryInCatalog(selectedHomeCategory)
                            } else {
                                onOpenCatalog()
                            }
                        }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            FilterChip(
                                selected = selectedHomeCategory == null,
                                onClick = { onSelectHomeCategory(null) },
                                label = { Text("Toutes") },
                                modifier = Modifier.testTag("home_genre_chip_all")
                            )
                        }
                        items(categories, key = { "home_genre_${it.category}" }) { cat ->
                            FilterChip(
                                selected = selectedHomeCategory == cat.category,
                                onClick = { onSelectHomeCategory(cat.category) },
                                label = { Text("${cat.category} (${cat.count})") },
                                modifier = Modifier.testTag("home_genre_chip_${cat.category}")
                            )
                        }
                    }

                    if (homeCategoryChannels.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(homeCategoryChannels, key = { "genre_card_${it.id}" }) { channel ->
                                ChannelGridCard(
                                    channel = channel,
                                    epgSummary = epgNowNextMap[channel.id],
                                    nowMs = nowMs,
                                    onPlayClick = { onPlayChannel(channel) },
                                    onToggleFavorite = { onToggleFavorite(channel) },
                                    modifier = Modifier.width(166.dp)
                                )
                            }
                        }
                    }
                }

                item {
                    SectionHeader(
                        title = "Thématiques",
                        actionLabel = "Catalogue",
                        onActionClick = onOpenCatalog
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(categories, key = { "cat_${it.category}" }) { cat ->
                            CategoryTile(
                                summary = cat,
                                onClick = { onOpenCategoryInCatalog(cat.category) }
                            )
                        }
                    }
                }
            }

            if (countries.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = "TV du Monde entier",
                        actionLabel = "${countries.size} pays",
                        onActionClick = onOpenCatalog
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(countries.take(24), key = { "country_${it.country}" }) { country ->
                            CountryTile(
                                summary = country,
                                onClick = { onSelectCountry(country.country) }
                            )
                        }
                    }
                }
            }

            item {
                Card(
                    onClick = onOpenSources,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("home_add_source_card"),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Public,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Encore plus de chaînes ?",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Ajoutez n'importe quelle playlist M3U gratuite ou un flux direct dans Sources.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Ouvrir les sources",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }

    if (showAppearanceSheet) {
        ModalBottomSheet(onDismissRequest = { showAppearanceSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Confort nocturne & Thème",
                    style = MaterialTheme.typography.headlineSmall
                )
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = if (isDarkActive) Icons.Filled.DarkMode else Icons.Outlined.LightMode,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text(
                                    text = "Mode sombre global",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Réduit la fatigue visuelle lors du visionnage nocturne.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Switch(
                            checked = isDarkActive,
                            onCheckedChange = { enabled ->
                                onThemeModeChange(if (enabled) ThemeMode.DARK else ThemeMode.LIGHT)
                            },
                            modifier = Modifier.testTag("home_dark_mode_switch")
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        ThemeMode.DARK to "Sombre",
                        ThemeMode.LIGHT to "Clair",
                        ThemeMode.SYSTEM to "Système"
                    ).forEach { (mode, label) ->
                        FilterChip(
                            selected = themeMode == mode,
                            onClick = { onThemeModeChange(mode) },
                            label = { Text(label) },
                            modifier = Modifier.testTag("home_theme_chip_${mode.name.lowercase()}")
                        )
                    }
                }

                OutlinedButton(
                    onClick = {
                        showAppearanceSheet = false
                        onOpenSources()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Tous les paramètres & Sources")
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HeroBroadcastBanner(
    totalChannelCount: Int,
    syncStatus: SyncStatus,
    isDarkActive: Boolean,
    onZapRandom: () -> Unit,
    onOpenCatalog: () -> Unit,
    onRefreshSources: () -> Unit,
    onOpenAppearance: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .defaultMinSize(minHeight = 204.dp)
            .clip(MaterialTheme.shapes.large)
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_tv_hero_banner_1795363703484),
            contentDescription = "Bannière TV en direct LibreTV",
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize()
        )

        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0x99090C12),
                            Color(0xD9090C12),
                            Color(0xF5090C12)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LivePulseBadge(label = "TV GRATUITE EN DIRECT")

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onOpenAppearance,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("hero_theme_button")
                    ) {
                        Icon(
                            imageVector = if (isDarkActive) Icons.Filled.DarkMode else Icons.Outlined.LightMode,
                            contentDescription = "Paramètres du mode sombre",
                            tint = Color.White
                        )
                    }
                    IconButton(
                        onClick = onRefreshSources,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("hero_refresh_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Actualiser toutes les chaînes",
                            tint = Color.White
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "LibreTV",
                style = MaterialTheme.typography.displaySmall,
                color = Color.White,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = if (totalChannelCount > 0) {
                    "$totalChannelCount chaînes gratuites accessibles en direct"
                } else if (syncStatus is SyncStatus.Syncing) {
                    "Synchronisation des chaînes mondiales..."
                } else {
                    "Toutes les télévisions gratuites du monde en direct"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFFCBD5E1),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(16.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = onZapRandom,
                    enabled = totalChannelCount > 0,
                    modifier = Modifier.testTag("hero_zap_random_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Filled.Shuffle,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Zapper", maxLines = 1)
                }

                FilledTonalButton(
                    onClick = onOpenCatalog,
                    modifier = Modifier.testTag("hero_search_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Parcourir", maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    actionLabel: String,
    onActionClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        TextButton(onClick = onActionClick) {
            Text(text = actionLabel, maxLines = 1)
        }
    }
}

@Composable
private fun CategoryTile(
    summary: CategorySummary,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .widthIn(min = 124.dp)
            .testTag("home_category_${summary.category}")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Filled.Category,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = summary.category,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
            Text(
                text = "${summary.count} chaînes",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CountryTile(
    summary: CountrySummary,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.testTag("home_country_${summary.country}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = summary.countryFlag,
                style = MaterialTheme.typography.headlineSmall
            )
            Column {
                Text(
                    text = summary.country,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${summary.count} TV",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
