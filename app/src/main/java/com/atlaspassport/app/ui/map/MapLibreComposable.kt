package com.atlaspassport.app.ui.map

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.os.Looper
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.atlaspassport.app.R
import com.atlaspassport.app.data.local.entity.LocalPoiEntity
import com.atlaspassport.app.data.local.entity.TravelPlaceEntity
import com.atlaspassport.app.domain.model.ExploredPin
import com.atlaspassport.app.domain.model.GeoPoint
import com.atlaspassport.app.domain.model.MapStyleOption
import com.atlaspassport.app.domain.model.PlaceStatus
import com.atlaspassport.app.domain.model.PoiCategory
import com.atlaspassport.app.location.LocationPermissionHelper
import com.atlaspassport.app.ui.components.VectorBitmapHelper
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.location.LocationComponentActivationOptions
import org.maplibre.android.location.LocationComponentOptions
import org.maplibre.android.location.modes.CameraMode
import org.maplibre.android.location.modes.RenderMode
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point

private const val SRC_PLACES = "atlas-places-source"
private const val SRC_POIS = "atlas-pois-source"
private const val SRC_ROUTE = "atlas-route-source"
private const val SRC_WORLD_ARCS = "atlas-world-arcs-source"
private const val SRC_EXPLORED_PIN = "atlas-explored-pin-source"
private const val LAYER_PLACES = "atlas-places-layer"
private const val LAYER_POIS = "atlas-pois-layer"
private const val LAYER_ROUTE = "atlas-route-layer"
private const val LAYER_WORLD_ARCS = "atlas-world-arcs-layer"
private const val LAYER_EXPLORED_PIN = "atlas-explored-pin-layer"
private const val ICON_VISITED = "place_visited"
private const val ICON_UNVISITED = "place_unvisited"
private const val ICON_EXPLORED = "place_explored_pin"

