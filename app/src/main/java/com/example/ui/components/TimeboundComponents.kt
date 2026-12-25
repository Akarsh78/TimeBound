package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.ApplicationStatus
import com.example.data.model.FtlLeadStatus
import com.example.data.model.RateStatus
import com.example.data.model.VehicleTypeEntity
import com.example.ui.theme.TimeboundAmber
import com.example.ui.theme.TimeboundAmberBg
import com.example.ui.theme.TimeboundBlue
import com.example.ui.theme.TimeboundBorder
import com.example.ui.theme.TimeboundDashedLine
import com.example.ui.theme.TimeboundGreen
import com.example.ui.theme.TimeboundGreenBg
import com.example.ui.theme.TimeboundIndigo
import com.example.ui.theme.TimeboundIndigoBg
import com.example.ui.theme.TimeboundRed
import com.example.ui.theme.TimeboundRedBg
import com.example.ui.theme.TimeboundTextMuted
import com.example.ui.theme.TimeboundTextPrimary
import com.example.ui.theme.TimeboundTextSecondary
import com.example.ui.theme.TimeboundTruckBg
import com.example.ui.theme.TimeboundWhite
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatInr(amount: Double): String {
    val format = NumberFormat.getIntegerInstance(Locale("en", "IN"))
    return "₹${format.format(amount.toLong())}"
}

fun formatFareRange(minAmount: Double, maxAmount: Double): String {
    return if (maxAmount > minAmount) {
        "${formatInr(minAmount)} – ${formatInr(maxAmount)}"
    } else {
        formatInr(minAmount)
    }
}

fun computeEstimateRange(estimatedFare: Double): Pair<Double, Double> {
    val minFare = ((Math.round((estimatedFare * 0.95) / 100.0) * 100)).toDouble().coerceAtLeast(100.0)
    val maxFare = ((Math.round((estimatedFare * 1.12) / 100.0) * 100)).toDouble().coerceAtLeast(minFare + 200.0)
    return minFare to maxFare
}

fun formatTimestamp(millis: Long): String {
    val sdf = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
    return sdf.format(Date(millis))
}

@Composable
fun TimeboundLogo(
    modifier: Modifier = Modifier,
    height: Dp = 42.dp
) {
    Image(
        painter = painterResource(id = R.drawable.logo_timebound),
        contentDescription = "TIME BOUND logo",
        contentScale = ContentScale.Fit,
        modifier = modifier.height(height)
    )
}

@Composable
fun TruckThumbnail(
    imageKey: String,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    val resId = when (imageKey) {
        "container" -> R.drawable.img_truck_container
        "heavy" -> R.drawable.img_truck_heavy
        else -> R.drawable.img_truck_ace
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(TimeboundTruckBg),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = resId),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
fun DirectionBadge(
    isLoading: Boolean,
    size: Dp = 20.dp
) {
    val bgColor = if (isLoading) TimeboundGreen else TimeboundRed
    val icon = if (isLoading) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(5.dp))
            .background(bgColor),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = if (isLoading) "Loading point" else "Destination",
            tint = Color.White,
            modifier = Modifier.size(size * 0.7f)
        )
    }
}

@Composable
fun RouteConnectorLine(modifier: Modifier = Modifier) {
    Canvas(
        modifier = modifier
            .height(14.dp)
    ) {
        val centerY = size.height / 2f
        val dotRadius = 3.5.dp.toPx()
        val squareSize = 6.dp.toPx()

        drawCircle(
            color = TimeboundGreen,
            radius = dotRadius,
            center = Offset(dotRadius + 2f, centerY)
        )

        drawLine(
            color = TimeboundDashedLine,
            start = Offset(dotRadius * 2 + 8.dp.toPx(), centerY),
            end = Offset(size.width - squareSize - 8.dp.toPx(), centerY),
            strokeWidth = 1.6.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
        )

        drawRect(
            color = TimeboundRed,
            topLeft = Offset(size.width - squareSize - 2f, centerY - squareSize / 2f),
            size = androidx.compose.ui.geometry.Size(squareSize, squareSize)
        )
    }
}

