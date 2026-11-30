package com.example.code.controllers

import Model
import com.example.code.model.Campsite
import com.example.code.model.Location
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

// see [33.a] in Citation.md
/**
 * tests picking which campsites go on the map and where it looks (US 02.01.02)
 * loading from firestore and drawing the map are tested in the app
 */
class MapControllerTest {
    // the model is lazy about firebase so this doesnt need it running
    private val model = Model()
    private val controller = MapController(model)

    private fun site(id: String, name: String, lat: Double? = null, lng: Double? = null) =
        Campsite(id = id, ownerId = "owner", name = name, latitude = lat, longitude = lng)

    @Test
    fun onlyCampsitesWithPinsGoOnTheMap() {
        val pinned = site("a", "Pine Ridge", 53.0, -117.0)
        val noPin = site("b", "Birch Hollow")
        assertEquals(listOf(pinned), controller.withPins(listOf(noPin, pinned)))
    }

    @Test
    fun mapCampsitesAreSortedByName() {
        val lake = site("l", "lakeside", 52.3, -114.1)
        val aspen = site("a", "Aspen Grove", 51.0, -115.0)
        assertEquals(listOf("Aspen Grove", "lakeside"), controller.withPins(listOf(lake, aspen)).map { it.name })
    }

    @Test
    fun mapLooksAtTheMiddleOfThePins() {
        val center = controller.centerOf(listOf(site("a", "A", 50.0, -110.0), site("b", "B", 54.0, -114.0)))
        assertEquals(52.0, center.latitude, 0.0001)
        assertEquals(-112.0, center.longitude, 0.0001)
    }

    @Test
    fun mapWithNoPinsLooksAtEdmonton() {
        assertEquals(MapController.DEFAULT_CENTER, controller.centerOf(listOf(site("b", "Birch Hollow"))))
        assertEquals(MapController.DEFAULT_CENTER, controller.centerOf(emptyList()))
    }

    @Test
    fun mapOpensOnThePickedCampsiteOnce() {
        val pine = site("pine", "Pine Ridge", 53.0, -117.0)
        model.mapFocusCampsiteId = "pine"
        assertEquals(pine, controller.takeFocus(listOf(pine)))
        // the next time the map opens it shows everything
        assertNull(controller.takeFocus(listOf(pine)))
    }

    @Test
    fun pickedCampsiteWithoutAPinShowsEverything() {
        model.mapFocusCampsiteId = "gone"
        assertNull(controller.takeFocus(listOf(site("pine", "Pine Ridge", 53.0, -117.0))))
        assertEquals("", model.mapFocusCampsiteId)
    }

    @Test
    fun coordinatesAreWrittenToFiveDecimals() {
        assertEquals("53.54610, -113.49380", controller.coordinatesText(53.5461, -113.4938))
    }

    @Test
    fun countLineSaysHowManyAreOnTheMap() {
        assertEquals("No campsites have a map location yet", controller.countText(0))
        assertEquals("1 campsite on the map", controller.countText(1))
        assertEquals("4 campsites on the map", controller.countText(4))
    }

    // see [34.a] in Citation.md
    private val edmonton = Location(53.5461, -113.4938, "You")
    private val stAlbert = site("stalbert", "St Albert Site", 53.6305, -113.6256)
    private val elkIsland = site("elk", "Elk Island Site", 53.5994, -112.8237)
    private val redDeer = site("reddeer", "Red Deer Site", 52.2690, -113.8116)
    private val jasper = site("jasper", "Jasper Site", 52.8737, -118.0814)

    @Test
    fun distanceMatchesRealDistances() {
        assertEquals(280.9, controller.distanceKm(edmonton, Location(51.0447, -114.0719, "Calgary")), 1.0)
        assertEquals(143.6, controller.distanceKm(edmonton, redDeer.mapLocation()!!), 1.0)
        assertEquals(0.0, controller.distanceKm(edmonton, edmonton), 0.0001)
    }

    @Test
    fun nearbyOnlyHasCampsitesInsideTheRadiusNearestFirst() {
        val near = controller.nearby(listOf(redDeer, elkIsland, jasper, stAlbert), edmonton, 50)
        assertEquals(listOf("stalbert", "elk"), near.map { it.campsite.id })
        assertEquals(12.8, near[0].km, 0.5)
    }

    @Test
    fun biggerRadiusFindsFurtherCampsites() {
        val near = controller.nearby(listOf(redDeer, elkIsland, jasper, stAlbert), edmonton, 250)
        assertEquals(listOf("stalbert", "elk", "reddeer"), near.map { it.campsite.id })
    }

    @Test
    fun campsitePickedFromItsDetailsStaysOnTheMap() {
        val near = controller.nearby(listOf(jasper, stAlbert), edmonton, 10, alwaysShow = "jasper")
        assertEquals(listOf("jasper"), near.map { it.campsite.id })
    }

    @Test
    fun campsitesWithoutPinsArentNearby() {
        assertEquals(emptyList<MapController.Nearby>(), controller.nearby(listOf(site("b", "Birch Hollow")), edmonton, 250))
    }

    @Test
    fun distanceIsWrittenForTheCard() {
        assertEquals("850 m away", controller.distanceText(0.85))
        assertEquals("4.2 km away", controller.distanceText(4.24))
        assertEquals("38 km away", controller.distanceText(38.4))
    }

    @Test
    fun biggerRadiusZoomsOut() {
        val zooms = MapController.RADII_KM.map { controller.zoomFor(it) }
        assertEquals(zooms.sortedDescending(), zooms)
    }

    @Test
    fun nearbyCountLineSaysTheRadius() {
        assertEquals("No campsites within 10 km, try a bigger distance", controller.nearbyCountText(0, 10))
        assertEquals("1 campsite within 25 km", controller.nearbyCountText(1, 25))
        assertEquals("3 campsites within 50 km", controller.nearbyCountText(3, 50))
    }
}
