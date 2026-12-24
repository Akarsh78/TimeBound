package com.example

import com.example.data.remote.CalculatedRoute
import com.example.data.remote.MapPoint
import com.example.data.remote.RouteProvider
import com.example.data.remote.RoutingService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RoutingServiceTest {

    @Test
    fun decodePolyline_decodesStandardGoogleSample() {
        val points = RoutingService.decodePolyline("_p~iF~ps|U_ulLnnqC_mqNvxq`@")
        assertEquals(3, points.size)
        assertEquals(38.5, points[0].lat, 1e-4)
        assertEquals(-120.2, points[0].lng, 1e-4)
        assertEquals(40.7, points[1].lat, 1e-4)
        assertEquals(-120.95, points[1].lng, 1e-4)
        assertEquals(43.252, points[2].lat, 1e-4)
        assertEquals(-126.453, points[2].lng, 1e-4)
    }

    @Test
    fun decodePolyline_handlesEmptyAndTruncatedInputGracefully() {
        assertTrue(RoutingService.decodePolyline("").isEmpty())
        val truncated = RoutingService.decodePolyline("_p~iF")
        assertTrue(truncated.isEmpty())
    }

    @Test
    fun calculatedRoute_formatsDistanceAndDuration() {
        val shortRoute = CalculatedRoute(
            distanceMeters = 12_450L,
            durationSeconds = 2_700L,
            points = listOf(MapPoint(26.85, 80.95), MapPoint(26.90, 81.00)),
            provider = RouteProvider.OSRM_OPEN_STREET_MAP
        )
        assertEquals("12.5 km", shortRoute.formattedDistance())
        assertEquals("45 min", shortRoute.formattedDuration())

        val intercityRoute = CalculatedRoute(
            distanceMeters = 532_100L,
            durationSeconds = 27_000L,
            points = listOf(MapPoint(26.85, 80.95), MapPoint(28.61, 77.21)),
            provider = RouteProvider.GOOGLE_ROUTES
        )
        assertEquals("532.1 km", intercityRoute.formattedDistance())
        assertEquals("7h 30m", intercityRoute.formattedDuration())

        val longHaulRoute = CalculatedRoute(
            distanceMeters = 1_415_000L,
            durationSeconds = 97_200L,
            points = listOf(MapPoint(28.61, 77.21), MapPoint(19.07, 72.88)),
            provider = RouteProvider.OSRM_OPEN_STREET_MAP
        )
        assertEquals("1415.0 km", longHaulRoute.formattedDistance())
        assertEquals("1d 3h", longHaulRoute.formattedDuration())
    }
}
