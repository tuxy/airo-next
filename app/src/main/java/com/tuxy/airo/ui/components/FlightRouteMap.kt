package com.tuxy.airo.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.foundation.relocation.bringIntoViewResponder
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.graphics.toColorInt
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.tuxy.airo.R
import com.tuxy.airo.core.model.Flight
import org.maplibre.android.MapLibre
import org.maplibre.android.annotations.MarkerOptions
import org.maplibre.android.annotations.PolylineOptions
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.Style
import org.maplibre.android.maps.MapView
import org.maplibre.android.annotations.IconFactory
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A static MapLibre route map. No gestures, no location permission, no Google
 * Play Services. The style and tiles are OpenFreeMap / OpenStreetMap.
 */
private object SharedFlightMap {
    var view: MapView? = null
    var map: MapLibreMap? = null
    var styleKey: Int? = null
    var ready: Boolean = false
}

/**
 * MapLibre's MapView requests a rectangle to be brought into view when it gains
 * focus (including focusable-in-touch-mode). A parent vertical scroll would
 * otherwise scroll the details page to the map as soon as the pane opens.
 * Maps are fixed-height cards here, so swallowing those requests is safe.
 */
internal val mapBringIntoViewResponder = object : androidx.compose.foundation.relocation.BringIntoViewResponder {
    override fun calculateRectForParent(rect: androidx.compose.ui.geometry.Rect) = rect

    override suspend fun bringChildIntoView(requester: () -> androidx.compose.ui.geometry.Rect?) = Unit
}

@Composable
fun FlightRouteMap(
    flight: Flight,
    modifier: Modifier = Modifier,
    dark: Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentFlight by rememberUpdatedState(flight)
    var mapView by remember { mutableStateOf<MapView?>(null) }
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var styleReady by remember { mutableStateOf(false) }
    val styleJson = remember(dark) {
        runCatching {
            context.assets.open(if (dark) "map_style_dark.json" else "map_style_light.json")
                .bufferedReader()
                .use { it.readText() }
        }.getOrNull()
    }

    Box(modifier = modifier.fillMaxWidth()) {
        AndroidView(
            modifier = Modifier
                .fillMaxSize()
                .focusProperties { canFocus = false }
                .bringIntoViewResponder(mapBringIntoViewResponder),
            factory = { ctx ->
                MapLibre.getInstance(ctx)
                val shared = SharedFlightMap
                val view = shared.view?.takeIf { it.context === ctx } ?: run {
                    shared.view?.let { old ->
                        runCatching {
                            old.onPause()
                            old.onStop()
                            old.onDestroy()
                        }
                    }
                    shared.view = null
                    shared.map = null
                    shared.styleKey = null
                    shared.ready = false
                    MapView(ctx).also {
                        it.setBackgroundColor(android.graphics.Color.rgb(14, 42, 61))
                        shared.view = it
                    }
                }
                view.isFocusable = false
                view.isFocusableInTouchMode = false
                view.isClickable = false
                view.isLongClickable = false
                view.descendantFocusability = android.view.ViewGroup.FOCUS_BLOCK_DESCENDANTS
                view.also { mapView = it }
                styleReady = shared.ready
                view.getMapAsync { mapLibreMap ->
                    map = mapLibreMap
                    shared.map = mapLibreMap
                    mapLibreMap.uiSettings.apply {
                        isScrollGesturesEnabled = false
                        isZoomGesturesEnabled = false
                        isTiltGesturesEnabled = false
                        isRotateGesturesEnabled = false
                        isAttributionEnabled = false
                        isLogoEnabled = false
                        isCompassEnabled = false
                    }
                    val key = styleJson.hashCode()
                    if (shared.styleKey == key) {
                        shared.ready = true
                        styleReady = true
                        drawRoute(mapLibreMap, currentFlight, ctx)
                    } else {
                        shared.styleKey = key
                        if (styleJson != null) {
                            mapLibreMap.setStyle(Style.Builder().fromJson(styleJson)) {
                                shared.ready = true
                                styleReady = true
                                drawRoute(mapLibreMap, currentFlight, ctx)
                            }
                        } else {
                            val style = if (dark) {
                                "https://tiles.openfreemap.org/styles/dark"
                            } else {
                                "https://tiles.openfreemap.org/styles/positron"
                            }
                            mapLibreMap.setStyle(style) {
                                shared.ready = true
                                styleReady = true
                                drawRoute(mapLibreMap, currentFlight, ctx)
                            }
                        }
                    }
                }
                view
            },
            onRelease = {
                mapView = null
                map = null
            },
        )

        if (!styleReady) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surfaceContainer),
            )
        }

    }

    LaunchedEffect(styleReady, flight.id, flight.lastRefreshedAt) {
        if (!styleReady) return@LaunchedEffect
        val mapLibreMap = map ?: return@LaunchedEffect
        drawRoute(mapLibreMap, currentFlight, context)
    }

    LaunchedEffect(dark, styleJson) {
        if (!styleReady) return@LaunchedEffect
        val mapLibreMap = map ?: return@LaunchedEffect
        val key = styleJson.hashCode()
        if (SharedFlightMap.styleKey != key) {
            SharedFlightMap.styleKey = key
            if (styleJson != null) {
                mapLibreMap.setStyle(Style.Builder().fromJson(styleJson)) {
                    SharedFlightMap.ready = true
                    drawRoute(mapLibreMap, currentFlight, context)
                }
            }
        }
    }

    LaunchedEffect(mapView, lifecycleOwner) {
        val view = mapView ?: return@LaunchedEffect
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(
                androidx.lifecycle.Lifecycle.State.STARTED,
            )
        ) {
            view.onStart()
        }
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(
                androidx.lifecycle.Lifecycle.State.RESUMED,
            )
        ) {
            view.onResume()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView?.onStart()
                Lifecycle.Event.ON_RESUME -> mapView?.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView?.onPause()
                Lifecycle.Event.ON_STOP -> mapView?.onStop()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
}

