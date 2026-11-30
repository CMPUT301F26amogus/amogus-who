package com.example.code.views

import android.annotation.SuppressLint
import android.content.Context
import android.view.MotionEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.code.model.Location
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourcePolicy
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.CopyrightOverlay
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon
import android.graphics.drawable.GradientDrawable

// see [33.a] in Citation.md
/**
 * a pin on an [OsmMap]
 *
 * @property id what the pin is for, eg the campsite id, so a tap knows which one it was
 * @property location where it goes, its display name shows when the pin is tapped
 * @property subtitle a second line under the name, eg the park
 * @property color draws the pin as a dot this colour instead of the usual marker, see [35.a] in Citation.md
 */
data class MapPin(val id: String, val location: Location, val subtitle: String = "", val color: Int? = null)

// see [35.a] in Citation.md
// a round dot with a white ring, for coloured pins and the campers own location
private fun dot(color: Int, size: Int) = GradientDrawable().apply {
    shape = GradientDrawable.OVAL
    setColor(color)
    setStroke(6, 0xFFFFFFFF.toInt())
    setSize(size, size)
}

// what the app calls itself when it asks openstreetmap for map tiles
// openstreetmap blocks apps that dont say who they are or that look like a sample app, eg com.example.code
private const val MAP_USER_AGENT = "CampsiteBookingApp/1.0 (Android)"

// openstreetmaps own map tiles, like osmdroids MAPNIK source but sending MAP_USER_AGENT
// MAPNIK swaps the user agent for the package name, which openstreetmap blocks for com.example apps
private val OSM_TILES = XYTileSource(
    "OpenStreetMap", 0, 19, 256, ".png", arrayOf("https://tile.openstreetmap.org/"),
    "© OpenStreetMap contributors",
    TileSourcePolicy(
        2,
        TileSourcePolicy.FLAG_NO_BULK or TileSourcePolicy.FLAG_NO_PREVENTIVE or TileSourcePolicy.FLAG_USER_AGENT_MEANINGFUL,
    ),
)

// osmdroid needs to know who is asking for map tiles before the first map is made
private fun setUpOsmdroid(context: Context) {
    val config = Configuration.getInstance()
    if (config.userAgentValue != MAP_USER_AGENT) {
        config.load(context, context.getSharedPreferences("osmdroid", Context.MODE_PRIVATE))
        config.userAgentValue = MAP_USER_AGENT
    }
}

// see [33.a] in Citation.md
/**
 * an openstreetmap map with pins, drawn with osmdroid inside compose
 *
 * the map is an android view so its pins dont show up to compose tests, screens list the pins in compose too
 *
 * @param pins the pins to show
 * @param center where to look, the map moves there whenever this changes, null leaves it where it is
 * @param zoom how close to look when it moves, 6 is about a province and 15 a few streets
 * @param modifier its size and test tag
 * @param onPinClick what happens when a pin is tapped
 * @param onMapTap gets the spot tapped as latitude and longitude, or null if tapping the map does nothing
 * @param me where the camper is, drawn as a blue dot, or null to leave it off, see [34.a] in Citation.md
 * @param radiusKm a circle around [me] showing how far the camper is looking, or null for none
 */
@SuppressLint("ClickableViewAccessibility")
@Composable
fun OsmMap(
    pins: List<MapPin>,
    center: Location?,
    zoom: Double,
    modifier: Modifier = Modifier,
    onPinClick: (MapPin) -> Unit = {},
    onMapTap: ((Double, Double) -> Unit)? = null,
    me: Location? = null,
    radiusKm: Int? = null,
) {
    val context = LocalContext.current
    val mapView = remember {
        setUpOsmdroid(context)
        MapView(context).apply {
            setTileSource(OSM_TILES)
            setMultiTouchControls(true)
            minZoomLevel = 3.0
            // dragging the map shouldnt scroll the screen its on
            setOnTouchListener { view, event ->
                if (event.action == MotionEvent.ACTION_DOWN) view.parent?.requestDisallowInterceptTouchEvent(true)
                false
            }
        }
    }
    // where and how close the map was last moved to so it only moves when the screen asks for something new
    val lastView = remember { arrayOfNulls<Pair<Location, Double>>(1) }

    // the map loads tiles in the background so it has to pause and resume with the screen
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> {}
            }
        }
        lifecycle.addObserver(observer)
        mapView.onResume()
        onDispose {
            lifecycle.removeObserver(observer)
            mapView.onPause()
            mapView.onDetach()
        }
    }

    AndroidView(
        factory = { mapView },
        // an android view can draw past its box so its clipped to it, otherwise it covers whats next to it
        modifier = modifier.clipToBounds(),
        update = { map ->
            map.overlays.clear()
            // openstreetmap asks every map using its tiles to credit it
            map.overlays.add(CopyrightOverlay(map.context))
            if (onMapTap != null) {
                map.overlays.add(MapEventsOverlay(object : MapEventsReceiver {
                    override fun singleTapConfirmedHelper(p: GeoPoint): Boolean {
                        onMapTap(p.latitude, p.longitude)
                        return true
                    }

                    override fun longPressHelper(p: GeoPoint): Boolean = false
                }))
            }
            // see [34.a] in Citation.md
            // the circle goes under the pins so they can still be tapped
            if (me != null && radiusKm != null) {
                map.overlays.add(Polygon(map).apply {
                    points = Polygon.pointsAsCircle(GeoPoint(me.latitude, me.longitude), radiusKm * 1000.0)
                    fillPaint.color = 0x221E6FD9
                    outlinePaint.color = 0xAA1E6FD9.toInt()
                    outlinePaint.strokeWidth = 4f
                    setOnClickListener { _, _, _ -> false }
                })
            }
            pins.forEach { pin ->
                map.overlays.add(Marker(map).apply {
                    position = GeoPoint(pin.location.latitude, pin.location.longitude)
                    title = pin.location.displayName
                    snippet = pin.subtitle
                    if (pin.color != null) {
                        icon = dot(pin.color, 56)
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    } else {
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                    }
                    setOnMarkerClickListener { marker, _ ->
                        marker.showInfoWindow()
                        onPinClick(pin)
                        true
                    }
                })
            }
            // see [34.a] in Citation.md
            if (me != null) {
                map.overlays.add(Marker(map).apply {
                    position = GeoPoint(me.latitude, me.longitude)
                    title = "You are here"
                    icon = dot(0xFF1E6FD9.toInt(), 48)
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                })
            }
            if (center != null && (center to zoom) != lastView[0]) {
                lastView[0] = center to zoom
                map.controller.setZoom(zoom)
                map.controller.setCenter(GeoPoint(center.latitude, center.longitude))
            }
            map.invalidate()
        },
    )
}
