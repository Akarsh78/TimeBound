package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.CityEntity
import com.example.data.remote.PlaceSource
import com.example.data.remote.PlacesSearchService
import com.example.ui.MainViewModel
import com.example.ui.components.DirectionBadge
import com.example.ui.theme.TimeboundAmberBg
import com.example.ui.theme.TimeboundBlue
import com.example.ui.theme.TimeboundBlueDeep
import com.example.ui.theme.TimeboundBorder
import com.example.ui.theme.TimeboundCanvas
import com.example.ui.theme.TimeboundGreen
import com.example.ui.theme.TimeboundGreenBg
import com.example.ui.theme.TimeboundInk
import com.example.ui.theme.TimeboundNavy
import com.example.ui.theme.TimeboundRed
import com.example.ui.theme.TimeboundSkyPill
import com.example.ui.theme.TimeboundTextMuted
import com.example.ui.theme.TimeboundTextPrimary
import com.example.ui.theme.TimeboundTextSecondary
import com.example.ui.theme.TimeboundWhite
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

private data class LocationSuggestion(
    val id: String,
    val title: String,
    val subtitle: String,
    val cityName: String,
    val stateName: String,
    val lat: Double? = null,
    val lng: Double? = null,
    val googlePlaceId: String? = null,
    val isRecent: Boolean = false,
    val isLiveResult: Boolean = false,
    val isCustomEntry: Boolean = false
)

