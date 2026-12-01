package com.example.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VpnLock
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.EpgSourceEntity
import com.example.data.model.EpgSyncStatus
import com.example.data.model.NetworkSettings
import com.example.data.model.PlaylistSourceEntity
import com.example.data.model.ProxyMode
import com.example.data.model.SyncStatus
import com.example.data.model.ThemeMode
import com.example.data.repository.TvRepository
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SourcesScreen(
    sources: List<PlaylistSourceEntity>,
    epgSources: List<EpgSourceEntity> = emptyList(),
    syncStatus: SyncStatus,
    epgSyncStatus: EpgSyncStatus = EpgSyncStatus.Idle,
    themeMode: ThemeMode,
    hideAdultContent: Boolean,
    networkSettings: NetworkSettings,
    onToggleSource: (PlaylistSourceEntity) -> Unit,
    onRefreshSource: (String) -> Unit,
    onRefreshAll: () -> Unit,
    onDeleteSource: (String) -> Unit,
    onAddPlaylist: (name: String, url: String) -> Unit,
    onAddDirectChannel: (name: String, url: String, category: String, country: String) -> Unit,
    onToggleEpgSource: (EpgSourceEntity) -> Unit = {},
    onRefreshEpgSource: (String) -> Unit = {},
    onRefreshAllEpg: () -> Unit = {},
    onDeleteEpgSource: (String) -> Unit = {},
    onAddEpgSource: (name: String, url: String) -> Unit = { _, _ -> },
    onThemeModeChange: (ThemeMode) -> Unit,
    onHideAdultChange: (Boolean) -> Unit,
    onNetworkSettingsChange: (NetworkSettings) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showAddPlaylistDialog by remember { mutableStateOf(false) }
    var showAddDirectDialog by remember { mutableStateOf(false) }
    var showAddEpgDialog by remember { mutableStateOf(false) }
    var showProxyDialog by remember { mutableStateOf(false) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Sources & Paramètres",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Flux TV gratuits et préférences d'affichage",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(
                    onClick = onRefreshAll,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("sources_refresh_all_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Tout actualiser"
                    )
                }
            }
        }

        if (syncStatus is SyncStatus.Syncing) {
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                    )
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = syncStatus.progressText,
                            style = MaterialTheme.typography.labelLarge
                        )
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { showAddPlaylistDialog = true },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("add_m3u_playlist_button")
                ) {
                    Icon(Icons.Filled.PlaylistAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Ajouter M3U", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                FilledTonalButton(
                    onClick = { showAddDirectDialog = true },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("add_direct_stream_button")
                ) {
                    Icon(Icons.Filled.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Flux direct", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        items(sources, key = { it.id }) { source ->
            PlaylistSourceCard(
                source = source,
                onToggle = { onToggleSource(source) },
                onRefresh = { onRefreshSource(source.id) },
                onDelete = { onDeleteSource(source.id) }
            )
        }

        item {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Playlists publiques recommandées (1 clic)",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(8.dp))
            val existingUrls = remember(sources) { sources.map { it.url }.toSet() }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TvRepository.PRESET_SOURCES.forEach { preset ->
                    val alreadyAdded = existingUrls.contains(preset.url)
                    AssistChip(
                        onClick = {
                            if (!alreadyAdded) {
                                onAddPlaylist(preset.name, preset.url)
                            }
                        },
                        enabled = !alreadyAdded,
                        label = {
                            Text(if (alreadyAdded) "${preset.name} ✓" else "+ ${preset.name}")
                        },
                        leadingIcon = if (!alreadyAdded) {
                            {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        } else null,
                        modifier = Modifier.testTag("preset_source_${preset.id}")
                    )
                }
            }
        }

        item {
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Guide TV (EPG XMLTV)",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Programmes en cours et à venir (.xml / .xml.gz)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onRefreshAllEpg,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("epg_refresh_all_button")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Actualiser tous les guides EPG")
                    }
                    FilledTonalButton(
                        onClick = { showAddEpgDialog = true },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("add_epg_source_button")
                    ) {
                        Icon(Icons.Filled.EventNote, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("XMLTV")
                    }
                }
            }
        }

        if (epgSyncStatus is EpgSyncStatus.Syncing) {
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                    )
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = epgSyncStatus.progressText,
                            style = MaterialTheme.typography.labelLarge
                        )
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }

        items(epgSources, key = { "epg_${it.id}" }) { epg ->
            EpgSourceCard(
                source = epg,
                onToggle = { onToggleEpgSource(epg) },
                onRefresh = { onRefreshEpgSource(epg.id) },
                onDelete = { onDeleteEpgSource(epg.id) }
            )
        }

        item {
            Text(
                text = "Guides XMLTV recommandés (1 clic)",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(6.dp))
            val existingEpgUrls = remember(epgSources) { epgSources.map { it.url }.toSet() }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TvRepository.PRESET_EPG_SOURCES.forEach { preset ->
                    val alreadyAdded = existingEpgUrls.contains(preset.url)
                    AssistChip(
                        onClick = {
                            if (!alreadyAdded) {
                                onAddEpgSource(preset.name, preset.url)
                            }
                        },
                        enabled = !alreadyAdded,
                        label = {
                            Text(if (alreadyAdded) "${preset.name} ✓" else "+ ${preset.name}")
                        },
                        leadingIcon = if (!alreadyAdded) {
                            {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        } else null,
                        modifier = Modifier.testTag("preset_epg_${preset.id}")
                    )
                }
            }
        }

        item {
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            Text(
                text = "Préférences",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(10.dp))

            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                val isDarkActive = when (themeMode) {
                    ThemeMode.DARK -> true
                    ThemeMode.LIGHT -> false
                    ThemeMode.SYSTEM -> isSystemInDarkTheme()
                }
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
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
                            modifier = Modifier.testTag("global_dark_mode_switch")
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Mode d'apparence",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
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
                                modifier = Modifier.testTag("theme_mode_${mode.name.lowercase()}")
                            )
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Filtrage familial",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Masquer automatiquement les flux réservés aux adultes (18+).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Switch(
                            checked = hideAdultContent,
                            onCheckedChange = onHideAdultChange,
                            modifier = Modifier.testTag("hide_adult_switch")
                        )
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                    Text(
                        text = "Réseau & Contournement géo-blocage",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Dns,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text(
                                    text = "DNS anti-blocage (DoH 1.1.1.1)",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "Contourne les blocages DNS FAI sur les flux TV.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Switch(
                            checked = networkSettings.useSecureDns,
                            onCheckedChange = {
                                onNetworkSettingsChange(networkSettings.copy(useSecureDns = it))
                            },
                            modifier = Modifier.testTag("secure_dns_switch")
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Public,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text(
                                    text = "Priorité IPv4",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "Évite les erreurs 403/token liées au double routage IPv6.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Switch(
                            checked = networkSettings.preferIpv4,
                            onCheckedChange = {
                                onNetworkSettingsChange(networkSettings.copy(preferIpv4 = it))
                            },
                            modifier = Modifier.testTag("prefer_ipv4_switch")
                        )
                    }

                    Spacer(Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showProxyDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("configure_proxy_button")
                        ) {
                            Icon(Icons.Filled.VpnLock, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (networkSettings.isProxyActive) {
                                    "Proxy: ${networkSettings.proxyMode.name}"
                                } else {
                                    "Proxy HTTP/SOCKS"
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Settings.ACTION_VPN_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_vpn_settings_button")
                        ) {
                            Text("Réglages VPN", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
        }
    }

    if (showAddPlaylistDialog) {
        AddPlaylistDialog(
            onDismiss = { showAddPlaylistDialog = false },
            onConfirm = { name, url ->
                onAddPlaylist(name, url)
                showAddPlaylistDialog = false
            }
        )
    }

    if (showAddDirectDialog) {
        AddDirectChannelDialog(
            onDismiss = { showAddDirectDialog = false },
            onConfirm = { name, url, cat, country ->
                onAddDirectChannel(name, url, cat, country)
                showAddDirectDialog = false
            }
        )
    }

    if (showProxyDialog) {
        ProxyConfigDialog(
            currentSettings = networkSettings,
            onDismiss = { showProxyDialog = false },
            onSave = { updated ->
                onNetworkSettingsChange(updated)
                showProxyDialog = false
            }
        )
    }

    if (showAddEpgDialog) {
        AddEpgSourceDialog(
            onDismiss = { showAddEpgDialog = false },
            onConfirm = { name, url ->
                onAddEpgSource(name, url)
                showAddEpgDialog = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProxyConfigDialog(
    currentSettings: NetworkSettings,
    onDismiss: () -> Unit,
    onSave: (NetworkSettings) -> Unit
) {
    var mode by remember { mutableStateOf(currentSettings.proxyMode) }
    var host by remember { mutableStateOf(currentSettings.proxyHost) }
    var portText by remember { mutableStateOf(currentSettings.proxyPort.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Proxy HTTP / SOCKS5") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Routage des flux TV et playlists via votre proxy (ex: tunnel SSH ou proxy du pays cible).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ProxyMode.entries.forEach { option ->
                        FilterChip(
                            selected = mode == option,
                            onClick = { mode = option },
                            label = {
                                Text(
                                    when (option) {
                                        ProxyMode.NONE -> "Désactivé"
                                        ProxyMode.HTTP -> "HTTP"
                                        ProxyMode.SOCKS -> "SOCKS5"
                                    }
                                )
                            }
                        )
                    }
                }
                if (mode != ProxyMode.NONE) {
                    OutlinedTextField(
                        value = host,
                        onValueChange = { host = it },
                        label = { Text("Hôte / IP du proxy") },
                        placeholder = { Text("127.0.0.1") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = portText,
                        onValueChange = { portText = it.filter(Char::isDigit).take(5) },
                        label = { Text("Port") },
                        placeholder = { Text("8080") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val port = (portText.toIntOrNull() ?: 8080).coerceIn(1, 65535)
                    onSave(
                        currentSettings.copy(
                            proxyMode = if (mode != ProxyMode.NONE && host.isBlank()) ProxyMode.NONE else mode,
                            proxyHost = host.trim(),
                            proxyPort = port
                        )
                    )
                }
            ) {
                Text("Enregistrer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler")
            }
        }
    )
}

@Composable
private fun PlaylistSourceCard(
    source: PlaylistSourceEntity,
    onToggle: () -> Unit,
    onRefresh: () -> Unit,
    onDelete: () -> Unit
) {
    val syncTimeText = remember(source.lastSyncedAt) {
        if (source.lastSyncedAt <= 0L) "Jamais synchronisée"
        else "Maj : " + DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
            .format(Date(source.lastSyncedAt))
    }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = source.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (source.description.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = source.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Switch(
                    checked = source.isEnabled,
                    onCheckedChange = { onToggle() },
                    modifier = Modifier.testTag("source_switch_${source.id}")
                )
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${source.channelCount} chaînes  •  $syncTimeText",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (!source.lastError.isNullOrBlank()) {
                        Text(
                            text = "Erreur : ${source.lastError}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row {
                    if (source.id != TvRepository.SOURCE_CUSTOM_DIRECT) {
                        IconButton(
                            onClick = onRefresh,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("source_refresh_${source.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Actualiser ${source.name}"
                            )
                        }
                    }
                    if (!source.isBuiltIn) {
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("source_delete_${source.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = "Supprimer ${source.name}",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddPlaylistDialog(
    onDismiss: () -> Unit,
    onConfirm: (name: String, url: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Importer une playlist M3U") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Collez le lien d'une playlist IPTV publique (.m3u ou .m3u8).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nom de la source") },
                    placeholder = { Text("Ex: TV Publiques Europe") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_playlist_name")
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("URL M3U / M3U8") },
                    placeholder = { Text("https://.../playlist.m3u") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_playlist_url")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name, url) },
                enabled = url.trim().startsWith("http"),
                modifier = Modifier.testTag("dialog_playlist_confirm")
            ) {
                Text("Importer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler")
            }
        }
    )
}

@Composable
private fun AddDirectChannelDialog(
    onDismiss: () -> Unit,
    onConfirm: (name: String, url: String, category: String, country: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Généraliste") }
    var country by remember { mutableStateOf("France") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ajouter un flux TV direct") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nom de la chaîne") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_direct_name")
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("URL du flux (.m3u8 / .mpd)") },
                    placeholder = { Text("https://.../stream.m3u8") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_direct_url")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = country,
                        onValueChange = { country = it },
                        label = { Text("Pays") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = category,
                        onValueChange = { category = it },
                        label = { Text("Catégorie") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name, url, category, country) },
                enabled = url.trim().startsWith("http"),
                modifier = Modifier.testTag("dialog_direct_confirm")
            ) {
                Text("Ajouter & Lire")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler")
            }
        }
    )
}

@Composable
private fun EpgSourceCard(
    source: EpgSourceEntity,
    onToggle: () -> Unit,
    onRefresh: () -> Unit,
    onDelete: () -> Unit
) {
    val syncTimeText = remember(source.lastSyncedAt) {
        if (source.lastSyncedAt <= 0L) "Jamais synchronisé"
        else "Maj : " + DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
            .format(Date(source.lastSyncedAt))
    }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = source.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (source.description.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = source.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Switch(
                    checked = source.isEnabled,
                    onCheckedChange = { onToggle() },
                    modifier = Modifier.testTag("epg_switch_${source.id}")
                )
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${source.programCount} programmes  •  $syncTimeText",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (!source.lastError.isNullOrBlank()) {
                        Text(
                            text = "Erreur : ${source.lastError}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row {
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("epg_refresh_${source.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Actualiser ${source.name}"
                        )
                    }
                    if (!source.isBuiltIn) {
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("epg_delete_${source.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = "Supprimer ${source.name}",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddEpgSourceDialog(
    onDismiss: () -> Unit,
    onConfirm: (name: String, url: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ajouter un guide TV (XMLTV)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Entrez l'URL d'un flux EPG au format XMLTV (.xml ou compressé .xml.gz).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nom du guide") },
                    placeholder = { Text("Ex: Guide Europe XMLTV") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_epg_name")
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("URL XMLTV (.xml / .xml.gz)") },
                    placeholder = { Text("https://.../xmltv.xml.gz") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_epg_url")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name, url) },
                enabled = url.trim().startsWith("http"),
                modifier = Modifier.testTag("dialog_epg_confirm")
            ) {
                Text("Importer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler")
            }
        }
    )
}