@Composable
fun RoutePriceCard(
    originCity: String,
    originState: String,
    destCity: String,
    destState: String,
    vehicle: VehicleTypeEntity,
    estimatedFare: Double,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showRateQuotePending: Boolean = false
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = TimeboundWhite,
        border = BorderStroke(1.dp, TimeboundBorder),
        shadowElevation = 0.5.dp
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1.1f)) {
                    Text(
                        text = originCity,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            color = TimeboundTextPrimary
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = originState,
                        style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextMuted),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                RouteConnectorLine(
                    modifier = Modifier
                        .weight(1.1f)
                        .padding(horizontal = 8.dp)
                )

                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = destCity,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            color = TimeboundTextPrimary
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = destState,
                        style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextMuted),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(thickness = 1.dp, color = TimeboundBorder.copy(alpha = 0.7f))
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TruckThumbnail(
                    imageKey = vehicle.imageKey,
                    contentDescription = vehicle.name,
                    modifier = Modifier
                        .width(74.dp)
                        .height(52.dp)
                )

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = vehicle.name,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            color = TimeboundTextPrimary
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "upto ${vehicle.weightCapacityTons} ton",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = TimeboundTextSecondary
                        )
                    )
                }

                if (showRateQuotePending) {
                    Column(horizontalAlignment = Alignment.End) {
                        if (estimatedFare > 0.0) {
                            val (rangeMin, rangeMax) = computeEstimateRange(estimatedFare)
                            Text(
                                text = "Est. range",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = TimeboundTextSecondary,
                                    fontStyle = FontStyle.Italic
                                )
                            )
                            Text(
                                text = formatFareRange(rangeMin, rangeMax),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    color = TimeboundTextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                ),
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = TimeboundAmberBg
                            ) {
                                Text(
                                    text = "Supply finalises",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = TimeboundAmber,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp
                                    ),
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = TimeboundAmberBg
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    horizontalAlignment = Alignment.End
                                ) {
                                    Text(
                                        text = "Rate Pending",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = TimeboundAmber,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                    Text(
                                        text = "Supply finalises",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = TimeboundTextSecondary,
                                            fontSize = 10.sp
                                        )
                                    )
                                }
                            }
                        }
                    }
                } else {
                    val (rangeMin, rangeMax) = computeEstimateRange(estimatedFare)
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Est. budget",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = TimeboundTextSecondary,
                                fontStyle = FontStyle.Italic
                            )
                        )
                        Text(
                            text = formatFareRange(rangeMin, rangeMax),
                            style = MaterialTheme.typography.titleSmall.copy(
                                color = TimeboundTextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            ),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun StatusBadge(
    status: String,
    modifier: Modifier = Modifier
) {
    val (bg, fg) = when (status) {
        ApplicationStatus.APPROVED -> TimeboundGreenBg to TimeboundGreen
        ApplicationStatus.PENDING -> TimeboundAmberBg to TimeboundAmber
        ApplicationStatus.UNDER_REVIEW -> TimeboundIndigoBg to TimeboundIndigo
        ApplicationStatus.RESUBMISSION_REQUIRED -> TimeboundAmberBg to Color(0xFFD97706)
        ApplicationStatus.REJECTED,
        ApplicationStatus.SUSPENDED -> TimeboundRedBg to TimeboundRed
        ApplicationStatus.DEACTIVATED -> Color(0xFFECEFF3) to TimeboundTextSecondary
        else -> Color(0xFFE7F6FE) to TimeboundBlue
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = bg
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(fg)
            )
            Text(
                text = ApplicationStatus.label(status),
                style = MaterialTheme.typography.labelSmall.copy(
                    color = fg,
                    fontWeight = FontWeight.SemiBold
                )
            )
        }
    }
}

@Composable
fun RateStatusBadge(
    status: String,
    modifier: Modifier = Modifier
) {
    val (bg, fg) = when (status) {
        RateStatus.RATE_PENDING -> TimeboundAmberBg to TimeboundAmber
        RateStatus.RATE_ENTERED -> Color(0xFFE7F6FE) to TimeboundBlue
        RateStatus.PENDING_APPROVAL -> TimeboundIndigoBg to TimeboundIndigo
        RateStatus.RATE_APPROVED -> TimeboundGreenBg to TimeboundGreen
        RateStatus.RATE_REJECTED -> TimeboundRedBg to TimeboundRed
        RateStatus.RATE_REVISED -> TimeboundAmberBg to Color(0xFFB45309)
        RateStatus.RATE_SHARED -> Color(0xFFE0F2FE) to Color(0xFF0369A1)
        else -> Color(0xFFECEFF3) to TimeboundTextSecondary
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = bg
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(fg)
            )
            Text(
                text = RateStatus.label(status),
                style = MaterialTheme.typography.labelSmall.copy(
                    color = fg,
                    fontWeight = FontWeight.SemiBold
                ),
                maxLines = 1
            )
        }
    }
}

@Composable
fun FtlLeadStatusBadge(
    status: String,
    modifier: Modifier = Modifier
) {
    val (bg, fg) = when (status) {
        FtlLeadStatus.ORDER_CONFIRMED,
        FtlLeadStatus.DELIVERED,
        FtlLeadStatus.POD_SUBMITTED,
        FtlLeadStatus.ORDER_COMPLETED,
        FtlLeadStatus.RATE_FINALISED -> TimeboundGreenBg to TimeboundGreen
        FtlLeadStatus.TRUCK_ASSIGNED,
        FtlLeadStatus.PICKUP,
        FtlLeadStatus.IN_TRANSIT,
        FtlLeadStatus.RATE_SHARED -> Color(0xFFE0F2FE) to Color(0xFF0369A1)
        FtlLeadStatus.PENDING_APPROVAL -> TimeboundIndigoBg to TimeboundIndigo
        FtlLeadStatus.NEGOTIATION,
        FtlLeadStatus.SUPPLY_REVIEW,
        FtlLeadStatus.NEW_LEAD,
        FtlLeadStatus.RATE_PENDING -> TimeboundAmberBg to TimeboundAmber
        FtlLeadStatus.CANCELLED -> TimeboundRedBg to TimeboundRed
        else -> Color(0xFFECEFF3) to TimeboundTextSecondary
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = bg
    ) {
        Text(
            text = FtlLeadStatus.label(status),
            style = MaterialTheme.typography.labelSmall.copy(
                color = fg,
                fontWeight = FontWeight.Bold
            ),
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

