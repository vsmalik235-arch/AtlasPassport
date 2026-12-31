package com.atlaspassport.app.ui.map

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.atlaspassport.app.core.common.DateFormatters
import com.atlaspassport.app.core.common.GeoMath
import com.atlaspassport.app.core.ui.theme.BotanicalSage
import com.atlaspassport.app.core.ui.theme.CompassTerracotta
import com.atlaspassport.app.core.ui.theme.PassportGold
import com.atlaspassport.app.data.local.entity.LocalPoiEntity
import com.atlaspassport.app.data.local.entity.TravelPlaceEntity
import com.atlaspassport.app.domain.model.GeoPoint
import com.atlaspassport.app.domain.model.OfflinePackStatus
import com.atlaspassport.app.domain.model.PlaceStatus
import com.atlaspassport.app.domain.model.PoiCategory
import com.atlaspassport.app.ui.components.AnimatedPlaceSeal
import com.atlaspassport.app.ui.components.NetworkStatusPill
import com.atlaspassport.app.ui.components.VectorBitmapHelper
import com.atlaspassport.app.ui.security.AtlasShieldSheet
import org.maplibre.android.geometry.LatLng

@Composable
fun MapScreen(
    hasLocationPermission: Boolean,
    onRequestLocationPermission: () -> Unit,
    onOpenPlaceDetail: (String) -> Unit,
    viewModel: MapViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val currentTravel = state.places.firstOrNull { it.status == PlaceStatus.CURRENT_TRAVEL }
        ?: state.places.firstOrNull()

    var userLocation by remember { mutableStateOf<LatLng?>(null) }
    var hasCenteredOnUser by remember { mutableStateOf(false) }
    var cameraMoveTrigger by remember { mutableIntStateOf(0) }
    var worldViewTrigger by remember { mutableIntStateOf(0) }
    var showShieldSheet by remember { mutableStateOf(false) }
    var cameraTarget by remember {
        mutableStateOf(
            currentTravel?.let { LatLng(it.latitude, it.longitude) } ?: LatLng(22.5937, 78.9629)
        )
    }
    var cameraZoom by remember { mutableDoubleStateOf(11.5) }

    // Smooth curved great-circle journey arcs connecting saved destinations globally
    val worldArcs = remember(state.places, userLocation) {
        val ordered = state.places.sortedBy { it.createdAtEpochMs }
        val arcs = mutableListOf<List<GeoPoint>>()
        for (i in 0 until ordered.size - 1) {
            arcs.add(
                GeoMath.greatCircleArc(
                    origin = GeoPoint(ordered[i].latitude, ordered[i].longitude),
                    destination = GeoPoint(ordered[i + 1].latitude, ordered[i + 1].longitude),
                    segments = 24
                )
            )
        }
        val live = userLocation
        if (live != null && currentTravel != null) {
            val distMeters = GeoMath.haversineDistanceMeters(
                live.latitude, live.longitude, currentTravel.latitude, currentTravel.longitude
            )
            if (distMeters > 5_000.0) {
                arcs.add(
                    GeoMath.greatCircleArc(
                        origin = GeoPoint(live.latitude, live.longitude),
                        destination = GeoPoint(currentTravel.latitude, currentTravel.longitude),
                        segments = 24
                    )
                )
            }
        }
        arcs
    }

    Box(modifier = Modifier.fillMaxSize()) {
        MapLibreComposable(
            places = state.places,
            pois = state.visiblePois,
            routePoints = state.routePoints,
            worldArcs = worldArcs,
            cameraTarget = cameraTarget,
            cameraZoom = cameraZoom,
            cameraMoveTrigger = cameraMoveTrigger,
            worldViewTrigger = worldViewTrigger,
            hasLocationPermission = hasLocationPermission,
            onUserLocationChanged = { latLng ->
                userLocation = latLng
                if (!hasCenteredOnUser) {
                    hasCenteredOnUser = true
                    cameraTarget = latLng
                    cameraZoom = 13.8
                    cameraMoveTrigger++
                }
            },
            onPlaceClick = { placeId -> viewModel.selectPlace(placeId) },
            onPoiClick = { poiId ->
                state.visiblePois.find { it.id == poiId }?.let { viewModel.selectPoi(it) }
            },
            modifier = Modifier.fillMaxSize()
        )

        // Top overlay: live pill + Shield button + network pill + 6-category POI filters
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    shadowElevation = 3.dp
                ) {
                    val pillText = when {
                        userLocation != null -> "Atlas · Your Location"
                        hasLocationPermission -> "Atlas · Locating…"
                        else -> currentTravel?.let { "Atlas · ${it.name}" } ?: "AtlasPassport"
                    }
                    Text(
                        text = pillText,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = { showShieldSheet = true },
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                        shadowElevation = 3.dp
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Security,
                            contentDescription = "Atlas Shield Security",
                            tint = PassportGold,
                            modifier = Modifier
                                .padding(7.dp)
                                .size(18.dp)
                        )
                    }
                    NetworkStatusPill(
                        isOnline = state.isOnline,
                        pendingCount = state.pendingSyncCount
                    )
                }
            }

            // 6 Toggleable POI Category Filter Chips
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(PoiCategory.entries) { category ->
                    val selected = category in state.enabledCategories
                    val accent = Color(android.graphics.Color.parseColor(category.colorHex))
                    FilterChip(
                        selected = selected,
                        onClick = { viewModel.toggleCategory(category) },
                        label = {
                            Text(
                                text = category.pluralLabel,
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        leadingIcon = {
                            Image(
                                painter = painterResource(VectorBitmapHelper.poiDrawableRes(category)),
                                contentDescription = category.label,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                            selectedContainerColor = accent.copy(alpha = 0.22f),
                            selectedLabelColor = MaterialTheme.colorScheme.onSurface
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = Color.Transparent,
                            selectedBorderColor = accent
                        )
                    )
                }
            }

            // Active route summary pill
            state.activeRoute?.let { route ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.92f),
                    modifier = Modifier.padding(horizontal = 16.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Directions,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "${DateFormatters.formatDistance(route.distanceMeters)} · ${
                                DateFormatters.formatDuration(route.durationSeconds)
                            } (${if (route.isFallbackStraightLine) "offline straight-line" else "OSRM"})",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White
                        )
                        IconButton(
                            onClick = { viewModel.clearRoute() },
                            modifier = Modifier.size(20.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Clear route",
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            // Stamp unlock banner
            AnimatedVisibility(
                visible = state.unlockedBanner != null,
                enter = fadeIn() + slideInVertically(),
                exit = fadeOut() + slideOutVertically()
            ) {
                state.unlockedBanner?.let { banner ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = BotanicalSage,
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = banner,
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { viewModel.dismissBanner() },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Dismiss", tint = Color.White)
                            }
                        }
                    }
                }
            }
        }

        // Stacked aesthetic map controls: World View (Globe) + Foreground Live GPS
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = if (state.selectedPlace != null || state.selectedPoi != null) 212.dp else 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SmallFloatingActionButton(
                onClick = { worldViewTrigger++ },
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = PassportGold
            ) {
                Icon(Icons.Rounded.Public, contentDescription = "World map view")
            }

            FloatingActionButton(
                onClick = {
                    val live = userLocation
                    when {
                        live != null -> {
                            cameraTarget = live
                            cameraZoom = 14.5
                            cameraMoveTrigger++
                        }
                        !hasLocationPermission -> onRequestLocationPermission()
                        currentTravel != null -> {
                            cameraTarget = LatLng(currentTravel.latitude, currentTravel.longitude)
                            cameraZoom = 12.2
                            cameraMoveTrigger++
                        }
                    }
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White
            ) {
                Icon(Icons.Rounded.MyLocation, contentDescription = "Center on my location")
            }
        }

        // Selected Place quick card
        AnimatedVisibility(
            visible = state.selectedPlace != null,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            state.selectedPlace?.let { place ->
                PlaceMarkerCard(
                    place = place,
                    onClose = { viewModel.clearSelection() },
                    onToggleVisited = { viewModel.toggleVisited(place) },
                    onDownloadPack = { viewModel.setCurrentTravel(place) },
                    onRoute = {
                        val originLat = userLocation?.latitude
                            ?: currentTravel?.takeIf { it.id != place.id }?.latitude
                            ?: (place.latitude - 0.045)
                        val originLon = userLocation?.longitude
                            ?: currentTravel?.takeIf { it.id != place.id }?.longitude
                            ?: (place.longitude - 0.045)
                        viewModel.buildRouteToPlace(place, originLat, originLon)
                    },
                    onOpenDetail = { onOpenPlaceDetail(place.id) }
                )
            }
        }

        // Selected POI quick card
        AnimatedVisibility(
            visible = state.selectedPoi != null,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            state.selectedPoi?.let { poi ->
                PoiMarkerCard(
                    poi = poi,
                    onClose = { viewModel.clearSelection() }
                )
            }
        }
    }

    if (showShieldSheet) {
        AtlasShieldSheet(onDismiss = { showShieldSheet = false })
    }
}