@Composable
fun LocationPickerScreen(
    isLoading: Boolean,
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onOpenMapPicker: () -> Unit = {},
    onLocationSelected: () -> Unit,
    isExtraStop: Boolean = false
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val addresses by viewModel.myAddresses.collectAsStateWithLifecycle()
    val activeCities by viewModel.activeCities.collectAsStateWithLifecycle()

    var query by remember { mutableStateOf("") }
    var sessionToken by remember { mutableStateOf(PlacesSearchService.newSessionToken()) }
    var liveSuggestions by remember { mutableStateOf<List<LocationSuggestion>>(emptyList()) }
    var activeSource by remember {
        mutableStateOf(
            if (PlacesSearchService.isGoogleMapsKeyConfigured) PlaceSource.GOOGLE_MAPS
            else PlaceSource.OPEN_STREET_MAP
        )
    }
    var isSearchingLive by remember { mutableStateOf(false) }
    var isResolvingDetails by remember { mutableStateOf(false) }
    var isFetchingCurrentLocation by remember { mutableStateOf(false) }
    var gpsError by remember { mutableStateOf<String?>(null) }
    var fallbackNotice by remember { mutableStateOf<String?>(null) }

    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    // Live debounced address autocomplete via Google Places API (New) -> Photon/Nominatim -> Device Geocoder
    LaunchedEffect(query) {
        val trimmed = query.trim()
        if (trimmed.length < 2) {
            liveSuggestions = emptyList()
            fallbackNotice = null
            isSearchingLive = false
            return@LaunchedEffect
        }
        isSearchingLive = true
        delay(320)
        val outcome = PlacesSearchService.searchAddressesDetailed(context, trimmed, sessionToken)
        activeSource = outcome.source
        fallbackNotice = outcome.fallbackNotice
        liveSuggestions = outcome.results.map { item ->
            val matchedCity = findBestMatchingCity(item.cityName, item.subtitle, activeCities)
            LocationSuggestion(
                id = item.id,
                title = item.title,
                subtitle = item.subtitle,
                cityName = matchedCity?.name ?: item.cityName,
                stateName = matchedCity?.state ?: item.stateName,
                lat = item.lat,
                lng = item.lng,
                googlePlaceId = item.googlePlaceId,
                isLiveResult = true
            )
        }
        isSearchingLive = false
    }

    val commitLocation: (LocationSuggestion) -> Unit = { finalItem ->
        val matchedCity = findBestMatchingCity(finalItem.cityName, finalItem.subtitle, activeCities)
        val resolvedCity = matchedCity?.name ?: finalItem.cityName.ifBlank { finalItem.title }
        val resolvedState = matchedCity?.state ?: finalItem.stateName.ifBlank { "India" }
        if (isExtraStop) {
            val stopAddress = when {
                finalItem.subtitle.isNotBlank() && finalItem.subtitle.contains(finalItem.title, ignoreCase = true) ->
                    finalItem.subtitle
                finalItem.subtitle.isNotBlank() ->
                    "${finalItem.title}, ${finalItem.subtitle}"
                else -> "${finalItem.title}, $resolvedCity"
            }
            viewModel.addExtraStop(isLoading = isLoading, address = stopAddress)
        } else if (isLoading) {
            viewModel.updateLoadingLocation(
                label = finalItem.title,
                fullAddress = finalItem.subtitle,
                cityName = resolvedCity,
                stateName = resolvedState,
                saveToRecent = true,
                lat = finalItem.lat,
                lng = finalItem.lng
            )
        } else {
            viewModel.updateUnloadingLocation(
                label = finalItem.title,
                fullAddress = finalItem.subtitle,
                cityName = resolvedCity,
                stateName = resolvedState,
                saveToRecent = true,
                lat = finalItem.lat,
                lng = finalItem.lng
            )
        }
        sessionToken = PlacesSearchService.newSessionToken()
        onLocationSelected()
    }

    val selectLocation: (LocationSuggestion) -> Unit = { item ->
        val placeId = item.googlePlaceId
        if (!placeId.isNullOrBlank()) {
            scope.launch {
                isResolvingDetails = true
                val detailed = PlacesSearchService.fetchGooglePlaceDetails(placeId, sessionToken)
                isResolvingDetails = false
                if (detailed != null) {
                    commitLocation(
                        item.copy(
                            title = detailed.title,
                            subtitle = detailed.subtitle,
                            cityName = detailed.cityName,
                            stateName = detailed.stateName,
                            lat = detailed.lat,
                            lng = detailed.lng
                        )
                    )
                } else {
                    commitLocation(item)
                }
            }
        } else {
            commitLocation(item)
        }
    }

    val openInGoogleMaps: (LocationSuggestion) -> Unit = { item ->
        val target = if (item.lat != null && item.lng != null) {
            "${item.lat},${item.lng}"
        } else {
            item.subtitle.ifBlank { item.title }
        }
        val uri = Uri.parse("https://www.google.com/maps/search/?api=1&query=${Uri.encode(target)}")
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
    }

    val fetchCurrentLocation: () -> Unit = {
        scope.launch {
            isFetchingCurrentLocation = true
            gpsError = null
            val location = getCurrentOrLastKnownLocation(context)
            if (location == null) {
                isFetchingCurrentLocation = false
                gpsError = "No GPS fix available right now. Turn on Location (or set a mock location in the emulator) or type any address above."
                return@launch
            }
            val geocoded = PlacesSearchService.reverseGeocode(context, location.latitude, location.longitude)
            isFetchingCurrentLocation = false
            if (geocoded != null) {
                activeSource = geocoded.source
                val matchedCity = findBestMatchingCity(geocoded.cityName, geocoded.subtitle, activeCities)
                commitLocation(
                    LocationSuggestion(
                        id = geocoded.id,
                        title = geocoded.title,
                        subtitle = geocoded.subtitle,
                        cityName = matchedCity?.name ?: geocoded.cityName,
                        stateName = matchedCity?.state ?: geocoded.stateName,
                        lat = location.latitude,
                        lng = location.longitude
                    )
                )
            } else {
                val fallbackCity = activeCities.firstOrNull()
                commitLocation(
                    LocationSuggestion(
                        id = "gps_coords",
                        title = "Current Location",
                        subtitle = String.format(Locale.US, "Lat %.5f, Lng %.5f", location.latitude, location.longitude),
                        cityName = fallbackCity?.name ?: "Gautam Buddha Nagar",
                        stateName = fallbackCity?.state ?: "Uttar Pradesh",
                        lat = location.latitude,
                        lng = location.longitude
                    )
                )
            }
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            fetchCurrentLocation()
        } else {
            gpsError = "Location permission denied. Type any address above to fetch it from live maps."
        }
    }

    val triggerCurrentLocation: () -> Unit = {
        val hasFine = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (hasFine || hasCoarse) {
            fetchCurrentLocation()
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    val trimmedQuery = query.trim()
    val preferredType = if (isLoading) "Loading" else "Unloading"

    val recentSuggestions = remember(addresses, trimmedQuery, preferredType) {
        val sorted = addresses.sortedByDescending { it.addressType.equals(preferredType, ignoreCase = true) }
        val filtered = if (trimmedQuery.isBlank()) sorted else sorted.filter {
            it.label.contains(trimmedQuery, ignoreCase = true) ||
                it.fullAddress.contains(trimmedQuery, ignoreCase = true) ||
                it.cityName.contains(trimmedQuery, ignoreCase = true)
        }
        filtered.map { addr ->
            LocationSuggestion(
                id = "addr_${addr.id}",
                title = addr.label,
                subtitle = addr.fullAddress,
                cityName = addr.cityName,
                stateName = addr.stateName,
                isRecent = true
            )
        }
    }

    val citySuggestions = remember(activeCities, trimmedQuery, recentSuggestions, liveSuggestions) {
        val matches = if (trimmedQuery.isBlank()) {
            activeCities
        } else {
            activeCities.filter {
                it.name.contains(trimmedQuery, ignoreCase = true) ||
                    it.state.contains(trimmedQuery, ignoreCase = true)
            }
        }
        matches.filter { city ->
            recentSuggestions.none {
                it.title.equals(city.name, ignoreCase = true) && it.cityName.equals(city.name, ignoreCase = true)
            } && liveSuggestions.none {
                it.title.equals(city.name, ignoreCase = true)
            }
        }.map { city ->
            LocationSuggestion(
                id = "city_${city.id}",
                title = city.name,
                subtitle = "${city.name}, ${city.state}, India",
                cityName = city.name,
                stateName = city.state,
                isRecent = trimmedQuery.isBlank()
            )
        }
    }

    val customEntry = remember(trimmedQuery, activeCities) {
        if (trimmedQuery.length >= 3) {
            val matched = findBestMatchingCity(trimmedQuery, trimmedQuery, activeCities)
            val displayCity = matched?.name ?: extractLikelyCity(trimmedQuery)
            val displayState = matched?.state ?: "India"
            LocationSuggestion(
                id = "custom_entry",
                title = trimmedQuery,
                subtitle = if (matched != null && !trimmedQuery.contains(matched.name, ignoreCase = true)) {
                    "$trimmedQuery, ${matched.name}, ${matched.state}"
                } else {
                    "$trimmedQuery, $displayState"
                },
                cityName = displayCity,
                stateName = displayState,
                isCustomEntry = true
            )
        } else null
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TimeboundWhite)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .imePadding()
    ) {
        // Clean elevated header matching uploaded reference screens
        Surface(
            color = TimeboundWhite,
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("location_picker_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = TimeboundInk
                        )
                    }
                    Text(
                        text = when {
                            isExtraStop && isLoading -> "Add Extra Loading Stop"
                            isExtraStop -> "Add Extra Unloading Stop"
                            isLoading -> "Loading Address (Source)"
                            else -> "Unloading Address (Destination)"
                        },
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = TimeboundTextPrimary,
                            fontWeight = FontWeight.SemiBold
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    // Subtle live provider indicator pill
                    val isGoogle = activeSource == PlaceSource.GOOGLE_MAPS
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (isGoogle) TimeboundGreenBg else TimeboundSkyPill,
                        modifier = Modifier.padding(end = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(if (isGoogle) TimeboundGreen else TimeboundBlueDeep)
                            )
                            Text(
                                text = activeSource.badgeLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = if (isGoogle) TimeboundGreen else TimeboundBlueDeep,
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DirectionBadge(isLoading = isLoading, size = 22.dp)
                    Spacer(modifier = Modifier.width(12.dp))
                    OutlinedTextField(
                        value = query,
                        onValueChange = {
                            query = it
                            gpsError = null
                        },
                        placeholder = {
                            Text(
                                text = when {
                                    isExtraStop && isLoading -> "Search extra loading stop address"
                                    isExtraStop -> "Search extra unloading stop address"
                                    isLoading -> "Enter your loading address"
                                    else -> "Enter your unloading address"
                                },
                                color = TimeboundTextMuted,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        },
                        trailingIcon = {
                            when {
                                isSearchingLive || isResolvingDetails -> {
                                    CircularProgressIndicator(
                                        modifier = Modifier
                                            .padding(end = 10.dp)
                                            .size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = TimeboundBlue
                                    )
                                }
                                query.isNotEmpty() -> {
                                    IconButton(
                                        onClick = { query = "" },
                                        modifier = Modifier.testTag("location_picker_clear_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Clear address",
                                            tint = TimeboundTextSecondary
                                        )
                                    }
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = TimeboundBlue,
                            unfocusedBorderColor = TimeboundBlue.copy(alpha = 0.7f),
                            focusedContainerColor = TimeboundWhite,
                            unfocusedContainerColor = TimeboundWhite,
                            cursorColor = TimeboundBlue
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                val pick = liveSuggestions.firstOrNull() ?: customEntry
                                if (pick != null) selectLocation(pick)
                            }
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(focusRequester)
                            .testTag(if (isLoading) "loading_address_input" else "unloading_address_input")
                    )
                }
            }
        }

        // Scrollable Results List
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(TimeboundWhite),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            if (fallbackNotice != null) {
                item(key = "fallback_notice") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(TimeboundAmberBg)
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = Color(0xFFB45309),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = fallbackNotice!!,
                            style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFF92400E))
                        )
                    }
                }
            }

            // "Pick on Interactive Map" row for both pickup and delivery
            item(key = "pick_on_map_row") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenMapPicker)
                        .padding(horizontal = 18.dp, vertical = 14.dp)
                        .testTag("open_map_from_picker_btn"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Map,
                        contentDescription = "Select location on interactive map",
                        tint = TimeboundNavy,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = when {
                            isExtraStop && isLoading -> "Select loading stop pin on map"
                            isExtraStop -> "Select unloading stop pin on map"
                            isLoading -> "Select pickup pin on map"
                            else -> "Select delivery pin on map"
                        },
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = TimeboundNavy,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }
                HorizontalDivider(thickness = 1.dp, color = TimeboundBorder)
            }

            // "Use your current location" row (available for main pickup and extra stops)
            if (isLoading || isExtraStop) {
                item(key = "use_current_location") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !isFetchingCurrentLocation, onClick = triggerCurrentLocation)
                            .padding(horizontal = 18.dp, vertical = 16.dp)
                            .testTag("use_current_location_btn"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isFetchingCurrentLocation) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.2.dp,
                                color = TimeboundBlueDeep
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.MyLocation,
                                contentDescription = "Use current GPS location",
                                tint = TimeboundBlueDeep,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = if (isFetchingCurrentLocation) "Detecting GPS location..." else "Use your current location",
                            style = MaterialTheme.typography.titleSmall.copy(
                                color = TimeboundBlueDeep,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }
                    if (gpsError != null) {
                        Text(
                            text = gpsError!!,
                            style = MaterialTheme.typography.bodySmall.copy(color = TimeboundRed),
                            modifier = Modifier.padding(start = 52.dp, end = 16.dp, bottom = 10.dp)
                        )
                    }
                    HorizontalDivider(thickness = 1.dp, color = TimeboundBorder)
                }
            }

            // Live fetched map results (Google Places API New / OpenStreetMap Photon / Nominatim)
            if (liveSuggestions.isNotEmpty()) {
                item(key = "header_live") {
                    SectionLabel("Live Results • ${activeSource.badgeLabel}")
                }
                items(liveSuggestions, key = { it.id }) { item ->
                    LocationSuggestionRow(
                        suggestion = item,
                        isLoadingMode = isLoading,
                        onClick = { selectLocation(item) },
                        onOpenMaps = { openInGoogleMaps(item) }
                    )
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = TimeboundBorder.copy(alpha = 0.7f),
                        modifier = Modifier.padding(start = 68.dp, end = 16.dp)
                    )
                }
            }

            // Manual custom typed address fallback
            if (customEntry != null && liveSuggestions.isEmpty() && !isSearchingLive) {
                item(key = customEntry.id) {
                    LocationSuggestionRow(
                        suggestion = customEntry,
                        isLoadingMode = isLoading,
                        onClick = { selectLocation(customEntry) },
                        onOpenMaps = { openInGoogleMaps(customEntry) },
                        testTag = "use_custom_location_row"
                    )
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = TimeboundBorder.copy(alpha = 0.7f),
                        modifier = Modifier.padding(start = 68.dp, end = 16.dp)
                    )
                }
            }

            // Recent / Saved addresses matching clock-icon rows in uploaded reference screens
            if (recentSuggestions.isNotEmpty()) {
                if (trimmedQuery.isNotBlank() || liveSuggestions.isNotEmpty()) {
                    item(key = "header_recent") {
                        SectionLabel("Saved & Recent Addresses")
                    }
                }
                items(recentSuggestions, key = { it.id }) { item ->
                    LocationSuggestionRow(
                        suggestion = item,
                        isLoadingMode = isLoading,
                        onClick = { selectLocation(item) },
                        onOpenMaps = { openInGoogleMaps(item) },
                        testTag = "recent_location_${item.id}"
                    )
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = TimeboundBorder.copy(alpha = 0.7f),
                        modifier = Modifier.padding(start = 68.dp, end = 16.dp)
                    )
                }
            }

            // Active Operating Cities from Admin master DB
            if (citySuggestions.isNotEmpty()) {
                if (recentSuggestions.isNotEmpty() || liveSuggestions.isNotEmpty()) {
                    item(key = "header_cities") {
                        SectionLabel("Active Cities")
                    }
                }
                items(citySuggestions, key = { it.id }) { item ->
                    LocationSuggestionRow(
                        suggestion = item,
                        isLoadingMode = isLoading,
                        onClick = { selectLocation(item) },
                        onOpenMaps = { openInGoogleMaps(item) },
                        testTag = "city_suggestion_${item.cityName.lowercase().replace(" ", "_")}"
                    )
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = TimeboundBorder.copy(alpha = 0.7f),
                        modifier = Modifier.padding(start = 68.dp, end = 16.dp)
                    )
                }
            }

            // Empty hint when nothing typed or matched
            if (recentSuggestions.isEmpty() && citySuggestions.isEmpty() && liveSuggestions.isEmpty() && customEntry == null) {
                item(key = "empty_state") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 32.dp, vertical = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocationOn,
                            contentDescription = null,
                            tint = TimeboundTextMuted,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "Type any street, city, landmark, or PIN code",
                            style = MaterialTheme.typography.titleSmall.copy(color = TimeboundTextPrimary)
                        )
                        Text(
                            text = "Results are fetched live from map search as you type.",
                            style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextSecondary)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium.copy(
            color = TimeboundTextSecondary,
            fontWeight = FontWeight.SemiBold
        ),
        modifier = Modifier
            .fillMaxWidth()
            .background(TimeboundCanvas)
            .padding(horizontal = 18.dp, vertical = 8.dp)
    )
}