@Composable
fun MapLibreComposable(
    places: List<TravelPlaceEntity>,
    pois: List<LocalPoiEntity>,
    routePoints: List<GeoPoint>,
    worldArcs: List<List<GeoPoint>>,
    exploredPin: ExploredPin?,
    mapStyle: MapStyleOption,
    followUser: Boolean,
    cameraTarget: LatLng?,
    cameraZoom: Double,
    cameraMoveTrigger: Int = 0,
    worldViewTrigger: Int = 0,
    hasLocationPermission: Boolean,
    onUserLocationChanged: (LatLng) -> Unit,
    onCameraIdle: (LatLng) -> Unit,
    onMapLongPress: (LatLng) -> Unit,
    onPlaceClick: (String) -> Unit,
    onPoiClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var mapRef by remember { mutableStateOf<MapLibreMap?>(null) }
    var styleReadyVersion by remember { mutableStateOf(0) }
    var loadedStyleUrl by remember { mutableStateOf<String?>(null) }
    var isForeground by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }

    val mapView = remember {
        MapView(context).apply {
            onCreate(Bundle())
        }
    }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    isForeground = true
                    mapView.onStart()
                }
                Lifecycle.Event.ON_RESUME -> {
                    isForeground = true
                    mapView.onResume()
                }
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> {
                    isForeground = false
                    disableLocationComponent(mapRef)
                    mapView.onStop()
                }
                Lifecycle.Event.ON_DESTROY -> {
                    isForeground = false
                    disableLocationComponent(mapRef)
                    mapView.onDestroy()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            disableLocationComponent(mapRef)
            mapView.onPause()
            mapView.onStop()
            mapView.onDestroy()
        }
    }

    // Load or swap OpenFreeMap style cleanly (Liberty / Bright / Dark)
    LaunchedEffect(mapRef, mapStyle) {
        val map = mapRef ?: return@LaunchedEffect
        if (loadedStyleUrl == mapStyle.styleUrl) return@LaunchedEffect
        loadedStyleUrl = mapStyle.styleUrl
        map.setStyle(mapStyle.styleUrl) { style ->
            registerMarkerImages(context, style)
            setupOverlayLayers(style, isDark = mapStyle == MapStyleOption.DARK)
            styleReadyVersion++
        }
    }

    // Foreground-only MapLibre LocationComponent puck + follow-user camera mode
    LaunchedEffect(styleReadyVersion, mapRef, hasLocationPermission, isForeground, followUser) {
        val map = mapRef ?: return@LaunchedEffect
        val style = map.style ?: return@LaunchedEffect
        if (styleReadyVersion == 0) return@LaunchedEffect

        val permitted = hasLocationPermission || LocationPermissionHelper.hasAnyLocation(context)
        if (permitted && isForeground) {
            enableLocationComponent(context, map, style, followUser)
        } else {
            disableLocationComponent(map)
        }
    }

    // Foreground-only FusedLocationProviderClient updates
    DisposableEffect(context, lifecycleOwner, hasLocationPermission, isForeground) {
        val permitted = hasLocationPermission || LocationPermissionHelper.hasAnyLocation(context)
        if (!permitted || !isForeground) {
            return@DisposableEffect onDispose {}
        }

        val fusedClient = LocationServices.getFusedLocationProviderClient(context)
        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val loc = result.lastLocation ?: return
                onUserLocationChanged(LatLng(loc.latitude, loc.longitude))
            }
        }
        val priority = if (LocationPermissionHelper.hasFineLocation(context)) {
            Priority.PRIORITY_HIGH_ACCURACY
        } else {
            Priority.PRIORITY_BALANCED_POWER_ACCURACY
        }
        val request = LocationRequest.Builder(priority, 5_000L)
            .setMinUpdateIntervalMillis(2_500L)
            .setWaitForAccurateLocation(false)
            .build()

        try {
            fusedClient.lastLocation.addOnSuccessListener { loc ->
                if (loc != null) {
                    onUserLocationChanged(LatLng(loc.latitude, loc.longitude))
                }
            }
            fusedClient.requestLocationUpdates(request, callback, Looper.getMainLooper())
        } catch (_: SecurityException) {
            // Permission revoked mid-flight; foreground puck stays inactive
        }

        onDispose {
            runCatching { fusedClient.removeLocationUpdates(callback) }
        }
    }

    LaunchedEffect(styleReadyVersion, places) {
        val style = mapRef?.style ?: return@LaunchedEffect
        if (styleReadyVersion == 0) return@LaunchedEffect
        val features = places.map { place ->
            Feature.fromGeometry(Point.fromLngLat(place.longitude, place.latitude)).apply {
                addStringProperty("id", place.id)
                addStringProperty("name", place.name)
                addStringProperty(
                    "icon",
                    if (place.status == PlaceStatus.VISITED) ICON_VISITED else ICON_UNVISITED
                )
            }
        }
        style.getSourceAs<GeoJsonSource>(SRC_PLACES)
            ?.setGeoJson(FeatureCollection.fromFeatures(features))
    }

    LaunchedEffect(styleReadyVersion, pois) {
        val style = mapRef?.style ?: return@LaunchedEffect
        if (styleReadyVersion == 0) return@LaunchedEffect
        val features = pois.map { poi ->
            Feature.fromGeometry(Point.fromLngLat(poi.longitude, poi.latitude)).apply {
                addStringProperty("id", poi.id)
                addStringProperty("name", poi.name)
                addStringProperty("icon", poi.category.iconResName)
            }
        }
        style.getSourceAs<GeoJsonSource>(SRC_POIS)
            ?.setGeoJson(FeatureCollection.fromFeatures(features))
    }

    LaunchedEffect(styleReadyVersion, exploredPin) {
        val style = mapRef?.style ?: return@LaunchedEffect
        if (styleReadyVersion == 0) return@LaunchedEffect
        val source = style.getSourceAs<GeoJsonSource>(SRC_EXPLORED_PIN) ?: return@LaunchedEffect
        if (exploredPin != null) {
            val feature = Feature.fromGeometry(
                Point.fromLngLat(exploredPin.longitude, exploredPin.latitude)
            ).apply {
                addStringProperty("icon", ICON_EXPLORED)
            }
            source.setGeoJson(feature)
        } else {
            source.setGeoJson(FeatureCollection.fromFeatures(emptyList()))
        }
    }

    LaunchedEffect(styleReadyVersion, routePoints) {
        val style = mapRef?.style ?: return@LaunchedEffect
        if (styleReadyVersion == 0) return@LaunchedEffect
        val source = style.getSourceAs<GeoJsonSource>(SRC_ROUTE) ?: return@LaunchedEffect
        if (routePoints.size >= 2) {
            val line = LineString.fromLngLats(
                routePoints.map { Point.fromLngLat(it.longitude, it.latitude) }
            )
            source.setGeoJson(Feature.fromGeometry(line))
        } else {
            source.setGeoJson(FeatureCollection.fromFeatures(emptyList()))
        }
    }

    LaunchedEffect(styleReadyVersion, worldArcs) {
        val style = mapRef?.style ?: return@LaunchedEffect
        if (styleReadyVersion == 0) return@LaunchedEffect
        val source = style.getSourceAs<GeoJsonSource>(SRC_WORLD_ARCS) ?: return@LaunchedEffect
        val features = worldArcs
            .filter { it.size >= 2 }
            .map { arc ->
                Feature.fromGeometry(
                    LineString.fromLngLats(arc.map { Point.fromLngLat(it.longitude, it.latitude) })
                )
            }
        source.setGeoJson(FeatureCollection.fromFeatures(features))
    }

    LaunchedEffect(mapRef, worldViewTrigger) {
        if (worldViewTrigger == 0) return@LaunchedEffect
        val map = mapRef ?: return@LaunchedEffect
        if (places.size >= 2) {
            val boundsBuilder = LatLngBounds.Builder()
            places.forEach { boundsBuilder.include(LatLng(it.latitude, it.longitude)) }
            map.animateCamera(CameraUpdateFactory.newLatLngBounds(boundsBuilder.build(), 120), 800)
        } else {
            map.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(20.0, 88.0), 2.1), 800)
        }
    }

    LaunchedEffect(mapRef, cameraTarget, cameraZoom, cameraMoveTrigger) {
        val target = cameraTarget ?: return@LaunchedEffect
        mapRef?.animateCamera(CameraUpdateFactory.newLatLngZoom(target, cameraZoom), 650)
    }

    Box(modifier = modifier) {
        AndroidView(
            factory = {
                mapView.apply {
                    getMapAsync { map ->
                        mapRef = map
                        map.uiSettings.isCompassEnabled = true
                        map.uiSettings.isRotateGesturesEnabled = true
                        map.uiSettings.isTiltGesturesEnabled = true
                        map.addOnCameraIdleListener {
                            map.cameraPosition.target?.let { onCameraIdle(it) }
                        }
                        map.addOnMapLongClickListener { latLng ->
                            onMapLongPress(latLng)
                            true
                        }
                        map.addOnMapClickListener { latLng ->
                            val screenPoint = map.projection.toScreenLocation(latLng)
                            val placeHits = map.queryRenderedFeatures(screenPoint, LAYER_PLACES)
                            val hitPlaceId = placeHits.firstOrNull()?.getStringProperty("id")
                            if (hitPlaceId != null) {
                                onPlaceClick(hitPlaceId)
                                return@addOnMapClickListener true
                            }
                            val poiHits = map.queryRenderedFeatures(screenPoint, LAYER_POIS)
                            val hitPoiId = poiHits.firstOrNull()?.getStringProperty("id")
                            if (hitPoiId != null) {
                                onPoiClick(hitPoiId)
                                return@addOnMapClickListener true
                            }
                            false
                        }
                        cameraTarget?.let { target ->
                            map.moveCamera(CameraUpdateFactory.newLatLngZoom(target, cameraZoom))
                        }
                    }
                }
            },
            modifier = modifier
        )
    }
}

