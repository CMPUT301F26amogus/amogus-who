package com.example.code.controllers

import Model
import com.example.code.model.Campsite
import com.example.code.model.EntrantReservation
import com.example.code.model.Reservation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// see [35.a] in Citation.md
/**
 * tests putting the campers stays on the reservation map (wow factor reservation map)
 * drawing the map is tested in the app
 */
class ReservationMapTest {
    // the model is lazy about firebase so this doesnt need it running
    private val controller = EntrantReservationsController(Model())

    private val lake = Campsite(id = "lake", ownerId = "o", name = "Lakeside Site 4", latitude = 52.3, longitude = -114.1)
    private val pine = Campsite(id = "pine", ownerId = "o", name = "Pine Ridge Site 12", latitude = 52.87, longitude = -118.08)
    private val birch = Campsite(id = "birch", ownerId = "o", name = "Birch Hollow Site 2")

    private fun stay(id: String, site: Campsite?, checkIn: String, checkOut: String) =
        EntrantReservation(Reservation(id = id, campsiteId = site?.id ?: "gone", entrantId = "me", checkIn = checkIn, checkOut = checkOut), site)

    @Test
    fun staysAtTheSameCampsiteShareOnePin() {
        val groups = controller.staysByCampsite(
            current = listOf(stay("a", lake, "2027-06-01", "2027-06-03")),
            previous = listOf(stay("b", lake, "2026-06-01", "2026-06-03")),
        )
        assertEquals(1, groups.size)
        assertEquals(listOf("a", "b"), groups.single().stays.map { it.entry.reservation.id })
        assertTrue(groups.single().upcoming)
    }

    @Test
    fun upcomingCampsitesComeFirstSoonestFirst() {
        val groups = controller.staysByCampsite(
            current = listOf(stay("later", pine, "2027-08-01", "2027-08-03"), stay("soon", lake, "2027-06-01", "2027-06-03")),
            previous = listOf(stay("old", birch, "2026-05-01", "2026-05-03")),
        )
        assertEquals(listOf("lake", "pine", "birch"), groups.map { it.campsite.id })
        assertFalse(groups.last().upcoming)
    }

    @Test
    fun pastCampsitesAreLatestFirst() {
        val groups = controller.staysByCampsite(
            current = emptyList(),
            previous = listOf(stay("older", lake, "2025-06-01", "2025-06-03"), stay("newer", pine, "2026-06-01", "2026-06-03")),
        )
        assertEquals(listOf("pine", "lake"), groups.map { it.campsite.id })
    }

    @Test
    fun staysAtDeletedCampsitesAreLeftOut() {
        val groups = controller.staysByCampsite(listOf(stay("x", null, "2027-06-01", "2027-06-03")), emptyList())
        assertTrue(groups.isEmpty())
    }

    @Test
    fun campsitesWithoutAPinHaveNoLocation() {
        val groups = controller.staysByCampsite(listOf(stay("a", birch, "2027-06-01", "2027-06-03")), emptyList())
        assertNull(groups.single().location())
        assertEquals(52.3, controller.staysByCampsite(listOf(stay("b", lake, "2027-06-01", "2027-06-03")), emptyList())
            .single().location()!!.latitude, 0.0)
    }

    @Test
    fun stayTextSaysUpcomingOrPastWithDates() {
        val groups = controller.staysByCampsite(
            current = listOf(stay("a", lake, "2027-06-01", "2027-06-03")),
            previous = listOf(stay("b", pine, "2026-05-10", "2026-05-12")),
        )
        assertEquals("Upcoming 06/01/27 to 06/03/27", controller.stayText(groups[0].stays.single()))
        assertEquals("Past 05/10/26 to 05/12/26", controller.stayText(groups[1].stays.single()))
    }

    @Test
    fun countLineMentionsCampsitesOffTheMap() {
        assertEquals("No reservations to show yet", controller.mapCountText(0, 0))
        assertEquals("None of your campsites are on the map yet", controller.mapCountText(0, 2))
        assertEquals("1 campsite on the map", controller.mapCountText(1, 0))
        assertEquals("2 campsites on the map, 1 without a map location", controller.mapCountText(2, 1))
    }
}
