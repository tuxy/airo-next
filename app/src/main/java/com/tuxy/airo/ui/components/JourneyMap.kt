package com.tuxy.airo.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.foundation.relocation.bringIntoViewResponder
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
import com.tuxy.airo.core.model.Airport
import com.tuxy.airo.core.model.Flight
import org.maplibre.android.MapLibre
import org.maplibre.android.annotations.IconFactory
import org.maplibre.android.annotations.MarkerOptions
import org.maplibre.android.annotations.PolylineOptions
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Interactive journey map: every flown route at once, with pan/zoom. Uses the
 * same open MapLibre styles and amber airport markers as the flight detail map.
 */
@Composable
fun JourneyMap(
    flights: List<Flight>,
    modifier: Modifier = Modifier,
    dark: Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentFlights by rememberUpdatedState(flights)
    var mapView by remember { mutableStateOf<MapView?>(null) }
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var styleReady by remember { mutableStateOf(false) }
    var appliedDark by remember { mutableStateOf(dark) }
    val styleJson = remember(dark) {
        runCatching {
            context.assets.open(if (dark) "map_style_dark.json" else "map_style_light.json")
                .bufferedReader()
                .use { it.readText() }
        }.getOrNull()
    }

    Box(modifier) {
        AndroidView(
            modifier = Modifier
                .fillMaxSize()
                .focusProperties { canFocus = false }
                .bringIntoViewResponder(mapBringIntoViewResponder),
            factory = { ctx ->
                MapLibre.getInstance(ctx)
                MapView(ctx).also { view ->
                    mapView = view
                    view.isFocusable = false
                    view.isFocusableInTouchMode = false
                    view.isClickable = false
                    view.isLongClickable = false
                    view.descendantFocusability = android.view.ViewGroup.FOCUS_BLOCK_DESCENDANTS
                    view.getMapAsync { mapLibreMap ->
                        map = mapLibreMap
                        mapLibreMap.uiSettings.apply {
                            isScrollGesturesEnabled = false
                            isZoomGesturesEnabled = false
                            isDoubleTapGesturesEnabled = false
                            isTiltGesturesEnabled = false
                            isRotateGesturesEnabled = false
                            isAttributionEnabled = false
                            isLogoEnabled = false
                            isCompassEnabled = false
                        }
                        if (styleJson != null) {
                            mapLibreMap.setStyle(Style.Builder().fromJson(styleJson)) {
                                styleReady = true
                                drawJourney(mapLibreMap, currentFlights, ctx)
                            }
                        } else {
                            val style = if (dark) {
                                "https://tiles.openfreemap.org/styles/dark"
                            } else {
                                "https://tiles.openfreemap.org/styles/positron"
                            }
                            mapLibreMap.setStyle(style) {
                                styleReady = true
                                drawJourney(mapLibreMap, currentFlights, ctx)
                            }
                        }
                    }
                }
            },
            onRelease = { view ->
                view.onStop()
                view.onDestroy()
                mapView = null
                map = null
            },
        )

        if (!styleReady) {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerHigh))
        }

    }

    LaunchedEffect(styleReady, flights) {
        if (!styleReady) return@LaunchedEffect
        drawJourney(map ?: return@LaunchedEffect, currentFlights, context)
    }

    LaunchedEffect(styleReady, dark) {
        if (!styleReady || appliedDark == dark) return@LaunchedEffect
        val mapLibreMap = map ?: return@LaunchedEffect
        if (styleJson != null) {
            mapLibreMap.setStyle(Style.Builder().fromJson(styleJson)) {
                appliedDark = dark
                drawJourney(mapLibreMap, currentFlights, context)
            }
        } else {
            val style = if (dark) {
                "https://tiles.openfreemap.org/styles/dark"
            } else {
                "https://tiles.openfreemap.org/styles/positron"
            }
            mapLibreMap.setStyle(style) {
                appliedDark = dark
                drawJourney(mapLibreMap, currentFlights, context)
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

private fun drawJourney(map: MapLibreMap, flights: List<Flight>, context: android.content.Context) {
    map.clear()
    val routeColors = listOf("#FFB875", "#7FD3F0", "#C5C3F5", "#F0C048")
    val airports = linkedMapOf<String, Airport>()
    val allPoints = mutableListOf<LatLng>()

    flights.forEachIndexed { index, flight ->
        val origin = flight.origin
        val destination = flight.destination
        if (!flight.hasCoordinates || origin.iata.isBlank() || destination.iata.isBlank()) {
            return@forEachIndexed
        }
        val lat1 = origin.latitude ?: return@forEachIndexed
        val lon1 = origin.longitude ?: return@forEachIndexed
        val lat2 = destination.latitude ?: return@forEachIndexed
        val lon2 = destination.longitude ?: return@forEachIndexed
        val points = greatCircle(lat1, lon1, lat2, lon2)
        if (points.size > 1) {
            map.addPolyline(
                PolylineOptions()
                    .addAll(points)
                    .color(routeColors[index % routeColors.size].toColorInt())
                    .width(3.5f),
            )
            allPoints += points
        }
        airports[origin.iata] = origin
        airports[destination.iata] = destination
    }

    val iconFactory = IconFactory.getInstance(context)
    val marker = iconFactory.fromBitmap(vectorMarker(context, R.drawable.ic_map_origin, 24))
    airports.values.forEach { airport ->
        val lat = airport.latitude ?: return@forEach
        val lon = airport.longitude ?: return@forEach
        map.addMarker(MarkerOptions().position(LatLng(lat, lon)).icon(marker).title(airport.iata))
    }

    if (allPoints.isNotEmpty()) {
        val bounds = LatLngBounds.fromLatLngs(allPoints)
        map.cameraPosition = map.getCameraForLatLngBounds(
            bounds,
            intArrayOf(50, 70, 50, 70),
        ) ?: CameraPosition.Builder().target(allPoints.first()).zoom(2.0).build()
    }
}

private fun vectorMarker(context: android.content.Context, resId: Int, sizeDp: Int): Bitmap {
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

private fun greatCircle(
    lat1: Double,
    lon1: Double,
    lat2: Double,
    lon2: Double,
    segments: Int = 48,
): List<LatLng> {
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
    if (d == 0.0) return listOf(LatLng(lat1, lon1), LatLng(lat2, lon2))
    return (0..segments).map { i ->
        val f = i.toDouble() / segments
        val a = sin((1 - f) * d) / sin(d)
        val b = sin(f * d) / sin(d)
        val x = a * cos(phi1) * cos(lambda1) + b * cos(phi2) * cos(lambda2)
        val y = a * cos(phi1) * sin(lambda1) + b * cos(phi2) * sin(lambda2)
        val z = a * sin(phi1) + b * sin(phi2)
        LatLng(Math.toDegrees(atan2(z, sqrt(x * x + y * y))), Math.toDegrees(atan2(y, x)))
    }
}
