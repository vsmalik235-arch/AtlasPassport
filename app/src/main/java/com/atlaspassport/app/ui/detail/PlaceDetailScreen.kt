package com.atlaspassport.app.ui.detail

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.atlaspassport.app.core.common.DateFormatters
import com.atlaspassport.app.core.ui.theme.BotanicalSage
import com.atlaspassport.app.core.ui.theme.CompassTerracotta
import com.atlaspassport.app.domain.model.OfflinePackStatus
import com.atlaspassport.app.domain.model.PlaceStatus
import com.atlaspassport.app.domain.model.PoiCategory
import com.atlaspassport.app.ui.components.AnimatedPlaceSeal
import com.atlaspassport.app.ui.components.NetworkStatusPill
import com.atlaspassport.app.ui.components.VectorBitmapHelper
import com.atlaspassport.app.ui.stamp.PassportStampCanvas
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaceDetailScreen(
    onBack: () -> Unit,
    viewModel: PlaceDetailViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val place = state.place
    var specialtyInput by remember(place?.id, place?.effectiveSpecialty) {
        mutableStateOf(place?.effectiveSpecialty.orEmpty())
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 5)
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.attachMemory(
                caption = "Captured in ${place?.name ?: "destination"}",
                photoUris = uris
            )
        }
    }

    LaunchedEffect(state.feedbackMessage) {
        state.feedbackMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearFeedback()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(place?.name ?: "Destination") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    NetworkStatusPill(
                        isOnline = state.isOnline,
                        modifier = Modifier.padding(end = 12.dp)
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        if (place == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Text("Place not found.")
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Hero card with animated checkmark seal
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 2.dp
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            AnimatedPlaceSeal(
                                visited = place.status == PlaceStatus.VISITED,
                                size = 56.dp,
                                onClick = { viewModel.toggleVisited() }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(place.name, style = MaterialTheme.typography.headlineSmall)
                                Text(
                                    text = listOfNotNull(
                                        place.region.takeIf(String::isNotBlank),
                                        place.country.takeIf(String::isNotBlank)
                                    ).joinToString(", "),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${"%.4f".format(place.latitude)}, ${"%.4f".format(place.longitude)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (place.offlinePackStatus == OfflinePackStatus.DOWNLOADING ||
                            place.offlinePackStatus == OfflinePackStatus.QUEUED
                        ) {
                            Spacer(Modifier.height(10.dp))
                            LinearProgressIndicator(
                                progress = { place.offlineProgress / 100f },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                text = "Caching offline pack… ${place.offlineProgress}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { viewModel.toggleVisited() },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (place.status == PlaceStatus.VISITED) BotanicalSage else MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (place.status == PlaceStatus.VISITED) "Visited & Stamped" else "Mark Visited")
                            }
                            OutlinedButton(
                                onClick = { viewModel.downloadOfflinePack() },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.DownloadForOffline, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("12 km Pack")
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    photoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.AddAPhoto, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Add Photos")
                            }
                            OutlinedButton(
                                onClick = { viewModel.refreshGuideAndPois() },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Sync Guide")
                            }
                        }
                    }
                }
            }

            // Passport Stamp card & specialty editor
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 2.dp
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Passport Stamp & Specialty",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Spacer(Modifier.height(8.dp))
                        state.stamp?.let { stamp ->
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                PassportStampCanvas(stamp = stamp, size = 160.dp)
                            }
                            Spacer(Modifier.height(8.dp))
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = specialtyInput,
                                onValueChange = { specialtyInput = it },
                                label = { Text("Local Specialty") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = { viewModel.updateSpecialty(specialtyInput) },
                                enabled = specialtyInput.isNotBlank()
                            ) {
                                Text("Save")
                            }
                        }
                    }
                }
            }

            // Offline Travel Guidelines (Wikivoyage / Wikipedia)
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 2.dp
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = place.guidelinesTitle.ifBlank { "Offline Travel Guidelines" },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = place.guidelinesSummary.ifBlank {
                                "No cached guide yet. Connect online and tap \"Sync Guide\" or mark as Current Travel to cache Wikivoyage/Wikipedia guidance offline."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (place.notes.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Personal Note: ${place.notes}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // Route Card (OSRM / Straight-line fallback)
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Route Preview",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            val route = state.route
                            Text(
                                text = if (route != null) {
                                    "${DateFormatters.formatDistance(route.distanceMeters)} · ${
                                        DateFormatters.formatDuration(route.durationSeconds)
                                    } (${if (route.isFallbackStraightLine) "straight-line offline" else "OSRM cached"})"
                                } else {
                                    "Cache an OSRM route or straight-line offline estimate"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                viewModel.computeRouteFrom(
                                    originLat = place.latitude - 0.045,
                                    originLon = place.longitude - 0.045
                                )
                            }
                        ) {
                            Icon(Icons.Rounded.Directions, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Calc")
                        }
                    }
                }
            }

            // Cached Local POIs (6 categories)
            item {
                Text(
                    text = "Offline-Cached POIs (${state.pois.size})",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(PoiCategory.entries) { category ->
                        FilterChip(
                            selected = state.selectedCategoryFilter == category,
                            onClick = { viewModel.selectCategory(category) },
                            label = { Text(category.pluralLabel, style = MaterialTheme.typography.labelSmall) },
                            leadingIcon = {
                                Image(
                                    painter = painterResource(VectorBitmapHelper.poiDrawableRes(category)),
                                    contentDescription = category.label,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        )
                    }
                }
            }

            items(state.filteredPois.take(40), key = { it.id }) { poi ->
                val accent = Color(android.graphics.Color.parseColor(poi.category.colorHex))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Image(
                            painter = painterResource(VectorBitmapHelper.poiDrawableRes(poi.category)),
                            contentDescription = poi.category.label,
                            modifier = Modifier.size(34.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(poi.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = listOfNotNull(
                                    poi.category.label,
                                    poi.address.takeIf(String::isNotBlank),
                                    poi.openingHours.takeIf(String::isNotBlank)
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Box(
                            modifier = Modifier
                                .background(accent.copy(alpha = 0.14f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(poi.category.label, style = MaterialTheme.typography.labelSmall, color = accent)
                        }
                    }
                }
            }

            // Photos / memories attached to this place
            if (state.entries.isNotEmpty()) {
                item {
                    Text(
                        text = "Memories (${state.entries.size})",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
                items(state.entries, key = { it.id }) { entry ->
                    val photos = viewModel.decodePhotoPaths(entry.photoPathsJson)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = DateFormatters.formatTimelineDate(entry.capturedAtEpochMs),
                                style = MaterialTheme.typography.labelSmall,
                                color = CompassTerracotta
                            )
                            Text(entry.caption, style = MaterialTheme.typography.bodyMedium)
                            if (photos.isNotEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(photos) { path ->
                                        AsyncImage(
                                            model = File(path),
                                            contentDescription = "Place photo",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(92.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
