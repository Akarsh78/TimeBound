package com.example.ui.components

import android.annotation.SuppressLint
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.remote.MapPoint
import org.json.JSONArray
import org.json.JSONObject

enum class MapEngine {
    GOOGLE_MAPS,
    OPEN_STREET_MAP
}

/**
 * Interactive dual-engine map supporting:
 * - Official Google Maps JavaScript API when GOOGLE_MAPS_API_KEY is supplied and accepted.
 * - Automatic OpenStreetMap + Leaflet fallback whenever the key is absent, restricted, or fails billing checks.
 *
 * Exposes tap-to-pick coordinates, Pickup (P) / Delivery (D) / User GPS markers,
 * real driving route polylines, and camera fit-bounds control.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun InteractiveMapView(
    engine: MapEngine,
    googleApiKey: String,
    pickup: MapPoint?,
    delivery: MapPoint?,
    userLocation: MapPoint?,
    routePoints: List<MapPoint>,
    isInteractive: Boolean,
    fitTrigger: Int,
    onMapTap: (Double, Double) -> Unit,
    onGoogleMapsReady: () -> Unit,
    onGoogleMapsError: (String) -> Unit,
    modifier: Modifier = Modifier,
    extraStop: MapPoint? = null,
    extraStopLabel: String = "+S",
    extraStopIsLoading: Boolean = true
) {
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var pageReady by remember { mutableStateOf(false) }

    val latestPickup by rememberUpdatedState(pickup)
    val latestDelivery by rememberUpdatedState(delivery)
    val latestUserLocation by rememberUpdatedState(userLocation)
    val latestRoutePoints by rememberUpdatedState(routePoints)
    val latestExtraStop by rememberUpdatedState(extraStop)
    val latestExtraStopLabel by rememberUpdatedState(extraStopLabel)
    val latestExtraStopIsLoading by rememberUpdatedState(extraStopIsLoading)
    val latestOnMapTap by rememberUpdatedState(onMapTap)
    val latestOnGoogleReady by rememberUpdatedState(onGoogleMapsReady)
    val latestOnGoogleError by rememberUpdatedState(onGoogleMapsError)

    val useGoogle = engine == MapEngine.GOOGLE_MAPS && googleApiKey.isNotBlank()
    val desiredTag = "${if (useGoogle) "G" else "O"}_${isInteractive}_${googleApiKey.hashCode()}"
    val htmlContent = remember(useGoogle, googleApiKey, isInteractive) {
        if (useGoogle) buildGoogleMapsHtml(googleApiKey, isInteractive)
        else buildOpenStreetMapHtml(isInteractive)
    }

    LaunchedEffect(pageReady, pickup, delivery, userLocation, routePoints, extraStop, extraStopLabel, extraStopIsLoading) {
        val wv = webViewRef ?: return@LaunchedEffect
        if (pageReady) {
            pushMapStateToWebView(
                webView = wv,
                pickup = pickup,
                delivery = delivery,
                userLocation = userLocation,
                routePoints = routePoints,
                extraStop = extraStop,
                extraStopLabel = extraStopLabel,
                extraStopIsLoading = extraStopIsLoading,
                forceFit = true
            )
        }
    }

    LaunchedEffect(fitTrigger) {
        val wv = webViewRef ?: return@LaunchedEffect
        if (pageReady && fitTrigger > 0) {
            wv.evaluateJavascript("if (window.fitMapBounds) window.fitMapBounds();", null)
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.cacheMode = WebSettings.LOAD_DEFAULT
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                webChromeClient = WebChromeClient()
                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        val isGooglePage = (view?.tag as? String)?.startsWith("G_") == true
                        if (view != null && !isGooglePage) {
                            pageReady = true
                            pushMapStateToWebView(
                                webView = view,
                                pickup = latestPickup,
                                delivery = latestDelivery,
                                userLocation = latestUserLocation,
                                routePoints = latestRoutePoints,
                                extraStop = latestExtraStop,
                                extraStopLabel = latestExtraStopLabel,
                                extraStopIsLoading = latestExtraStopIsLoading,
                                forceFit = true
                            )
                        }
                    }
                }
                addJavascriptInterface(
                    object {
                        @JavascriptInterface
                        fun onMapTap(lat: Double, lng: Double) {
                            mainHandler.post { latestOnMapTap(lat, lng) }
                        }

                        @JavascriptInterface
                        fun onGoogleReady() {
                            mainHandler.post {
                                pageReady = true
                                latestOnGoogleReady()
                                webViewRef?.let { wv ->
                                    pushMapStateToWebView(
                                        webView = wv,
                                        pickup = latestPickup,
                                        delivery = latestDelivery,
                                        userLocation = latestUserLocation,
                                        routePoints = latestRoutePoints,
                                        extraStop = latestExtraStop,
                                        extraStopLabel = latestExtraStopLabel,
                                        extraStopIsLoading = latestExtraStopIsLoading,
                                        forceFit = true
                                    )
                                }
                            }
                        }

                        @JavascriptInterface
                        fun onGoogleError(reason: String) {
                            mainHandler.post { latestOnGoogleError(reason) }
                        }
                    },
                    "AndroidBridge"
                )
                tag = desiredTag
                webViewRef = this
                loadDataWithBaseURL("https://timebound.app/", htmlContent, "text/html", "UTF-8", null)
            }
        },
        update = { webView ->
            val currentTag = webView.tag as? String
            if (currentTag != desiredTag) {
                pageReady = false
                webView.tag = desiredTag
                webView.loadDataWithBaseURL("https://timebound.app/", htmlContent, "text/html", "UTF-8", null)
            }
        }
    )

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.apply {
                stopLoading()
                removeJavascriptInterface("AndroidBridge")
                destroy()
            }
            webViewRef = null
        }
    }
}

private fun pushMapStateToWebView(
    webView: WebView,
    pickup: MapPoint?,
    delivery: MapPoint?,
    userLocation: MapPoint?,
    routePoints: List<MapPoint>,
    extraStop: MapPoint?,
    extraStopLabel: String,
    extraStopIsLoading: Boolean,
    forceFit: Boolean
) {
    val payload = JSONObject().apply {
        put("pickup", pickup?.let { JSONObject().put("lat", it.lat).put("lng", it.lng) } ?: JSONObject.NULL)
        put("delivery", delivery?.let { JSONObject().put("lat", it.lat).put("lng", it.lng) } ?: JSONObject.NULL)
        put("user", userLocation?.let { JSONObject().put("lat", it.lat).put("lng", it.lng) } ?: JSONObject.NULL)
        put(
            "extraStop",
            extraStop?.let {
                JSONObject()
                    .put("lat", it.lat)
                    .put("lng", it.lng)
                    .put("label", extraStopLabel)
                    .put("isLoading", extraStopIsLoading)
            } ?: JSONObject.NULL
        )
        put(
            "route",
            JSONArray().apply {
                routePoints.forEach { pt ->
                    put(JSONArray().put(pt.lat).put(pt.lng))
                }
            }
        )
        put("fit", forceFit)
    }.toString()
    webView.evaluateJavascript("if (window.updateMapState) window.updateMapState($payload);", null)
}

private fun buildOpenStreetMapHtml(isInteractive: Boolean): String = """
<!DOCTYPE html>
<html>
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
  <link rel="stylesheet" href="https://unpkg.com/leaflet@1.9.4/dist/leaflet.css" />
  <script src="https://unpkg.com/leaflet@1.9.4/dist/leaflet.js"></script>
  <style>
    html, body, #map { margin: 0; padding: 0; width: 100%; height: 100%; background: #eef4f8; font-family: sans-serif; }
    .tb-pin {
      width: 28px; height: 28px; border-radius: 50%;
      color: #fff; font-weight: 800; font-size: 13px;
      display: flex; align-items: center; justify-content: center;
      border: 3px solid #fff; box-shadow: 0 2px 8px rgba(0,0,0,0.32);
    }
    .tb-pickup { background: #14A86B; }
    .tb-delivery { background: #D93048; }
    .tb-extra-load { background: #0D9488; border: 3px dashed #FFFFFF; }
    .tb-extra-unload { background: #E11D48; border: 3px dashed #FFFFFF; }
    .tb-user {
      width: 16px; height: 16px; border-radius: 50%;
      background: #1A87C9; border: 3px solid #fff;
      box-shadow: 0 0 0 6px rgba(50,165,228,0.28);
    }
    .leaflet-control-attribution { font-size: 9px !important; }
  </style>
</head>
<body>
  <div id="map"></div>
  <script>
    const interactive = $isInteractive;
    const map = L.map('map', { zoomControl: true }).setView([22.5937, 78.9629], 5);
    L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
      maxZoom: 19,
      attribution: '&copy; OpenStreetMap contributors'
    }).addTo(map);

    let pickupMarker = null;
    let deliveryMarker = null;
    let extraStopMarker = null;
    let userMarker = null;
    let routeLine = null;
    let latestState = null;

    function createPinIcon(label, cls) {
      return L.divIcon({
        className: '',
        html: '<div class="tb-pin ' + cls + '">' + label + '</div>',
        iconSize: [28, 28],
        iconAnchor: [14, 14]
      });
    }

    const userIcon = L.divIcon({
      className: '',
      html: '<div class="tb-user"></div>',
      iconSize: [16, 16],
      iconAnchor: [8, 8]
    });

    if (interactive) {
      map.on('click', function(e) {
        AndroidBridge.onMapTap(e.latlng.lat, e.latlng.lng);
      });
    }

    window.fitMapBounds = function() {
      const pts = [];
      if (latestState) {
        if (latestState.pickup) pts.push([latestState.pickup.lat, latestState.pickup.lng]);
        if (latestState.delivery) pts.push([latestState.delivery.lat, latestState.delivery.lng]);
        if (latestState.extraStop) pts.push([latestState.extraStop.lat, latestState.extraStop.lng]);
        if (latestState.route && latestState.route.length > 1) {
          latestState.route.forEach(p => pts.push(p));
        }
        if (pts.length === 0 && latestState.user) pts.push([latestState.user.lat, latestState.user.lng]);
      }
      if (pts.length >= 2) {
        map.fitBounds(L.latLngBounds(pts), { padding: [46, 46], maxZoom: 15 });
      } else if (pts.length === 1) {
        map.setView(pts[0], 14);
      }
    };

    window.updateMapState = function(state) {
      latestState = state;
      if (state.pickup) {
        if (!pickupMarker) {
          pickupMarker = L.marker([state.pickup.lat, state.pickup.lng], { icon: createPinIcon('P', 'tb-pickup') }).addTo(map);
        } else {
          pickupMarker.setLatLng([state.pickup.lat, state.pickup.lng]);
        }
      } else if (pickupMarker) {
        map.removeLayer(pickupMarker); pickupMarker = null;
      }

      if (state.delivery) {
        if (!deliveryMarker) {
          deliveryMarker = L.marker([state.delivery.lat, state.delivery.lng], { icon: createPinIcon('D', 'tb-delivery') }).addTo(map);
        } else {
          deliveryMarker.setLatLng([state.delivery.lat, state.delivery.lng]);
        }
      } else if (deliveryMarker) {
        map.removeLayer(deliveryMarker); deliveryMarker = null;
      }

      if (state.extraStop) {
        const cls = state.extraStop.isLoading ? 'tb-extra-load' : 'tb-extra-unload';
        const lbl = state.extraStop.label || '+S';
        if (extraStopMarker) { map.removeLayer(extraStopMarker); }
        extraStopMarker = L.marker([state.extraStop.lat, state.extraStop.lng], { icon: createPinIcon(lbl, cls) }).addTo(map);
      } else if (extraStopMarker) {
        map.removeLayer(extraStopMarker); extraStopMarker = null;
      }

      if (state.user) {
        if (!userMarker) {
          userMarker = L.marker([state.user.lat, state.user.lng], { icon: userIcon }).addTo(map);
        } else {
          userMarker.setLatLng([state.user.lat, state.user.lng]);
        }
      }

      if (routeLine) { map.removeLayer(routeLine); routeLine = null; }
      if (state.route && state.route.length > 1) {
        routeLine = L.polyline(state.route, { color: '#0A5C8E', weight: 5, opacity: 0.9 }).addTo(map);
      }

      if (state.fit) window.fitMapBounds();
    };
  </script>
</body>
</html>
""".trimIndent()

private fun buildGoogleMapsHtml(apiKey: String, isInteractive: Boolean): String {
    val quotedKey = JSONObject.quote(apiKey)
    return """
<!DOCTYPE html>
<html>
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
  <style>
    html, body, #map { margin: 0; padding: 0; width: 100%; height: 100%; background: #eef4f8; }
  </style>
</head>
<body>
  <div id="map"></div>
  <script>
    const interactive = $isInteractive;
    let map = null;
    let pickupMarker = null;
    let deliveryMarker = null;
    let extraStopMarker = null;
    let userMarker = null;
    let routeLine = null;
    let latestState = null;
    let authFailed = false;
    let readyFired = false;

    const loadTimer = setTimeout(function() {
      if (!readyFired && !authFailed) {
        authFailed = true;
        AndroidBridge.onGoogleError('Google Maps JavaScript API timed out or was blocked.');
      }
    }, 8500);

    window.gm_authFailure = function() {
      authFailed = true;
      clearTimeout(loadTimer);
      AndroidBridge.onGoogleError('Google Maps demo key rejected or requires billing.');
    };

    window.initGoogleMap = function() {
      if (authFailed) return;
      clearTimeout(loadTimer);
      readyFired = true;
      map = new google.maps.Map(document.getElementById('map'), {
        center: { lat: 22.5937, lng: 78.9629 },
        zoom: 5,
        mapTypeControl: false,
        streetViewControl: false,
        fullscreenControl: false
      });
      if (interactive) {
        map.addListener('click', function(e) {
          AndroidBridge.onMapTap(e.latLng.lat(), e.latLng.lng());
        });
      }
      AndroidBridge.onGoogleReady();
      if (latestState) window.updateMapState(latestState);
    };

    window.fitMapBounds = function() {
      if (!map || !latestState) return;
      const bounds = new google.maps.LatLngBounds();
      let count = 0;
      if (latestState.pickup) { bounds.extend(latestState.pickup); count++; }
      if (latestState.delivery) { bounds.extend(latestState.delivery); count++; }
      if (latestState.extraStop) { bounds.extend({ lat: latestState.extraStop.lat, lng: latestState.extraStop.lng }); count++; }
      if (latestState.route && latestState.route.length > 1) {
        latestState.route.forEach(p => bounds.extend({ lat: p[0], lng: p[1] }));
        count += 2;
      }
      if (count === 0 && latestState.user) { bounds.extend(latestState.user); count++; }
      if (count >= 2) {
        map.fitBounds(bounds, 54);
      } else if (count === 1) {
        map.setCenter(bounds.getCenter());
        map.setZoom(14);
      }
    };

    window.updateMapState = function(state) {
      latestState = state;
      if (!map) return;

      if (state.pickup) {
        if (!pickupMarker) {
          pickupMarker = new google.maps.Marker({
            position: state.pickup, map: map,
            label: { text: 'P', color: '#FFFFFF', fontWeight: 'bold' },
            icon: {
              path: google.maps.SymbolPath.CIRCLE, scale: 13,
              fillColor: '#14A86B', fillOpacity: 1,
              strokeColor: '#FFFFFF', strokeWeight: 3
            }
          });
        } else {
          pickupMarker.setPosition(state.pickup);
        }
      } else if (pickupMarker) {
        pickupMarker.setMap(null); pickupMarker = null;
      }

      if (state.delivery) {
        if (!deliveryMarker) {
          deliveryMarker = new google.maps.Marker({
            position: state.delivery, map: map,
            label: { text: 'D', color: '#FFFFFF', fontWeight: 'bold' },
            icon: {
              path: google.maps.SymbolPath.CIRCLE, scale: 13,
              fillColor: '#D93048', fillOpacity: 1,
              strokeColor: '#FFFFFF', strokeWeight: 3
            }
          });
        } else {
          deliveryMarker.setPosition(state.delivery);
        }
      } else if (deliveryMarker) {
        deliveryMarker.setMap(null); deliveryMarker = null;
      }

      if (state.extraStop) {
        const stopColor = state.extraStop.isLoading ? '#0D9488' : '#E11D48';
        const stopLabel = state.extraStop.label || '+S';
        if (extraStopMarker) { extraStopMarker.setMap(null); }
        extraStopMarker = new google.maps.Marker({
          position: { lat: state.extraStop.lat, lng: state.extraStop.lng },
          map: map,
          label: { text: stopLabel, color: '#FFFFFF', fontWeight: 'bold', fontSize: '11px' },
          icon: {
            path: google.maps.SymbolPath.CIRCLE, scale: 14,
            fillColor: stopColor, fillOpacity: 1,
            strokeColor: '#FFFFFF', strokeWeight: 3
          }
        });
      } else if (extraStopMarker) {
        extraStopMarker.setMap(null); extraStopMarker = null;
      }

      if (state.user) {
        if (!userMarker) {
          userMarker = new google.maps.Marker({
            position: state.user, map: map,
            icon: {
              path: google.maps.SymbolPath.CIRCLE, scale: 7,
              fillColor: '#1A87C9', fillOpacity: 1,
              strokeColor: '#FFFFFF', strokeWeight: 3
            }
          });
        } else {
          userMarker.setPosition(state.user);
        }
      }

      if (routeLine) { routeLine.setMap(null); routeLine = null; }
      if (state.route && state.route.length > 1) {
        routeLine = new google.maps.Polyline({
          path: state.route.map(p => ({ lat: p[0], lng: p[1] })),
          strokeColor: '#0A5C8E', strokeOpacity: 0.92, strokeWeight: 5,
          map: map
        });
      }

      if (state.fit) window.fitMapBounds();
    };

    const script = document.createElement('script');
    script.src = 'https://maps.googleapis.com/maps/api/js?key=' + encodeURIComponent($quotedKey) + '&callback=initGoogleMap';
    script.async = true;
    script.onerror = function() {
      authFailed = true;
      clearTimeout(loadTimer);
      AndroidBridge.onGoogleError('Could not load Google Maps JavaScript SDK.');
    };
    document.head.appendChild(script);
  </script>
</body>
</html>
""".trimIndent()
}
