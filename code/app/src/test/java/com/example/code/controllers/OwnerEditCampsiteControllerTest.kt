package com.example.code.controllers

import Model
import org.junit.Assert.assertEquals
import com.example.code.model.Campsite
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

// see [28.a] in Citation.md
/**
 * tests checking and saving the booking period on the add and edit campsite screen (US 02.04.04)
 * saving goes to firestore so thats tested in the app
 */
class OwnerEditCampsiteControllerTest {
    // the model is lazy about firebase so this doesnt need it running
    private val controller = OwnerEditCampsiteController(Model())
    private val today = LocalDate.of(2026, 11, 29)

    @Test
    fun realPeriodIsFine() {
        assertNull(controller.bookingPeriodError("06012027", "06302027", today))
    }

    @Test
    fun savedDatesAreFineToo() {
        assertNull(controller.bookingPeriodError("2027-06-01", "2027-06-30", today))
    }

    @Test
    fun blankBoxesAreRefused() {
        assertEquals("Enter when bookings open", controller.bookingPeriodError("", "06302027", today))
        assertEquals("Enter when bookings end", controller.bookingPeriodError("06012027", "  ", today))
    }

    @Test
    fun unreadableDatesAreRefused() {
        assertEquals("Bookings Open should look like MM/DD/YYYY", controller.bookingPeriodError("13012027", "06302027", today))
        assertEquals("Bookings End should look like MM/DD/YYYY", controller.bookingPeriodError("06012027", "0630", today))
    }

    @Test
    fun endHasToBeAfterOpen() {
        val message = "Bookings End has to be after Bookings Open"
        assertEquals(message, controller.bookingPeriodError("06302027", "06012027", today))
        assertEquals(message, controller.bookingPeriodError("06012027", "06012027", today))
    }

    @Test
    fun periodThatAlreadyEndedIsRefused() {
        val message = "Bookings End has to be after today"
        assertEquals(message, controller.bookingPeriodError("10012026", "11012026", today))
        assertEquals(message, controller.bookingPeriodError("11012026", "11292026", today))
    }

    @Test
    fun periodIsSavedAsYearMonthDay() {
        assertEquals(listOf("2027-06-01", "2027-06-30"), controller.bookingPeriod("06012027", "06302027"))
    }

    @Test
    fun savedDateGoesBackInTheBoxAsDigits() {
        assertEquals("06012027", controller.toDateField("2027-06-01"))
    }

    @Test
    fun noSavedDateLeavesTheBoxBlank() {
        assertEquals("", controller.toDateField(""))
        assertEquals("", controller.toDateField(null))
    }

    // see [32.a] in Citation.md
    @Test
    fun pickedPhotoShowsOverTheSavedOne() {
        assertEquals("picked", controller.photoToShow("picked", removed = false, saved = "https://saved"))
    }

    @Test
    fun savedPhotoShowsUntilChanged() {
        assertEquals("https://saved", controller.photoToShow(null, removed = false, saved = "https://saved"))
    }

    @Test
    fun removedPhotoShowsNothing() {
        assertNull(controller.photoToShow(null, removed = true, saved = "https://saved"))
    }

    @Test
    fun noPhotoShowsNothing() {
        assertNull(controller.photoToShow(null, removed = false, saved = null))
        assertNull(controller.photoToShow(null, removed = false, saved = " "))
    }

    // the Tags box [12.h]
    @Test
    fun typedTagsAreSplitOnCommas() {
        assertEquals(listOf("lake", "pets", "fire pit"), controller.tagsFromField("lake, pets, fire pit"))
    }

    @Test
    fun typedTagsAreCleaned() {
        assertEquals(listOf("lake", "pets"), controller.tagsFromField("  LAKE ,, Pets, lake , "))
    }

    @Test
    fun blankTagsBoxSavesNoTags() {
        assertEquals(emptyList<String>(), controller.tagsFromField(""))
        assertEquals(emptyList<String>(), controller.tagsFromField(" , "))
    }

    @Test
    fun savedTagsGoBackInTheBox() {
        assertEquals("lake, pets", controller.toTagsField(listOf("lake", "pets")))
        assertEquals("", controller.toTagsField(emptyList()))
    }

    @Test
    fun tagsSurviveGoingIntoTheBoxAndBack() {
        val saved = listOf("lake", "pets", "fire pit")
        assertEquals(saved, controller.tagsFromField(controller.toTagsField(saved)))
    }

    @Test
    fun campsiteMadeWithTypedTagsCanBeSearched() {
        // what the owner types has to be found by what an entrant types in search
        val campsite = Campsite(name = "Pine Lake", tags = controller.tagsFromField("Lake, Pets"))
        assertTrue(SearchController(Model()).matchesTags(campsite, "pets, LAKE"))
    }

    // see [33.a] in Citation.md
    @Test
    fun movedPinIsSavedAsCoordinates() {
        assertEquals(mapOf("latitude" to 52.87, "longitude" to -118.08), controller.pinUpdates(52.87 to -118.08))
    }

    @Test
    fun noPinLeavesTheMapLocationAlone() {
        assertEquals(emptyMap<String, Any>(), controller.pinUpdates(null))
    }
}
