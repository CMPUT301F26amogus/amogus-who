package com.example.code.controllers

import Model
import com.example.code.model.Campsite
import com.example.code.model.DateInput
import com.example.code.model.DateRange
import com.example.code.model.Lottery
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * Tests the search filter rules (US 01.01.02). The Firestore part isn't tested here.
 */
class SearchControllerTest {
    private val controller = SearchController(Model())
    private val dates = DateInput()

    // see [37.a] in Citation.md
    // in a lottery booking June 1 to June 30 2027, with June 10-12 already booked
    private val june = Campsite(
        id = "pine",
        ownerId = "owner",
        name = "Pine Lake",
        location = "Elk Island",
        description = "Quiet lakeside site",
    )
    private val juneLottery = Lottery(
        id = "june",
        campsiteIds = listOf("pine"),
        registrationStart = "2027-04-01",
        registrationEnd = "2027-05-01",
        bookingStart = "2027-06-01",
        bookingEnd = "2027-06-30",
    )
    private val juneBooked = listOf(DateRange("2027-06-10", "2027-06-12"))
    // not in any lottery so nobody can book it
    private val noDates = Campsite(id = "none", ownerId = "owner", name = "No Dates")
    private val beforeJune = LocalDate.of(2027, 5, 1)

    // checks a stay against the june lottery like search does
    private fun isOpen(
        site: Campsite,
        arrival: LocalDate?,
        departure: LocalDate?,
        booked: List<DateRange> = juneBooked,
        today: LocalDate = beforeJune,
        lotteries: List<Lottery> = listOf(juneLottery),
    ) = controller.isOpenFor(site, arrival, departure, booked, lotteries, today)

    @Test
    fun blankNameMatchesEverything() {
        assertTrue(controller.matchesName(june, ""))
    }

    @Test
    fun nameMatchesNameLocationOrDescription() {
        assertTrue(controller.matchesName(june, "pine"))
        assertTrue(controller.matchesName(june, "elk"))
        assertTrue(controller.matchesName(june, "lakeside"))
        assertFalse(controller.matchesName(june, "banff"))
    }

    @Test
    fun noDatesSearchedShowsEveryCampsite() {
        assertTrue(isOpen(june, null, null))
        assertTrue(isOpen(noDates, null, null))
    }

    @Test
    fun stayInsideBookingPeriodIsOpen() {
        assertTrue(isOpen(june, LocalDate.of(2027, 6, 2), LocalDate.of(2027, 6, 5)))
    }

    @Test
    fun stayOutsideBookingPeriodIsNotOpen() {
        assertFalse(isOpen(june, LocalDate.of(2027, 5, 28), LocalDate.of(2027, 6, 3)))
        assertFalse(isOpen(june, LocalDate.of(2027, 6, 28), LocalDate.of(2027, 7, 2)))
    }

    @Test
    fun stayOverlappingABookingIsNotOpen() {
        assertFalse(isOpen(june, LocalDate.of(2027, 6, 9), LocalDate.of(2027, 6, 11)))
    }

    @Test
    fun stayRightAfterABookingIsOpen() {
        // the booking ends the morning of the 12th, so arriving the 12th is fine
        assertTrue(isOpen(june, LocalDate.of(2027, 6, 12), LocalDate.of(2027, 6, 14)))
    }

    // see [37.a] in Citation.md
    @Test
    fun lotteryForAnotherCampsiteDoesntCount() {
        val other = Campsite(id = "other", ownerId = "owner", name = "Other Site")
        assertFalse(isOpen(other, LocalDate.of(2027, 6, 2), LocalDate.of(2027, 6, 5)))
    }

    // see [37.a] in Citation.md
    @Test
    fun anyOfTheCampsitesLotteriesCanCoverTheStay() {
        val july = Lottery(
            id = "july", campsiteIds = listOf("pine"),
            registrationStart = "2027-04-01", registrationEnd = "2027-05-01",
            bookingStart = "2027-07-01", bookingEnd = "2027-07-31",
        )
        val stay = LocalDate.of(2027, 7, 4) to LocalDate.of(2027, 7, 6)
        assertFalse(isOpen(june, stay.first, stay.second))
        assertTrue(isOpen(june, stay.first, stay.second, lotteries = listOf(juneLottery, july)))
    }