@SuppressLint("MissingPermission")
private fun enableLocationComponent(
    context: android.content.Context,
    map: MapLibreMap,
    style: Style,
    followUser: Boolean
) {
    runCatching {
        val options = LocationComponentOptions.builder(context)
            .accuracyColor(AndroidColor.parseColor("#2563EB"))
            .accuracyAlpha(0.22f)
            .foregroundTintColor(AndroidColor.parseColor("#1B2A41"))
            .bearingTintColor(AndroidColor.parseColor("#C45C3E"))
            .pulseEnabled(true)
            .pulseColor(AndroidColor.parseColor("#2E6F5E"))
            .pulseAlpha(0.45f)
            .elevation(6f)
            .build()

        val activationOptions = LocationComponentActivationOptions.builder(context, style)
            .locationComponentOptions(options)
            .useDefaultLocationEngine(true)
            .build()

        map.locationComponent.apply {
            if (!isLocationComponentActivated) {
                activateLocationComponent(activationOptions)
            }
            isLocationComponentEnabled = true
            cameraMode = if (followUser) CameraMode.TRACKING_COMPASS else CameraMode.NONE
            renderMode = RenderMode.COMPASS
        }
    }
}

@SuppressLint("MissingPermission")
private fun disableLocationComponent(map: MapLibreMap?) {
    runCatching {
        val lc = map?.locationComponent ?: return
        if (lc.isLocationComponentActivated && lc.isLocationComponentEnabled) {
            lc.isLocationComponentEnabled = false
        }
    }
}

