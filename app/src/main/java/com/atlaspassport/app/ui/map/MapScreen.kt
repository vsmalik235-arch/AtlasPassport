package com.atlaspassport.app.ui.map

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsBike
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.TurnRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.atlaspassport.app.R
import com.atlaspassport.app.core.common.DateFormatters
import com.atlaspassport.app.core.common.GeoMath
import com.atlaspassport.app.core.ui.theme.BotanicalSage
import com.atlaspassport.app.core.ui.theme.CompassTerracotta
import com.atlaspassport.app.core.ui.theme.PassportGold
import com.atlaspassport.app.data.local.entity.LocalPoiEntity
import com.atlaspassport.app.data.local.entity.TravelPlaceEntity
import com.atlaspassport.app.domain.model.ActiveRouteState
import com.atlaspassport.app.domain.model.ExploredPin
import com.atlaspassport.app.domain.model.GeoPoint
import com.atlaspassport.app.domain.model.MapStyleOption
import com.atlaspassport.app.domain.model.OfflinePackStatus
import com.atlaspassport.app.domain.model.PlaceStatus
import com.atlaspassport.app.domain.model.PoiCategory
import com.atlaspassport.app.domain.model.RouteProfile
import com.atlaspassport.app.ui.components.AnimatedPlaceSeal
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
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val currentTravel = state.places.firstOrNull { it.status == PlaceStatus.CURRENT_TRAVEL }
        ?: state.places.firstOrNull()

    var userLocation by remember { mutableStateOf<LatLng?>(null) }
    var viewportCenter by remember {
        mutableStateOf(
            currentTravel?.let { LatLng(it.latitude, it.longitude) } ?: LatLng(22.5937, 78.9629)
        )
    }
    var hasCenteredOnUser by remember { mutableStateOf(false) }
    var cameraMoveTrigger by remember { mutableIntStateOf(0) }
    var worldViewTrigger by remember { mutableIntStateOf(0) }
    var showShieldSheet by remember { mutableStateOf(false) }
    var showStyleMenu by remember { mutableStateOf(false) }
    var showStepsExpanded by remember { mutableStateOf(false) }
    var customPlaceDraft by remember { mutableStateOf<Triple<String, Double, Double>?>(null) }
    var cameraTarget by remember {
        mutableStateOf(
            currentTravel?.let { LatLng(it.latitude, it.longitude) } ?: LatLng(22.5937, 78.9629)
        )
    }
    var cameraZoom by remember { mutableDoubleStateOf(11.5) }

    val originForRouting: (Double, Double) -> Pair<Double, Double> = { destLat, destLon ->
        val live = userLocation
        when {
            live != null -> live.latitude to live.longitude
            currentTravel != null &&
                GeoMath.haversineDistanceMeters(currentTravel.latitude, currentTravel.longitude, destLat, destLon) > 100.0 ->
                currentTravel.latitude to currentTravel.longitude
            else -> (destLat - 0.03) to (destLon - 0.03)
        }
    }

    val worldArcs = remember(state.places, userLocation) {
        val ordered = state.places.sortedBy { it.createdAtEpochMs }
        val arcs = mutableListOf<List<GeoPoint>>()
        for (i in 0 until ordered.size - 1) {
            arcs.add(
                GeoMath.greatCircleArc(
                    GeoPoint(ordered[i].latitude, ordered[i].longitude),
                    GeoPoint(ordered[i + 1].latitude, ordered[i + 1].longitude),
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
                        GeoPoint(live.latitude, live.longitude),
                        GeoPoint(currentTravel.latitude, currentTravel.longitude),
                        segments = 24
                    )
                )
            }
        }
        arcs
    }

    val anyBottomCard = state.selectedPlace != null || state.selectedPoi != null || state.exploredPin != null

    Box(modifier = Modifier.fillMaxSize()) {
        MapLibreComposable(
            places = state.places,
            pois = state.visiblePois,
            routePoints = state.activeRoute?.points.orEmpty(),
            worldArcs = worldArcs,
            exploredPin = state.exploredPin,
            mapStyle = state.mapStyle,
            followUser = state.followUser,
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
                    cameraZoom = 14.0
                    cameraMoveTrigger++
                }
            },
            onCameraIdle = { center -> viewportCenter = center },
            onMapLongPress = { latLng ->
                focusManager.clearFocus()
                viewModel.dropPin(latLng.latitude, latLng.longitude)
            },
            onPlaceClick = { placeId ->
                focusManager.clearFocus()
                viewModel.selectPlace(placeId)
            },
            onPoiClick = { poiId ->
                focusManager.clearFocus()
                state.visiblePois.find { it.id == poiId }?.let { viewModel.selectPoi(it) }
            },
            modifier = Modifier.fillMaxSize()
        )

        // Top Google Maps-style floating Search Pill + Dropdown + Category Chips
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Unified floating search bar
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Search",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (state.searchQuery.isEmpty()) {
                            Text(
                                text = "Search places, farmhouses, shops or coords…",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = state.searchQuery,
                            onValueChange = {
                                val biasLat = userLocation?.latitude ?: viewportCenter.latitude
                                val biasLon = userLocation?.longitude ?: viewportCenter.longitude
                                viewModel.onSearchQueryChange(it, biasLat, biasLon)
                            },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.secondary),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    focusManager.clearFocus()
                                    val biasLat = userLocation?.latitude ?: viewportCenter.latitude
                                    val biasLon = userLocation?.longitude ?: viewportCenter.longitude
                                    viewModel.submitSearch(biasLat, biasLon)
                                }
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (state.isSearching) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .padding(horizontal = 6.dp)
                                .size(18.dp),
                            strokeWidth = 2.dp
                        )
                    } else if (state.searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { viewModel.clearSearch() },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search", modifier = Modifier.size(18.dp))
                        }
                    }

                    // Atlas Shield icon inside pill
                    IconButton(
                        onClick = { showShieldSheet = true },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Security,
                            contentDescription = "Atlas Shield",
                            tint = PassportGold,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    // Compact Online/Offline status dot badge
                    Box(
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(if (state.isOnline) BotanicalSage else CompassTerracotta)
                    )
                }
            }

            // Live autocomplete dropdown (offline saved + cached POIs + Overpass Local + Photon + Nominatim + Coords)
            val trimmedQuery = state.searchQuery.trim()
            AnimatedVisibility(visible = trimmedQuery.length >= 2) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.98f),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .heightIn(max = 320.dp)
                ) {
                    LazyColumn {
                        items(state.searchResults, key = { it.id }) { hit ->
                            val distText = (userLocation ?: viewportCenter).let { ref ->
                                DateFormatters.formatDistance(
                                    GeoMath.haversineDistanceMeters(
                                        ref.latitude, ref.longitude, hit.latitude, hit.longitude
                                    )
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        focusManager.clearFocus()
                                        viewModel.selectSearchHit(hit)
                                        cameraTarget = LatLng(hit.latitude, hit.longitude)
                                        cameraZoom = if (
                                            hit.cachedPoi != null ||
                                            hit.source == "Local OSM" ||
                                            hit.source == "Coordinates" ||
                                            hit.source == "Photon"
                                        ) 15.2 else 12.8
                                        cameraMoveTrigger++
                                    }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LocationOn,
                                    contentDescription = null,
                                    tint = when (hit.source) {
                                        "Saved", "Local OSM" -> BotanicalSage
                                        "Coordinates" -> PassportGold
                                        else -> CompassTerracotta
                                    },
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = hit.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = hit.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = distText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = hit.source,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                        }

                        if (!state.isSearching && state.searchResults.isEmpty()) {
                            item(key = "no_osm_hits") {
                                Text(
                                    text = "Not listed on OpenStreetMap yet. You can add it offline below, paste its GPS coords/pin link, or check an external map:",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                            }
                        }

                        // Action footer for unlisted farmhouses, villas, and small local businesses
                        item(key = "add_custom_local") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        focusManager.clearFocus()
                                        val target = userLocation ?: viewportCenter
                                        customPlaceDraft = Triple(trimmedQuery, target.latitude, target.longitude)
                                    }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AddLocationAlt,
                                    contentDescription = null,
                                    tint = BotanicalSage,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Add \"$trimmedQuery\" on this map",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Save farmhouse, shop or pin offline forever (long-press map to pick exact spot)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2
                                    )
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                        }

                        item(key = "external_map_handoff") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        focusManager.clearFocus()
                                        val ref = userLocation ?: viewportCenter
                                        val geoUri = Uri.parse(
                                            "geo:${ref.latitude},${ref.longitude}?q=${Uri.encode(trimmedQuery)}"
                                        )
                                        val intent = Intent(Intent.ACTION_VIEW, geoUri)
                                        runCatching { context.startActivity(intent) }
                                    }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Look up \"$trimmedQuery\" in another map app",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // "Search this area" + 6 Toggleable POI Category Filter Chips
            if (trimmedQuery.length < 2) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item(key = "explore_area") {
                        FilterChip(
                            selected = state.isExploringArea,
                            onClick = {
                                viewModel.exploreNearby(viewportCenter.latitude, viewportCenter.longitude)
                            },
                            label = {
                                Text(
                                    text = if (state.isExploringArea) "Scanning…" else "Search area",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            leadingIcon = {
                                if (state.isExploringArea) {
                                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 1.8.dp)
                                } else {
                                    Icon(Icons.Rounded.Radar, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.92f),
                                labelColor = Color.White,
                                iconColor = PassportGold,
                                selectedContainerColor = MaterialTheme.colorScheme.primary
                            ),
                            border = null
                        )
                    }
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
                                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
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
            }

            // Active Google Maps-style Directions Banner with Drive / Walk / Cycle & Turn Steps
            state.activeRoute?.let { route ->
                ActiveRouteBanner(
                    route = route,
                    followUser = state.followUser,
                    stepsExpanded = showStepsExpanded,
                    onToggleSteps = { showStepsExpanded = !showStepsExpanded },
                    onSelectProfile = { profile ->
                        val (oLat, oLon) = originForRouting(route.destLat, route.destLon)
                        viewModel.switchRouteProfile(profile, oLat, oLon)
                    },
                    onToggleFollow = {
                        if (!hasLocationPermission) onRequestLocationPermission()
                        viewModel.toggleFollowUser()
                    },
                    onClear = {
                        showStepsExpanded = false
                        viewModel.clearRoute()
                    }
                )
            }

            // Toast / status banner (stamp unlocked, saved pin, nearby POIs)
            AnimatedVisibility(
                visible = state.statusBanner != null,
                enter = fadeIn() + slideInVertically(),
                exit = fadeOut() + slideOutVertically()
            ) {
                state.statusBanner?.let { banner ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = BotanicalSage,
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp)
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

        // Right-side stacked map controls: Layers, World Globe, Live GPS
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 14.dp, bottom = if (anyBottomCard) 232.dp else 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box {
                SmallFloatingActionButton(
                    onClick = { showStyleMenu = true },
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.primary
                ) {
                    Icon(Icons.Rounded.Layers, contentDescription = "Map style layers")
                }
                DropdownMenu(
                    expanded = showStyleMenu,
                    onDismissRequest = { showStyleMenu = false }
                ) {
                    MapStyleOption.entries.forEach { option ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (state.mapStyle == option) "✓ ${option.label}" else option.label,
                                    fontWeight = if (state.mapStyle == option) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            onClick = {
                                viewModel.setMapStyle(option)
                                showStyleMenu = false
                            }
                        )
                    }
                }
            }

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
                            cameraZoom = 14.8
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
                containerColor = if (state.followUser) BotanicalSage else MaterialTheme.colorScheme.primary,
                contentColor = Color.White
            ) {
                Icon(Icons.Rounded.MyLocation, contentDescription = "Center on my location")
            }
        }

        // Selected Saved Place Card
        AnimatedVisibility(
            visible = state.selectedPlace != null,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            state.selectedPlace?.let { place ->
                PlaceMarkerCard(
                    place = place,
                    userLocation = userLocation,
                    onClose = { viewModel.clearSelection() },
                    onToggleVisited = { viewModel.toggleVisited(place) },
                    onDownloadPack = { viewModel.setCurrentTravel(place) },
                    onRoute = {
                        val (oLat, oLon) = originForRouting(place.latitude, place.longitude)
                        viewModel.routeToTarget(
                            savedPlaceId = place.id,
                            name = place.name,
                            originLat = oLat,
                            originLon = oLon,
                            destLat = place.latitude,
                            destLon = place.longitude
                        )
                    },
                    onOpenDetail = { onOpenPlaceDetail(place.id) }
                )
            }
        }

        // Searched / Long-Press Dropped Pin Card
        AnimatedVisibility(
            visible = state.exploredPin != null,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            state.exploredPin?.let { pin ->
                ExploredPinCard(
                    pin = pin,
                    userLocation = userLocation,
                    onClose = { viewModel.clearSelection() },
                    onDirections = {
                        val (oLat, oLon) = originForRouting(pin.latitude, pin.longitude)
                        viewModel.routeToTarget(
                            savedPlaceId = null,
                            name = pin.name,
                            originLat = oLat,
                            originLon = oLon,
                            destLat = pin.latitude,
                            destLon = pin.longitude
                        )
                    },
                    onNearby = { viewModel.exploreNearby(pin.latitude, pin.longitude) },
                    onEditAndSave = {
                        val prefill = if (pin.name == "Dropped Pin" || pin.name == "Pinned Location") "" else pin.name
                        customPlaceDraft = Triple(prefill, pin.latitude, pin.longitude)
                    },
                    onSaveTrip = { viewModel.saveExploredPinToTrips(pin, downloadOfflinePack = false) },
                    onSaveOffline = { viewModel.saveExploredPinToTrips(pin, downloadOfflinePack = true) }
                )
            }
        }

        // Selected POI Card
        AnimatedVisibility(
            visible = state.selectedPoi != null,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            state.selectedPoi?.let { poi ->
                PoiMarkerCard(
                    poi = poi,
                    userLocation = userLocation,
                    onDirections = {
                        val (oLat, oLon) = originForRouting(poi.latitude, poi.longitude)
                        viewModel.routeToTarget(
                            savedPlaceId = null,
                            name = poi.name,
                            originLat = oLat,
                            originLon = oLon,
                            destLat = poi.latitude,
                            destLon = poi.longitude
                        )
                    },
                    onClose = { viewModel.clearSelection() }
                )
            }
        }
    }

    if (showShieldSheet) {
        AtlasShieldSheet(onDismiss = { showShieldSheet = false })
    }

    customPlaceDraft?.let { (initialName, lat, lon) ->
        AddCustomPlaceDialog(
            initialName = initialName,
            latitude = lat,
            longitude = lon,
            onDismiss = { customPlaceDraft = null },
            onSave = { name, category, notes, downloadOffline ->
                viewModel.saveCustomPlace(
                    name = name,
                    categoryHint = category,
                    notes = notes,
                    latitude = lat,
                    longitude = lon,
                    downloadOfflinePack = downloadOffline
                )
                customPlaceDraft = null
            }
        )
    }
}

