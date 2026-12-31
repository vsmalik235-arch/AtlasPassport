package com.atlaspassport.app.ui.trips

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.FlightTakeoff
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.atlaspassport.app.core.ui.theme.BotanicalSage
import com.atlaspassport.app.core.ui.theme.CompassTerracotta
import com.atlaspassport.app.core.ui.theme.PassportGold
import com.atlaspassport.app.data.local.entity.TravelPlaceEntity
import com.atlaspassport.app.domain.model.OfflinePackStatus
import com.atlaspassport.app.domain.model.PlaceStatus
import com.atlaspassport.app.ui.components.AnimatedPlaceSeal
import com.atlaspassport.app.ui.components.EmptyStateCard
import com.atlaspassport.app.ui.components.NetworkStatusPill
import com.atlaspassport.app.ui.security.AtlasShieldSheet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripsScreen(
    onOpenPlaceDetail: (String) -> Unit,
    viewModel: TripsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showAddSheet by remember { mutableStateOf(false) }
    var showShieldSheet by remember { mutableStateOf(false) }

    LaunchedEffect(state.feedbackMessage) {
        state.feedbackMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearFeedback()
        }
    }

    val currentPlaces = state.places.filter { it.status == PlaceStatus.CURRENT_TRAVEL }
    val plannedPlaces = state.places.filter { it.status == PlaceStatus.PLANNED }
    val visitedPlaces = state.places.filter { it.status == PlaceStatus.VISITED }
    val countryCount = state.places.mapNotNull { it.country.takeIf(String::isNotBlank) }.distinct().size
    val offlineReadyCount = state.places.count { it.offlinePackStatus == OfflinePackStatus.READY }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Trips & Offline Packs",
                        style = MaterialTheme.typography.headlineSmall
                    )
                },
                actions = {
                    IconButton(onClick = { showShieldSheet = true }) {
                        Icon(
                            Icons.Rounded.Security,
                            contentDescription = "Atlas Shield Security",
                            tint = PassportGold
                        )
                    }
                    NetworkStatusPill(
                        isOnline = state.isOnline,
                        pendingCount = state.places.count { it.syncPending },
                        modifier = Modifier.padding(end = 12.dp)
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAddSheet = true },
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text("Add Destination") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Aesthetic Global Journey summary card
            item(key = "world_stats_hero") {
                val gradient = Brush.linearGradient(
                    colors = listOf(Color(0xFF0E1F36), Color(0xFF16354E), Color(0xFF1E4D5A))
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(gradient)
                        .border(1.dp, PassportGold.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
                        .padding(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "WORLD ATLAS · GLOBAL OFFLINE READY",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = PassportGold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            TripHeroMetric("$countryCount", "Countries")
                            TripHeroMetric("${state.places.size}", "Destinations")
                            TripHeroMetric("$offlineReadyCount", "Offline Packs")
                            TripHeroMetric("${visitedPlaces.size}", "Visited")
                        }
                    }
                }
            }

            if (state.places.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Explore,
                        title = "No destinations yet",
                        subtitle = "Search with Photon/Nominatim or add a spot offline to auto-sync later."
                    )
                }
            }

            if (currentPlaces.isNotEmpty()) {
                item {
                    SectionHeader(title = "Current Travel", badge = "${currentPlaces.size}")
                }
                items(currentPlaces, key = { it.id }) { place ->
                    TripPlaceCard(
                        place = place,
                        onOpenDetail = { onOpenPlaceDetail(place.id) },
                        onSetCurrent = { viewModel.setCurrentTravel(place) },
                        onToggleVisited = { viewModel.toggleVisited(place) },
                        onDelete = { viewModel.deletePlace(place.id) }
                    )
                }
            }

            if (plannedPlaces.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(4.dp))
                    SectionHeader(title = "Planned Destinations", badge = "${plannedPlaces.size}")
                }
                items(plannedPlaces, key = { it.id }) { place ->
                    TripPlaceCard(
                        place = place,
                        onOpenDetail = { onOpenPlaceDetail(place.id) },
                        onSetCurrent = { viewModel.setCurrentTravel(place) },
                        onToggleVisited = { viewModel.toggleVisited(place) },
                        onDelete = { viewModel.deletePlace(place.id) }
                    )
                }
            }

            if (visitedPlaces.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(4.dp))
                    SectionHeader(title = "Visited & Stamped", badge = "${visitedPlaces.size}")
                }
                items(visitedPlaces, key = { it.id }) { place ->
                    TripPlaceCard(
                        place = place,
                        onOpenDetail = { onOpenPlaceDetail(place.id) },
                        onSetCurrent = { viewModel.setCurrentTravel(place) },
                        onToggleVisited = { viewModel.toggleVisited(place) },
                        onDelete = { viewModel.deletePlace(place.id) }
                    )
                }
            }
        }
    }

    if (showAddSheet) {
        ModalBottomSheet(onDismissRequest = { showAddSheet = false }) {
            AddDestinationSheet(
                state = state,
                onQueryChange = viewModel::onSearchQueryChange,
                onSearch = viewModel::executeSearch,
                onAddSearchResult = { result, current ->
                    viewModel.addFromSearch(result, current)
                    showAddSheet = false
                },
                onAddManual = { name, country, lat, lon, notes, specialty, current ->
                    viewModel.addManualPlace(name, country, lat, lon, notes, specialty, current)
                    showAddSheet = false
                }
            )
        }
    }

    if (showShieldSheet) {
        AtlasShieldSheet(onDismiss = { showShieldSheet = false })
    }
}

@Composable
private fun TripHeroMetric(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = Color.White
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.74f)
        )
    }
}

