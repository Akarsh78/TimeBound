package com.example.data.repository

import android.content.Context
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.timeboundDataStore by preferencesDataStore(name = "timebound_session")

data class SessionState(
    val userId: Long? = null,
    val role: String? = null,
    val loadingAddressLabel: String = "",
    val loadingAddressFull: String = "",
    val originCity: String = "Gautam Buddha Nagar",
    val originState: String = "Uttar Pradesh",
    val originLat: Double? = null,
    val originLng: Double? = null,
    val unloadingAddressLabel: String = "",
    val unloadingAddressFull: String = "",
    val destCity: String = "",
    val destState: String = "",
    val destLat: Double? = null,
    val destLng: Double? = null,
    val routeDistanceKm: Double? = null,
    val routeDurationMinutes: Int? = null,
    val routeProvider: String? = null,
    val extraLoadingStops: List<String> = emptyList(),
    val extraUnloadingStops: List<String> = emptyList()
) {
    val hasLoadingLocation: Boolean
        get() = loadingAddressFull.isNotBlank() && originCity.isNotBlank()

    val hasUnloadingLocation: Boolean
        get() = unloadingAddressFull.isNotBlank() && destCity.isNotBlank()

    val hasValidRoute: Boolean
        get() = hasLoadingLocation && hasUnloadingLocation

    val totalExtraStops: Int
        get() = extraLoadingStops.size + extraUnloadingStops.size
}

class SessionManager(private val context: Context) {
    private object Keys {
        val USER_ID = longPreferencesKey("session_user_id")
        val USER_ROLE = stringPreferencesKey("session_user_role")
        val ORIGIN_LABEL = stringPreferencesKey("origin_label")
        val ORIGIN_FULL = stringPreferencesKey("origin_full")
        val ORIGIN_CITY = stringPreferencesKey("origin_city")
        val ORIGIN_STATE = stringPreferencesKey("origin_state")
        val ORIGIN_LAT = doublePreferencesKey("origin_lat")
        val ORIGIN_LNG = doublePreferencesKey("origin_lng")
        val DEST_LABEL = stringPreferencesKey("dest_label")
        val DEST_FULL = stringPreferencesKey("dest_full")
        val DEST_CITY = stringPreferencesKey("dest_city")
        val DEST_STATE = stringPreferencesKey("dest_state")
        val DEST_LAT = doublePreferencesKey("dest_lat")
        val DEST_LNG = doublePreferencesKey("dest_lng")
        val ROUTE_DISTANCE_KM = doublePreferencesKey("route_distance_km")
        val ROUTE_DURATION_MIN = intPreferencesKey("route_duration_min")
        val ROUTE_PROVIDER = stringPreferencesKey("route_provider")
        val EXTRA_LOADING_STOPS = stringPreferencesKey("extra_loading_stops")
        val EXTRA_UNLOADING_STOPS = stringPreferencesKey("extra_unloading_stops")
    }

    val sessionFlow: Flow<SessionState> = context.timeboundDataStore.data.map { prefs ->
        SessionState(
            userId = prefs[Keys.USER_ID],
            role = prefs[Keys.USER_ROLE],
            loadingAddressLabel = prefs[Keys.ORIGIN_LABEL] ?: "",
            loadingAddressFull = prefs[Keys.ORIGIN_FULL] ?: "",
            originCity = prefs[Keys.ORIGIN_CITY] ?: "Gautam Buddha Nagar",
            originState = prefs[Keys.ORIGIN_STATE] ?: "Uttar Pradesh",
            originLat = prefs[Keys.ORIGIN_LAT],
            originLng = prefs[Keys.ORIGIN_LNG],
            unloadingAddressLabel = prefs[Keys.DEST_LABEL] ?: "",
            unloadingAddressFull = prefs[Keys.DEST_FULL] ?: "",
            destCity = prefs[Keys.DEST_CITY] ?: "",
            destState = prefs[Keys.DEST_STATE] ?: "",
            destLat = prefs[Keys.DEST_LAT],
            destLng = prefs[Keys.DEST_LNG],
            routeDistanceKm = prefs[Keys.ROUTE_DISTANCE_KM],
            routeDurationMinutes = prefs[Keys.ROUTE_DURATION_MIN],
            routeProvider = prefs[Keys.ROUTE_PROVIDER],
            extraLoadingStops = (prefs[Keys.EXTRA_LOADING_STOPS] ?: "")
                .split("\n").map { it.trim() }.filter { it.isNotEmpty() },
            extraUnloadingStops = (prefs[Keys.EXTRA_UNLOADING_STOPS] ?: "")
                .split("\n").map { it.trim() }.filter { it.isNotEmpty() }
        )
    }

