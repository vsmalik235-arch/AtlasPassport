package com.atlaspassport.app.ui.navigation

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.FlightTakeoff
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.atlaspassport.app.R
import com.atlaspassport.app.location.LocationPermissionHelper
import com.atlaspassport.app.ui.detail.PlaceDetailScreen
import com.atlaspassport.app.ui.map.MapScreen
import com.atlaspassport.app.ui.passport.PassportScreen
import com.atlaspassport.app.ui.timeline.TimelineScreen
import com.atlaspassport.app.ui.trips.TripsScreen

sealed class AtlasTab(
    val route: String,
    val labelRes: Int,
    val icon: ImageVector
) {
    data object Map : AtlasTab("tab_map", R.string.nav_map, Icons.Rounded.Map)
    data object Trips : AtlasTab("tab_trips", R.string.nav_trips, Icons.Rounded.FlightTakeoff)
    data object Timeline : AtlasTab("tab_timeline", R.string.nav_timeline, Icons.Rounded.AutoStories)
    data object Passport : AtlasTab("tab_passport", R.string.nav_passport, Icons.Rounded.Verified)

    companion object {
        val all = listOf(Map, Trips, Timeline, Passport)
    }
}

private const val ROUTE_DETAIL = "place_detail/{placeId}"

@Composable
fun AtlasNavHost() {
    val navController = rememberNavController()
    val context = LocalContext.current
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val showBottomBar = AtlasTab.all.any { tab ->
        currentDestination?.hierarchy?.any { it.route == tab.route } == true
    }

    var hasLocationPermission by remember {
        mutableStateOf(LocationPermissionHelper.hasAnyLocation(context))
    }

    // Request foreground-only ("While using the app") location plus notifications
    val initialPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasLocationPermission =
            results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                results[Manifest.permission.ACCESS_COARSE_LOCATION] == true ||
                LocationPermissionHelper.hasAnyLocation(context)
    }

    val requestLocationOnly: () -> Unit = {
        initialPermissionLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        )
    }

    LaunchedEffect(Unit) {
        val perms = buildList {
            if (!LocationPermissionHelper.hasAnyLocation(context)) {
                add(Manifest.permission.ACCESS_FINE_LOCATION)
                add(Manifest.permission.ACCESS_COARSE_LOCATION)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                !LocationPermissionHelper.hasNotificationPermission(context)
            ) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (perms.isNotEmpty()) {
            initialPermissionLauncher.launch(perms.toTypedArray())
        }
    }

    val openDetail: (String) -> Unit = { placeId ->
        navController.navigate("place_detail/$placeId")
    }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                Surface(
                    shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 10.dp
                ) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp,
                        modifier = Modifier.clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                    ) {
                        AtlasTab.all.forEach { tab ->
                            val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                            val label = stringResource(tab.labelRes)
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(tab.icon, contentDescription = label) },
                                label = { Text(label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.secondary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = AtlasTab.Map.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(AtlasTab.Map.route) {
                MapScreen(
                    hasLocationPermission = hasLocationPermission,
                    onRequestLocationPermission = requestLocationOnly,
                    onOpenPlaceDetail = openDetail
                )
            }
            composable(AtlasTab.Trips.route) {
                TripsScreen(onOpenPlaceDetail = openDetail)
            }
            composable(AtlasTab.Timeline.route) {
                TimelineScreen(onOpenPlaceDetail = openDetail)
            }
            composable(AtlasTab.Passport.route) {
                PassportScreen(onOpenPlaceDetail = openDetail)
            }
            composable(
                route = ROUTE_DETAIL,
                arguments = listOf(navArgument("placeId") { type = NavType.StringType })
            ) {
                PlaceDetailScreen(onBack = { navController.popBackStack() })
            }
        }
    }
}
