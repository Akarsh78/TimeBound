package com.example.data.remote

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.net.Uri
import android.os.Build
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

data class RemotePlaceSuggestion(
    val id: String,
    val title: String,
    val subtitle: String,
    val cityName: String,
    val stateName: String,
    val postalCode: String = "",
    val lat: Double? = null,
    val lng: Double? = null,
    val googlePlaceId: String? = null,
    val source: PlaceSource
)

enum class PlaceSource(val badgeLabel: String) {
    GOOGLE_MAPS("Google Maps"),
    OPEN_STREET_MAP("Live Map Search"),
    DEVICE_GEOCODER("Device Geocoder")
}

data class SearchOutcome(
    val source: PlaceSource,
    val results: List<RemotePlaceSuggestion>,
    val fallbackNotice: String? = null,
    val errorMessage: String? = null
)

/**
 * Live address autocomplete & reverse-geocoding client.
 *
 * Uses Google Places API (New) + Google Geocoding API whenever BuildConfig.GOOGLE_MAPS_API_KEY
 * is supplied via the AI Studio Secrets panel (.env). Automatically falls back to live
 * OpenStreetMap Photon/Nominatim APIs (no key required) and device Geocoder so typing any
 * Indian address always returns real-world results immediately.
 */
object PlacesSearchService {