@Composable
private fun PlaceMarkerCard(
    place: TravelPlaceEntity,
    onClose: () -> Unit,
    onToggleVisited: () -> Unit,
    onDownloadPack: () -> Unit,
    onRoute: () -> Unit,
    onOpenDetail: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(12.dp),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 8.dp
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AnimatedPlaceSeal(
                    visited = place.status == PlaceStatus.VISITED,
                    size = 46.dp,
                    onClick = onToggleVisited
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = place.name,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${place.country} · ${place.effectiveSpecialty}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close")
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
                Text(
                    text = "Caching offline pack… ${place.offlineProgress}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onToggleVisited,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (place.status == PlaceStatus.VISITED) BotanicalSage else MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (place.status == PlaceStatus.VISITED) "Visited" else "Mark Visited")
                }
                OutlinedButton(onClick = onDownloadPack) {
                    Icon(Icons.Rounded.DownloadForOffline, contentDescription = "Download pack", modifier = Modifier.size(18.dp))
                }
                OutlinedButton(onClick = onRoute) {
                    Icon(Icons.Rounded.Directions, contentDescription = "Route", modifier = Modifier.size(18.dp))
                }
                OutlinedButton(onClick = onOpenDetail) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "Details", modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun PoiMarkerCard(
    poi: LocalPoiEntity,
    onClose: () -> Unit
) {
    val accent = Color(android.graphics.Color.parseColor(poi.category.colorHex))
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(12.dp),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 8.dp
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Image(
                painter = painterResource(VectorBitmapHelper.poiDrawableRes(poi.category)),
                contentDescription = poi.category.label,
                modifier = Modifier.size(44.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .background(accent.copy(alpha = 0.14f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = poi.category.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = accent
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = poi.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (poi.address.isNotBlank()) {
                    Text(
                        text = poi.address,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (poi.cuisine.isNotBlank()) {
                    Text(
                        text = "Cuisine: ${poi.cuisine.replace(';', ',').trim()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = CompassTerracotta
                    )
                }
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = "Close")
            }
        }
    }
}