@Composable
private fun LocationSuggestionRow(
    suggestion: LocationSuggestion,
    isLoadingMode: Boolean,
    onClick: () -> Unit,
    onOpenMaps: () -> Unit,
    testTag: String? = null
) {
    val iconTint: Color
    val iconBg: Color
    val icon = when {
        suggestion.isCustomEntry -> {
            iconTint = if (isLoadingMode) TimeboundGreen else TimeboundRed
            iconBg = if (isLoadingMode) TimeboundGreen.copy(alpha = 0.12f) else TimeboundRed.copy(alpha = 0.12f)
            Icons.Rounded.AddLocationAlt
        }
        suggestion.isRecent -> {
            iconTint = TimeboundTextMuted
            iconBg = Color(0xFFF1F3F6)
            Icons.Rounded.History
        }
        else -> {
            iconTint = TimeboundBlueDeep
            iconBg = TimeboundSkyPill
            Icons.Rounded.LocationOn
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(iconBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (suggestion.isCustomEntry) "Use \"${suggestion.title}\"" else suggestion.title,
                style = MaterialTheme.typography.titleSmall.copy(
                    color = TimeboundTextPrimary,
                    fontWeight = FontWeight.SemiBold
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = suggestion.subtitle,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = TimeboundTextSecondary
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        // Quick action to verify exact pin in Google Maps (48.dp touch target)
        IconButton(onClick = onOpenMaps) {
            Icon(
                imageVector = Icons.Rounded.OpenInNew,
                contentDescription = "Verify location in Google Maps",
                tint = TimeboundTextMuted,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

private fun findBestMatchingCity(
    primary: String,
    fallback: String,
    cities: List<CityEntity>
): CityEntity? {
    val combined = "$primary $fallback"
    return cities.firstOrNull { it.name.equals(primary, ignoreCase = true) }
        ?: cities.firstOrNull { combined.contains(it.name, ignoreCase = true) }
        ?: cities.firstOrNull {
            val cityLower = it.name.lowercase()
            primary.length >= 4 && cityLower.contains(primary.lowercase())
        }
}

private fun extractLikelyCity(input: String): String {
    val parts = input.split(",").map { it.trim() }.filter { it.isNotEmpty() && !it.all(Char::isDigit) }
    return parts.lastOrNull() ?: input.trim()
}

/**
 * Checks last-known location across all enabled providers first, then actively requests
 * a fresh single GPS/Network fix (with 6-second timeout) so cold emulators and devices resolve cleanly.
 */
@SuppressLint("MissingPermission")
@Suppress("DEPRECATION")
internal suspend fun getCurrentOrLastKnownLocation(context: Context): Location? {
    val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        ?: return null
    val providers = runCatching { manager.getProviders(true) }.getOrDefault(emptyList())
    if (providers.isEmpty()) return null

    var bestLocation: Location? = null
    for (provider in providers) {
        val loc = runCatching { manager.getLastKnownLocation(provider) }.getOrNull()
        if (loc != null && (bestLocation == null || loc.accuracy < bestLocation.accuracy)) {
            bestLocation = loc
        }
    }
    if (bestLocation != null) return bestLocation

    val preferredProvider = when {
        providers.contains(LocationManager.FUSED_PROVIDER) -> LocationManager.FUSED_PROVIDER
        providers.contains(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
        providers.contains(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
        else -> providers.first()
    }

    return withTimeoutOrNull(6000L) {
        suspendCancellableCoroutine { cont ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val cancellation = CancellationSignal()
                cont.invokeOnCancellation { cancellation.cancel() }
                try {
                    manager.getCurrentLocation(
                        preferredProvider,
                        cancellation,
                        ContextCompat.getMainExecutor(context)
                    ) { loc ->
                        if (cont.isActive) cont.resume(loc)
                    }
                } catch (_: Exception) {
                    if (cont.isActive) cont.resume(null)
                }
            } else {
                val listener = object : LocationListener {
                    override fun onLocationChanged(location: Location) {
                        runCatching { manager.removeUpdates(this) }
                        if (cont.isActive) cont.resume(location)
                    }

                    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
                    override fun onProviderEnabled(provider: String) {}
                    override fun onProviderDisabled(provider: String) {}
                }
                cont.invokeOnCancellation { runCatching { manager.removeUpdates(listener) } }
                try {
                    manager.requestSingleUpdate(preferredProvider, listener, Looper.getMainLooper())
                } catch (_: Exception) {
                    if (cont.isActive) cont.resume(null)
                }
            }
        }
    }
}
