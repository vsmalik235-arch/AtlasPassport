package com.atlaspassport.app.ui.timeline

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.atlaspassport.app.core.common.DateFormatters
import com.atlaspassport.app.core.ui.theme.CompassTerracotta
import com.atlaspassport.app.core.ui.theme.PassportGold
import com.atlaspassport.app.data.local.entity.TravelPlaceEntity
import com.atlaspassport.app.ui.components.EmptyStateCard
import com.atlaspassport.app.ui.components.NetworkStatusPill
import com.atlaspassport.app.ui.stamp.PassportStampCanvas
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimelineScreen(
    onOpenPlaceDetail: (String) -> Unit,
    viewModel: TimelineViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showAddMemory by remember { mutableStateOf(false) }

    LaunchedEffect(state.feedbackMessage) {
        state.feedbackMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearFeedback()
        }
    }

    val grouped = remember(state.entries) {
        state.entries.groupBy { DateFormatters.formatTimelineDate(it.entry.capturedAtEpochMs) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Travel Timeline",
                        style = MaterialTheme.typography.headlineSmall
                    )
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
        floatingActionButton = {
            if (state.places.isNotEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = { showAddMemory = true },
                    icon = { Icon(Icons.Rounded.AddAPhoto, contentDescription = null) },
                    text = { Text("Add Memory") },
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (state.isSaving) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (state.entries.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.AutoStories,
                            title = "Your travel journal is empty",
                            subtitle = "Add photos or check in to a destination to build your chronological story offline."
                        )
                    }
                } else {
                    grouped.forEach { (dateLabel, itemsForDay) ->
                        item(key = "hdr_$dateLabel") {
                            Text(
                                text = dateLabel,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                            )
                        }
                        items(itemsForDay, key = { it.entry.id }) { item ->
                            TimelineCard(
                                model = item,
                                onOpenPlace = { item.place?.let { onOpenPlaceDetail(it.id) } },
                                onDelete = { viewModel.deleteEntry(item.entry.id) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddMemory && state.places.isNotEmpty()) {
        ModalBottomSheet(onDismissRequest = { showAddMemory = false }) {
            AddMemorySheet(
                places = state.places,
                onSave = { placeId, tripLabel, caption, uris ->
                    viewModel.saveMemory(placeId, tripLabel, caption, uris)
                    showAddMemory = false
                }
            )
        }
    }
}

@Composable
private fun TimelineCard(
    model: TimelineEntryUiModel,
    onOpenPlace: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Vertical timeline spine
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .padding(top = 14.dp)
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(if (model.entry.isVisitEvent) PassportGold else CompassTerracotta)
            )
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .height(64.dp)
                    .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
            )
        }

        Surface(
            modifier = Modifier
                .weight(1f)
                .clickable(onClick = onOpenPlace),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 2.dp
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = model.entry.tripLabel.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = CompassTerracotta
                        )
                        Text(
                            text = model.place?.name ?: "Destination",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = DateFormatters.formatTime(model.entry.capturedAtEpochMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete entry",
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))
                Text(
                    text = model.entry.caption,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                // Photo grid stored in filesDir/travel_photos/
                if (model.photoPaths.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(model.photoPaths) { path ->
                            AsyncImage(
                                model = File(path),
                                contentDescription = "Travel photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(116.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                        }
                    }
                }

                // Earned stamp thumbnail
                model.stamp?.let { stamp ->
                    Spacer(Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                RoundedCornerShape(12.dp)
                            )
                            .padding(8.dp)
                    ) {
                        if (stamp.stampBitmapPath != null && File(stamp.stampBitmapPath).exists()) {
                            AsyncImage(
                                model = File(stamp.stampBitmapPath),
                                contentDescription = "${stamp.placeName} stamp",
                                modifier = Modifier.size(56.dp)
                            )
                        } else {
                            PassportStampCanvas(stamp = stamp, size = 56.dp)
                        }
                        Column {
                            Text(
                                text = "Stamp Earned",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = stamp.specialtyLabel,
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "${stamp.arrivalDateText} · ${stamp.unlockedVia.label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddMemorySheet(
    places: List<TravelPlaceEntity>,
    onSave: (String, String, String, List<Uri>) -> Unit
) {
    val context = LocalContext.current
    var selectedPlace by remember { mutableStateOf(places.first()) }
    var expandPicker by remember { mutableStateOf(false) }
    var tripLabel by remember { mutableStateOf(selectedPlace.country.ifBlank { selectedPlace.name }) }
    var caption by remember { mutableStateOf("") }
    val selectedUris = remember { mutableStateListOf<Uri>() }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 6)
    ) { uris ->
        selectedUris.addAll(uris)
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success) {
            pendingCameraUri?.let { selectedUris.add(it) }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Add Travel Memory", style = MaterialTheme.typography.headlineSmall)

        Box {
            OutlinedButton(
                onClick = { expandPicker = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Place: ${selectedPlace.name} (${selectedPlace.country})")
            }
            DropdownMenu(expanded = expandPicker, onDismissRequest = { expandPicker = false }) {
                places.forEach { place ->
                    DropdownMenuItem(
                        text = { Text("${place.name} · ${place.country}") },
                        onClick = {
                            selectedPlace = place
                            tripLabel = place.country.ifBlank { place.name }
                            expandPicker = false
                        }
                    )
                }
            }
        }

        OutlinedTextField(
            value = tripLabel,
            onValueChange = { tripLabel = it },
            label = { Text("Trip / Chapter") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = caption,
            onValueChange = { caption = it },
            label = { Text("Caption / Journal Note") },
            minLines = 2,
            modifier = Modifier.fillMaxWidth()
        )

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = {
                    photoPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Photo Picker")
            }
            OutlinedButton(
                onClick = {
                    val cacheDir = File(context.cacheDir, "camera_captures").apply { mkdirs() }
                    val photoFile = File(cacheDir, "cap_${System.currentTimeMillis()}.jpg")
                    val uri = FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        photoFile
                    )
                    pendingCameraUri = uri
                    cameraLauncher.launch(uri)
                },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Camera")
            }
        }

        if (selectedUris.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(selectedUris) { uri ->
                    AsyncImage(
                        model = uri,
                        contentDescription = "Selected photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(72.dp)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(10.dp))
                    )
                }
            }
        }

        Button(
            onClick = { onSave(selectedPlace.id, tripLabel, caption, selectedUris.toList()) },
            enabled = caption.isNotBlank() || selectedUris.isNotEmpty(),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Save Offline Memory")
        }

        Spacer(Modifier.height(20.dp))
    }
}