    @Test
    fun campsiteWithoutBookingPeriodIsHiddenWhenDatesSearched() {
        assertFalse(isOpen(noDates, LocalDate.of(2027, 6, 2), LocalDate.of(2027, 6, 5)))
    }

    @Test
    fun readsTypedDates() {
        assertEquals(LocalDate.of(2027, 6, 1), dates.toLocalDate("06/01/2027"))
        assertEquals(LocalDate.of(2027, 6, 1), dates.toLocalDate("06012027"))
        assertEquals(LocalDate.of(2027, 6, 1), dates.toLocalDate("06/01/27"))
        assertEquals(LocalDate.of(2027, 6, 1), dates.toLocalDate("2027-06-01"))
    }

    @Test
    fun badDatesAreNull() {
        assertNull(dates.toLocalDate(""))
        assertNull(dates.toLocalDate("13/01/2027"))
        assertNull(dates.toLocalDate("02/30/2027"))
        assertNull(dates.toLocalDate("hello"))
    }

    @Test
    fun savesDatesAsYearMonthDay() {
        assertEquals("2027-06-01", dates.toSaved("06/01/2027"))
        assertEquals("", dates.toSaved(""))
    }

    // see [27.a] in Citation.md
    // reservations live in their own collection so search gets them passed in

    @Test
    fun stayOverlappingAReservationIsNotOpen() {
        val reserved = listOf(DateRange("2027-06-04", "2027-06-06"))
        assertFalse(isOpen(june, LocalDate.of(2027, 6, 3), LocalDate.of(2027, 6, 5), reserved))
    }

    @Test
    fun reservationAtAnotherTimeStaysOpen() {
        val reserved = listOf(DateRange("2027-06-20", "2027-06-22"))
        assertTrue(isOpen(june, LocalDate.of(2027, 6, 3), LocalDate.of(2027, 6, 5), reserved))
    }

    @Test
    fun stayRightAfterAReservationIsOpen() {
        val reserved = listOf(DateRange("2027-06-01", "2027-06-03"))
        assertTrue(isOpen(june, LocalDate.of(2027, 6, 3), LocalDate.of(2027, 6, 5), reserved))
    }

    @Test
    fun pastNightsAreNotOpen() {
        val today = LocalDate.of(2027, 6, 4)
        assertFalse(isOpen(june, LocalDate.of(2027, 6, 2), LocalDate.of(2027, 6, 5), emptyList(), today))
    }

    // searching by tags, the campsite needs every tag typed [11.h]
    private val tagged = Campsite(name = "Tagged", tags = listOf("Lake", "pets", "fire pit"))

    @Test
    fun blankTagsMatchEverything() {
        assertTrue(controller.matchesTags(tagged, ""))
        assertTrue(controller.matchesTags(tagged, " , ,"))
        assertTrue(controller.matchesTags(noDates, ""))
    }

    @Test
    fun oneTagMatches() {
        assertTrue(controller.matchesTags(tagged, "lake"))
        assertFalse(controller.matchesTags(tagged, "beach"))
    }

    @Test
    fun campsiteNeedsEveryTag() {
        assertTrue(controller.matchesTags(tagged, "lake, pets"))
        assertTrue(controller.matchesTags(tagged, "lake,pets,fire pit"))
        assertFalse(controller.matchesTags(tagged, "lake, beach"))
    }

    @Test
    fun tagsIgnoreCapsAndSpaces() {
        assertTrue(controller.matchesTags(tagged, "  LAKE ,Pets  "))
        assertTrue(controller.matchesTags(tagged, "Fire Pit"))
    }

    @Test
    fun campsiteWithoutTagsDoesntMatchATag() {
        assertFalse(controller.matchesTags(noDates, "lake"))
    }
}