private fun drawRoute(map: MapLibreMap, flight: Flight, context: android.content.Context) {
    if (!flight.hasCoordinates) return
    val originLat = flight.origin.latitude ?: return
    val originLon = flight.origin.longitude ?: return
    val destLat = flight.destination.latitude ?: return
    val destLon = flight.destination.longitude ?: return

    map.clear()
    val points = greatCirclePoints(originLat, originLon, destLat, destLon)
    if (points.size > 1) {
        map.addPolyline(
            PolylineOptions()
                .addAll(points)
                .color("#FF8A5A".toColorInt())
                .width(4f),
        )
    }
    val iconFactory = IconFactory.getInstance(context)
    map.addMarker(
        MarkerOptions()
            .position(LatLng(originLat, originLon))
            .icon(iconFactory.fromBitmap(vectorBitmap(context, R.drawable.ic_map_origin, 28)))
            .title(flight.origin.iata),
    )
    map.addMarker(
        MarkerOptions()
            .position(LatLng(destLat, destLon))
            .icon(iconFactory.fromBitmap(vectorBitmap(context, R.drawable.ic_map_origin, 28)))
            .title(flight.destination.iata),
    )
    val bounds = LatLngBounds.fromLatLngs(points)
    map.cameraPosition = map.getCameraForLatLngBounds(
        bounds,
        intArrayOf(90, 120, 90, 120),
    ) ?: CameraPosition.Builder()
        .target(LatLng((originLat + destLat) / 2, (originLon + destLon) / 2))
        .zoom(2.0)
        .build()
}

private fun vectorBitmap(context: android.content.Context, resId: Int, sizeDp: Int): Bitmap {
    val density = context.resources.displayMetrics.density
    val size = (sizeDp * density).toInt().coerceAtLeast(1)
    val drawable = ContextCompat.getDrawable(context, resId)
        ?: return Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    drawable.setBounds(0, 0, size, size)
    drawable.draw(canvas)
    return bitmap
}

private fun greatCirclePoints(
    lat1: Double,
    lon1: Double,
    lat2: Double,
    lon2: Double,
    segments: Int = 64,
): List<LatLng> {
    if (!lat1.isFinite() || !lon1.isFinite() || !lat2.isFinite() || !lon2.isFinite()) {
        return emptyList()
    }
    val phi1 = Math.toRadians(lat1)
    val lambda1 = Math.toRadians(lon1)
    val phi2 = Math.toRadians(lat2)
    val lambda2 = Math.toRadians(lon2)
    val d = 2 * asin(
        sqrt(
            sin((phi2 - phi1) / 2).pow(2) +
                cos(phi1) * cos(phi2) * sin((lambda2 - lambda1) / 2).pow(2),
        ),
    )
    if (d.isNaN() || d < 1e-9) return listOf(LatLng(lat1, lon1))

    val points = ArrayList<LatLng>(segments + 1)
    var previousLon = lon1
    for (i in 0..segments) {
        val f = i.toDouble() / segments
        val a = sin((1 - f) * d) / sin(d)
        val b = sin(f * d) / sin(d)
        val x = a * cos(phi1) * cos(lambda1) + b * cos(phi2) * cos(lambda2)
        val y = a * cos(phi1) * sin(lambda1) + b * cos(phi2) * sin(lambda2)
        val z = a * sin(phi1) + b * sin(phi2)
        val phi = Math.toDegrees(atan2(z, sqrt(x * x + y * y)))
        var lon = Math.toDegrees(atan2(y, x))
        while (lon - previousLon > 180) lon -= 360
        while (lon - previousLon < -180) lon += 360
        previousLon = lon
        if (phi.isFinite() && lon.isFinite()) points += LatLng(phi, lon)
    }
    return points
}
