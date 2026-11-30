package com.example.code.controllers

import Model
import androidx.navigation.NavController
import com.example.code.Routes
import com.example.code.model.Campsite
import com.example.code.model.Location
import java.util.Locale
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

// see [33.a] in Citation.md
/**
 * what the Map screen and the map pickers do (US 02.01.02)
 *
 * campsites only show on the map once their owner has dropped a pin for them
 *
 * @param model the model to load campsites from
 */
class MapController(private val model: Model) {

    companion object {
        /** where maps start when theres nothing to show, edmonton */
        val DEFAULT_CENTER = Location(53.5461, -113.4938, "Edmonton")

        /** about a province across, used to see every campsite */
        const val WIDE_ZOOM = 6.0

        /** a few streets across, used to look at one campsite */
        const val CLOSE_ZOOM = 13.0

        // see [34.a] in Citation.md
        /** the distances a camper can pick to see campsites near them, in km */
        val RADII_KM = listOf(10, 25, 50, 100, 250)

        /** what the map starts on when it knows where the camper is */
        const val DEFAULT_RADIUS_KM = 50

        // the earths average radius, close enough for how far away a campsite is
        private const val EARTH_RADIUS_KM = 6371.0088
    }

    // see [34.a] in Citation.md
    /**
     * a campsite near the camper with how far away it is
     *
     * @property campsite the campsite
     * @property km how far it is from the camper in a straight line
     */
    data class Nearby(val campsite: Campsite, val km: Double)

    // see [34.a] in Citation.md
    /**
     * how far apart two places are in a straight line over the earth (the haversine formula)
     *
     * @param from one place
     * @param to the other
     * @return the distance in km
     */
    fun distanceKm(from: Location, to: Location): Double {
        val lat1 = Math.toRadians(from.latitude)
        val lat2 = Math.toRadians(to.latitude)
        val dLat = lat2 - lat1
        val dLng = Math.toRadians(to.longitude - from.longitude)
        val h = sin(dLat / 2) * sin(dLat / 2) + cos(lat1) * cos(lat2) * sin(dLng / 2) * sin(dLng / 2)
        return 2 * EARTH_RADIUS_KM * asin(sqrt(h.coerceIn(0.0, 1.0)))
    }

    // see [34.a] in Citation.md
    /**
     * the campsites within a radius of the camper, nearest first (wow factor map view)
     *
     * a campsite picked from its details page always shows even if its further away
     *
     * @param campsites campsites with pins
     * @param me where the camper is
     * @param radiusKm how far they want to look
     * @param alwaysShow id of a campsite to keep even outside the radius, or null
     * @return the campsites in range with their distances
     */
    fun nearby(campsites: List<Campsite>, me: Location, radiusKm: Int, alwaysShow: String? = null): List<Nearby> =
        campsites.mapNotNull { site ->
            val pin = runCatching { site.mapLocation() }.getOrNull() ?: return@mapNotNull null
            Nearby(site, distanceKm(me, pin))
        }.filter { it.km <= radiusKm || it.campsite.id == alwaysShow }
            .sortedBy { it.km }

    // see [34.a] in Citation.md
    /**
     * how far away a campsite is for its card
     *
     * @param km the distance
     * @return eg 850 m away under a km, 4.2 km away under 10 km, otherwise 38 km away
     */
    fun distanceText(km: Double): String = when {
        km < 1 -> "${(km * 1000).roundToInt()} m away"
        km < 10 -> String.format(Locale.US, "%.1f km away", km)
        else -> "${km.roundToInt()} km away"
    }

    // see [34.a] in Citation.md
    /**
     * how close the map looks so the whole radius fits on screen
     *
     * @param radiusKm the radius picked
     * @return an osmdroid zoom level
     */
    fun zoomFor(radiusKm: Int): Double = when {
        radiusKm <= 10 -> 11.0
        radiusKm <= 25 -> 10.0
        radiusKm <= 50 -> 9.0
        radiusKm <= 100 -> 8.0
        else -> 7.0
    }

    // see [34.a] in Citation.md
    /**
     * the line under the map when it knows where the camper is
     *
     * @param count campsites inside the radius
     * @param radiusKm the radius picked
     * @return eg 3 campsites within 50 km
     */
    fun nearbyCountText(count: Int, radiusKm: Int): String = when (count) {
        0 -> "No campsites within $radiusKm km, try a bigger distance"
        1 -> "1 campsite within $radiusKm km"
        else -> "$count campsites within $radiusKm km"
    }

    /**
     * loads every campsite that has a pin for the Map screen
     *
     * @param onResult gets them sorted by name
     */
    fun onMap(onResult: (List<Campsite>) -> Unit) {
        model.getAllCampsites { onResult(withPins(it)) }
    }

    /**
     * the campsites that can go on the map
     *
     * @param campsites any campsites
     * @return the ones with a pin, sorted by name
     */
    fun withPins(campsites: List<Campsite>): List<Campsite> =
        campsites.filter { runCatching { it.mapLocation() }.getOrNull() != null }.sortedBy { it.name.lowercase() }

    /**
     * the middle of a group of pins so the map can start looking at all of them
     *
     * @param campsites campsites with pins, others are skipped
     * @return the average of their pins, or [DEFAULT_CENTER] if none have one
     */
    fun centerOf(campsites: List<Campsite>): Location {
        val pins = campsites.mapNotNull { runCatching { it.mapLocation() }.getOrNull() }
        if (pins.isEmpty()) return DEFAULT_CENTER
        return Location(pins.map { it.latitude }.average(), pins.map { it.longitude }.average(), "Campsites")
    }

    /**
     * which campsite the Map screen should open on, then forgets it so the next visit shows everything
     *
     * @param campsites the campsites on the map
     * @return the one picked from its details page, or null to show them all
     */
    fun takeFocus(campsites: List<Campsite>): Campsite? {
        val id = model.mapFocusCampsiteId
        model.mapFocusCampsiteId = ""
        return campsites.firstOrNull { it.id == id }
    }

    /**
     * opens the Map screen looking at one campsite, eg from its details page
     *
     * @param campsite the campsite to look at
     * @param navController opens the map
     */
    fun viewOnMap(campsite: Campsite, navController: NavController) {
        model.mapFocusCampsiteId = campsite.id
        navController.navigate(Routes.MAP)
    }

    /**
     * opens the details page for a campsite picked on the map
     *
     * @param campsite the campsite tapped
     * @param navController opens the details page
     */
    fun viewCampsite(campsite: Campsite, navController: NavController) {
        model.settTempCampsite(campsite)
        navController.navigate(Routes.CAMPSITE_DETAILS)
    }

    /**
     * a pin written out for the owner to check, eg 53.54610, -113.49380
     *
     * @param latitude the pins latitude
     * @param longitude the pins longitude
     * @return both to 5 decimal places, about a metre
     */
    fun coordinatesText(latitude: Double, longitude: Double): String =
        String.format(Locale.US, "%.5f, %.5f", latitude, longitude)

    /**
     * how many campsites are on the map, for the line under it
     *
     * @param count campsites with pins
     * @return eg 3 campsites on the map
     */
    fun countText(count: Int): String = when (count) {
        0 -> "No campsites have a map location yet"
        1 -> "1 campsite on the map"
        else -> "$count campsites on the map"
    }
}
