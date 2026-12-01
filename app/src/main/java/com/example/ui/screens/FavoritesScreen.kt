package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.ChannelEntity
import com.example.data.model.ChannelEpgSummary
import com.example.ui.components.ChannelGridCard
import com.example.ui.components.EmptyTvState

@Composable
fun FavoritesScreen(
    favorites: List<ChannelEntity>,
    epgNowNextMap: Map<String, ChannelEpgSummary> = emptyMap(),
    nowMs: Long = System.currentTimeMillis(),
    onPlayChannel: (ChannelEntity) -> Unit,
    onToggleFavorite: (ChannelEntity) -> Unit,
    onExploreChannels: () -> Unit,
    modifier: Modifier = Modifier
) {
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Mes Favoris",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${favorites.size} chaîne(s) enregistrée(s)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (favorites.isEmpty()) {
                EmptyTvState(
                    title = "Aucun favori pour le moment",
                    subtitle = "Touchez le cœur sur n'importe quelle chaîne pour l'ajouter à votre liste personnelle.",
                    actionButton = {
                        Button(
                            onClick = onExploreChannels,
                            modifier = Modifier.testTag("favorites_explore_button")
                        ) {
                            Text("Découvrir les chaînes")
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
            } else {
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
                        items(favorites, key = { "fav_${it.id}" }) { channel ->
                            ChannelGridCard(
                                channel = channel,
                                epgSummary = epgNowNextMap[channel.id],
                                nowMs = nowMs,
                                onPlayClick = { onPlayChannel(channel) },
                                onToggleFavorite = { onToggleFavorite(channel) }
                            )
                        }
                    }
                }
            }
        }
    }
}
