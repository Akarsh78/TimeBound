package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EditLocationAlt
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.CityEntity
import com.example.data.model.GoodsTypeEntity
import com.example.data.model.VehicleTypeEntity
import com.example.data.repository.TimeboundRepository
import com.example.dispatch.DispatchRepository
import com.example.firebase.CloudRepository
import com.example.firebase.FtlRateRepository
import com.example.ui.MainViewModel
import com.example.ui.components.DirectionBadge
import java.util.UUID
import com.example.ui.components.RouteMapCard
import com.example.ui.components.RoutePriceCard
import com.example.ui.components.TruckThumbnail
import com.example.ui.components.computeEstimateRange
import com.example.ui.components.formatFareRange
import com.example.ui.components.formatInr
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.TimeboundAmber
import com.example.ui.theme.TimeboundBlue
import com.example.ui.theme.TimeboundBlueDeep
import com.example.ui.theme.TimeboundBorder
import com.example.ui.theme.TimeboundCanvas
import com.example.ui.theme.TimeboundDashedLine
import com.example.ui.theme.TimeboundGreen
import com.example.ui.theme.TimeboundGreenBg
import com.example.ui.theme.TimeboundInk
import com.example.ui.theme.TimeboundNavy
import com.example.ui.theme.TimeboundRed
import com.example.ui.theme.TimeboundRedBg
import com.example.ui.theme.TimeboundSkyBanner
import com.example.ui.theme.TimeboundSkyMid
import com.example.ui.theme.TimeboundSkyPill
import com.example.ui.theme.TimeboundSkyTop
import com.example.ui.theme.TimeboundTextMuted
import com.example.ui.theme.TimeboundTextPrimary
import com.example.ui.theme.TimeboundTextSecondary
import com.example.ui.theme.TimeboundWhite
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerHomeScreen(
    viewModel: MainViewModel,
    onOpenRouteExplorer: (String?) -> Unit,
    onOpenLocationPicker: (Boolean) -> Unit,
    onOpenExtraStopPicker: (Boolean) -> Unit = {},
    onOpenRouteMap: () -> Unit = {},
    onOpenProfile: () -> Unit,
    onOpenCallSupport: () -> Unit,
    onBookingCreated: () -> Unit,
    cloudRepository: CloudRepository? = null,
    ftlRateRepository: FtlRateRepository? = null
) {
    val user by viewModel.currentUser.collectAsStateWithLifecycle()
    val session by viewModel.session.collectAsStateWithLifecycle()
    val activeCities by viewModel.activeCities.collectAsStateWithLifecycle()
    val activeVehicles by viewModel.activeVehicleTypes.collectAsStateWithLifecycle()
    val activeGoods by viewModel.activeGoodsTypes.collectAsStateWithLifecycle()
    val selectedLoadType by viewModel.selectedLoadType.collectAsStateWithLifecycle()

    var locationValidationError by remember { mutableStateOf<String?>(null) }
    var bookingVehicle by remember { mutableStateOf<VehicleTypeEntity?>(null) }
    var addStopIsLoading by remember { mutableStateOf<Boolean?>(null) }

    val selectedDestCity = remember(activeCities, session.destCity, session.destState, session.originCity) {
        if (session.hasUnloadingLocation) {
            activeCities.firstOrNull { it.name.equals(session.destCity, ignoreCase = true) }
                ?: CityEntity(
                    id = -1L,
                    name = session.destCity,
                    state = session.destState.ifBlank { "India" },
                    distanceFromHubKm = 480,
                    isActive = true
                )
        } else {
            activeCities.firstOrNull { !it.name.equals(session.originCity, ignoreCase = true) }
                ?: activeCities.firstOrNull()
        }
    }
    val originCityState = remember(activeCities, session.originCity, session.originState) {
        activeCities.firstOrNull { it.name.equals(session.originCity, ignoreCase = true) }?.state
            ?: session.originState.ifBlank { "Uttar Pradesh" }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(TimeboundCanvas),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        // Sky-blue Hero Header with generous safe status-bar spacing
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(TimeboundSkyTop, TimeboundSkyMid, TimeboundSkyBanner)
                        )
                    )
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 16.dp)
            ) {
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = TimeboundWhite.copy(alpha = 0.96f)
                        ) {
                            com.example.ui.components.TimeboundLogo(
                                height = 22.dp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Hello, ${user?.fullName ?: "Customer"}",
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = TimeboundNavy,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }

                    // Call support button (48.dp touch target)
                    IconButton(
                        onClick = onOpenCallSupport,
                        modifier = Modifier.testTag("home_call_btn")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(TimeboundWhite),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Call,
                                contentDescription = "Call support",
                                tint = TimeboundGreen,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(2.dp))

                    // Profile avatar with yellow KYC alert badge matching image_39d206fc.png
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onOpenProfile)
                            .testTag("home_profile_avatar"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF3F464C)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = (user?.fullName?.firstOrNull() ?: 'A').uppercase(),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                        if (user?.kycCompleted == false) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .offset(x = (-3).dp, y = (-3).dp)
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(TimeboundAmber),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "!",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = Color.Black,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 10.sp
                                    )
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Sleek animated segmented toggle: Full Truck | Part Load
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.White.copy(alpha = 0.52f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(4.dp)
                    ) {
                        listOf("Full Truck", "Part Load").forEach { mode ->
                            val selected = selectedLoadType == mode
                            val pillColor by animateColorAsState(
                                targetValue = if (selected) TimeboundWhite else Color.Transparent,
                                animationSpec = spring(stiffness = 500f),
                                label = "load_type_pill"
                            )
                            val labelColor by animateColorAsState(
                                targetValue = if (selected) TimeboundInk else TimeboundNavy.copy(alpha = 0.78f),
                                label = "load_type_label"
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = pillColor,
                                shadowElevation = if (selected) 2.dp else 0.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { viewModel.setLoadType(mode) }
                                    .testTag("toggle_${mode.lowercase().replace(" ", "_")}")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = mode,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = labelColor
                                        )
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Clean, connected, interactive Pickup → Drop card
                val loadingMissing = locationValidationError != null && !session.hasLoadingLocation
                val unloadingMissing = locationValidationError != null && !session.hasUnloadingLocation
                var swapRotationTarget by remember { mutableFloatStateOf(0f) }
                val swapRotation by animateFloatAsState(
                    targetValue = swapRotationTarget,
                    animationSpec = spring(stiffness = 420f),
                    label = "swap_spin"
                )
                val containerBorderColor = if (loadingMissing || unloadingMissing) {
                    TimeboundRed.copy(alpha = 0.65f)
                } else {
                    TimeboundBorder
                }

                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = TimeboundWhite,
                    shadowElevation = 4.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = TimeboundCanvas.copy(alpha = 0.6f),
                            border = BorderStroke(1.dp, containerBorderColor),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(modifier = Modifier.fillMaxWidth()) {
                                // Subtle vertical dashed connector between Pickup & Drop badges
                                Canvas(
                                    modifier = Modifier
                                        .align(Alignment.CenterStart)
                                        .padding(start = 24.dp)
                                        .width(2.dp)
                                        .height(40.dp)
                                ) {
                                    drawLine(
                                        color = TimeboundDashedLine,
                                        start = Offset(size.width / 2f, 0f),
                                        end = Offset(size.width / 2f, size.height),
                                        strokeWidth = 3f,
                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                                    )
                                }

                                Column(modifier = Modifier.fillMaxWidth()) {
                                    ConnectedRouteRow(
                                        isLoading = true,
                                        primaryText = if (session.hasLoadingLocation) session.loadingAddressLabel else "Pickup location",
                                        cityHint = if (session.hasLoadingLocation) session.originCity else null,
                                        isPlaceholder = !session.hasLoadingLocation,
                                        isError = loadingMissing,
                                        testTag = "loading_location_card",
                                        onClick = {
                                            locationValidationError = null
                                            onOpenLocationPicker(true)
                                        }
                                    )

                                    HorizontalDivider(
                                        thickness = 1.dp,
                                        color = TimeboundBorder,
                                        modifier = Modifier.padding(start = 46.dp, end = 60.dp)
                                    )

                                    ConnectedRouteRow(
                                        isLoading = false,
                                        primaryText = if (session.hasUnloadingLocation) session.unloadingAddressLabel else "Drop location",
                                        cityHint = if (session.hasUnloadingLocation) session.destCity else null,
                                        isPlaceholder = !session.hasUnloadingLocation,
                                        isError = unloadingMissing,
                                        testTag = "unloading_location_card",
                                        onClick = {
                                            locationValidationError = null
                                            onOpenLocationPicker(false)
                                        }
                                    )
                                }

                                // Crisp rotating Swap button nestled on the divider line (48.dp touch target)
                                IconButton(
                                    onClick = {
                                        locationValidationError = null
                                        swapRotationTarget += 180f
                                        viewModel.swapLocations()
                                    },
                                    modifier = Modifier
                                        .align(Alignment.CenterEnd)
                                        .padding(end = 6.dp)
                                        .testTag("swap_locations_btn")
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = TimeboundWhite,
                                        border = BorderStroke(1.dp, TimeboundBorder),
                                        shadowElevation = 2.dp,
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.SwapVert,
                                                contentDescription = "Swap pickup and drop",
                                                tint = TimeboundBlueDeep,
                                                modifier = Modifier
                                                    .size(18.dp)
                                                    .rotate(swapRotation)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Full Truck multi-stop controls: extra Loading Points & Unloading Points
                        AnimatedVisibility(
                            visible = selectedLoadType == "Full Truck",
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                session.extraLoadingStops.forEachIndexed { idx, stop ->
                                    ExtraStopChipRow(
                                        badge = "L${idx + 2}",
                                        label = "Loading stop: $stop",
                                        isLoading = true,
                                        testTag = "extra_loading_stop_$idx",
                                        onRemove = { viewModel.removeExtraStop(isLoading = true, index = idx) }
                                    )
                                }
                                session.extraUnloadingStops.forEachIndexed { idx, stop ->
                                    ExtraStopChipRow(
                                        badge = "U${idx + 2}",
                                        label = "Unloading stop: $stop",
                                        isLoading = false,
                                        testTag = "extra_unloading_stop_$idx",
                                        onRemove = { viewModel.removeExtraStop(isLoading = false, index = idx) }
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { onOpenExtraStopPicker(true) },
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, TimeboundGreen.copy(alpha = 0.45f)),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("add_loading_stop_btn")
                                    ) {
                                        Icon(
                                            Icons.Rounded.Add,
                                            contentDescription = null,
                                            tint = TimeboundGreen,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            "Add Loading",
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                color = TimeboundGreen,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { onOpenExtraStopPicker(false) },
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, TimeboundRed.copy(alpha = 0.4f)),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("add_unloading_stop_btn")
                                    ) {
                                        Icon(
                                            Icons.Rounded.Add,
                                            contentDescription = null,
                                            tint = TimeboundRed,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            "Add Unloading",
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                color = TimeboundRed,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        // Compact live distance pill shown only when a route has been calculated
                        AnimatedVisibility(
                            visible = session.hasValidRoute && session.routeDistanceKm != null,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically()
                        ) {
                            val distKm = session.routeDistanceKm ?: 0.0
                            val etaLabel = session.routeDurationMinutes?.let { totalMin ->
                                val h = totalMin / 60
                                val m = totalMin % 60
                                when {
                                    h > 0 && m > 0 -> "${h}h ${m}m"
                                    h > 0 -> "${h}h"
                                    else -> "${m.coerceAtLeast(1)} min"
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = TimeboundGreenBg,
                                modifier = Modifier
                                    .padding(top = 10.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable(onClick = onOpenRouteMap)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(TimeboundGreen)
                                    )
                                    Text(
                                        text = if (etaLabel != null) {
                                            "${String.format("%.1f km", distKm)} • ~$etaLabel"
                                        } else {
                                            String.format("%.1f km", distKm)
                                        },
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            color = TimeboundGreen,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                        contentDescription = "Open route on map",
                                        tint = TimeboundGreen,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }

                        // Minimal inline validation feedback
                        AnimatedVisibility(
                            visible = locationValidationError != null,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 10.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(TimeboundRedBg)
                                    .padding(horizontal = 10.dp, vertical = 7.dp)
                                    .testTag("location_validation_error")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = TimeboundRed,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = locationValidationError.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = TimeboundRed,
                                        fontWeight = FontWeight.Medium
                                    )
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Sleek side-by-side interactive Map pill + primary CTA button
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = TimeboundSkyPill,
                                border = BorderStroke(1.dp, TimeboundBlue.copy(alpha = 0.25f)),
                                modifier = Modifier
                                    .height(52.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable(onClick = onOpenRouteMap)
                                    .testTag("pick_on_interactive_map_btn")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Map,
                                        contentDescription = "Open interactive map",
                                        tint = TimeboundBlueDeep,
                                        modifier = Modifier.size(19.dp)
                                    )
                                    Text(
                                        text = "Map",
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            color = TimeboundBlueDeep,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    when {
                                        !session.hasLoadingLocation && !session.hasUnloadingLocation -> {
                                            locationValidationError = "Pick both pickup & drop"
                                        }
                                        !session.hasLoadingLocation -> {
                                            locationValidationError = "Pick a pickup location"
                                            onOpenLocationPicker(true)
                                        }
                                        !session.hasUnloadingLocation -> {
                                            locationValidationError = "Pick a drop location"
                                            onOpenLocationPicker(false)
                                        }
                                        else -> {
                                            locationValidationError = null
                                            onOpenRouteExplorer(session.destCity.ifBlank { selectedDestCity?.name })
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = TimeboundInk),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .testTag("book_any_truck_btn")
                            ) {
                                Text(
                                    text = if (selectedLoadType == "Part Load") "Part Load" else "Book Truck",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Promotional Route Map Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(168.dp)
                    .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
                    .background(TimeboundSkyBanner)
                    .clickable { onOpenRouteExplorer(selectedDestCity?.name) }
                    .testTag("search_routes_banner")
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_india_routes),
                    contentDescription = "India freight route network map",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxWidth(0.58f)
                        .fillMaxHeight()
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 20.dp, end = 16.dp)
                        .fillMaxWidth(0.56f)
                ) {
                    Text(
                        text = "Search prices\nfor any route",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            color = TimeboundBlueDeep,
                            fontWeight = FontWeight.ExtraBold,
                            lineHeight = 27.sp
                        )
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Prices available across\n19,000+ PIN codes",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = TimeboundNavy.copy(alpha = 0.85f),
                            lineHeight = 18.sp
                        )
                    )
                }
            }
        }

        // Section Heading
        item {
            Spacer(modifier = Modifier.height(22.dp))
            Text(
                text = "Check prices from ${session.originCity}",
                style = MaterialTheme.typography.titleLarge.copy(
                    color = TimeboundInk,
                    fontWeight = FontWeight.Bold
                ),
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            Spacer(modifier = Modifier.height(14.dp))

            if (selectedDestCity != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HorizontalDivider(modifier = Modifier.weight(1f), color = TimeboundBorder)
                    Text(
                        text = if (selectedLoadType == "Full Truck") {
                            "  Available trucks for ${selectedDestCity.name} • Manual FTL Quote  "
                        } else {
                            "  Showing prices for ${selectedDestCity.name}  "
                        },
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = TimeboundTextSecondary
                        )
                    )
                    HorizontalDivider(modifier = Modifier.weight(1f), color = TimeboundBorder)
                }
                Spacer(modifier = Modifier.height(14.dp))
            }
        }

        // Dynamic Truck Cards from DB (no auto-fare for Full Truck!)
        if (selectedDestCity != null) {
            val isFullTruckMode = selectedLoadType == "Full Truck"
            val liveRoadKm = if (
                session.routeDistanceKm != null &&
                session.destCity.equals(selectedDestCity.name, ignoreCase = true)
            ) session.routeDistanceKm?.roundToInt()?.coerceAtLeast(1) else null

            items(activeVehicles.take(2), key = { it.id }) { vehicle ->
                val (_, fare) = viewModel.calculateEstimate(
                    vehicle = vehicle,
                    originCityName = session.originCity,
                    destCity = selectedDestCity,
                    isPartLoad = !isFullTruckMode,
                    overrideDistanceKm = liveRoadKm
                )
                RoutePriceCard(
                    originCity = session.originCity,
                    originState = originCityState,
                    destCity = selectedDestCity.name,
                    destState = selectedDestCity.state,
                    vehicle = vehicle,
                    estimatedFare = fare,
                    showRateQuotePending = isFullTruckMode,
                    onClick = {
                        if (!session.hasValidRoute) {
                            locationValidationError = "Select both loading (source) and unloading (destination) locations to request a truck."
                            onOpenLocationPicker(!session.hasLoadingLocation)
                        } else {
                            bookingVehicle = vehicle
                        }
                    },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }

            item {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = TimeboundBorder.copy(alpha = 0.6f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clickable { onOpenRouteExplorer(selectedDestCity.name) }
                        .testTag("check_more_prices_btn")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 14.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (selectedLoadType == "Full Truck") "Explore all trucks & submit FTL lead" else "Check more prices on this lane",
                            style = MaterialTheme.typography.titleSmall.copy(
                                color = TimeboundInk,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = TimeboundInk,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }

    if (addStopIsLoading != null) {
        val pickupPt = if (session.originLat != null && session.originLng != null) {
            com.example.data.remote.MapPoint(session.originLat!!, session.originLng!!)
        } else null
        val deliveryPt = if (session.destLat != null && session.destLng != null) {
            com.example.data.remote.MapPoint(session.destLat!!, session.destLng!!)
        } else null
        AddStopMapDialog(
            isLoading = addStopIsLoading!!,
            cities = activeCities,
            pickupPoint = pickupPt,
            deliveryPoint = deliveryPt,
            onDismiss = { addStopIsLoading = null },
            onAdd = { address ->
                viewModel.addExtraStop(isLoading = addStopIsLoading!!, address = address)
                addStopIsLoading = null
            }
        )
    }

    if (bookingVehicle != null && selectedDestCity != null) {
        val isMatchingLiveRoute = session.routeDistanceKm != null &&
            session.destCity.equals(selectedDestCity.name, ignoreCase = true)
        val liveRoadKm = if (isMatchingLiveRoute) session.routeDistanceKm?.roundToInt()?.coerceAtLeast(1) else null
        val (dist, fare) = viewModel.calculateEstimate(
            vehicle = bookingVehicle!!,
            originCityName = session.originCity,
            destCity = selectedDestCity,
            overrideDistanceKm = liveRoadKm
        )
        BookingConfirmSheet(
            viewModel = viewModel,
            originCity = session.originCity,
            originAddress = session.loadingAddressFull,
            destCity = selectedDestCity,
            destAddress = session.unloadingAddressFull.ifBlank { "${selectedDestCity.name}, ${selectedDestCity.state}" },
            vehicle = bookingVehicle!!,
            goodsList = activeGoods,
            distanceKm = dist,
            estimatedFare = fare,
            loadType = selectedLoadType,
            liveDurationMinutes = if (isMatchingLiveRoute) session.routeDurationMinutes else null,
            liveRouteProvider = if (isMatchingLiveRoute) session.routeProvider else null,
            onDismiss = { bookingVehicle = null },
            onBooked = {
                bookingVehicle = null
                onBookingCreated()
            },
            cloudRepository = cloudRepository,
            ftlRateRepository = ftlRateRepository
        )
    }
}

@Composable
private fun ExtraStopChipRow(
    badge: String,
    label: String,
    isLoading: Boolean,
    testTag: String,
    onRemove: () -> Unit
) {
    val accent = if (isLoading) TimeboundGreen else TimeboundRed
    val bg = if (isLoading) TimeboundGreenBg else TimeboundRedBg
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bg,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 2.dp),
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
                    text = badge,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp
                    )
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = TimeboundTextPrimary,
                    fontWeight = FontWeight.Medium
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onRemove) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Remove stop",
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}


@Composable
private fun ConnectedRouteRow(
    isLoading: Boolean,
    primaryText: String,
    cityHint: String?,
    isPlaceholder: Boolean,
    isError: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 14.dp, end = 60.dp, top = 15.dp, bottom = 15.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        DirectionBadge(isLoading = isLoading, size = 22.dp)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = primaryText,
                style = MaterialTheme.typography.titleSmall.copy(
                    color = when {
                        isError -> TimeboundRed
                        isPlaceholder -> TimeboundTextSecondary
                        else -> TimeboundInk
                    },
                    fontWeight = if (isPlaceholder) FontWeight.Medium else FontWeight.SemiBold,
                    fontSize = 15.sp
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!cityHint.isNullOrBlank()) {
                Text(
                    text = cityHint,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = TimeboundTextMuted,
                        fontSize = 12.sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun RoutePriceExplorerScreen(
    initialDestCity: String?,
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onOpenLocationPicker: (Boolean) -> Unit,
    onBookingCreated: () -> Unit,
    cloudRepository: CloudRepository? = null,
    ftlRateRepository: FtlRateRepository? = null
) {
    val session by viewModel.session.collectAsStateWithLifecycle()
    val activeCities by viewModel.activeCities.collectAsStateWithLifecycle()
    val activeVehicles by viewModel.activeVehicleTypes.collectAsStateWithLifecycle()
    val activeGoods by viewModel.activeGoodsTypes.collectAsStateWithLifecycle()
    val selectedLoadType by viewModel.selectedLoadType.collectAsStateWithLifecycle()

    var query by remember { mutableStateOf("") }
    val filteredCities = remember(activeCities, query) {
        if (query.isBlank()) activeCities
        else activeCities.filter {
            it.name.contains(query, ignoreCase = true) || it.state.contains(query, ignoreCase = true)
        }
    }

    var selectedDestCityName by remember(initialDestCity, session.destCity, activeCities) {
        mutableStateOf(
            session.destCity.takeIf { it.isNotBlank() }
                ?: initialDestCity
                ?: activeCities.firstOrNull { !it.name.equals(session.originCity, ignoreCase = true) }?.name
                ?: activeCities.firstOrNull()?.name
                ?: "Lucknow"
        )
    }
    val selectedDestCity = activeCities.firstOrNull { it.name.equals(selectedDestCityName, ignoreCase = true) }
        ?: if (session.destCity.equals(selectedDestCityName, ignoreCase = true) && session.destCity.isNotBlank()) {
            CityEntity(
                id = -1L,
                name = session.destCity,
                state = session.destState.ifBlank { "India" },
                distanceFromHubKm = 480,
                isActive = true
            )
        } else {
            filteredCities.firstOrNull()
        }
    val originState = activeCities.firstOrNull { it.name.equals(session.originCity, ignoreCase = true) }?.state
        ?: session.originState.ifBlank { "Uttar Pradesh" }

    var bookingVehicle by remember { mutableStateOf<VehicleTypeEntity?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TimeboundCanvas)
            .windowInsetsPadding(WindowInsets.statusBars)
    ) {
        // Top header with clickable Source (Loading) and Destination (Unloading) pickers
        Surface(color = TimeboundWhite, shadowElevation = 1.dp) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenLocationPicker(true) }
                        .padding(start = 6.dp, end = 16.dp, top = 6.dp, bottom = 2.dp)
                        .testTag("explorer_loading_row"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("explorer_back_btn")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = TimeboundInk
                        )
                    }
                    DirectionBadge(isLoading = true, size = 18.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Loading from ",
                        style = MaterialTheme.typography.bodyMedium.copy(color = TimeboundTextSecondary)
                    )
                    Text(
                        text = session.loadingAddressLabel.ifBlank { "Select source location" },
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = if (session.hasLoadingLocation) TimeboundInk else TimeboundRed,
                            fontWeight = FontWeight.SemiBold
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Change loading address",
                        tint = TimeboundTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                // Search price pill bar with red down arrow + full address picker button
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = {
                        Text(
                            if (session.hasUnloadingLocation) "Unloading: ${session.unloadingAddressLabel}"
                            else "Search price for any city",
                            color = if (session.hasUnloadingLocation) TimeboundTextPrimary else TimeboundTextMuted,
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Box(modifier = Modifier.padding(start = 10.dp)) {
                            DirectionBadge(isLoading = false, size = 20.dp)
                        }
                    },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                            }
                        } else {
                            IconButton(
                                onClick = { onOpenLocationPicker(false) },
                                modifier = Modifier.testTag("explorer_pick_dest_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.EditLocationAlt,
                                    contentDescription = "Enter full unloading address",
                                    tint = TimeboundBlueDeep,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(999.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = TimeboundBlue,
                        unfocusedBorderColor = TimeboundBorder,
                        focusedContainerColor = TimeboundWhite,
                        unfocusedContainerColor = TimeboundWhite
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .testTag("search_city_input")
                )

                // Horizontal Destination City Tabs with active blue underline
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(22.dp)
                ) {
                    items(filteredCities, key = { it.id }) { city ->
                        val isSelected = selectedDestCity?.id == city.id
                        Column(
                            modifier = Modifier
                                .clickable { selectedDestCityName = city.name }
                                .padding(top = 8.dp)
                                .testTag("city_tab_${city.name.lowercase().replace(" ", "_")}"),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = city.name,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = if (isSelected) TimeboundBlue else TimeboundTextSecondary,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                ),
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Box(
                                modifier = Modifier
                                    .width(64.dp)
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                                    .background(if (isSelected) TimeboundBlue else Color.Transparent)
                            )
                        }
                    }
                }
                HorizontalDivider(color = TimeboundBorder)
            }
        }

        // Dynamic Truck Price List
        if (selectedDestCity == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "No matching active city found.",
                    style = MaterialTheme.typography.bodyLarge.copy(color = TimeboundTextSecondary)
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val isMatchingLiveRoute = session.routeDistanceKm != null &&
                    session.destCity.equals(selectedDestCity.name, ignoreCase = true)
                val liveRoadKm = if (isMatchingLiveRoute) session.routeDistanceKm?.roundToInt()?.coerceAtLeast(1) else null

                item(key = "route_map_preview") {
                    val previewVehicle = activeVehicles.firstOrNull()
                    val previewDistance = if (previewVehicle != null) {
                        viewModel.calculateEstimate(
                            vehicle = previewVehicle,
                            originCityName = session.originCity,
                            destCity = selectedDestCity,
                            overrideDistanceKm = liveRoadKm
                        ).first
                    } else {
                        liveRoadKm ?: 500
                    }
                    RouteMapCard(
                        originCity = session.originCity,
                        destCity = selectedDestCity.name,
                        distanceKm = previewDistance,
                        originAddress = session.loadingAddressFull,
                        destAddress = if (session.destCity.equals(selectedDestCity.name, ignoreCase = true)) {
                            session.unloadingAddressFull
                        } else {
                            ""
                        }
                    )
                }

                val isFullTruckMode = selectedLoadType == "Full Truck"
                items(activeVehicles, key = { it.id }) { vehicle ->
                    val (_, fare) = viewModel.calculateEstimate(
                        vehicle = vehicle,
                        originCityName = session.originCity,
                        destCity = selectedDestCity,
                        isPartLoad = !isFullTruckMode,
                        overrideDistanceKm = liveRoadKm
                    )
                    RoutePriceCard(
                        originCity = session.originCity,
                        originState = originState,
                        destCity = selectedDestCity.name,
                        destState = selectedDestCity.state,
                        vehicle = vehicle,
                        estimatedFare = fare,
                        showRateQuotePending = isFullTruckMode,
                        onClick = { bookingVehicle = vehicle }
                    )
                }

                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isFullTruckMode) Color(0xFFFFF8E1) else if (isMatchingLiveRoute) TimeboundGreenBg else TimeboundBorder.copy(alpha = 0.65f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = when {
                                    isFullTruckMode -> "Showing indicative FTL price range • Supply Team manually finalises and approves your final quotation."
                                    isMatchingLiveRoute -> "Live road distance via ${session.routeProvider ?: "Routing API"} (${liveRoadKm ?: 0} km) • Showing Part Load estimated budget range"
                                    else -> "Showing Part Load estimated budget range • final fare confirmed after booking"
                                },
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = if (isFullTruckMode) Color(0xFF92400E) else if (isMatchingLiveRoute) TimeboundGreen else TimeboundTextSecondary
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    if (bookingVehicle != null && selectedDestCity != null) {
        val isMatchingLiveRoute = session.routeDistanceKm != null &&
            session.destCity.equals(selectedDestCity.name, ignoreCase = true)
        val liveRoadKm = if (isMatchingLiveRoute) session.routeDistanceKm?.roundToInt()?.coerceAtLeast(1) else null
        val (dist, fare) = viewModel.calculateEstimate(
            vehicle = bookingVehicle!!,
            originCityName = session.originCity,
            destCity = selectedDestCity,
            overrideDistanceKm = liveRoadKm
        )
        BookingConfirmSheet(
            viewModel = viewModel,
            originCity = session.originCity,
            originAddress = session.loadingAddressFull,
            destCity = selectedDestCity,
            destAddress = if (session.destCity.equals(selectedDestCity.name, ignoreCase = true) && session.unloadingAddressFull.isNotBlank()) {
                session.unloadingAddressFull
            } else {
                "${selectedDestCity.name}, ${selectedDestCity.state}"
            },
            vehicle = bookingVehicle!!,
            goodsList = activeGoods,
            distanceKm = dist,
            estimatedFare = fare,
            loadType = selectedLoadType,
            liveDurationMinutes = if (isMatchingLiveRoute) session.routeDurationMinutes else null,
            liveRouteProvider = if (isMatchingLiveRoute) session.routeProvider else null,
            onDismiss = { bookingVehicle = null },
            onBooked = {
                bookingVehicle = null
                onBookingCreated()
            },
            cloudRepository = cloudRepository,
            ftlRateRepository = ftlRateRepository
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookingConfirmSheet(
    viewModel: MainViewModel,
    originCity: String,
    originAddress: String,
    destCity: CityEntity,
    destAddress: String,
    vehicle: VehicleTypeEntity,
    goodsList: List<GoodsTypeEntity>,
    distanceKm: Int,
    estimatedFare: Double,
    loadType: String,
    liveDurationMinutes: Int? = null,
    liveRouteProvider: String? = null,
    onDismiss: () -> Unit,
    onBooked: () -> Unit,
    cloudRepository: CloudRepository? = null,
    ftlRateRepository: FtlRateRepository? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val user by viewModel.currentUser.collectAsStateWithLifecycle()
    val session by viewModel.session.collectAsStateWithLifecycle()
    val activeCities by viewModel.activeCities.collectAsStateWithLifecycle()
    var selectedGoods by remember(goodsList) {
        mutableStateOf(goodsList.firstOrNull { !it.isRestricted })
    }
    var ftlForm by remember(originAddress, destAddress, user?.id) {
        mutableStateOf(
            FtlBookingFormState(
                pickupContactName = user?.fullName.orEmpty(),
                pickupContactMobile = user?.mobileNumber.orEmpty().takeUnless { it.startsWith("G-") }.orEmpty().filter { it.isDigit() }.take(10),
                pickupFullAddress = originAddress,
                deliveryFullAddress = destAddress,
                vendorCompany = user?.companyName.orEmpty(),
                gstNumber = user?.gstNumber.orEmpty()
            )
        )
    }
    var showFtlValidation by remember { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }
    val sheetIdempotencyKey = remember(originCity, destCity.name, vehicle.id, loadType) {
        "ftl_${UUID.randomUUID().toString().replace("-", "").take(20)}"
    }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var addStopIsLoading by remember { mutableStateOf<Boolean?>(null) }
    val isFullTruck = loadType == "Full Truck"
    val extraLoadStops = if (isFullTruck) session.extraLoadingStops else emptyList()
    val extraUnloadStops = if (isFullTruck) session.extraUnloadingStops else emptyList()
    val extraStopsCount = extraLoadStops.size + extraUnloadStops.size
    // Indicative estimate range is shown to vendors for budgeting ONLY.
    // For Full Truck, final rate stays strictly 0.0 / Rate Pending until Supply Team finalises!
    val indicativeFtlFare = remember(vehicle, distanceKm, extraStopsCount) {
        val raw = vehicle.minimumFare + (distanceKm * vehicle.perKmRate) + vehicle.additionalCharges + (extraStopsCount * 1500.0)
        ((raw / 100.0).roundToInt() * 100).toDouble()
    }
    val (ftlUnitMin, ftlUnitMax) = remember(indicativeFtlFare) {
        computeEstimateRange(indicativeFtlFare)
    }
    val liveEstimateFare = remember(vehicle, distanceKm, loadType) {
        if (isFullTruck) {
            0.0
        } else {
            val raw = vehicle.minimumFare + (distanceKm * vehicle.perKmRate) + vehicle.additionalCharges
            (((raw * 0.42) / 100.0).roundToInt() * 100).toDouble()
        }
    }
    val (rangeMin, rangeMax) = remember(liveEstimateFare) {
        if (isFullTruck) 0.0 to 0.0 else computeEstimateRange(liveEstimateFare)
    }

    val etaText = remember(liveDurationMinutes) {
        liveDurationMinutes?.let { totalMin ->
            val h = totalMin / 60
            val m = totalMin % 60
            when {
                h >= 24 -> "${h / 24}d ${h % 24}h"
                h > 0 -> if (m == 0) "${h}h" else "${h}h ${m}m"
                else -> "${m.coerceAtLeast(1)} min"
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = TimeboundWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TruckThumbnail(
                    imageKey = vehicle.imageKey,
                    contentDescription = vehicle.name,
                    modifier = Modifier
                        .width(82.dp)
                        .height(58.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(vehicle.name, style = MaterialTheme.typography.titleLarge)
                    Text(
                        "${vehicle.weightCapacityTons} ton • ${vehicle.dimensions}",
                        style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextSecondary)
                    )
                    Text(
                        "$originCity → ${destCity.name} ($distanceKm km${etaText?.let { " • ~$it" } ?: ""})",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = if (liveRouteProvider != null) TimeboundGreen else TimeboundBlueDeep,
                            fontWeight = FontWeight.Medium
                        )
                    )
                    if (!liveRouteProvider.isNullOrBlank()) {
                        Text(
                            text = "Road distance via $liveRouteProvider",
                            style = MaterialTheme.typography.labelSmall.copy(color = TimeboundGreen)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = TimeboundCanvas,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        DirectionBadge(isLoading = true, size = 16.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = originAddress.ifBlank { originCity },
                            style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextPrimary),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    extraLoadStops.forEachIndexed { idx, stop ->
                        ExtraStopChipRow(
                            badge = "L${idx + 2}",
                            label = stop,
                            isLoading = true,
                            testTag = "sheet_loading_stop_$idx",
                            onRemove = { viewModel.removeExtraStop(isLoading = true, index = idx) }
                        )
                    }
                    extraUnloadStops.forEachIndexed { idx, stop ->
                        ExtraStopChipRow(
                            badge = "U${idx + 2}",
                            label = stop,
                            isLoading = false,
                            testTag = "sheet_unloading_stop_$idx",
                            onRemove = { viewModel.removeExtraStop(isLoading = false, index = idx) }
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        DirectionBadge(isLoading = false, size = 16.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = destAddress.ifBlank { "${destCity.name}, ${destCity.state}" },
                            style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextPrimary),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (isFullTruck) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { addStopIsLoading = true },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, TimeboundGreen.copy(alpha = 0.45f)),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("sheet_add_loading_stop_btn")
                            ) {
                                Text("+ Loading Stop", color = TimeboundGreen, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { addStopIsLoading = false },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, TimeboundRed.copy(alpha = 0.4f)),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("sheet_add_unloading_stop_btn")
                            ) {
                                Text("+ Unloading Stop", color = TimeboundRed, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = TimeboundBorder)
            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Select Goods Category",
                style = MaterialTheme.typography.titleSmall.copy(color = TimeboundInk)
            )
            Spacer(modifier = Modifier.height(8.dp))

            goodsList.forEach { goods ->
                val isSelected = selectedGoods?.id == goods.id
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = when {
                        goods.isRestricted -> TimeboundRedBg
                        isSelected -> TimeboundSkyBanner.copy(alpha = 0.55f)
                        else -> TimeboundCanvas
                    },
                    border = BorderStroke(
                        1.dp,
                        when {
                            goods.isRestricted -> TimeboundRed.copy(alpha = 0.3f)
                            isSelected -> TimeboundBlue
                            else -> TimeboundBorder
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                        .clickable {
                            if (goods.isRestricted) {
                                errorMsg = "Restricted goods (${goods.name}) cannot be selected for booking."
                            } else {
                                selectedGoods = goods
                                errorMsg = null
                            }
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (goods.isRestricted) Icons.Rounded.Block else Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = if (goods.isRestricted) TimeboundRed
                            else if (isSelected) TimeboundBlueDeep else TimeboundTextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                goods.name,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (goods.isRestricted) TimeboundRed else TimeboundTextPrimary
                                )
                            )
                            Text(
                                if (goods.isRestricted) "RESTRICTED • Not bookable" else goods.handlingInstructions,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = if (goods.isRestricted) TimeboundRed else TimeboundTextSecondary
                                )
                            )
                        }
                    }
                }
            }

            if (errorMsg != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(errorMsg!!, style = MaterialTheme.typography.bodySmall.copy(color = TimeboundRed))
            }

            if (isFullTruck) {
                Spacer(modifier = Modifier.height(10.dp))
                FtlCompleteBookingFormSection(
                    state = ftlForm,
                    onStateChange = {
                        ftlForm = it
                        errorMsg = null
                    },
                    showValidationErrors = showFtlValidation
                )
                Spacer(modifier = Modifier.height(12.dp))
                val truckCount = ftlForm.numberOfVehicles.coerceAtLeast(1)
                val estMinTotal = ftlUnitMin * truckCount
                val estMaxTotal = ftlUnitMax * truckCount
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = TimeboundCanvas,
                    border = BorderStroke(1.dp, TimeboundBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ftl_estimate_range_card")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (truckCount > 1) "Estimated Range ($truckCount trucks)" else "Estimated Price Range",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, color = TimeboundInk)
                            )
                            Text(
                                text = if (truckCount > 1) {
                                    "${formatFareRange(ftlUnitMin, ftlUnitMax)} per truck • indicative only"
                                } else {
                                    "Indicative budget • final rate by Supply Team"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(color = TimeboundTextSecondary)
                            )
                        }
                        Text(
                            text = formatFareRange(estMinTotal, estMaxTotal),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = JetBrainsMono,
                                color = TimeboundNavy,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFFFF8E1),
                    border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ftl_manual_rate_notice")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Estimate Only • Final Rate by Supply Team",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF92400E)
                            )
                        )
                        Text(
                            text = "This range is indicative and not a final quote. Our Owner assigns a Seller coordinator and the Supply Team manually finalises and shares your approved quotation.",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = Color(0xFF78350F)
                            )
                        )
                    }
                }
            } else {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = TimeboundCanvas,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val distanceCharge = distanceKm * vehicle.perKmRate
                    val rawSubtotal = vehicle.minimumFare + distanceCharge + vehicle.additionalCharges
                    val partLoadSavings = rawSubtotal * 0.58
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Base Fare", style = MaterialTheme.typography.bodySmall, color = TimeboundTextSecondary)
                            Text(formatInr(vehicle.minimumFare), style = MaterialTheme.typography.bodySmall)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                "Distance ($distanceKm km × ${formatInr(vehicle.perKmRate)}/km)",
                                style = MaterialTheme.typography.bodySmall,
                                color = TimeboundTextSecondary
                            )
                            Text(formatInr(distanceCharge), style = MaterialTheme.typography.bodySmall)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Additional Charges", style = MaterialTheme.typography.bodySmall, color = TimeboundTextSecondary)
                            Text(formatInr(vehicle.additionalCharges), style = MaterialTheme.typography.bodySmall)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                "Part Load Sharing Savings",
                                style = MaterialTheme.typography.bodySmall.copy(color = TimeboundGreen, fontWeight = FontWeight.Medium)
                            )
                            Text(
                                "−${formatInr(partLoadSavings)}",
                                style = MaterialTheme.typography.bodySmall.copy(color = TimeboundGreen, fontWeight = FontWeight.Medium)
                            )
                        }
                        HorizontalDivider(color = TimeboundBorder, modifier = Modifier.padding(vertical = 4.dp))
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Estimated Budget (Part Load)", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                Text(
                                    "Estimate range • final fare confirmed after booking",
                                    style = MaterialTheme.typography.labelSmall.copy(color = TimeboundTextSecondary)
                                )
                            }
                            Text(
                                formatFareRange(rangeMin, rangeMax),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = JetBrainsMono,
                                    color = TimeboundNavy,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onDismiss,
                    enabled = !isSubmitting,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .weight(0.4f)
                        .height(50.dp)
                ) {
                    Text("Cancel")
                }
                Button(
                    enabled = !isSubmitting,
                    onClick = {
                        val goods = selectedGoods
                        val uid = user?.id
                        val effectiveOriginAddress = if (isFullTruck) ftlForm.pickupFullAddress.trim() else originAddress
                        val effectiveDestAddress = if (isFullTruck) ftlForm.deliveryFullAddress.trim() else destAddress
                        if (effectiveOriginAddress.isBlank() || originCity.isBlank() || destCity.name.isBlank() || effectiveDestAddress.isBlank()) {
                            showFtlValidation = true
                            errorMsg = "Both complete loading and unloading addresses are required."
                            return@Button
                        }
                        if (goods == null || uid == null) {
                            errorMsg = "Select an allowed goods category."
                            return@Button
                        }
                        val validatedSchedule = if (isFullTruck) {
                            showFtlValidation = true
                            val result = ftlForm.validate()
                            if (result.isFailure) {
                                errorMsg = result.exceptionOrNull()?.message ?: "Complete all mandatory FTL fields."
                                return@Button
                            }
                            result.getOrNull()
                        } else {
                            null
                        }
                        val parsedWeight = ftlForm.weightTonsInput.toDoubleOrNull() ?: 0.0
                        isSubmitting = true
                        scope.launch {
                            viewModel.repository.createTripBooking(
                                userId = uid,
                                originCity = originCity,
                                originAddress = effectiveOriginAddress,
                                destCity = destCity.name,
                                destState = destCity.state,
                                vehicle = vehicle,
                                goods = goods,
                                loadType = loadType,
                                distanceKm = distanceKm,
                                estimatedFare = if (isFullTruck) 0.0 else liveEstimateFare,
                                extraLoadingStops = extraLoadStops,
                                extraUnloadingStops = extraUnloadStops,
                                destAddress = effectiveDestAddress,
                                materialDescription = ftlForm.materialDescription,
                                weightTons = parsedWeight,
                                preferredLoadingDate = validatedSchedule?.pickupDate.orEmpty(),
                                idempotencyKey = if (isFullTruck) sheetIdempotencyKey else null,
                                pickupDate = validatedSchedule?.pickupDate.orEmpty(),
                                pickupTime = validatedSchedule?.pickupTime.orEmpty(),
                                pickupContactName = ftlForm.pickupContactName,
                                pickupContactMobile = ftlForm.pickupContactMobile,
                                deliveryDate = validatedSchedule?.deliveryDate.orEmpty(),
                                deliveryTime = validatedSchedule?.deliveryTime.orEmpty(),
                                deliveryContactName = ftlForm.deliveryContactName,
                                deliveryContactMobile = ftlForm.deliveryContactMobile,
                                numberOfVehicles = ftlForm.numberOfVehicles,
                                quantityDescription = ftlForm.quantityDescription,
                                loadingInstructions = ftlForm.loadingInstructions,
                                unloadingInstructions = ftlForm.unloadingInstructions,
                                specialRequirements = ftlForm.specialRequirements,
                                vendorCompany = ftlForm.vendorCompany.ifBlank { user?.companyName ?: "" },
                                gstNumber = ftlForm.gstNumber,
                                supportingDocName = ftlForm.supportingDocName,
                                supportingDocUri = ftlForm.supportingDocUri,
                                additionalRemarks = ftlForm.additionalRemarks
                            ).onSuccess { ref ->
                                if (isFullTruck && validatedSchedule != null) {
                                    val dispatchRepo = DispatchRepository.get(context)
                                    val isCloudSignedIn = dispatchRepo.uid != null
                                    val leadCloudResult = if (ftlRateRepository != null && isCloudSignedIn) {
                                        ftlRateRepository.createFtlLead(
                                            idempotencyKey = sheetIdempotencyKey,
                                            bookingRef = ref,
                                            vendorCompany = ftlForm.vendorCompany.ifBlank { user?.companyName ?: "" },
                                            originCity = originCity,
                                            originAddress = effectiveOriginAddress,
                                            destCity = destCity.name,
                                            destState = destCity.state,
                                            destAddress = effectiveDestAddress,
                                            extraLoadingStops = extraLoadStops,
                                            extraUnloadingStops = extraUnloadStops,
                                            vehicleTypeName = vehicle.name,
                                            goodsName = goods.name,
                                            materialDescription = ftlForm.materialDescription,
                                            weightTons = parsedWeight,
                                            preferredLoadingDate = validatedSchedule.pickupDate,
                                            distanceKm = distanceKm,
                                            pickupDate = validatedSchedule.pickupDate,
                                            pickupTime = validatedSchedule.pickupTime,
                                            pickupDateTimeIso = validatedSchedule.pickupDateTimeIso,
                                            pickupContactName = ftlForm.pickupContactName,
                                            pickupContactMobile = ftlForm.pickupContactMobile,
                                            deliveryDate = validatedSchedule.deliveryDate,
                                            deliveryTime = validatedSchedule.deliveryTime,
                                            deliveryDateTimeIso = validatedSchedule.deliveryDateTimeIso,
                                            deliveryContactName = ftlForm.deliveryContactName,
                                            deliveryContactMobile = ftlForm.deliveryContactMobile,
                                            numberOfVehicles = ftlForm.numberOfVehicles,
                                            quantityDescription = ftlForm.quantityDescription,
                                            loadingInstructions = ftlForm.loadingInstructions,
                                            unloadingInstructions = ftlForm.unloadingInstructions,
                                            specialRequirements = ftlForm.specialRequirements,
                                            gstNumber = ftlForm.gstNumber,
                                            supportingDocName = ftlForm.supportingDocName,
                                            additionalRemarks = ftlForm.additionalRemarks
                                        )
                                    } else {
                                        null
                                    }
                                    val dispatchResult = if (isCloudSignedIn) {
                                        dispatchRepo.createRequest(
                                            bookingRef = ref,
                                            origin = originCity,
                                            destination = destCity.name,
                                            vehicleType = vehicle.name,
                                            pickupDate = "${validatedSchedule.pickupDate} ${validatedSchedule.pickupTime}",
                                            contactPhone = ftlForm.pickupContactMobile.ifBlank { user?.mobileNumber.orEmpty() }
                                        )
                                    } else {
                                        null
                                    }
                                    cloudRepository?.saveCloudTrip(
                                        bookingRef = ref,
                                        originCity = originCity,
                                        destCity = destCity.name,
                                        vehicleTypeName = vehicle.name,
                                        goodsName = goods.name,
                                        loadType = loadType,
                                        distanceKm = distanceKm,
                                        estimatedFare = 0.0,
                                        status = "Rate Pending"
                                    )
                                    viewModel.clearExtraStops()
                                    val statusMsg = when {
                                        !isCloudSignedIn ->
                                            "Saved on this device ($ref) • Sign in with Google to send live to Supply Team"
                                        leadCloudResult?.isSuccess == true && dispatchResult?.isSuccess == true ->
                                            "FTL booking submitted ($ref) • Sent live to Supply Team"
                                        dispatchResult?.isSuccess == true ->
                                            "FTL booking submitted ($ref) • Sent to Live Trips"
                                        leadCloudResult?.isSuccess == true ->
                                            "FTL booking submitted ($ref) • Synced to Cloud Leads"
                                        else -> {
                                            val err = leadCloudResult?.exceptionOrNull()?.message
                                                ?: dispatchResult?.exceptionOrNull()?.message
                                                ?: "Check internet connection"
                                            "Saved locally ($ref) • Cloud sync failed: $err"
                                        }
                                    }
                                    viewModel.showMessage(statusMsg)
                                } else {
                                    cloudRepository?.saveCloudTrip(
                                        bookingRef = ref,
                                        originCity = originCity,
                                        destCity = destCity.name,
                                        vehicleTypeName = vehicle.name,
                                        goodsName = goods.name,
                                        loadType = loadType,
                                        distanceKm = distanceKm,
                                        estimatedFare = liveEstimateFare,
                                        status = "Confirmed"
                                    )
                                    viewModel.clearExtraStops()
                                    viewModel.showMessage("Booking confirmed: $ref")
                                }
                                isSubmitting = false
                                onBooked()
                            }.onFailure {
                                isSubmitting = false
                                errorMsg = it.message
                            }
                        }
                    },
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = TimeboundInk),
                    modifier = Modifier
                        .weight(0.6f)
                        .height(50.dp)
                        .testTag("confirm_booking_btn")
                ) {
                    Text(
                        text = when {
                            isSubmitting -> "Submitting..."
                            isFullTruck -> "Submit FTL Lead"
                            else -> "Confirm Booking"
                        },
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Spacer(modifier = Modifier.height(22.dp))
        }
    }

    if (addStopIsLoading != null) {
        val pickupPt = if (session.originLat != null && session.originLng != null) {
            com.example.data.remote.MapPoint(session.originLat!!, session.originLng!!)
        } else null
        val deliveryPt = if (session.destLat != null && session.destLng != null) {
            com.example.data.remote.MapPoint(session.destLat!!, session.destLng!!)
        } else null
        AddStopMapDialog(
            isLoading = addStopIsLoading!!,
            cities = activeCities,
            pickupPoint = pickupPt,
            deliveryPoint = deliveryPt,
            onDismiss = { addStopIsLoading = null },
            onAdd = { address ->
                viewModel.addExtraStop(isLoading = addStopIsLoading!!, address = address)
                addStopIsLoading = null
            }
        )
    }
}
