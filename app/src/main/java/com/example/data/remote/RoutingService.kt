package com.example.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class MapPoint(val lat: Double, val lng: Double)

enum class RouteProvider(val displayName: String) {
    GOOGLE_ROUTES("Google Routes API"),
    OSRM_OPEN_STREET_MAP("OSRM (OpenStreetMap)")
}

data class CalculatedRoute(
    val distanceMeters: Long,
    val durationSeconds: Long,
    val points: List<MapPoint>,
    val provider: RouteProvider,
    val fallbackNotice: String? = null
) {
    val distanceKm: Double get() = distanceMeters / 1000.0
    val durationMinutes: Int get() = (durationSeconds / 60L).toInt().coerceAtLeast(1)

    fun formattedDistance(): String = String.format("%.1f km", distanceKm)

    fun formattedDuration(): String {
        val totalMin = durationMinutes
        val hours = totalMin / 60
        val mins = totalMin % 60
        return when {
            hours >= 24 -> {
                val days = hours / 24
                val remHours = hours % 24
                if (remHours == 0) "${days}d" else "${days}d ${remHours}h"
            }
            hours > 0 -> if (mins == 0) "${hours}h" else "${hours}h ${mins}m"
            else -> "${mins} min"
        }
    }
}

sealed interface RouteResult {
    data class Success(val route: CalculatedRoute) : RouteResult
    data class Failure(val message: String, val googleError: String? = null) : RouteResult
}

/**
 * Real driving route & distance calculator.
 *
 * Uses Google Routes API v2 when GOOGLE_MAPS_API_KEY is configured and accepted.
 * Automatically falls back to the free OSRM (OpenStreetMap) routing API if the
 * Google key is absent, unbilled, or rejected — and reports exact error reasons honestly.
 * Never fabricates a route or pretends a distance was calculated when APIs fail.
 */
object RoutingService {

    private const val USER_AGENT = "TIMEBOUND-Logistics-Android/1.0"
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(7, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .writeTimeout(7, TimeUnit.SECONDS)
            .build()
    }

    suspend fun calculateRoute(
        origin: MapPoint,
        destination: MapPoint,
        preferGoogle: Boolean = true
    ): RouteResult = withContext(Dispatchers.IO) {
        var googleFailureReason: String? = null

        // 1. Official Google Routes API v2 (requires billing-enabled key or supported demo key)
        if (preferGoogle && PlacesSearchService.isGoogleMapsKeyConfigured) {
            when (val gResult = fetchGoogleRoutesV2(origin, destination)) {
                is RouteResult.Success -> return@withContext gResult
                is RouteResult.Failure -> googleFailureReason = gResult.message
            }
        } else if (!PlacesSearchService.isGoogleMapsKeyConfigured) {
            googleFailureReason = null
        }

        // 2. Real free OSRM driving route fallback (OpenStreetMap road network)
        when (val osmResult = fetchOsrmRoute(origin, destination)) {
            is RouteResult.Success -> {
                val notice = googleFailureReason?.let {
                    "$it Showing live OpenStreetMap (OSRM) route instead."
                }
                RouteResult.Success(osmResult.route.copy(fallbackNotice = notice))
            }
            is RouteResult.Failure -> {
                val msg = if (googleFailureReason != null) {
                    "$googleFailureReason OpenStreetMap routing also failed: ${osmResult.message}"
                } else {
                    "Could not calculate driving route: ${osmResult.message}"
                }
                RouteResult.Failure(msg, googleError = googleFailureReason)
            }
        }
    }

