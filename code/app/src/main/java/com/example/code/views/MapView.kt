package com.example.code.views

import Model
import View
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.code.controllers.MapController
import com.example.code.model.Campsite
import com.example.code.model.Location

// see [33.a] in Citation.md
/**
 * campsites on an openstreetmap map
 *
 * with the campers location it shows the campsites within the distance they pick, nearest first,
 * with a circle around them (the map view wow factor), see [34.a] in Citation.md
 * without it, eg they said no, it shows every campsite with a pin
 *
 * tapping a pin or a card under the map picks that campsite and its card can open the details page
 * it opens on one campsite when it came from that campsites View on map button
 *
 * @param model the model to load campsites from
 */
class MapView(private val model: Model) : View() {
    private val controller = MapController(model)

    // the map loads itself when it opens so it doesnt need model updates
    override fun update(model: Model) {}

    @Composable
    fun ShowScreen(navController: NavController) {
        val context = LocalContext.current
        val campsites = remember { mutableStateListOf<Campsite>() }
        var loaded by remember { mutableStateOf(false) }
        var selectedId by remember { mutableStateOf<String?>(null) }
        // a campsite opened from its details page, it stays on the map even outside the distance
        var focusId by remember { mutableStateOf<String?>(null) }
        var center by remember { mutableStateOf<Location?>(null) }
        var zoom by remember { mutableStateOf(MapController.WIDE_ZOOM) }
        val listState = rememberLazyListState()

        // see [34.a] in Citation.md
        // where the camper is, null until its found or if they said no
        var me by remember { mutableStateOf<Location?>(null) }
        var locationMessage by remember { mutableStateOf<String?>(null) }
        var radiusKm by remember { mutableStateOf(MapController.DEFAULT_RADIUS_KM) }

        // picks a campsite, moves the map to it and scrolls its card into view
        fun pick(campsite: Campsite) {
            selectedId = campsite.id
            center = campsite.mapLocation()
            zoom = MapController.CLOSE_ZOOM
        }

        // looks at the camper and the distance around them unless a campsite was picked to look at
        fun lookAtMe() {
            val here = me ?: return
            if (focusId != null) return
            selectedId = null
            center = here
            zoom = controller.zoomFor(radiusKm)
        }

        fun locate() {
            locationMessage = "Finding where you are..."
            findDeviceLocation(context) { found ->
                me = found
                locationMessage = if (found == null) "Couldn't find where you are, showing every campsite" else null
                lookAtMe()
            }
        }

        val askForLocation = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
            if (granted.values.any { it }) locate()
            else locationMessage = "Allow location to see campsites near you"
        }

        LaunchedEffect(Unit) {
            controller.onMap { list ->
                campsites.clear()
                campsites.addAll(list)
                loaded = true
                val focus = controller.takeFocus(list)
                if (focus != null) {
                    focusId = focus.id
                    pick(focus)
                } else if (me != null) {
                    lookAtMe()
                } else {
                    center = controller.centerOf(list)
                    zoom = MapController.WIDE_ZOOM
                }
            }
            if (hasLocationPermission(context)) locate() else askForLocation.launch(LOCATION_PERMISSIONS)
        }

        // what shows under the map, nearest first once the campers location is known
        val here = me
        val shown: List<MapController.Nearby> =
            if (here != null) controller.nearby(campsites, here, radiusKm, focusId)
            else campsites.map { MapController.Nearby(it, -1.0) }

        LaunchedEffect(selectedId, shown.size) {
            val index = shown.indexOfFirst { it.campsite.id == selectedId }
            if (index >= 0) listState.animateScrollToItem(index)
        }