    suspend fun saveSession(userId: Long, role: String) {
        context.timeboundDataStore.edit { prefs ->
            prefs[Keys.USER_ID] = userId
            prefs[Keys.USER_ROLE] = role
        }
    }

    suspend fun updateLoadingLocation(
        label: String,
        fullAddress: String,
        cityName: String,
        stateName: String = "",
        lat: Double? = null,
        lng: Double? = null
    ) {
        context.timeboundDataStore.edit { prefs ->
            prefs[Keys.ORIGIN_LABEL] = label.trim()
            prefs[Keys.ORIGIN_FULL] = fullAddress.trim()
            prefs[Keys.ORIGIN_CITY] = cityName.trim()
            if (stateName.isNotBlank()) prefs[Keys.ORIGIN_STATE] = stateName.trim()
            if (lat != null && lng != null) {
                prefs[Keys.ORIGIN_LAT] = lat
                prefs[Keys.ORIGIN_LNG] = lng
            } else {
                prefs.remove(Keys.ORIGIN_LAT)
                prefs.remove(Keys.ORIGIN_LNG)
            }
            prefs.remove(Keys.ROUTE_DISTANCE_KM)
            prefs.remove(Keys.ROUTE_DURATION_MIN)
            prefs.remove(Keys.ROUTE_PROVIDER)
        }
    }

    suspend fun updateUnloadingLocation(
        label: String,
        fullAddress: String,
        cityName: String,
        stateName: String = "",
        lat: Double? = null,
        lng: Double? = null
    ) {
        context.timeboundDataStore.edit { prefs ->
            prefs[Keys.DEST_LABEL] = label.trim()
            prefs[Keys.DEST_FULL] = fullAddress.trim()
            prefs[Keys.DEST_CITY] = cityName.trim()
            if (stateName.isNotBlank()) prefs[Keys.DEST_STATE] = stateName.trim()
            if (lat != null && lng != null) {
                prefs[Keys.DEST_LAT] = lat
                prefs[Keys.DEST_LNG] = lng
            } else {
                prefs.remove(Keys.DEST_LAT)
                prefs.remove(Keys.DEST_LNG)
            }
            prefs.remove(Keys.ROUTE_DISTANCE_KM)
            prefs.remove(Keys.ROUTE_DURATION_MIN)
            prefs.remove(Keys.ROUTE_PROVIDER)
        }
    }

    suspend fun updateRouteMetrics(
        distanceKm: Double?,
        durationMinutes: Int?,
        provider: String?
    ) {
        context.timeboundDataStore.edit { prefs ->
            if (distanceKm != null) prefs[Keys.ROUTE_DISTANCE_KM] = distanceKm
            else prefs.remove(Keys.ROUTE_DISTANCE_KM)
            if (durationMinutes != null) prefs[Keys.ROUTE_DURATION_MIN] = durationMinutes
            else prefs.remove(Keys.ROUTE_DURATION_MIN)
            if (!provider.isNullOrBlank()) prefs[Keys.ROUTE_PROVIDER] = provider
            else prefs.remove(Keys.ROUTE_PROVIDER)
        }
    }

