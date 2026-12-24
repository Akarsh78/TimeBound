package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.TimeboundBlue
import com.example.ui.theme.TimeboundBlueDeep
import com.example.ui.theme.TimeboundBorder
import com.example.ui.theme.TimeboundGreen
import com.example.ui.theme.TimeboundNavy
import com.example.ui.theme.TimeboundRed
import com.example.ui.theme.TimeboundSkyBanner
import com.example.ui.theme.TimeboundSkyMid
import com.example.ui.theme.TimeboundTextSecondary
import com.example.ui.theme.TimeboundWhite
import kotlin.math.abs

private data class HubPoint(val label: String, val xFrac: Float, val yFrac: Float)

private val INDIA_HUB_POINTS = mapOf(
    "delhi" to HubPoint("Delhi", 0.36f, 0.24f),
    "gautam buddha nagar" to HubPoint("Noida/GB Nagar", 0.39f, 0.27f),
    "noida" to HubPoint("Noida", 0.39f, 0.27f),
    "lucknow" to HubPoint("Lucknow", 0.50f, 0.34f),
    "jaipur" to HubPoint("Jaipur", 0.28f, 0.32f),
    "ahmedabad" to HubPoint("Ahmedabad", 0.20f, 0.45f),
    "kolkata" to HubPoint("Kolkata", 0.72f, 0.48f),
    "mumbai" to HubPoint("Mumbai", 0.22f, 0.60f),
    "pune" to HubPoint("Pune", 0.27f, 0.64f),
    "hyderabad" to HubPoint("Hyderabad", 0.42f, 0.66f),
    "bengaluru" to HubPoint("Bengaluru", 0.37f, 0.79f),
    "chennai" to HubPoint("Chennai", 0.50f, 0.80f)
)

private fun lookupHub(cityName: String, fallback: HubPoint): HubPoint {
    val key = cityName.trim().lowercase()
    return INDIA_HUB_POINTS[key]
        ?: INDIA_HUB_POINTS.entries.firstOrNull { key.contains(it.key) || it.key.contains(key) }?.value
        ?: fallback
}

/**
 * Native Compose India freight corridor preview card with one-tap launch into Google Maps
 * turn-by-turn directions (requires no embedded Maps API key).
 */