private fun registerMarkerImages(context: android.content.Context, style: Style) {
    style.addImage(
        ICON_VISITED,
        VectorBitmapHelper.renderBitmap(context, R.drawable.ic_place_visited_badge, 108)
    )
    style.addImage(
        ICON_UNVISITED,
        VectorBitmapHelper.renderBitmap(context, R.drawable.ic_place_unvisited_badge, 108)
    )
    style.addImage(
        ICON_EXPLORED,
        VectorBitmapHelper.renderBitmap(context, R.drawable.ic_explored_pin, 112)
    )
    for (category in PoiCategory.entries) {
        style.addImage(
            category.iconResName,
            VectorBitmapHelper.renderBitmap(
                context = context,
                drawableRes = VectorBitmapHelper.poiDrawableRes(category),
                sizePx = 88
            )
        )
    }
}

private fun setupOverlayLayers(style: Style, isDark: Boolean) {
    style.addSource(GeoJsonSource(SRC_WORLD_ARCS))
    style.addLayer(
        LineLayer(LAYER_WORLD_ARCS, SRC_WORLD_ARCS).withProperties(
            PropertyFactory.lineColor(AndroidColor.parseColor(if (isDark) "#F2D392" else "#C89B3C")),
            PropertyFactory.lineWidth(2.6f),
            PropertyFactory.lineOpacity(0.84f),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
            PropertyFactory.lineDasharray(arrayOf(2.4f, 1.8f))
        )
    )

    style.addSource(GeoJsonSource(SRC_ROUTE))
    style.addLayer(
        LineLayer(LAYER_ROUTE, SRC_ROUTE).withProperties(
            PropertyFactory.lineColor(AndroidColor.parseColor("#C45C3E")),
            PropertyFactory.lineWidth(5.2f),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
        )
    )

    style.addSource(GeoJsonSource(SRC_POIS))
    style.addLayer(
        SymbolLayer(LAYER_POIS, SRC_POIS).withProperties(
            PropertyFactory.iconImage(Expression.get("icon")),
            PropertyFactory.iconSize(0.72f),
            PropertyFactory.iconAllowOverlap(true),
            PropertyFactory.iconIgnorePlacement(true)
        )
    )

    style.addSource(GeoJsonSource(SRC_PLACES))
    style.addLayer(
        SymbolLayer(LAYER_PLACES, SRC_PLACES).withProperties(
            PropertyFactory.iconImage(Expression.get("icon")),
            PropertyFactory.iconSize(0.92f),
            PropertyFactory.iconAllowOverlap(true),
            PropertyFactory.iconIgnorePlacement(true)
        )
    )

    style.addSource(GeoJsonSource(SRC_EXPLORED_PIN))
    style.addLayer(
        SymbolLayer(LAYER_EXPLORED_PIN, SRC_EXPLORED_PIN).withProperties(
            PropertyFactory.iconImage(Expression.get("icon")),
            PropertyFactory.iconSize(0.98f),
            PropertyFactory.iconAnchor(Property.ICON_ANCHOR_BOTTOM),
            PropertyFactory.iconAllowOverlap(true),
            PropertyFactory.iconIgnorePlacement(true)
        )
    )
}
