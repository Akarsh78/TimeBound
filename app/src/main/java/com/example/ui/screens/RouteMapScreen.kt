package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FitScreen
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.remote.CalculatedRoute
import com.example.data.remote.MapPoint
import com.example.data.remote.PlacesSearchService
import com.example.data.remote.RouteResult
import com.example.data.remote.RoutingService
import com.example.ui.MainViewModel
import com.example.ui.components.DirectionBadge
import com.example.ui.components.InteractiveMapView
import com.example.ui.components.MapEngine
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.TimeboundAmberBg
import com.example.ui.theme.TimeboundBlue
import com.example.ui.theme.TimeboundBlueDeep
import com.example.ui.theme.TimeboundBorder
import com.example.ui.theme.TimeboundGreen
import com.example.ui.theme.TimeboundGreenBg
import com.example.ui.theme.TimeboundInk
import com.example.ui.theme.TimeboundNavy
import com.example.ui.theme.TimeboundRed
import com.example.ui.theme.TimeboundRedBg
import com.example.ui.theme.TimeboundSkyPill
import com.example.ui.theme.TimeboundTextMuted
import com.example.ui.theme.TimeboundTextPrimary
import com.example.ui.theme.TimeboundTextSecondary
import com.example.ui.theme.TimeboundWhite
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun RouteMapScreen(
    isDriverMode: Boolean,
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onOpenLocationPicker: (Boolean) -> Unit,
    onConfirmRoute: () -> Unit,
    isExtraStop: Boolean = false,
    extraStopIsLoading: Boolean = true
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val session by viewModel.session.collectAsStateWithLifecycle()
    val activeCities by viewModel.activeCities.collectAsStateWithLifecycle()

    val hasGoogleKey = PlacesSearchService.isGoogleMapsKeyConfigured
    var mapEngine by remember {
        mutableStateOf(if (hasGoogleKey) MapEngine.GOOGLE_MAPS else MapEngine.OPEN_STREET_MAP)
    }
    var mapNotice by remember {
        mutableStateOf(
            if (!hasGoogleKey) {
                "No GOOGLE_MAPS_API_KEY secret configured. Using live OpenStreetMap + OSRM."
            } else null
        )
    }

    var selectingPickup by remember { mutableStateOf(!session.hasLoadingLocation) }
    var extraStopPoint by remember { mutableStateOf<MapPoint?>(null) }
    var extraStopAddress by remember { mutableStateOf("") }
    var userLocation by remember { mutableStateOf<MapPoint?>(null) }
    var isFetchingGps by remember { mutableStateOf(false) }
    var isGeocodingTap by remember { mutableStateOf(false) }
    var gpsError by remember { mutableStateOf<String?>(null) }

    var routeState by remember { mutableStateOf<CalculatedRoute?>(null) }
    var routeError by remember { mutableStateOf<String?>(null) }
    var isCalculatingRoute by remember { mutableStateOf(false) }
    var routeRetryTick by remember { mutableIntStateOf(0) }
    var fitTrigger by remember { mutableIntStateOf(0) }

    val pickupPoint = remember(session.originLat, session.originLng) {
        if (session.originLat != null && session.originLng != null) {
            MapPoint(session.originLat!!, session.originLng!!)
        } else null
    }
    val deliveryPoint = remember(session.destLat, session.destLng) {
        if (session.destLat != null && session.destLng != null) {
            MapPoint(session.destLat!!, session.destLng!!)
        } else null
    }

    // Automatically calculate real driving route whenever both coordinates exist
    LaunchedEffect(pickupPoint, deliveryPoint, routeRetryTick) {
        val origin = pickupPoint
        val dest = deliveryPoint
        if (origin == null || dest == null) {
            routeState = null
            routeError = null
            isCalculatingRoute = false
            return@LaunchedEffect
        }
        isCalculatingRoute = true
        routeError = null
        when (val result = RoutingService.calculateRoute(origin, dest, preferGoogle = hasGoogleKey)) {
            is RouteResult.Success -> {
                routeState = result.route
                routeError = null
                if (!result.route.fallbackNotice.isNullOrBlank()) {
                    mapNotice = result.route.fallbackNotice
                }
                viewModel.updateRouteMetrics(
                    distanceKm = result.route.distanceKm,
                    durationMinutes = result.route.durationMinutes,
                    provider = result.route.provider.displayName
                )
            }
            is RouteResult.Failure -> {
                routeState = null
                routeError = result.message
                viewModel.updateRouteMetrics(null, null, null)
            }
        }
        isCalculatingRoute = false
    }

    val fetchCurrentLocation: () -> Unit = {
        scope.launch {
            isFetchingGps = true
            gpsError = null
            val loc = getCurrentOrLastKnownLocation(context)
            if (loc == null) {
                isFetchingGps = false
                gpsError = "No GPS fix available right now. Enable Location or tap the map to drop a pin."
                return@launch
            }
            val pt = MapPoint(loc.latitude, loc.longitude)
            userLocation = pt
            fitTrigger++
            if (isExtraStop) {
                isGeocodingTap = true
                val geocoded = PlacesSearchService.reverseGeocode(context, loc.latitude, loc.longitude)
                extraStopPoint = pt
                extraStopAddress = geocoded?.subtitle
                    ?: String.format(Locale.US, "Pinned location (%.5f, %.5f)", loc.latitude, loc.longitude)
                isGeocodingTap = false
            } else if (!isDriverMode && !session.hasLoadingLocation) {
                val geocoded = PlacesSearchService.reverseGeocode(context, loc.latitude, loc.longitude)
                val city = geocoded?.cityName?.ifBlank { "Current Location" } ?: "Current Location"
                val state = geocoded?.stateName?.ifBlank { "India" } ?: "India"
                viewModel.updateLoadingLocation(
                    label = geocoded?.title ?: "Current Location",
                    fullAddress = geocoded?.subtitle ?: String.format(Locale.US, "Lat %.5f, Lng %.5f", loc.latitude, loc.longitude),
                    cityName = city,
                    stateName = state,
                    saveToRecent = false,
                    lat = loc.latitude,
                    lng = loc.longitude
                )
            }
            isFetchingGps = false
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) fetchCurrentLocation()
        else gpsError = "Location permission denied. Tap anywhere on the map or search an address."
    }

    val triggerGps: () -> Unit = {
        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (hasFine || hasCoarse) fetchCurrentLocation()
        else permissionLauncher.launch(
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        )
    }

    val handleMapTap: (Double, Double) -> Unit = { lat, lng ->
        if (!isDriverMode) {
            scope.launch {
                isGeocodingTap = true
                val geocoded = PlacesSearchService.reverseGeocode(context, lat, lng)
                if (isExtraStop) {
                    extraStopPoint = MapPoint(lat, lng)
                    extraStopAddress = geocoded?.subtitle?.ifBlank { geocoded.title }
                        ?: String.format(Locale.US, "Pinned stop (%.5f, %.5f)", lat, lng)
                } else {
                    val fallbackCity = activeCities.firstOrNull {
                        geocoded?.subtitle?.contains(it.name, ignoreCase = true) == true
                    }?.name
                    val label = geocoded?.title ?: if (selectingPickup) "Pickup Pin" else "Delivery Pin"
                    val full = geocoded?.subtitle ?: String.format(Locale.US, "Pinned location (%.5f, %.5f)", lat, lng)
                    val city = fallbackCity ?: geocoded?.cityName?.ifBlank { label } ?: label
                    val state = geocoded?.stateName?.ifBlank { "India" } ?: "India"
                    if (selectingPickup) {
                        viewModel.updateLoadingLocation(label, full, city, state, saveToRecent = true, lat = lat, lng = lng)
                        selectingPickup = false
                    } else {
                        viewModel.updateUnloadingLocation(label, full, city, state, saveToRecent = true, lat = lat, lng = lng)
                    }
                }
                isGeocodingTap = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TimeboundWhite)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        // Header Bar
        Surface(color = TimeboundWhite, shadowElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("route_map_back_btn")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = TimeboundInk
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                isDriverMode -> "Route & Pickup/Delivery Map"
                                isExtraStop && extraStopIsLoading -> "Pin Extra Loading Stop"
                                isExtraStop -> "Pin Extra Unloading Stop"
                                else -> "Interactive Route Map"
                            },
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = TimeboundInk,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when {
                                isDriverMode -> "Prepared for future live GPS tracking"
                                isExtraStop && extraStopIsLoading -> "Tap the map to place your extra Loading pin (+L)"
                                isExtraStop -> "Tap the map to place your extra Unloading pin (+U)"
                                else -> "Tap the map to set ${if (selectingPickup) "Pickup (P)" else "Delivery (D)"} pin"
                            },
                            style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextSecondary),
                            maxLines = 1
                        )
                    }
                    if (session.hasValidRoute) {
                        IconButton(
                            onClick = {
                                val origin = session.loadingAddressFull.ifBlank { session.originCity }
                                val dest = session.unloadingAddressFull.ifBlank { session.destCity }
                                val link = "https://www.google.com/maps/dir/?api=1&origin=${Uri.encode(origin)}&destination=${Uri.encode(dest)}&travelmode=driving"
                                val metrics = routeState?.let {
                                    "\nDistance: ${it.formattedDistance()} • ETA: ${it.formattedDuration()} (${it.provider.displayName})"
                                } ?: ""
                                val shareText = "TIME BOUND Route Summary\nPickup: $origin\nDelivery: $dest$metrics\nDirections: $link"
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "TIME BOUND Route: ${session.originCity} → ${session.destCity}")
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                }
                                runCatching {
                                    context.startActivity(Intent.createChooser(sendIntent, "Share route summary"))
                                }
                            },
                            modifier = Modifier.testTag("route_map_share_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = "Share route summary",
                                tint = TimeboundNavy,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    // Engine Toggle Pill (Google Maps <-> OpenStreetMap)
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (mapEngine == MapEngine.GOOGLE_MAPS) TimeboundGreenBg else TimeboundSkyPill,
                        modifier = Modifier
                            .padding(end = 10.dp)
                            .clickable {
                                if (mapEngine == MapEngine.OPEN_STREET_MAP && hasGoogleKey) {
                                    mapEngine = MapEngine.GOOGLE_MAPS
                                    mapNotice = null
                                } else if (mapEngine == MapEngine.OPEN_STREET_MAP) {
                                    mapNotice = "Add GOOGLE_MAPS_API_KEY in AI Studio Secrets to enable Google Maps JS."
                                } else {
                                    mapEngine = MapEngine.OPEN_STREET_MAP
                                    mapNotice = "Switched manually to OpenStreetMap."
                                }
                            }
                            .testTag("toggle_map_engine_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Layers,
                                contentDescription = "Switch map provider",
                                tint = if (mapEngine == MapEngine.GOOGLE_MAPS) TimeboundGreen else TimeboundBlueDeep,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (mapEngine == MapEngine.GOOGLE_MAPS) "Google" else "OSM",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = if (mapEngine == MapEngine.GOOGLE_MAPS) TimeboundGreen else TimeboundBlueDeep,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }

                // Pickup & Delivery quick selector chips + Swap button (Customer Mode)
                if (!isDriverMode && !isExtraStop) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        MapPinSelectorChip(
                            isLoading = true,
                            isSelected = selectingPickup,
                            text = session.loadingAddressLabel.ifBlank { "Set Pickup" },
                            onSelectPinMode = { selectingPickup = true },
                            onSearchClick = { onOpenLocationPicker(true) },
                            modifier = Modifier.weight(1f),
                            testTag = "map_select_pickup_chip"
                        )
                        IconButton(
                            onClick = { viewModel.swapLocations() },
                            enabled = session.hasLoadingLocation || session.hasUnloadingLocation,
                            modifier = Modifier.testTag("map_swap_pins_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SwapHoriz,
                                contentDescription = "Swap pickup and delivery",
                                tint = if (session.hasLoadingLocation || session.hasUnloadingLocation) TimeboundBlueDeep else TimeboundTextMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        MapPinSelectorChip(
                            isLoading = false,
                            isSelected = !selectingPickup,
                            text = session.unloadingAddressLabel.ifBlank { "Set Delivery" },
                            onSelectPinMode = { selectingPickup = false },
                            onSearchClick = { onOpenLocationPicker(false) },
                            modifier = Modifier.weight(1f),
                            testTag = "map_select_delivery_chip"
                        )
                    }
                } else if (isExtraStop) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MapPinSelectorChip(
                            isLoading = extraStopIsLoading,
                            isSelected = true,
                            text = extraStopAddress.ifBlank {
                                if (extraStopIsLoading) "Tap map or search extra loading stop"
                                else "Tap map or search extra unloading stop"
                            },
                            onSelectPinMode = {},
                            onSearchClick = onBack,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "map_extra_stop_chip"
                        )
                    }
                }

                if (mapNotice != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(TimeboundAmberBg)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = Color(0xFFB45309),
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = mapNotice!!,
                            style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFF92400E)),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Interactive Map Canvas
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            InteractiveMapView(
                engine = mapEngine,
                googleApiKey = PlacesSearchService.googleApiKey,
                pickup = pickupPoint,
                delivery = deliveryPoint,
                userLocation = userLocation,
                routePoints = routeState?.points.orEmpty(),
                isInteractive = !isDriverMode,
                fitTrigger = fitTrigger,
                onMapTap = handleMapTap,
                onGoogleMapsReady = {
                    if (routeState?.fallbackNotice.isNullOrBlank()) {
                        mapNotice = null
                    }
                },
                onGoogleMapsError = { reason ->
                    mapEngine = MapEngine.OPEN_STREET_MAP
                    mapNotice = "$reason Switched automatically to OpenStreetMap."
                },
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("interactive_map_view"),
                extraStop = if (isExtraStop) extraStopPoint else null,
                extraStopLabel = if (extraStopIsLoading) "+L" else "+U",
                extraStopIsLoading = extraStopIsLoading
            )

            // Floating status badge while geocoding a tapped point
            if (isGeocodingTap || isFetchingGps) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = TimeboundWhite,
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = TimeboundBlue)
                        Text(
                            text = if (isFetchingGps) "Getting current location..." else "Fetching address for pin...",
                            style = MaterialTheme.typography.labelMedium.copy(color = TimeboundInk)
                        )
                    }
                }
            }

            // Right-side Map Action Buttons (48.dp touch targets)
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 12.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = TimeboundWhite,
                    shadowElevation = 4.dp
                ) {
                    IconButton(onClick = { fitTrigger++ }, modifier = Modifier.testTag("map_fit_bounds_btn")) {
                        Icon(
                            imageVector = Icons.Rounded.FitScreen,
                            contentDescription = "Fit route bounds",
                            tint = TimeboundNavy
                        )
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = TimeboundWhite,
                    shadowElevation = 4.dp
                ) {
                    IconButton(
                        onClick = triggerGps,
                        enabled = !isFetchingGps,
                        modifier = Modifier.testTag("map_my_location_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MyLocation,
                            contentDescription = "Show my current location",
                            tint = TimeboundBlueDeep
                        )
                    }
                }
            }
        }

        // Bottom Summary & Action Card
        Surface(
            color = TimeboundWhite,
            shadowElevation = 8.dp,
            shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (gpsError != null) {
                    Text(
                        text = gpsError!!,
                        style = MaterialTheme.typography.bodySmall.copy(color = TimeboundRed)
                    )
                }

                // Pickup & Delivery Addresses
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DirectionBadge(isLoading = true, size = 16.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = session.loadingAddressFull.ifBlank { "No pickup selected (tap map or search)" },
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = if (session.hasLoadingLocation) TimeboundTextPrimary else TimeboundTextMuted
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DirectionBadge(isLoading = false, size = 16.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = session.unloadingAddressFull.ifBlank { "No delivery selected (tap map or search)" },
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = if (session.hasUnloadingLocation) TimeboundTextPrimary else TimeboundTextMuted
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Honest Route Calculation Box
                when {
                    isCalculatingRoute -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(TimeboundSkyPill)
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = TimeboundBlueDeep)
                            Text(
                                "Calculating driving route & distance...",
                                style = MaterialTheme.typography.bodySmall.copy(color = TimeboundBlueDeep)
                            )
                        }
                    }
                    routeState != null -> {
                        val r = routeState!!
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(TimeboundGreenBg)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "${r.formattedDistance()}  •  ${r.formattedDuration()}",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = JetBrainsMono,
                                        color = TimeboundNavy,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    modifier = Modifier.testTag("route_distance_label")
                                )
                                Text(
                                    text = "Live road route via ${r.provider.displayName}",
                                    style = MaterialTheme.typography.labelSmall.copy(color = TimeboundGreen)
                                )
                            }
                            IconButton(
                                onClick = { routeRetryTick++ },
                                modifier = Modifier.testTag("recalculate_route_btn")
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Recalculate route", tint = TimeboundNavy)
                            }
                        }
                    }
                    routeError != null -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(TimeboundRedBg)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = TimeboundRed, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = routeError!!,
                                style = MaterialTheme.typography.bodySmall.copy(color = TimeboundRed),
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { routeRetryTick++ }) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Retry route calculation", tint = TimeboundRed)
                            }
                        }
                    }
                }

                if (isExtraStop) {
                    val accent = if (extraStopIsLoading) TimeboundGreen else TimeboundRed
                    val bg = if (extraStopIsLoading) TimeboundGreenBg else TimeboundRedBg
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(bg)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(accent),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (extraStopIsLoading) "+L" else "+U",
                                style = MaterialTheme.typography.labelSmall.copy(color = Color.White, fontWeight = FontWeight.Bold)
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = extraStopAddress.ifBlank { "Tap anywhere on the map to drop this stop pin" },
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = if (extraStopAddress.isNotBlank()) TimeboundTextPrimary else TimeboundTextSecondary
                            ),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Button(
                        onClick = {
                            if (extraStopAddress.isNotBlank()) {
                                viewModel.addExtraStop(isLoading = extraStopIsLoading, address = extraStopAddress)
                                onConfirmRoute()
                            }
                        },
                        enabled = extraStopAddress.isNotBlank(),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("confirm_extra_stop_pin_btn")
                    ) {
                        Text(
                            text = when {
                                extraStopAddress.isBlank() -> "Tap Map to Select Stop Pin"
                                extraStopIsLoading -> "Add Loading Stop"
                                else -> "Add Unloading Stop"
                            },
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else if (isDriverMode) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(TimeboundSkyPill)
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.GpsFixed, contentDescription = null, tint = TimeboundBlueDeep, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Driver live GPS tracking interface ready. Continuous background tracking is not enabled yet.",
                            style = MaterialTheme.typography.bodySmall.copy(color = TimeboundBlueDeep)
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            val o = session.loadingAddressFull.ifBlank { session.originCity }
                            val d = session.unloadingAddressFull.ifBlank { session.destCity.ifBlank { "India" } }
                            val uri = Uri.parse(
                                "https://www.google.com/maps/dir/?api=1&origin=${Uri.encode(o)}&destination=${Uri.encode(d)}&travelmode=driving"
                            )
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, TimeboundBlue),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Directions, contentDescription = null, tint = TimeboundBlueDeep)
                        Spacer(Modifier.width(6.dp))
                        Text("Open Route in Google Maps", color = TimeboundBlueDeep, fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    Button(
                        onClick = onConfirmRoute,
                        enabled = session.hasValidRoute,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = TimeboundInk),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("confirm_map_route_btn")
                    ) {
                        Text(
                            text = if (session.hasValidRoute) "Confirm Route & View Prices" else "Select Pickup & Delivery Pins",
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MapPinSelectorChip(
    isLoading: Boolean,
    isSelected: Boolean,
    text: String,
    onSelectPinMode: () -> Unit,
    onSearchClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String
) {
    val activeColor = if (isLoading) TimeboundGreen else TimeboundRed
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) activeColor.copy(alpha = 0.08f) else TimeboundWhite,
        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, if (isSelected) activeColor else TimeboundBorder),
        modifier = modifier
            .clickable(onClick = onSelectPinMode)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DirectionBadge(isLoading = isLoading, size = 16.dp)
            Spacer(Modifier.width(6.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium.copy(
                    color = TimeboundTextPrimary,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onSearchClick) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = if (isLoading) "Search pickup address" else "Search delivery address",
                    tint = TimeboundTextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