@Composable
fun RouteMapCard(
    originCity: String,
    destCity: String,
    distanceKm: Int,
    modifier: Modifier = Modifier,
    originAddress: String = "",
    destAddress: String = ""
) {
    val context = LocalContext.current
    val originHub = remember(originCity) { lookupHub(originCity, HubPoint(originCity, 0.38f, 0.28f)) }
    val destHub = remember(destCity) { lookupHub(destCity, HubPoint(destCity, 0.52f, 0.54f)) }
    val estHours = remember(distanceKm) { ((distanceKm / 48.0).coerceAtLeast(1.0)).toInt() }
    val etaLabel = remember(estHours) {
        if (estHours >= 24) {
            val days = estHours / 24
            val rem = estHours % 24
            if (rem == 0) "${days}d transit" else "${days}d ${rem}h transit"
        } else {
            "~${estHours}h transit"
        }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = TimeboundWhite,
        border = BorderStroke(1.dp, TimeboundBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Route,
                        contentDescription = null,
                        tint = TimeboundBlueDeep,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Freight Corridor Preview",
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = TimeboundNavy,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = TimeboundSkyBanner
                ) {
                    Text(
                        text = "$distanceKm km • $etaLabel",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = TimeboundBlueDeep,
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.SemiBold
                        ),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(152.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFFEFF8FE), TimeboundSkyMid.copy(alpha = 0.45f))
                        )
                    )
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height

                    // Stylized subtle grid lines
                    val gridColor = Color(0xFFBFE2F5).copy(alpha = 0.5f)
                    for (i in 1..4) {
                        val y = h * (i / 5f)
                        drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1.dp.toPx())
                    }
                    for (i in 1..6) {
                        val x = w * (i / 7f)
                        drawLine(gridColor, Offset(x, 0f), Offset(x, h), strokeWidth = 1.dp.toPx())
                    }

                    // Soft India silhouette polygon hint
                    val silhouette = Path().apply {
                        moveTo(w * 0.34f, h * 0.12f)
                        lineTo(w * 0.48f, h * 0.22f)
                        lineTo(w * 0.66f, h * 0.32f)
                        lineTo(w * 0.80f, h * 0.44f)
                        lineTo(w * 0.66f, h * 0.56f)
                        lineTo(w * 0.52f, h * 0.84f)
                        lineTo(w * 0.38f, h * 0.92f)
                        lineTo(w * 0.28f, h * 0.72f)
                        lineTo(w * 0.16f, h * 0.48f)
                        lineTo(w * 0.26f, h * 0.26f)
                        close()
                    }
                    drawPath(silhouette, color = Color(0xFFFDFEFE).copy(alpha = 0.85f))
                    drawPath(
                        silhouette,
                        color = TimeboundBlue.copy(alpha = 0.32f),
                        style = Stroke(width = 1.5.dp.toPx())
                    )

                    // Background network nodes
                    INDIA_HUB_POINTS.values.distinctBy { it.label }.forEach { hub ->
                        drawCircle(
                            color = TimeboundBlue.copy(alpha = 0.35f),
                            radius = 3.dp.toPx(),
                            center = Offset(w * hub.xFrac, h * hub.yFrac)
                        )
                    }

                    // Active route arc
                    val start = Offset(w * originHub.xFrac, h * originHub.yFrac)
                    val end = Offset(w * destHub.xFrac, h * destHub.yFrac)
                    val midX = (start.x + end.x) / 2f
                    val arcLift = (abs(end.x - start.x) * 0.28f + 16.dp.toPx()).coerceAtMost(42.dp.toPx())
                    val control = Offset(midX, minOf(start.y, end.y) - arcLift * 0.45f)

                    val routePath = Path().apply {
                        moveTo(start.x, start.y)
                        quadraticTo(control.x, control.y, end.x, end.y)
                    }
                    drawPath(
                        path = routePath,
                        color = TimeboundBlueDeep,
                        style = Stroke(
                            width = 3.dp.toPx(),
                            cap = StrokeCap.Round,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                        )
                    )

                    // Origin pin (Green)
                    drawCircle(color = TimeboundGreen.copy(alpha = 0.24f), radius = 11.dp.toPx(), center = start)
                    drawCircle(color = TimeboundWhite, radius = 6.dp.toPx(), center = start)
                    drawCircle(color = TimeboundGreen, radius = 4.dp.toPx(), center = start)

                    // Destination pin (Red)
                    drawCircle(color = TimeboundRed.copy(alpha = 0.24f), radius = 11.dp.toPx(), center = end)
                    drawCircle(color = TimeboundWhite, radius = 6.dp.toPx(), center = end)
                    drawCircle(color = TimeboundRed, radius = 4.dp.toPx(), center = end)
                }

                // Bottom-left legend overlay
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = TimeboundWhite.copy(alpha = 0.92f),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                ) {
                    Text(
                        text = "$originCity  →  $destCity",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = TimeboundNavy,
                            fontWeight = FontWeight.Bold
                        ),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Open live highway routing & tolls",
                    style = MaterialTheme.typography.bodySmall.copy(color = TimeboundTextSecondary),
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                OutlinedButton(
                    onClick = {
                        val originQuery = originAddress.ifBlank { "$originCity, India" }
                        val destQuery = destAddress.ifBlank { "$destCity, India" }
                        val originEnc = Uri.encode(originQuery)
                        val destEnc = Uri.encode(destQuery)
                        val mapsUri = Uri.parse("https://www.google.com/maps/dir/?api=1&origin=$originEnc&destination=$destEnc&travelmode=driving")
                        val intent = Intent(Intent.ACTION_VIEW, mapsUri)
                        runCatching { context.startActivity(intent) }
                    },
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, TimeboundBlue),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = TimeboundBlueDeep),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("open_google_maps_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Directions,
                        contentDescription = "Directions in Google Maps",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Directions in Maps",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
            }
        }
    }
}
