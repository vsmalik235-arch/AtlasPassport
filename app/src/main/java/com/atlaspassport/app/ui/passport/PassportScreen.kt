package com.atlaspassport.app.ui.passport

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.atlaspassport.app.core.ui.theme.InkNavy
import com.atlaspassport.app.core.ui.theme.PassportGold
import com.atlaspassport.app.data.local.entity.PassportStampEntity
import com.atlaspassport.app.data.local.entity.TravelPlaceEntity
import com.atlaspassport.app.domain.model.StampBorderShape
import com.atlaspassport.app.ui.components.NetworkStatusPill
import com.atlaspassport.app.ui.security.AtlasShieldSheet
import com.atlaspassport.app.ui.stamp.PassportStampCanvas
import com.atlaspassport.app.ui.stamp.PlannedStampSilhouette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PassportScreen(
    onOpenPlaceDetail: (String) -> Unit,
    viewModel: PassportViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showShieldSheet by remember { mutableStateOf(false) }

    val countriesStamped = remember(state.collectedStamps) {
        state.collectedStamps.mapNotNull { it.country.takeIf(String::isNotBlank) }.distinct().size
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
                title = {
                    Text(
                        text = "Passport Book",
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
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Luxury Passport Cover matching app icon midnight-to-teal gradient
            item(span = { GridItemSpan(2) }) {
                val coverGradient = Brush.linearGradient(
                    colors = listOf(Color(0xFF0E1F36), Color(0xFF16354E), Color(0xFF1E4D5A))
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(coverGradient)
                        .border(
                            width = 1.2.dp,
                            color = PassportGold.copy(alpha = 0.58f),
                            shape = RoundedCornerShape(24.dp)
                        )
                        .padding(22.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "ATLAS PASSPORT",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = PassportGold
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "${state.collectedStamps.size} of ${state.totalPlaces} Stamps Collected",
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White
                        )
                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            PassportStatChip(value = "$countriesStamped", label = "Countries")
                            PassportStatChip(value = "${state.collectedStamps.size}", label = "Stamped")
                            PassportStatChip(value = "${state.unvisitedPlaces.size}", label = "Upcoming")
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Tap any stamp to edit its local specialty emblem & ink.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.76f),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // Collected stamps
            if (state.collectedStamps.isNotEmpty()) {
                item(span = { GridItemSpan(2) }) {
                    Text(
                        text = "Collected Stamps",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
                items(state.collectedStamps, key = { it.id }) { stamp ->
                    StampGridTile(
                        stamp = stamp,
                        onClick = { viewModel.selectStamp(stamp.id) }
                    )
                }
            }

            // Planned / Unvisited silhouettes
            if (state.unvisitedPlaces.isNotEmpty()) {
                item(span = { GridItemSpan(2) }) {
                    Text(
                        text = "Upcoming Destinations",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 10.dp)
                    )
                }
                items(state.unvisitedPlaces, key = { it.id }) { place ->
                    PlannedSilhouetteTile(
                        place = place,
                        onStampNow = { viewModel.unlockManualStamp(place) },
                        onOpenDetail = { onOpenPlaceDetail(place.id) }
                    )
                }
            }
        }
    }

    state.selectedStamp?.let { stamp ->
        StampInspectorDialog(
            stamp = stamp,
            isFetchingPhoto = state.isFetchingPhoto,
            onDismiss = { viewModel.selectStamp(null) },
            onSaveSpecialty = { newSpecialty -> viewModel.updateStampSpecialty(stamp.placeId, newSpecialty) },
            onFetchLandmarkPhoto = { viewModel.fetchLandmarkPhoto(stamp.placeId) },
            onPickCustomPhoto = { uri -> viewModel.setCustomStampPhoto(stamp.placeId, uri) },
            onOpenPlace = {
                viewModel.selectStamp(null)
                onOpenPlaceDetail(stamp.placeId)
            }
        )
    }

    if (showShieldSheet) {
        AtlasShieldSheet(onDismiss = { showShieldSheet = false })
    }
}

@Composable
private fun PassportStatChip(
    value: String,
    label: String
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .background(Color.White.copy(alpha = 0.09f), RoundedCornerShape(14.dp))
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = PassportGold
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.8f)
        )
    }
}

@Composable
private fun StampGridTile(
    stamp: PassportStampEntity,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            PassportStampCanvas(stamp = stamp, size = 132.dp)
            Spacer(Modifier.height(6.dp))
            Text(
                text = stamp.placeName,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stamp.specialtyLabel,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PlannedSilhouetteTile(
    place: TravelPlaceEntity,
    onStampNow: () -> Unit,
    onOpenDetail: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenDetail),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(contentAlignment = Alignment.Center) {
                PlannedStampSilhouette(
                    placeName = place.name,
                    borderShape = StampBorderShape.entries[kotlin.math.abs(place.id.hashCode()) % StampBorderShape.entries.size],
                    outlineColor = MaterialTheme.colorScheme.primary,
                    size = 120.dp
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = place.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = place.country,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            OutlinedButton(
                onClick = onStampNow,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text("Check In", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun StampInspectorDialog(
    stamp: PassportStampEntity,
    isFetchingPhoto: Boolean,
    onDismiss: () -> Unit,
    onSaveSpecialty: (String) -> Unit,
    onFetchLandmarkPhoto: () -> Unit,
    onPickCustomPhoto: (Uri) -> Unit,
    onOpenPlace: () -> Unit
) {
    var editingSpecialty by remember(stamp.id) { mutableStateOf(stamp.specialtyLabel) }
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onPickCustomPhoto(uri)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Verified, contentDescription = null, tint = PassportGold)
                Text("${stamp.placeName} Stamp")
            }
        },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PassportStampCanvas(stamp = stamp, size = 212.dp)
                Text(
                    text = "${stamp.arrivalDateText} · ${stamp.unlockedVia.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (isFetchingPhoto) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onFetchLandmarkPhoto,
                        enabled = !isFetchingPhoto,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "Landmark Photo",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !isFetchingPhoto,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            Icons.Rounded.PhotoLibrary,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "My Photo",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                OutlinedTextField(
                    value = editingSpecialty,
                    onValueChange = { editingSpecialty = it },
                    label = { Text("Local Specialty Keyword") },
                    trailingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Tip: Use Landmark Photo for a real photo of this place, pick My Photo, or try keywords like temple, skyline, alpine, matcha, coastal, or bazaar!",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSaveSpecialty(editingSpecialty) },
                enabled = editingSpecialty.isNotBlank() && !isFetchingPhoto
            ) {
                Text("Regenerate")
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onOpenPlace) {
                    Text("Place Guide")
                }
                TextButton(onClick = onDismiss) {
                    Text("Close")
                }
            }
        }
    )
}