        Column(modifier = Modifier.fillMaxSize()) {
            Row {
                Header(
                    headerText = "Campsite Map",
                    backgroundColor = entrantHeaderBackgroundColor,
                    textColor = entrantHeaderTextColor,
                )
            }
            // see [34.a] in Citation.md
            // how far to look once the campers location is known
            if (here != null) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().background(secondaryGreenColor).testTag("radiusPicker"),
                ) {
                    items(MapController.RADII_KM) { km ->
                        FilterChip(
                            selected = km == radiusKm,
                            onClick = {
                                radiusKm = km
                                focusId = null
                                lookAtMe()
                            },
                            label = { Text("$km km") },
                            modifier = Modifier.testTag("radius-$km"),
                        )
                    }
                }
            }
            locationMessage?.let { message ->
                Row(
                    modifier = Modifier.fillMaxWidth().background(light).padding(horizontal = 16.dp, vertical = 6.dp)
                        .testTag("locationBanner"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(message, fontSize = 13.sp, color = primaryGreenTextColor, modifier = Modifier.weight(1f))
                    if (me == null && message != "Finding where you are...") {
                        TextButton(
                            onClick = { askForLocation.launch(LOCATION_PERMISSIONS) },
                            modifier = Modifier.testTag("useMyLocation"),
                        ) { Text("Use my location", color = secondaryPurple, fontSize = 13.sp) }
                    }
                }
            }
            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                OsmMap(
                    pins = shown.mapNotNull { (site, _) ->
                        site.mapLocation()?.let { MapPin(site.id, it, site.location) }
                    },
                    center = center,
                    zoom = zoom,
                    modifier = Modifier.fillMaxSize().testTag("campsiteMap"),
                    onPinClick = { pin -> campsites.firstOrNull { it.id == pin.id }?.let { pick(it) } },
                    me = here,
                    radiusKm = if (here != null) radiusKm else null,
                )
            }
            Column(modifier = Modifier.fillMaxWidth().background(secondaryGreenColor).padding(vertical = 8.dp)) {
                Text(
                    text = when {
                        !loaded -> "Loading campsites..."
                        here != null -> controller.nearbyCountText(shown.size, radiusKm)
                        else -> controller.countText(shown.size)
                    },
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = primaryGreenTextColor,
                    modifier = Modifier.padding(horizontal = 16.dp).testTag("mapCount"),
                )
                LazyRow(
                    state = listState,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.testTag("mapCampsiteList"),
                ) {
                    items(shown, key = { it.campsite.id }) { (site, km) ->
                        CampsiteMapCard(
                            campsite = site,
                            distance = if (km >= 0) controller.distanceText(km) else null,
                            selected = site.id == selectedId,
                            onPick = { pick(site) },
                            onDetails = { controller.viewCampsite(site, navController) },
                        )
                    }
                }
            }
            Row {
                Footer(
                    navController = navController,
                    textColor = entrantFooterTextColor,
                    backgroundColor = entrantFooterBackgroundColor,
                    buttonColor = entrantFooterButtonColor,
                )
            }
        }
    }

    // one campsite under the map, tapping it shows it on the map and Details opens its page
    @Composable
    private fun CampsiteMapCard(campsite: Campsite, distance: String?, selected: Boolean, onPick: () -> Unit, onDetails: () -> Unit) {
        val shape = RoundedCornerShape(8.dp)
        Column(
            modifier = Modifier
                .width(220.dp)
                .clip(shape)
                .background(if (selected) cardPrimary else light)
                .border(width = if (selected) 2.dp else 0.dp, color = primaryGreenTextColor, shape = shape)
                .clickable(onClick = onPick)
                .padding(10.dp)
                .testTag("mapCard-${campsite.id}"),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                campsite.imageUrl?.takeIf { it.isNotBlank() }?.let { url ->
                    CampsitePhoto(url, campsite.name, Modifier.width(56.dp).height(44.dp).clip(RoundedCornerShape(6.dp)))
                    Spacer(Modifier.width(8.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(campsite.name, fontWeight = FontWeight.SemiBold, color = primaryGreenTextColor,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(campsite.location, fontSize = 12.sp, color = primaryGreenTextColor,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            // see [34.a] in Citation.md
            distance?.let {
                Text(it, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = secondaryPurple,
                    modifier = Modifier.testTag("mapDistance-${campsite.id}"))
            }
            TextButton(
                onClick = onDetails,
                contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp),
                modifier = Modifier.height(32.dp).testTag("mapDetails-${campsite.id}"),
            ) {
                Text("> Details", color = secondaryPurple, fontSize = 14.sp)
            }
        }
    }
}