    private const val USER_AGENT = "TIMEBOUND-Logistics-Android/1.0"
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .writeTimeout(6, TimeUnit.SECONDS)
            .build()
    }

    val googleApiKey: String
        get() {
            val raw = runCatching { BuildConfig.GOOGLE_MAPS_API_KEY }.getOrDefault("").trim()
            return if (raw.isBlank() || raw == "MY_GOOGLE_MAPS_API_KEY" || raw.startsWith("YOUR_")) "" else raw
        }

    val isGoogleMapsKeyConfigured: Boolean
        get() = googleApiKey.isNotEmpty()

    fun newSessionToken(): String = UUID.randomUUID().toString()

    suspend fun searchAddresses(
        context: Context,
        query: String,
        sessionToken: String
    ): Pair<PlaceSource, List<RemotePlaceSuggestion>> {
        val outcome = searchAddressesDetailed(context, query, sessionToken)
        return outcome.source to outcome.results
    }

    suspend fun searchAddressesDetailed(
        context: Context,
        query: String,
        sessionToken: String
    ): SearchOutcome = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.length < 2) {
            val defaultSource = if (isGoogleMapsKeyConfigured) PlaceSource.GOOGLE_MAPS else PlaceSource.OPEN_STREET_MAP
            return@withContext SearchOutcome(defaultSource, emptyList())
        }

        var googleNotice: String? = null

        // 1. Google Places API (New) when key is configured
        if (isGoogleMapsKeyConfigured) {
            val (googleResults, googleError) = fetchGooglePlacesAutocomplete(trimmed, sessionToken)
            if (googleResults.isNotEmpty()) {
                return@withContext SearchOutcome(PlaceSource.GOOGLE_MAPS, googleResults)
            }
            if (googleError != null) {
                googleNotice = "Google Places unavailable ($googleError). Showing OpenStreetMap results."
            }
        }

        // 2. Photon by Komoot (fast, zero-key OpenStreetMap typeahead biased to India)
        val photonResults = fetchPhotonAutocomplete(trimmed)
        if (photonResults.isNotEmpty()) {
            return@withContext SearchOutcome(
                source = PlaceSource.OPEN_STREET_MAP,
                results = photonResults,
                fallbackNotice = googleNotice
            )
        }

        // 3. OpenStreetMap Nominatim (zero-key fallback with rich India addressdetails)
        val nominatimResults = fetchNominatimSearch(trimmed)
        if (nominatimResults.isNotEmpty()) {
            return@withContext SearchOutcome(
                source = PlaceSource.OPEN_STREET_MAP,
                results = nominatimResults,
                fallbackNotice = googleNotice
            )
        }

        // 4. Device Geocoder fallback
        if (Geocoder.isPresent()) {
            val geoResults = fetchDeviceGeocoderSearch(context, trimmed)
            if (geoResults.isNotEmpty()) {
                return@withContext SearchOutcome(
                    source = PlaceSource.DEVICE_GEOCODER,
                    results = geoResults,
                    fallbackNotice = googleNotice
                )
            }
        }

        val defaultSource = if (isGoogleMapsKeyConfigured) PlaceSource.GOOGLE_MAPS else PlaceSource.OPEN_STREET_MAP
        SearchOutcome(
            source = defaultSource,
            results = emptyList(),
            fallbackNotice = googleNotice,
            errorMessage = "No live map matches found. Check your internet connection or try a nearby city/PIN."
        )
    }

    /**
     * Resolves exact formatted address, city, state, postal code, and coordinates for a Google Place ID.
     */
    suspend fun fetchGooglePlaceDetails(
        placeId: String,
        sessionToken: String
    ): RemotePlaceSuggestion? = withContext(Dispatchers.IO) {
        val key = googleApiKey
        if (key.isEmpty() || placeId.isBlank()) return@withContext null
        runCatching {
            val url = "https://places.googleapis.com/v1/places/${Uri.encode(placeId)}" +
                "?sessionToken=${Uri.encode(sessionToken)}"
            val req = Request.Builder()
                .url(url)
                .header("X-Goog-Api-Key", key)
                .header(
                    "X-Goog-FieldMask",
                    "id,displayName,formattedAddress,location,addressComponents"
                )
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return@runCatching null
                val obj = JSONObject(body)
                val displayName = obj.optJSONObject("displayName")?.optString("text").orEmpty()
                val formatted = obj.optString("formattedAddress").orEmpty()
                val location = obj.optJSONObject("location")
                val lat = location?.optDouble("latitude")?.takeUnless { it.isNaN() }
                val lng = location?.optDouble("longitude")?.takeUnless { it.isNaN() }

                var city = ""
                var state = ""
                var pin = ""
                val components = obj.optJSONArray("addressComponents")
                if (components != null) {
                    for (i in 0 until components.length()) {
                        val comp = components.optJSONObject(i) ?: continue
                        val types = comp.optJSONArray("types") ?: continue
                        val longText = comp.optString("longText")
                        for (t in 0 until types.length()) {
                            when (types.optString(t)) {
                                "locality" -> if (city.isBlank()) city = longText
                                "administrative_area_level_3", "administrative_area_level_2" ->
                                    if (city.isBlank()) city = longText
                                "administrative_area_level_1" -> if (state.isBlank()) state = longText
                                "postal_code" -> if (pin.isBlank()) pin = longText
                            }
                        }
                    }
                }
                val title = buildTitleWithPin(displayName.ifBlank { city.ifBlank { formatted } }, pin)
                RemotePlaceSuggestion(
                    id = "gplace_$placeId",
                    title = title,
                    subtitle = formatted.ifBlank { title },
                    cityName = city.ifBlank { displayName },
                    stateName = state.ifBlank { "India" },
                    postalCode = pin,
                    lat = lat,
                    lng = lng,
                    googlePlaceId = placeId,
                    source = PlaceSource.GOOGLE_MAPS
                )
            }
        }.getOrNull()
    }

    suspend fun reverseGeocode(
        context: Context,
        lat: Double,
        lng: Double
    ): RemotePlaceSuggestion? = withContext(Dispatchers.IO) {
        // 1. Google Geocoding API when configured
        if (isGoogleMapsKeyConfigured) {
            fetchGoogleReverseGeocode(lat, lng)?.let { return@withContext it }
        }
        // 2. OpenStreetMap Nominatim Reverse (zero-key live fallback)
        fetchNominatimReverse(lat, lng)?.let { return@withContext it }
        // 3. Device Geocoder fallback
        if (Geocoder.isPresent()) {
            fetchDeviceReverseGeocode(context, lat, lng)?.let { return@withContext it }
        }
        null
    }

    private fun fetchGooglePlacesAutocomplete(
        query: String,
        sessionToken: String
    ): Pair<List<RemotePlaceSuggestion>, String?> {
        val key = googleApiKey
        if (key.isEmpty()) return emptyList<RemotePlaceSuggestion>() to null
        return runCatching {
            val payload = JSONObject().apply {
                put("input", query)
                put("sessionToken", sessionToken)
                put("includedRegionCodes", JSONArray().put("in"))
                put("languageCode", "en")
            }.toString()

            val req = Request.Builder()
                .url("https://places.googleapis.com/v1/places:autocomplete")
                .header("X-Goog-Api-Key", key)
                .header(
                    "X-Goog-FieldMask",
                    "suggestions.placePrediction.placeId," +
                        "suggestions.placePrediction.text," +
                        "suggestions.placePrediction.structuredFormat"
                )
                .post(payload.toRequestBody(jsonMediaType))
                .build()

            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val reason = runCatching {
                        val msg = JSONObject(body).optJSONObject("error")?.optString("message").orEmpty()
                        when {
                            msg.contains("billing", ignoreCase = true) -> "billing required"
                            msg.contains("not enabled", ignoreCase = true) -> "Places API not enabled"
                            msg.contains("API key", ignoreCase = true) -> "API key rejected or restricted"
                            else -> "HTTP ${resp.code}"
                        }
                    }.getOrDefault("HTTP ${resp.code}")
                    return@runCatching emptyList<RemotePlaceSuggestion>() to reason
                }
                val root = JSONObject(body)
                val suggestions = root.optJSONArray("suggestions")
                    ?: return@runCatching emptyList<RemotePlaceSuggestion>() to null
                val list = mutableListOf<RemotePlaceSuggestion>()
                for (i in 0 until suggestions.length()) {
                    val pred = suggestions.optJSONObject(i)?.optJSONObject("placePrediction") ?: continue
                    val placeId = pred.optString("placeId")
                    if (placeId.isBlank()) continue
                    val fullText = pred.optJSONObject("text")?.optString("text").orEmpty()
                    val structured = pred.optJSONObject("structuredFormat")
                    val mainText = structured?.optJSONObject("mainText")?.optString("text").orEmpty()
                        .ifBlank { fullText.substringBefore(",").trim() }
                    val secondaryText = structured?.optJSONObject("secondaryText")?.optString("text").orEmpty()
                    val subtitle = fullText.ifBlank {
                        listOf(mainText, secondaryText).filter { it.isNotBlank() }.joinToString(", ")
                    }
                    val parsedCity = secondaryText.split(",")
                        .map { it.trim() }
                        .firstOrNull { it.isNotBlank() && !it.equals("India", ignoreCase = true) }
                        ?: mainText
                    val parsedState = secondaryText.split(",")
                        .map { it.trim() }
                        .filter { it.isNotBlank() && !it.equals("India", ignoreCase = true) }
                        .lastOrNull()
                        ?: "India"
                    list.add(
                        RemotePlaceSuggestion(
                            id = "gp_$placeId",
                            title = mainText,
                            subtitle = subtitle,
                            cityName = parsedCity,
                            stateName = parsedState,
                            googlePlaceId = placeId,
                            source = PlaceSource.GOOGLE_MAPS
                        )
                    )
                }
                list to null
            }
        }.getOrElse { e ->
            emptyList<RemotePlaceSuggestion>() to (e.javaClass.simpleName)
        }
    }

    private fun fetchGoogleReverseGeocode(lat: Double, lng: Double): RemotePlaceSuggestion? {
        val key = googleApiKey
        if (key.isEmpty()) return null
        return runCatching {
            val url = "https://maps.googleapis.com/maps/api/geocode/json" +
                "?latlng=$lat,$lng&language=en&key=${Uri.encode(key)}"
            val req = Request.Builder().url(url).get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val root = JSONObject(resp.body?.string().orEmpty())
                val results = root.optJSONArray("results") ?: return@runCatching null
                val first = results.optJSONObject(0) ?: return@runCatching null
                val formatted = first.optString("formatted_address")
                var city = ""
                var state = ""
                var pin = ""
                var area = ""
                val comps = first.optJSONArray("address_components")
                if (comps != null) {
                    for (i in 0 until comps.length()) {
                        val c = comps.optJSONObject(i) ?: continue
                        val types = c.optJSONArray("types") ?: continue
                        val longName = c.optString("long_name")
                        for (t in 0 until types.length()) {
                            when (types.optString(t)) {
                                "sublocality_level_1", "sublocality", "neighborhood" ->
                                    if (area.isBlank()) area = longName
                                "locality" -> if (city.isBlank()) city = longName
                                "administrative_area_level_2" -> if (city.isBlank()) city = longName
                                "administrative_area_level_1" -> if (state.isBlank()) state = longName
                                "postal_code" -> if (pin.isBlank()) pin = longName
                            }
                        }
                    }
                }
                val title = buildTitleWithPin(area.ifBlank { city.ifBlank { "Current Location" } }, pin)
                RemotePlaceSuggestion(
                    id = "gps_google",
                    title = title,
                    subtitle = formatted.ifBlank { title },
                    cityName = city.ifBlank { area },
                    stateName = state.ifBlank { "India" },
                    postalCode = pin,
                    lat = lat,
                    lng = lng,
                    source = PlaceSource.GOOGLE_MAPS
                )
            }
        }.getOrNull()
    }

    private fun fetchPhotonAutocomplete(query: String): List<RemotePlaceSuggestion> {
        return runCatching {
            val encoded = Uri.encode(query)
            // Bias slightly toward central India so Indian addresses rank first
            val url = "https://photon.komoot.io/api/?q=$encoded&limit=8&lang=en&lat=22.5937&lon=78.9629"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching emptyList()
                val root = JSONObject(resp.body?.string().orEmpty())
                val features = root.optJSONArray("features") ?: return@runCatching emptyList()
                val results = mutableListOf<RemotePlaceSuggestion>()
                for (i in 0 until features.length()) {
                    val feat = features.optJSONObject(i) ?: continue
                    val props = feat.optJSONObject("properties") ?: continue
                    val country = props.optString("countrycode")
                    if (country.isNotBlank() && !country.equals("IN", ignoreCase = true)) continue

                    val name = props.optString("name").orEmpty()
                    val street = props.optString("street").orEmpty()
                    val district = props.optString("district").orEmpty()
                    val locality = props.optString("locality").orEmpty()
                    val city = props.optString("city").orEmpty()
                        .ifBlank { props.optString("county").orEmpty() }
                    val state = props.optString("state").orEmpty()
                    val pin = props.optString("postcode").orEmpty()
                    val countryName = props.optString("country").orEmpty().ifBlank { "India" }

                    val coords = feat.optJSONObject("geometry")?.optJSONArray("coordinates")
                    val lng = coords?.optDouble(0)?.takeUnless { it.isNaN() }
                    val lat = coords?.optDouble(1)?.takeUnless { it.isNaN() }

                    val baseTitle = name.ifBlank { street.ifBlank { locality.ifBlank { city.ifBlank { "Location" } } } }
                    val title = buildTitleWithPin(baseTitle, pin)
                    val subtitle = listOf(street, district, locality, city, state, pin, countryName)
                        .filter { it.isNotBlank() }
                        .distinctBy { it.lowercase() }
                        .joinToString(", ")
                        .ifBlank { title }

                    results.add(
                        RemotePlaceSuggestion(
                            id = "photon_${i}_${props.optLong("osm_id", i.toLong())}",
                            title = title,
                            subtitle = subtitle,
                            cityName = city.ifBlank { district.ifBlank { baseTitle } },
                            stateName = state.ifBlank { "India" },
                            postalCode = pin,
                            lat = lat,
                            lng = lng,
                            source = PlaceSource.OPEN_STREET_MAP
                        )
                    )
                }
                results
            }
        }.getOrDefault(emptyList())
    }

    private fun fetchNominatimSearch(query: String): List<RemotePlaceSuggestion> {
        return runCatching {
            val encoded = Uri.encode(query)
            val url = "https://nominatim.openstreetmap.org/search" +
                "?format=jsonv2&addressdetails=1&countrycodes=in&limit=8&q=$encoded"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching emptyList()
                val arr = JSONArray(resp.body?.string().orEmpty())
                val results = mutableListOf<RemotePlaceSuggestion>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    results.add(parseNominatimObject(obj, "nom_$i"))
                }
                results
            }
        }.getOrDefault(emptyList())
    }

    private fun fetchNominatimReverse(lat: Double, lng: Double): RemotePlaceSuggestion? {
        return runCatching {
            val url = "https://nominatim.openstreetmap.org/reverse" +
                "?format=jsonv2&addressdetails=1&lat=$lat&lon=$lng"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val obj = JSONObject(resp.body?.string().orEmpty())
                if (obj.has("error")) return@runCatching null
                parseNominatimObject(obj, "gps_nom")
            }
        }.getOrNull()
    }

    private fun parseNominatimObject(obj: JSONObject, fallbackId: String): RemotePlaceSuggestion {
        val display = obj.optString("display_name")
        val name = obj.optString("name")
        val addr = obj.optJSONObject("address")
        val city = addr?.optString("city").orEmpty()
            .ifBlank { addr?.optString("town").orEmpty() }
            .ifBlank { addr?.optString("village").orEmpty() }
            .ifBlank { addr?.optString("state_district").orEmpty() }
            .ifBlank { addr?.optString("county").orEmpty() }
        val area = addr?.optString("suburb").orEmpty()
            .ifBlank { addr?.optString("neighbourhood").orEmpty() }
            .ifBlank { addr?.optString("road").orEmpty() }
        val state = addr?.optString("state").orEmpty().ifBlank { "India" }
        val pin = addr?.optString("postcode").orEmpty()
        val lat = obj.optString("lat").toDoubleOrNull()
        val lng = obj.optString("lon").toDoubleOrNull()

        val baseTitle = name.ifBlank { area.ifBlank { city.ifBlank { display.substringBefore(",").trim() } } }
        val title = buildTitleWithPin(baseTitle.ifBlank { "Selected Location" }, pin)
        return RemotePlaceSuggestion(
            id = "${fallbackId}_${obj.optLong("place_id", 0L)}",
            title = title,
            subtitle = display.ifBlank { title },
            cityName = city.ifBlank { baseTitle },
            stateName = state,
            postalCode = pin,
            lat = lat,
            lng = lng,
            source = PlaceSource.OPEN_STREET_MAP
        )
    }

    @Suppress("DEPRECATION")
    private suspend fun fetchDeviceGeocoderSearch(
        context: Context,
        query: String
    ): List<RemotePlaceSuggestion> {
        val geocoder = Geocoder(context, Locale("en", "IN"))
        val scopedQuery = if (query.contains("india", ignoreCase = true)) query else "$query, India"
        val addresses = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            suspendCancellableCoroutine<List<Address>> { cont ->
                try {
                    geocoder.getFromLocationName(
                        scopedQuery,
                        6,
                        object : Geocoder.GeocodeListener {
                            override fun onGeocode(result: MutableList<Address>) {
                                if (cont.isActive) cont.resume(result)
                            }

                            override fun onError(errorMessage: String?) {
                                if (cont.isActive) cont.resume(emptyList())
                            }
                        }
                    )
                } catch (_: Exception) {
                    if (cont.isActive) cont.resume(emptyList())
                }
            }
        } else {
            try {
                geocoder.getFromLocationName(scopedQuery, 6) ?: emptyList()
            } catch (_: Exception) {
                emptyList()
            }
        }
        return addresses.mapIndexed { i, addr -> addr.toRemoteSuggestion("geo_$i") }
    }

    @Suppress("DEPRECATION")
    private suspend fun fetchDeviceReverseGeocode(
        context: Context,
        lat: Double,
        lng: Double
    ): RemotePlaceSuggestion? {
        val geocoder = Geocoder(context, Locale("en", "IN"))
        val addresses = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            suspendCancellableCoroutine<List<Address>> { cont ->
                try {
                    geocoder.getFromLocation(
                        lat,
                        lng,
                        1,
                        object : Geocoder.GeocodeListener {
                            override fun onGeocode(result: MutableList<Address>) {
                                if (cont.isActive) cont.resume(result)
                            }

                            override fun onError(errorMessage: String?) {
                                if (cont.isActive) cont.resume(emptyList())
                            }
                        }
                    )
                } catch (_: Exception) {
                    if (cont.isActive) cont.resume(emptyList())
                }
            }
        } else {
            try {
                geocoder.getFromLocation(lat, lng, 1) ?: emptyList()
            } catch (_: Exception) {
                emptyList()
            }
        }
        return addresses.firstOrNull()?.toRemoteSuggestion("gps_geo")
    }

    private fun Address.toRemoteSuggestion(id: String): RemotePlaceSuggestion {
        val pin = postalCode.orEmpty()
        val baseTitle = featureName?.takeIf { it.isNotBlank() && it != pin }
            ?: subLocality?.takeIf { it.isNotBlank() }
            ?: locality?.takeIf { it.isNotBlank() }
            ?: subAdminArea?.takeIf { it.isNotBlank() }
            ?: adminArea
            ?: "Selected Location"
        val line = (0..maxAddressLineIndex)
            .mapNotNull { getAddressLine(it)?.takeIf(String::isNotBlank) }
            .joinToString(", ")
        return RemotePlaceSuggestion(
            id = id,
            title = buildTitleWithPin(baseTitle, pin),
            subtitle = line.ifBlank { baseTitle },
            cityName = locality ?: subAdminArea ?: adminArea ?: baseTitle,
            stateName = adminArea ?: "India",
            postalCode = pin,
            lat = if (hasLatitude()) latitude else null,
            lng = if (hasLongitude()) longitude else null,
            source = PlaceSource.DEVICE_GEOCODER
        )
    }

    private fun buildTitleWithPin(base: String, pin: String): String {
        val clean = base.trim()
        return if (pin.isNotBlank() && !clean.contains(pin)) "$clean • $pin" else clean
    }
}