@Composable
private fun ActiveRouteBanner(
    route: ActiveRouteState,
    followUser: Boolean,
    stepsExpanded: Boolean,
    onToggleSteps: () -> Unit,
    onSelectProfile: (RouteProfile) -> Unit,
    onToggleFollow: () -> Unit,
    onClear: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.96f),
        shadowElevation = 6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Directions, contentDescription = null, tint = PassportGold, modifier = Modifier.size(20.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${DateFormatters.formatDistance(route.distanceMeters)} · ${DateFormatters.formatDuration(route.durationSeconds)}",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                    Text(
                        text = "${route.destinationName} · ${if (route.isFallbackStraightLine) "straight-line offline" else "OSRM"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onToggleFollow, modifier = Modifier.size(32.dp)) {
                    Icon(
                        Icons.Rounded.Navigation,
                        contentDescription = "Follow mode",
                        tint = if (followUser) BotanicalSage else Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onClear, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Clear route", tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }

            Spacer(Modifier.height(6.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RouteProfile.entries.forEach { profile ->
                    val selected = profile == route.profile
                    val icon = when (profile) {
                        RouteProfile.DRIVING -> Icons.Rounded.DirectionsCar
                        RouteProfile.WALKING -> Icons.AutoMirrored.Rounded.DirectionsWalk
                        RouteProfile.CYCLING -> Icons.AutoMirrored.Rounded.DirectionsBike
                    }
                    Surface(
                        onClick = { onSelectProfile(profile) },
                        shape = RoundedCornerShape(50),
                        color = if (selected) PassportGold else Color.White.copy(alpha = 0.14f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                icon,
                                contentDescription = profile.label,
                                tint = if (selected) Color(0xFF0E1F36) else Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = profile.label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (selected) Color(0xFF0E1F36) else Color.White
                            )
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                if (route.steps.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onToggleSteps)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Steps", style = MaterialTheme.typography.labelSmall, color = Color.White)
                        Icon(
                            if (stepsExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = "Toggle turn steps",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            if (stepsExpanded && route.steps.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                HorizontalDivider(color = Color.White.copy(alpha = 0.16f))
                Spacer(Modifier.height(6.dp))
                LazyColumn(modifier = Modifier.heightIn(max = 150.dp)) {
                    items(route.steps) { step ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.TurnRight, contentDescription = null, tint = PassportGold, modifier = Modifier.size(16.dp))
                            Text(
                                text = step.instruction,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = DateFormatters.formatDistance(step.distanceMeters),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.72f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExploredPinCard(
    pin: ExploredPin,
    userLocation: LatLng?,
    onClose: () -> Unit,
    onDirections: () -> Unit,
    onNearby: () -> Unit,
    onEditAndSave: () -> Unit,
    onSaveTrip: () -> Unit,
    onSaveOffline: () -> Unit
) {
    val distText = userLocation?.let { live ->
        DateFormatters.formatDistance(
            GeoMath.haversineDistanceMeters(live.latitude, live.longitude, pin.latitude, pin.longitude)
        )
    }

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
                Image(
                    painter = painterResource(R.drawable.ic_explored_pin),
                    contentDescription = "Dropped pin",
                    modifier = Modifier.size(44.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = pin.name,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append(pin.subtitle)
                            if (distText != null) append(" · $distText away")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onEditAndSave) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Name & save place")
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close")
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onDirections, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Directions, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Directions")
                }
                OutlinedButton(onClick = onNearby) {
                    Icon(Icons.Rounded.Radar, contentDescription = "Nearby", modifier = Modifier.size(18.dp))
                }
                OutlinedButton(onClick = onSaveTrip) {
                    Icon(Icons.Rounded.BookmarkAdd, contentDescription = "Save to Trips", modifier = Modifier.size(18.dp))
                }
                OutlinedButton(onClick = onSaveOffline) {
                    Icon(Icons.Rounded.DownloadForOffline, contentDescription = "Save offline pack", modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun PlaceMarkerCard(
    place: TravelPlaceEntity,
    userLocation: LatLng?,
    onClose: () -> Unit,
    onToggleVisited: () -> Unit,
    onDownloadPack: () -> Unit,
    onRoute: () -> Unit,
    onOpenDetail: () -> Unit
) {
    val distText = userLocation?.let { live ->
        DateFormatters.formatDistance(
            GeoMath.haversineDistanceMeters(live.latitude, live.longitude, place.latitude, place.longitude)
        )
    }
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
                        text = buildString {
                            append(place.country.ifBlank { "Saved" })
                            append(" · ")
                            append(place.effectiveSpecialty)
                            if (distText != null) append(" · $distText")
                        },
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
    userLocation: LatLng?,
    onDirections: () -> Unit,
    onClose: () -> Unit
) {
    val accent = Color(android.graphics.Color.parseColor(poi.category.colorHex))
    val distText = userLocation?.let { live ->
        DateFormatters.formatDistance(
            GeoMath.haversineDistanceMeters(live.latitude, live.longitude, poi.latitude, poi.longitude)
        )
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(12.dp),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 8.dp
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Image(
                    painter = painterResource(VectorBitmapHelper.poiDrawableRes(poi.category)),
                    contentDescription = poi.category.label,
                    modifier = Modifier.size(44.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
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
                        if (distText != null) {
                            Text(
                                text = "$distText away",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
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
            Spacer(Modifier.height(10.dp))
            Button(onClick = onDirections, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Directions, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Directions")
            }
        }
    }
}

@Composable
private fun AddCustomPlaceDialog(
    initialName: String,
    latitude: Double,
    longitude: Double,
    onDismiss: () -> Unit,
    onSave: (name: String, category: String, notes: String, downloadOffline: Boolean) -> Unit
) {
    val categoryOptions = listOf("Farmhouse", "Local Shop", "Homestay", "Dhaba / Food", "Enterprise", "Temple")
    var placeName by remember(initialName) { mutableStateOf(initialName) }
    var selectedCategory by remember { mutableStateOf("Farmhouse") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.AddLocationAlt, contentDescription = null, tint = BotanicalSage)
                Text("Add Local Place")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = String.format(java.util.Locale.US, "Pin: %.5f, %.5f", latitude, longitude),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = placeName,
                    onValueChange = { placeName = it },
                    label = { Text("Place / Business Name") },
                    placeholder = { Text("e.g., Patil Farmhouse, Shree Dairy") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(categoryOptions) { option ->
                        FilterChip(
                            selected = selectedCategory == option,
                            onClick = { selectedCategory = option },
                            label = { Text(option, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes / Phone / Landmark (optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Tip: Saved locally in Room and searchable offline. You can also paste WhatsApp coordinates or map links in the search bar.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(placeName, selectedCategory, notes, false) },
                enabled = placeName.isNotBlank()
            ) {
                Text("Save Place")
            }
        },
        dismissButton = {
            Row {
                TextButton(
                    onClick = { onSave(placeName, selectedCategory, notes, true) },
                    enabled = placeName.isNotBlank()
                ) {
                    Text("Save Offline Pack")
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        }
    )
}
