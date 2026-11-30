package com.example.myapplication

import android.view.MotionEvent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import java.io.File
import java.util.Locale

/**
 * Displays an interactive OpenStreetMap map with an optional campsite pin.
 *
 * In editing mode, tapping the map updates the selected coordinates.
 * In viewing mode, the map displays the saved campsite location.
 *
 * @param latitude The selected campsite latitude.
 * @param longitude The selected campsite longitude.
 * @param editable Whether the user can select a new location.
 * @param onLocationSelected Callback receiving the selected coordinates.
 * @param modifier Modifier applied to the map container.
 *
 * The following code was written with assistance from OpenAI, ChatGPT when prompted with
 * "Please provide assistance creating a campsite map object and it's associated methods"
 */
@Composable
fun CampsiteMap(
    latitude: Double?,
    longitude: Double?,
    editable: Boolean = false,
    onLocationSelected: (Double, Double) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val currentCallback by rememberUpdatedState(onLocationSelected)
    val currentEditable by rememberUpdatedState(editable)
    val uriHandler = LocalUriHandler.current

    val hasLocation = latitude != null && longitude != null

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Map location",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary
        )

        if (editable) {
            Text(
                text = "Pan, zoom and tap the map to select a location.",
                style = MaterialTheme.typography.bodySmall
            )
        }

        if (editable || hasLocation) {
            AndroidView(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(300.dp)
                    .clipToBounds(),
                factory = { context ->
                    val configuration = Configuration.getInstance()

                    configuration.userAgentValue =
                        "${context.packageName} AtomicCryptids"

                    configuration.osmdroidBasePath =
                        File(context.filesDir, "osmdroid")

                    configuration.osmdroidTileCache =
                        File(configuration.osmdroidBasePath, "tiles")
                            .apply { mkdirs() }

                    MapView(context).apply {
                        setTileSource(
                            XYTileSource(
                                "OpenStreetMap",
                                0,
                                19,
                                256,
                                ".png",
                                arrayOf(
                                    "https://tile.openstreetmap.org/"
                                )
                            )
                        )

                        setMultiTouchControls(true)
                        zoomController.setVisibility(
                            org.osmdroid.views.CustomZoomButtonsController.Visibility.ALWAYS
                        )

                        setOnTouchListener { view, event ->
                            when (event.actionMasked) {
                                MotionEvent.ACTION_DOWN,
                                MotionEvent.ACTION_MOVE,
                                MotionEvent.ACTION_POINTER_DOWN -> {
                                    view.parent?.requestDisallowInterceptTouchEvent(true)
                                }

                                MotionEvent.ACTION_UP,
                                MotionEvent.ACTION_CANCEL -> {
                                    view.parent?.requestDisallowInterceptTouchEvent(false)
                                }
                            }

                            false
                        }


                        controller.setZoom(
                            if (hasLocation) 14.0 else 5.0
                        )

                        controller.setCenter(
                            if (latitude != null && longitude != null) {
                                GeoPoint(latitude, longitude)
                            } else {
                                GeoPoint(53.5461, -113.4938)
                            }
                        )

                        overlays.add(
                            MapEventsOverlay(
                                object : MapEventsReceiver {

                                    /** Selects a location when the map is tapped. */
                                    override fun singleTapConfirmedHelper(
                                        point: GeoPoint
                                    ): Boolean {
                                        if (!currentEditable) {
                                            return false
                                        }

                                        currentCallback(
                                            point.latitude,
                                            point.longitude
                                        )

                                        return true
                                    }

                                    /** Leaves long presses unhandled. */
                                    override fun longPressHelper(
                                        point: GeoPoint
                                    ): Boolean {
                                        return false
                                    }
                                }
                            )
                        )

                        onResume()
                    }
                },
                update = { map ->
                    val marker = map.overlays
                        .filterIsInstance<Marker>()
                        .firstOrNull()

                    if (latitude != null && longitude != null) {
                        val campsiteMarker = marker ?: Marker(map).apply {
                            setAnchor(
                                Marker.ANCHOR_CENTER,
                                Marker.ANCHOR_BOTTOM
                            )

                            title = "Campsite location"
                            map.overlays.add(this)
                        }

                        campsiteMarker.position =
                            GeoPoint(latitude, longitude)

                    } else if (marker != null) {
                        map.overlays.remove(marker)
                    }

                    map.invalidate()
                },
                onRelease = { map ->
                    map.onPause()
                    map.onDetach()
                }
            )

            Text(
                text = "© OpenStreetMap contributors",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.clickable {
                    uriHandler.openUri(
                        "https://www.openstreetmap.org/copyright"
                    )
                }
            )
        }

        if (latitude != null && longitude != null) {
            Text(
                text = String.format(
                    Locale.US,
                    "Latitude: %.5f | Longitude: %.5f",
                    latitude,
                    longitude
                ),
                style = MaterialTheme.typography.bodySmall
            )
        } else {
            Text(
                text = if (editable) {
                    "No location selected."
                } else {
                    "No map location available."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}