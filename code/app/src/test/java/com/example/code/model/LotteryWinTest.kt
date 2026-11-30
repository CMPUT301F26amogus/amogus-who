package com.example.code.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

// US 01.04.01 01.04.02 01.04.03 only a winner who hasnt answered yet can reserve or decline
// see [14.a] in Citation.md
class LotteryWinTest {

    private fun lottery(status: EntryStatus?, bookingStart: String = "2027-04-10", bookingEnd: String = "2027-04-20") =
        Lottery(
            id = "lottery-1",
            campsiteIds = listOf("site-1", "site-2"),
            registrationStart = "2027-03-01",
            registrationEnd = "2027-04-01",
            bookingStart = bookingStart,
            bookingEnd = bookingEnd,
            numWinners = 1,
            waitlist = listOfNotNull(
                WaitlistEntry(deviceId = "someone-else", lotteryId = "lottery-1", status = EntryStatus.NOT_SELECTED),
                status?.let { WaitlistEntry(deviceId = "me", lotteryId = "lottery-1", status = it) },
            ),
        )

    private val duringBooking = LocalDate.of(2027, 4, 15)

    @Test
    fun entryFor_findsTheirEntry() {
        assertEquals(EntryStatus.SELECTED, lottery(EntryStatus.SELECTED).entryFor("me")?.status)
        assertNull(lottery(null).entryFor("me"))
    }

    @Test
    fun winner_canReserveAndDecline() {
        val won = lottery(EntryStatus.SELECTED)
        assertNull(won.whyNotAWinner("me"))
        assertNull(won.whyCantReserve("me", duringBooking))
    }

    @Test
    fun notAWinner_cantReserveOrDecline() {
        for (status in listOf(null, EntryStatus.WAITING, EntryStatus.NOT_SELECTED)) {
            assertEquals("Only lottery winners can do that", lottery(status).whyNotAWinner("me"))
            assertEquals("Only lottery winners can do that", lottery(status).whyCantReserve("me", duringBooking))
        }
    }

    @Test
    fun alreadyAnswered_cantAnswerAgain() {
        assertEquals(
            "You already reserved a campsite from this lottery",
            lottery(EntryStatus.RESERVED).whyCantReserve("me", duringBooking),
        )
        assertEquals("You already declined this lottery", lottery(EntryStatus.DECLINED).whyNotAWinner("me"))
    }

    // see [37.a] in Citation.md
    // the booking period is when they stay so they can book as soon as theyre drawn
    @Test
    fun reserving_worksBeforeTheStayStarts() {
        val won = lottery(EntryStatus.SELECTED)
        assertNull(won.whyCantReserve("me", LocalDate.of(2027, 4, 2)))
        assertNull(won.whyCantReserve("me", LocalDate.of(2027, 4, 19)))
    }

    // see [37.a] in Citation.md
    @Test
    fun reserving_closesOnTheLastCheckOutDay() {
        val won = lottery(EntryStatus.SELECTED)
        // no night is left to stay once the last check out day comes
        assertEquals("Booking for this lottery has closed", won.whyCantReserve("me", LocalDate.of(2027, 4, 20)))
        // declining still works after since they can change their mind any time
        assertNull(won.whyNotAWinner("me"))
    }

    // see [37.a] in Citation.md
    // the booking period is the nights a winner can pick, april 10 to the april 20 check out
    private val before = LocalDate.of(2027, 4, 2)

    @Test
    fun bookingSchedule_freeDatesInsideThePeriodAreFine() {
        val schedule = lottery(EntryStatus.SELECTED).bookingSchedule()
        assertTrue(schedule.canBook(DateRange("2027-04-12", "2027-04-15"), emptyList(), before))
        // ending on the last check out day is fine too
        assertTrue(schedule.canBook(DateRange("2027-04-18", "2027-04-20"), emptyList(), before))
    }

    @Test
    fun bookingSchedule_outsideThePeriodIsRefused() {
        val schedule = lottery(EntryStatus.SELECTED).bookingSchedule()
        assertFalse(schedule.canBook(DateRange("2027-04-08", "2027-04-11"), emptyList(), before))
        assertFalse(schedule.canBook(DateRange("2027-04-19", "2027-04-21"), emptyList(), before))
    }

    @Test
    fun bookingSchedule_bookedNightsAreTakenButBackToBackIsFine() {
        val schedule = lottery(EntryStatus.SELECTED).bookingSchedule()
        val booked = listOf(DateRange("2027-04-13", "2027-04-15"))
        assertFalse(schedule.canBook(DateRange("2027-04-12", "2027-04-14"), booked, before))
        assertTrue(schedule.canBook(DateRange("2027-04-15", "2027-04-17"), booked, before))
        assertEquals(
            listOf(DateRange("2027-04-10", "2027-04-13"), DateRange("2027-04-15", "2027-04-20")),
            schedule.freeStays(booked, before),
        )
    }

    @Test
    fun bookingSchedule_noPeriodHasNothingToBook() {
        val schedule = lottery(EntryStatus.SELECTED, bookingStart = "", bookingEnd = "").bookingSchedule()
        assertTrue(schedule.freeStays(emptyList(), before).isEmpty())
    }

    @Test
    fun noBookingPeriod_canReserveAnyTime() {
        val won = lottery(EntryStatus.SELECTED, bookingStart = "", bookingEnd = "")
        assertNull(won.whyCantReserve("me", LocalDate.of(2030, 1, 1)))
    }

    @Test // this test was written by Copilot [7]
    fun registrationStatus_changesAtRegistrationStart() {
        val lottery = Lottery(
            registrationStart = "2027-03-01",
            registrationEnd = "2027-04-01",
        )

        assertEquals(LotteryStatus.INACTIVE, lottery.registrationStatusOn(LocalDate.of(2027, 2, 28)))
        assertEquals(LotteryStatus.OPEN, lottery.registrationStatusOn(LocalDate.of(2027, 3, 1)))
        assertEquals(LotteryStatus.OPEN, lottery.registrationStatusOn(LocalDate.of(2027, 3, 2)))
    }
}
