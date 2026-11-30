package com.example.code.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

// see [33.a] in Citation.md
/**
 * tests the map pin a campsite owner drops (US 02.01.02)
 */
class CampsiteMapLocationTest {
    private fun site(lat: Double?, lng: Double?) =
        Campsite(id = "pine", ownerId = "owner", name = "Pine Ridge Site 12", latitude = lat, longitude = lng)

    @Test
    fun pinIsNamedAfterTheCampsite() {
        val pin = site(52.87, -118.08).mapLocation()!!
        assertEquals(52.87, pin.latitude, 0.0)
        assertEquals(-118.08, pin.longitude, 0.0)
        assertEquals("Pine Ridge Site 12", pin.displayName)
    }

    @Test
    fun campsiteWithoutAPinHasNoMapLocation() {
        assertNull(site(null, null).mapLocation())
    }

    @Test(expected = IllegalArgumentException::class)
    fun pinNeedsBothCoordinates() {
        site(52.87, null)
    }

    @Test(expected = IllegalArgumentException::class)
    fun latitudeHasToBeOnTheMap() {
        site(91.0, -118.0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun longitudeHasToBeOnTheMap() {
        site(52.0, -181.0)
    }

    @Test
    fun edgesOfTheMapAreFine() {
        assertEquals(90.0, site(90.0, 180.0).mapLocation()!!.latitude, 0.0)
    }
}