@Composable
private fun SectionHeader(title: String, badge: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.primary
        )
        Box(
            modifier = Modifier
                .background(
                    MaterialTheme.colorScheme.primaryContainer,
                    RoundedCornerShape(50)
                )
                .padding(horizontal = 8.dp, vertical = 2.dp)
        ) {
            Text(
                text = badge,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

@Composable
private fun TripPlaceCard(
    place: TravelPlaceEntity,
    onOpenDetail: () -> Unit,
    onSetCurrent: () -> Unit,
    onToggleVisited: () -> Unit,
    onDelete: () -> Unit
) {
    val isCurrent = place.status == PlaceStatus.CURRENT_TRAVEL
    val isVisited = place.status == PlaceStatus.VISITED

    androidx.compose.material3.Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenDetail),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = if (isCurrent) 3.dp else 1.dp,
        shadowElevation = if (isCurrent) 3.dp else 1.dp
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AnimatedPlaceSeal(
                    visited = isVisited,
                    size = 46.dp,
                    onClick = onToggleVisited
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = place.name,
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isCurrent) {
                            Box(
                                modifier = Modifier
                                    .background(PassportGold.copy(alpha = 0.24f), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "CURRENT",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }
                    }
                    Text(
                        text = buildString {
                            append(place.country.ifBlank { "Coordinates saved" })
                            append(" · ")
                            append(place.effectiveSpecialty)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete destination",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Offline status chips
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val packColor = when (place.offlinePackStatus) {
                    OfflinePackStatus.READY -> BotanicalSage
                    OfflinePackStatus.DOWNLOADING, OfflinePackStatus.QUEUED -> PassportGold
                    OfflinePackStatus.FAILED -> CompassTerracotta
                    OfflinePackStatus.NONE -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Box(
                    modifier = Modifier
                        .background(packColor.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "${place.offlinePackStatus.label} · ${place.poiCount} POIs",
                        style = MaterialTheme.typography.labelSmall,
                        color = packColor
                    )
                }
                if (place.syncPending) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Rounded.CloudOff,
                            contentDescription = null,
                            tint = CompassTerracotta,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Sync queued",
                            style = MaterialTheme.typography.labelSmall,
                            color = CompassTerracotta
                        )
                    }
                }
            }

            if (place.offlinePackStatus == OfflinePackStatus.DOWNLOADING ||
                place.offlinePackStatus == OfflinePackStatus.QUEUED
            ) {
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { place.offlineProgress / 100f },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onSetCurrent,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        if (isCurrent) Icons.Rounded.DownloadForOffline else Icons.Rounded.FlightTakeoff,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (isCurrent) "Refresh 12 km Pack" else "Current Travel")
                }
                Button(
                    onClick = onToggleVisited,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (isVisited) "Stamped" else "Mark Visited")
                }
            }
        }
    }
}

@Composable
private fun AddDestinationSheet(
    state: TripsUiState,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onAddSearchResult: (com.atlaspassport.app.domain.model.PlaceSearchResult, Boolean) -> Unit,
    onAddManual: (String, String, Double, Double, String, String, Boolean) -> Unit
) {
    var manualMode by remember { mutableStateOf(!state.isOnline) }
    var markAsCurrent by remember { mutableStateOf(false) }
    var manualName by remember { mutableStateOf("") }
    var manualCountry by remember { mutableStateOf("") }
    var manualLat by remember { mutableStateOf("41.9028") }
    var manualLon by remember { mutableStateOf("12.4964") }
    var manualSpecialty by remember { mutableStateOf("") }
    var manualNotes by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Add Destination", style = MaterialTheme.typography.headlineSmall)
            TextButton(onClick = { manualMode = !manualMode }) {
                Text(if (manualMode) "Use Search" else "Add Offline")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Set as Current Travel", style = MaterialTheme.typography.titleSmall)
                Text(
                    "Auto-downloads 12 km offline map pack, 6 POI categories & guide",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(checked = markAsCurrent, onCheckedChange = { markAsCurrent = it })
        }

        if (!manualMode) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = onQueryChange,
                    label = { Text("Search Photon / Nominatim") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(onClick = onSearch, enabled = !state.isSearching) {
                    if (state.isSearching) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.Search, contentDescription = "Search")
                    }
                }
            }
            state.searchMessage?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = CompassTerracotta)
            }
            state.searchResults.take(5).forEach { result ->
                androidx.compose.material3.Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onAddSearchResult(result, markAsCurrent) }
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(result.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                listOfNotNull(
                                    result.region.takeIf(String::isNotBlank),
                                    result.country.takeIf(String::isNotBlank)
                                ).joinToString(", "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            result.source,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        } else {
            OutlinedTextField(
                value = manualName,
                onValueChange = { manualName = it },
                label = { Text("Place Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = manualCountry,
                onValueChange = { manualCountry = it },
                label = { Text("Country") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = manualLat,
                    onValueChange = { manualLat = it },
                    label = { Text("Latitude") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = manualLon,
                    onValueChange = { manualLon = it },
                    label = { Text("Longitude") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            OutlinedTextField(
                value = manualSpecialty,
                onValueChange = { manualSpecialty = it },
                label = { Text("Local Specialty (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = manualNotes,
                onValueChange = { manualNotes = it },
                label = { Text("Notes") },
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    onAddManual(
                        manualName,
                        manualCountry,
                        manualLat.toDoubleOrNull() ?: 0.0,
                        manualLon.toDoubleOrNull() ?: 0.0,
                        manualNotes,
                        manualSpecialty,
                        markAsCurrent
                    )
                },
                enabled = manualName.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (state.isOnline) "Save Destination" else "Save Offline (Auto-Sync Later)")
            }
        }

        Spacer(Modifier.height(20.dp))
    }
}
