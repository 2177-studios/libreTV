package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.CategorySummary
import com.example.data.model.ChannelEntity
import com.example.data.model.ChannelEpgSummary
import com.example.data.model.CountrySummary
import com.example.ui.components.ChannelGridCard
import com.example.ui.components.ChannelListRow
import com.example.ui.components.EmptyTvState
import com.example.ui.viewmodel.CatalogFilters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatalogScreen(
    channels: List<ChannelEntity>,
    totalEnabledCount: Int,
    filters: CatalogFilters,
    categories: List<CategorySummary>,
    countries: List<CountrySummary>,
    epgNowNextMap: Map<String, ChannelEpgSummary> = emptyMap(),
    nowMs: Long = System.currentTimeMillis(),
    onQueryChange: (String) -> Unit,
    onSelectCategory: (String?) -> Unit,
    onSelectCountry: (String?) -> Unit,
    onClearFilters: () -> Unit,
    onLoadMore: () -> Unit,
    onPlayChannel: (ChannelEntity) -> Unit,
    onToggleFavorite: (ChannelEntity) -> Unit,
    onRefreshSources: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isGridView by remember { mutableStateOf(true) }
    var showCountrySheet by remember { mutableStateOf(false) }

    val hasActiveFilter = filters.query.isNotBlank() ||
        filters.selectedCategory != null ||
        filters.selectedCountry != null

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 1040.dp)
                .fillMaxSize()
        ) {
            // Search Bar + View Mode Toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = filters.query,
                    onValueChange = onQueryChange,
                    placeholder = { Text("Rechercher une chaîne, pays...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (filters.query.isNotEmpty()) {
                            IconButton(
                                onClick = { onQueryChange("") },
                                modifier = Modifier.testTag("catalog_clear_search")
                            ) {
                                Icon(Icons.Filled.Clear, contentDescription = "Effacer la recherche")
                            }
                        }
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("catalog_search_input")
                )

                IconButton(
                    onClick = { isGridView = !isGridView },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("catalog_view_toggle")
                ) {
                    Icon(
                        imageVector = if (isGridView) Icons.AutoMirrored.Filled.ViewList else Icons.Filled.GridView,
                        contentDescription = if (isGridView) "Affichage en liste" else "Affichage en grille"
                    )
                }
            }

            // Country & Category Filter Bar
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                item {
                    FilterChip(
                        selected = filters.selectedCountry != null,
                        onClick = { showCountrySheet = true },
                        label = {
                            Text(
                                text = filters.selectedCountry?.let { selected ->
                                    val flag = countries.firstOrNull { it.country == selected }?.countryFlag ?: "🌍"
                                    "$flag $selected"
                                } ?: "Tous les pays"
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Public,
                                contentDescription = null,
                                modifier = Modifier.height(18.dp)
                            )
                        },
                        modifier = Modifier.testTag("catalog_country_filter_chip")
                    )
                }

                item {
                    FilterChip(
                        selected = filters.selectedCategory == null,
                        onClick = { onSelectCategory(null) },
                        label = { Text("Toutes") },
                        modifier = Modifier.testTag("catalog_cat_chip_all")
                    )
                }

                if (hasActiveFilter) {
                    item {
                        FilterChip(
                            selected = false,
                            onClick = onClearFilters,
                            label = { Text("Réinitialiser") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = null,
                                    modifier = Modifier.height(16.dp)
                                )
                            },
                            modifier = Modifier.testTag("catalog_reset_filters_chip")
                        )
                    }
                }

                items(categories, key = { "cat_chip_${it.category}" }) { cat ->
                    FilterChip(
                        selected = filters.selectedCategory == cat.category,
                        onClick = { onSelectCategory(cat.category) },
                        label = { Text("${cat.category} (${cat.count})") },
                        modifier = Modifier.testTag("catalog_cat_chip_${cat.category}")
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (hasActiveFilter) {
                        "${channels.size} chaîne(s) trouvée(s)"
                    } else {
                        "${channels.size} affichées sur $totalEnabledCount chaînes"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (channels.isEmpty()) {
                EmptyTvState(
                    title = "Aucune chaîne trouvée",
                    subtitle = if (totalEnabledCount == 0) {
                        "Synchronisez les playlists publiques pour découvrir des milliers de chaînes TV gratuites."
                    } else {
                        "Essayez un autre mot-clé ou réinitialisez les filtres actifs."
                    },
                    actionButton = {
                        if (totalEnabledCount == 0) {
                            Button(onClick = onRefreshSources) {
                                Icon(Icons.Filled.Refresh, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Synchroniser")
                            }
                        } else {
                            OutlinedButton(onClick = onClearFilters) {
                                Text("Tout afficher")
                            }
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
            } else if (isGridView) {
                BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    val gridColumns = if (maxWidth < 600.dp) {
                        GridCells.Fixed(2)
                    } else {
                        GridCells.Adaptive(minSize = 180.dp)
                    }

                    LazyVerticalGrid(
                        columns = gridColumns,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(channels, key = { it.id }) { channel ->
                            ChannelGridCard(
                                channel = channel,
                                epgSummary = epgNowNextMap[channel.id],
                                nowMs = nowMs,
                                onPlayClick = { onPlayChannel(channel) },
                                onToggleFavorite = { onToggleFavorite(channel) }
                            )
                        }

                        if (!hasActiveFilter && channels.size < totalEnabledCount) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                OutlinedButton(
                                    onClick = onLoadMore,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 8.dp)
                                        .testTag("catalog_load_more_button")
                                ) {
                                    Text("Afficher plus de chaînes (+600)")
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(channels, key = { it.id }) { channel ->
                        ChannelListRow(
                            channel = channel,
                            epgSummary = epgNowNextMap[channel.id],
                            nowMs = nowMs,
                            onPlayClick = { onPlayChannel(channel) },
                            onToggleFavorite = { onToggleFavorite(channel) }
                        )
                    }

                    if (!hasActiveFilter && channels.size < totalEnabledCount) {
                        item {
                            OutlinedButton(
                                onClick = onLoadMore,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp)
                                    .testTag("catalog_load_more_list_button")
                            ) {
                                Text("Afficher plus de chaînes (+600)")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCountrySheet) {
        CountryPickerSheet(
            countries = countries,
            selectedCountry = filters.selectedCountry,
            onSelectCountry = { country ->
                onSelectCountry(country)
                showCountrySheet = false
            },
            onDismiss = { showCountrySheet = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CountryPickerSheet(
    countries: List<CountrySummary>,
    selectedCountry: String?,
    onSelectCountry: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    var countryQuery by remember { mutableStateOf("") }
    val filteredCountries = remember(countries, countryQuery) {
        if (countryQuery.isBlank()) countries
        else countries.filter { it.country.contains(countryQuery.trim(), ignoreCase = true) }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Choisir un pays",
                    style = MaterialTheme.typography.headlineSmall
                )
                if (selectedCountry != null) {
                    TextButton(onClick = { onSelectCountry(null) }) {
                        Text("Tous")
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = countryQuery,
                onValueChange = { countryQuery = it },
                placeholder = { Text("Filtrer les pays...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("country_sheet_search")
            )
            Spacer(modifier = Modifier.height(10.dp))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(380.dp)
            ) {
                item {
                    ListItem(
                        headlineContent = { Text("🌍 Tous les pays") },
                        trailingContent = {
                            if (selectedCountry == null) {
                                Text("Actif", color = MaterialTheme.colorScheme.primary)
                            }
                        },
                        modifier = Modifier.clickable { onSelectCountry(null) }
                    )
                    HorizontalDivider()
                }
                items(filteredCountries, key = { it.country }) { item ->
                    ListItem(
                        headlineContent = { Text("${item.countryFlag}  ${item.country}") },
                        supportingContent = { Text("${item.count} chaînes gratuites") },
                        trailingContent = {
                            if (selectedCountry == item.country) {
                                Text("Actif", color = MaterialTheme.colorScheme.primary)
                            }
                        },
                        modifier = Modifier
                            .clickable { onSelectCountry(item.country) }
                            .testTag("country_item_${item.country}")
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