    private fun fetchGoogleRoutesV2(origin: MapPoint, destination: MapPoint): RouteResult {
        val key = PlacesSearchService.googleApiKey
        if (key.isEmpty()) return RouteResult.Failure("Google Maps API key not configured.")
        return runCatching {
            val payload = JSONObject().apply {
                put(
                    "origin",
                    JSONObject().put(
                        "location",
                        JSONObject().put(
                            "latLng",
                            JSONObject().put("latitude", origin.lat).put("longitude", origin.lng)
                        )
                    )
                )
                put(
                    "destination",
                    JSONObject().put(
                        "location",
                        JSONObject().put(
                            "latLng",
                            JSONObject().put("latitude", destination.lat).put("longitude", destination.lng)
                        )
                    )
                )
                put("travelMode", "DRIVE")
                put("routingPreference", "TRAFFIC_AWARE")
                put("units", "METRIC")
            }.toString()

            val req = Request.Builder()
                .url("https://routes.googleapis.com/directions/v2:computeRoutes")
                .header("X-Goog-Api-Key", key)
                .header(
                    "X-Goog-FieldMask",
                    "routes.duration,routes.distanceMeters,routes.polyline.encodedPolyline"
                )
                .post(payload.toRequestBody(jsonMediaType))
                .build()

            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val errText = parseGoogleApiError(body, resp.code)
                    return@runCatching RouteResult.Failure("Google Routes API unavailable ($errText).")
                }
                val root = JSONObject(body)
                val routes = root.optJSONArray("routes")
                val first = routes?.optJSONObject(0)
                    ?: return@runCatching RouteResult.Failure("Google Routes API returned no drivable route.")
                val distanceMeters = first.optLong("distanceMeters", -1L)
                if (distanceMeters <= 0L) {
                    return@runCatching RouteResult.Failure("Google Routes API returned an invalid distance.")
                }
                val durationStr = first.optString("duration", "0s")
                val durationSeconds = durationStr.removeSuffix("s").toDoubleOrNull()?.toLong() ?: 0L
                val encoded = first.optJSONObject("polyline")?.optString("encodedPolyline").orEmpty()
                val points = if (encoded.isNotBlank()) decodePolyline(encoded) else listOf(origin, destination)
                RouteResult.Success(
                    CalculatedRoute(
                        distanceMeters = distanceMeters,
                        durationSeconds = durationSeconds,
                        points = points,
                        provider = RouteProvider.GOOGLE_ROUTES
                    )
                )
            }
        }.getOrElse { e ->
            RouteResult.Failure("Google Routes API request failed (${e.javaClass.simpleName}).")
        }
    }

    private fun fetchOsrmRoute(origin: MapPoint, destination: MapPoint): RouteResult {
        return runCatching {
            val url = "https://router.project-osrm.org/route/v1/driving/" +
                "${origin.lng},${origin.lat};${destination.lng},${destination.lat}" +
                "?overview=full&geometries=geojson"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@runCatching RouteResult.Failure("HTTP ${resp.code} from OSRM server.")
                }
                val root = JSONObject(body)
                if (root.optString("code") != "Ok") {
                    val msg = root.optString("message").ifBlank { root.optString("code") }
                    return@runCatching RouteResult.Failure(msg.ifBlank { "No road route found." })
                }
                val first = root.optJSONArray("routes")?.optJSONObject(0)
                    ?: return@runCatching RouteResult.Failure("No route geometry returned.")
                val distanceMeters = first.optDouble("distance", -1.0).toLong()
                val durationSeconds = first.optDouble("duration", 0.0).toLong()
                if (distanceMeters <= 0L) {
                    return@runCatching RouteResult.Failure("Invalid distance returned by routing server.")
                }
                val coords: JSONArray? = first.optJSONObject("geometry")?.optJSONArray("coordinates")
                val points = mutableListOf<MapPoint>()
                if (coords != null) {
                    for (i in 0 until coords.length()) {
                        val pair = coords.optJSONArray(i) ?: continue
                        val lng = pair.optDouble(0)
                        val lat = pair.optDouble(1)
                        if (!lat.isNaN() && !lng.isNaN()) {
                            points.add(MapPoint(lat, lng))
                        }
                    }
                }
                RouteResult.Success(
                    CalculatedRoute(
                        distanceMeters = distanceMeters,
                        durationSeconds = durationSeconds,
                        points = points,
                        provider = RouteProvider.OSRM_OPEN_STREET_MAP
                    )
                )
            }
        }.getOrElse { e ->
            RouteResult.Failure("Network error (${e.localizedMessage ?: e.javaClass.simpleName}).")
        }
    }

    private fun parseGoogleApiError(body: String, httpCode: Int): String {
        val status = runCatching {
            val err = JSONObject(body).optJSONObject("error")
            val message = err?.optString("message").orEmpty()
            val reason = err?.optString("status").orEmpty()
            when {
                message.contains("billing", ignoreCase = true) -> "billing not enabled for this demo key"
                message.contains("not enabled", ignoreCase = true) -> "Routes API not enabled on key"
                message.contains("API key", ignoreCase = true) -> "API key rejected or restricted"
                reason.isNotBlank() -> reason
                else -> "HTTP $httpCode"
            }
        }.getOrDefault("HTTP $httpCode")
        return status
    }

    /**
     * Decodes Google Encoded Polyline Algorithm format into geographic coordinate points.
     */
    internal fun decodePolyline(encoded: String): List<MapPoint> {
        val poly = mutableListOf<MapPoint>()
        var index = 0
        val len = encoded.length
        var lat = 0
        var lng = 0

        while (index < len) {
            var b: Int
            var shift = 0
            var result = 0
            do {
                if (index >= len) return poly
                b = encoded[index++].code - 63
                result = result or ((b and 0x1f) shl shift)
                shift += 5
            } while (b >= 0x20)
            val dLat = if ((result and 1) != 0) (result shr 1).inv() else (result shr 1)
            lat += dLat

            shift = 0
            result = 0
            do {
                if (index >= len) return poly
                b = encoded[index++].code - 63
                result = result or ((b and 0x1f) shl shift)
                shift += 5
            } while (b >= 0x20)
            val dLng = if ((result and 1) != 0) (result shr 1).inv() else (result shr 1)
            lng += dLng

            poly.add(MapPoint(lat / 1E5, lng / 1E5))
        }
        return poly
    }
}
