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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.data.model.CityEntity
import com.example.data.remote.MapPoint
import com.example.data.remote.RemotePlaceSuggestion
import com.example.data.remote.PlaceSource
import com.example.data.remote.PlacesSearchService
import com.example.ui.components.InteractiveMapView
import com.example.ui.components.MapEngine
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Full live-Maps stop picker dialog used inside BookingConfirmSheet so users can
 * search live addresses, use GPS, or drop a pin on the interactive map without losing
 * entered cargo/weight/date details.
 */
@Composable
fun AddStopMapDialog(
    isLoading: Boolean,
    cities: List<CityEntity>,
    pickupPoint: MapPoint? = null,
    deliveryPoint: MapPoint? = null,
    onDismiss: () -> Unit,
    onAdd: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val hasGoogleKey = PlacesSearchService.isGoogleMapsKeyConfigured
    val accent = if (isLoading) TimeboundGreen else TimeboundRed
    val accentBg = if (isLoading) TimeboundGreenBg else TimeboundRedBg

    var addressText by remember { mutableStateOf("") }
    var selectedPin by remember { mutableStateOf<MapPoint?>(null) }
    var showMapMode by remember { mutableStateOf(false) }
    var mapEngine by remember {
        mutableStateOf(if (hasGoogleKey) MapEngine.GOOGLE_MAPS else MapEngine.OPEN_STREET_MAP)
    }
    var sessionToken by remember { mutableStateOf(PlacesSearchService.newSessionToken()) }
    var liveSuggestions by remember { mutableStateOf<List<RemotePlaceSuggestion>>(emptyList()) }
    var activeSource by remember {
        mutableStateOf(if (hasGoogleKey) PlaceSource.GOOGLE_MAPS else PlaceSource.OPEN_STREET_MAP)
    }
    var isSearching by remember { mutableStateOf(false) }
    var isResolving by remember { mutableStateOf(false) }
    var isFetchingGps by remember { mutableStateOf(false) }
    var errorNotice by remember { mutableStateOf<String?>(null) }
    var fitTrigger by remember { mutableIntStateOf(0) }

    LaunchedEffect(addressText, showMapMode) {
        if (showMapMode) return@LaunchedEffect
        val trimmed = addressText.trim()
        if (trimmed.length < 2) {
            liveSuggestions = emptyList()
            isSearching = false
            return@LaunchedEffect
        }
        isSearching = true
        delay(320)
        val outcome = PlacesSearchService.searchAddressesDetailed(context, trimmed, sessionToken)
        activeSource = outcome.source
        liveSuggestions = outcome.results
        isSearching = false
    }

    val fetchCurrentGps: () -> Unit = {
        scope.launch {
            isFetchingGps = true
            errorNotice = null
            val loc = getCurrentOrLastKnownLocation(context)
            if (loc == null) {
                isFetchingGps = false
                errorNotice = "No GPS fix available. Search an address or tap the map."
                return@launch
            }
            val pt = MapPoint(loc.latitude, loc.longitude)
            selectedPin = pt
            fitTrigger++
            val geocoded = PlacesSearchService.reverseGeocode(context, loc.latitude, loc.longitude)
            addressText = geocoded?.subtitle?.ifBlank { geocoded.title }
                ?: String.format(Locale.US, "Pinned location (%.5f, %.5f)", loc.latitude, loc.longitude)
            isFetchingGps = false
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) fetchCurrentGps()
        else errorNotice = "Location permission denied. Search an address or tap the map."
    }

    val triggerGps: () -> Unit = {
        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (hasFine || hasCoarse) fetchCurrentGps()
        else permissionLauncher.launch(
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = TimeboundWhite,
            shadowElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(accentBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isLoading) "+L" else "+U",
                            style = MaterialTheme.typography.labelMedium.copy(color = accent, fontWeight = FontWeight.Bold)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isLoading) "Add Loading Point" else "Add Unloading Point",
                            style = MaterialTheme.typography.titleMedium.copy(color = TimeboundInk, fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Search live maps, use GPS, or drop a pin.",
                            style = MaterialTheme.typography.labelSmall.copy(color = TimeboundTextSecondary)
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close stop picker", tint = TimeboundTextSecondary)
                    }
                }

                // Mode Switch: Search Address <-> Pick on Map
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (!showMapMode) TimeboundInk else TimeboundSkyPill,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showMapMode = false }
                            .testTag("add_stop_search_tab")
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.Search,
                                contentDescription = null,
                                tint = if (!showMapMode) Color.White else TimeboundBlueDeep,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "Search Places",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = if (!showMapMode) Color.White else TimeboundBlueDeep,
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (showMapMode) TimeboundInk else TimeboundSkyPill,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showMapMode = true }
                            .testTag("add_stop_map_tab")
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.Map,
                                contentDescription = null,
                                tint = if (showMapMode) Color.White else TimeboundBlueDeep,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "Pick on Map",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = if (showMapMode) Color.White else TimeboundBlueDeep,
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                        }
                    }
                }

                // Selected address input + GPS action
                OutlinedTextField(
                    value = addressText,
                    onValueChange = {
                        addressText = it
                        errorNotice = null
                    },
                    label = {
                        Text(if (isLoading) "Loading stop address" else "Unloading stop address")
                    },
                    trailingIcon = {
                        when {
                            isSearching || isResolving || isFetchingGps -> {
                                CircularProgressIndicator(
                                    modifier = Modifier
                                        .padding(end = 10.dp)
                                        .size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = TimeboundBlue
                                )
                            }
                            addressText.isNotEmpty() -> {
                                IconButton(onClick = { addressText = ""; selectedPin = null }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear address", tint = TimeboundTextSecondary)
                                }
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_stop_address_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = triggerGps,
                        enabled = !isFetchingGps,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, TimeboundBlue.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("add_stop_gps_btn")
                    ) {
                        Icon(Icons.Rounded.MyLocation, contentDescription = null, tint = TimeboundBlueDeep, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (isFetchingGps) "Getting GPS..." else "Use GPS",
                            color = TimeboundBlueDeep,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                    if (addressText.isNotBlank() || selectedPin != null) {
                        OutlinedButton(
                            onClick = {
                                val target = selectedPin?.let { "${it.lat},${it.lng}" } ?: addressText.trim()
                                val uri = Uri.parse("https://www.google.com/maps/search/?api=1&query=${Uri.encode(target)}")
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                            },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, TimeboundBorder),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Rounded.OpenInNew, contentDescription = "Verify on Google Maps", tint = TimeboundNavy, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Verify", color = TimeboundNavy, maxLines = 1)
                        }
                    }
                }

                if (errorNotice != null) {
                    Text(
                        text = errorNotice!!,
                        style = MaterialTheme.typography.bodySmall.copy(color = TimeboundRed)
                    )
                }

                if (showMapMode) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(250.dp)
                            .clip(RoundedCornerShape(14.dp))
                    ) {
                        InteractiveMapView(
                            engine = mapEngine,
                            googleApiKey = PlacesSearchService.googleApiKey,
                            pickup = pickupPoint,
                            delivery = deliveryPoint,
                            userLocation = null,
                            routePoints = emptyList(),
                            isInteractive = true,
                            fitTrigger = fitTrigger,
                            onMapTap = { lat, lng ->
                                scope.launch {
                                    isResolving = true
                                    selectedPin = MapPoint(lat, lng)
                                    val geocoded = PlacesSearchService.reverseGeocode(context, lat, lng)
                                    addressText = geocoded?.subtitle?.ifBlank { geocoded.title }
                                        ?: String.format(Locale.US, "Pinned stop (%.5f, %.5f)", lat, lng)
                                    isResolving = false
                                }
                            },
                            onGoogleMapsReady = {},
                            onGoogleMapsError = { mapEngine = MapEngine.OPEN_STREET_MAP },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(250.dp)
                                .testTag("add_stop_interactive_map"),
                            extraStop = selectedPin,
                            extraStopLabel = if (isLoading) "+L" else "+U",
                            extraStopIsLoading = isLoading
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = TimeboundWhite.copy(alpha = 0.94f),
                            shadowElevation = 2.dp,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 8.dp)
                        ) {
                            Text(
                                text = "Tap map to place ${if (isLoading) "Loading (+L)" else "Unloading (+U)"} pin",
                                style = MaterialTheme.typography.labelSmall.copy(color = TimeboundInk, fontWeight = FontWeight.SemiBold),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                } else {
                    if (liveSuggestions.isNotEmpty()) {
                        Text(
                            text = "Live Results • ${activeSource.badgeLabel}",
                            style = MaterialTheme.typography.labelSmall.copy(color = TimeboundTextSecondary, fontWeight = FontWeight.SemiBold)
                        )
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 190.dp)
                        ) {
                            items(liveSuggestions, key = { it.id }) { item ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            val placeId = item.googlePlaceId
                                            if (!placeId.isNullOrBlank()) {
                                                scope.launch {
                                                    isResolving = true
                                                    val details = PlacesSearchService.fetchGooglePlaceDetails(placeId, sessionToken)
                                                    isResolving = false
                                                    if (details != null) {
                                                        addressText = details.subtitle.ifBlank { details.title }
                                                        if (details.lat != null && details.lng != null) {
                                                            selectedPin = MapPoint(details.lat, details.lng)
                                                        }
                                                    } else {
                                                        addressText = item.subtitle.ifBlank { item.title }
                                                        if (item.lat != null && item.lng != null) {
                                                            selectedPin = MapPoint(item.lat, item.lng)
                                                        }
                                                    }
                                                    sessionToken = PlacesSearchService.newSessionToken()
                                                    liveSuggestions = emptyList()
                                                }
                                            } else {
                                                addressText = item.subtitle.ifBlank { item.title }
                                                if (item.lat != null && item.lng != null) {
                                                    selectedPin = MapPoint(item.lat, item.lng)
                                                }
                                                liveSuggestions = emptyList()
                                            }
                                        }
                                        .padding(vertical = 10.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(TimeboundSkyPill),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = TimeboundBlueDeep, modifier = Modifier.size(16.dp))
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.title,
                                            style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextPrimary, fontWeight = FontWeight.SemiBold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = item.subtitle,
                                            style = MaterialTheme.typography.labelSmall.copy(color = TimeboundTextSecondary),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                HorizontalDivider(color = TimeboundBorder.copy(alpha = 0.6f))
                            }
                        }
                    } else if (addressText.trim().length < 2) {
                        Text(
                            text = "Type a street, industrial area, city, or PIN code — or switch to Pick on Map.",
                            style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextMuted)
                        )
                    }

                    if (cities.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(cities.take(6), key = { it.id }) { city ->
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = TimeboundSkyPill,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .clickable {
                                            addressText = "${city.name}, ${city.state}"
                                        }
                                ) {
                                    Text(
                                        text = "+ ${city.name}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = TimeboundBlueDeep,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Footer actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val trimmed = addressText.trim()
                            if (trimmed.isNotEmpty()) onAdd(trimmed)
                        },
                        enabled = addressText.trim().isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = accent),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("confirm_add_stop_btn")
                    ) {
                        Text(
                            text = if (isLoading) "Add Loading Stop" else "Add Unloading Stop",
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