    suspend fun swapLocations() {
        context.timeboundDataStore.edit { prefs ->
            val oldOriginLabel = prefs[Keys.ORIGIN_LABEL] ?: ""
            val oldOriginFull = prefs[Keys.ORIGIN_FULL] ?: ""
            val oldOriginCity = prefs[Keys.ORIGIN_CITY] ?: ""
            val oldOriginState = prefs[Keys.ORIGIN_STATE] ?: ""
            val oldOriginLat = prefs[Keys.ORIGIN_LAT]
            val oldOriginLng = prefs[Keys.ORIGIN_LNG]

            val oldDestLabel = prefs[Keys.DEST_LABEL] ?: ""
            val oldDestFull = prefs[Keys.DEST_FULL] ?: ""
            val oldDestCity = prefs[Keys.DEST_CITY] ?: ""
            val oldDestState = prefs[Keys.DEST_STATE] ?: ""
            val oldDestLat = prefs[Keys.DEST_LAT]
            val oldDestLng = prefs[Keys.DEST_LNG]

            prefs[Keys.ORIGIN_LABEL] = oldDestLabel
            prefs[Keys.ORIGIN_FULL] = oldDestFull
            prefs[Keys.ORIGIN_CITY] = oldDestCity
            prefs[Keys.ORIGIN_STATE] = oldDestState
            if (oldDestLat != null && oldDestLng != null) {
                prefs[Keys.ORIGIN_LAT] = oldDestLat
                prefs[Keys.ORIGIN_LNG] = oldDestLng
            } else {
                prefs.remove(Keys.ORIGIN_LAT)
                prefs.remove(Keys.ORIGIN_LNG)
            }

            prefs[Keys.DEST_LABEL] = oldOriginLabel
            prefs[Keys.DEST_FULL] = oldOriginFull
            prefs[Keys.DEST_CITY] = oldOriginCity
            prefs[Keys.DEST_STATE] = oldOriginState
            if (oldOriginLat != null && oldOriginLng != null) {
                prefs[Keys.DEST_LAT] = oldOriginLat
                prefs[Keys.DEST_LNG] = oldOriginLng
            } else {
                prefs.remove(Keys.DEST_LAT)
                prefs.remove(Keys.DEST_LNG)
            }

            prefs.remove(Keys.ROUTE_DISTANCE_KM)
            prefs.remove(Keys.ROUTE_DURATION_MIN)
            prefs.remove(Keys.ROUTE_PROVIDER)
        }
    }

    suspend fun addExtraStop(isLoading: Boolean, address: String) {
        val clean = address.trim().replace("\n", " ")
        if (clean.isEmpty()) return
        context.timeboundDataStore.edit { prefs ->
            val key = if (isLoading) Keys.EXTRA_LOADING_STOPS else Keys.EXTRA_UNLOADING_STOPS
            val current = (prefs[key] ?: "").split("\n").map { it.trim() }.filter { it.isNotEmpty() }
            if (current.size < 5 && current.none { it.equals(clean, ignoreCase = true) }) {
                prefs[key] = (current + clean).joinToString("\n")
            }
        }
    }

    suspend fun removeExtraStop(isLoading: Boolean, index: Int) {
        context.timeboundDataStore.edit { prefs ->
            val key = if (isLoading) Keys.EXTRA_LOADING_STOPS else Keys.EXTRA_UNLOADING_STOPS
            val current = (prefs[key] ?: "").split("\n").map { it.trim() }.filter { it.isNotEmpty() }
            if (index in current.indices) {
                val updated = current.toMutableList().apply { removeAt(index) }
                if (updated.isEmpty()) prefs.remove(key) else prefs[key] = updated.joinToString("\n")
            }
        }
    }

    suspend fun clearExtraStops() {
        context.timeboundDataStore.edit { prefs ->
            prefs.remove(Keys.EXTRA_LOADING_STOPS)
            prefs.remove(Keys.EXTRA_UNLOADING_STOPS)
        }
    }

    suspend fun clearSession() {
        context.timeboundDataStore.edit { prefs ->
            prefs.remove(Keys.USER_ID)
            prefs.remove(Keys.USER_ROLE)
        }
    }
}
