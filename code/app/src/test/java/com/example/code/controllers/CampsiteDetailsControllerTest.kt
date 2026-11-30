package com.example.code.controllers

import Model
import com.example.code.model.EntryStatus
import com.example.code.model.Lottery
import com.example.code.model.LotteryStatus
import com.example.code.model.WaitlistEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * Tests the messages CampsiteDetailsController gives when someone can't join a
 * lottery (US 01.02.01, 02.05.01). Joining itself goes to Firestore, so it's
 * tested in the app.
 */
class CampsiteDetailsControllerTest {
    private val controller = CampsiteDetailsController(Model())
    private val today = LocalDate.now()

    private fun lottery(
        start: LocalDate,
        end: LocalDate,
        status: LotteryStatus = LotteryStatus.OPEN,
    ) = Lottery(
        id = "lot-1",
        registrationStart = start.toString(),
        registrationEnd = end.toString(),
        status = status,
    )

    // a lottery for the list tests, open from start to end with whoever is on its waitlist
    private fun listed(
        id: String,
        start: LocalDate,
        end: LocalDate,
        status: LotteryStatus = LotteryStatus.OPEN,
        waitlist: List<WaitlistEntry> = emptyList(),
    ) = Lottery(
        id = id,
        registrationStart = start.toString(),
        registrationEnd = end.toString(),
        status = status,
        waitlist = waitlist,
    )

    private val me = "me"
    private val day = LocalDate.of(2026, 11, 30)

    @Test
    fun openLotteriesAreListedClosingSoonestFirst() {
        val later = listed("later", day.minusDays(2), day.plusDays(9))
        val sooner = listed("sooner", day.minusDays(2), day.plusDays(3))
        assertEquals(listOf("sooner", "later"), controller.lotteriesToShow(listOf(later, sooner), me, day).map { it.id })
    }

    @Test
    fun lotteriesOutsideRegistrationAreLeftOut() {
        val notYet = listed("notYet", day.plusDays(2), day.plusDays(9))
        val closed = listed("closed", day.minusDays(9), day.minusDays(2))
        val drawn = listed("drawn", day.minusDays(2), day.plusDays(3), LotteryStatus.DRAWN)
        assertTrue(controller.lotteriesToShow(listOf(notYet, closed, drawn), me, day).isEmpty())
    }

    @Test
    fun aLotteryImWaitingInStaysAfterRegistrationCloses() {
        val closed = listed(
            "closed", day.minusDays(9), day.minusDays(2),
            waitlist = listOf(WaitlistEntry(deviceId = me, lotteryId = "closed", status = EntryStatus.WAITING)),
        )
        assertEquals(listOf("closed"), controller.lotteriesToShow(listOf(closed), me, day).map { it.id })
    }

    @Test
    fun aLotteryILostDoesntStay() {
        val lost = listed(
            "lost", day.minusDays(9), day.minusDays(2), LotteryStatus.DRAWN,
            waitlist = listOf(WaitlistEntry(deviceId = me, lotteryId = "lost", status = EntryStatus.NOT_SELECTED)),
        )
        assertTrue(controller.lotteriesToShow(listOf(lost), me, day).isEmpty())
    }

    @Test
    fun lotteryImInFindsTheOneImOn() {
        val other = listed("other", day.minusDays(2), day.plusDays(3))
        val mine = listed(
            "mine", day.minusDays(2), day.plusDays(3),
            waitlist = listOf(WaitlistEntry(deviceId = me, lotteryId = "mine")),
        )
        assertEquals("mine", controller.lotteryImIn(listOf(other, mine), me))
        assertEquals("", controller.lotteryImIn(listOf(other), me))
    }

    private fun joinMessage(lottery: Lottery): String? {
        var message: String? = null
        controller.joinLottery(lottery) { message = it }
        return message
    }

    @Test
    fun noLotteryOnTheCampsite() {
        assertEquals("This campsite has no lottery yet", joinMessage(Lottery()))
    }

    @Test
    fun cantJoinADrawnLottery() {
        val drawn = lottery(today.minusDays(5), today.plusDays(5), LotteryStatus.DRAWN)
        assertEquals("This lottery has already been drawn", joinMessage(drawn))
    }

    @Test
    fun cantJoinBeforeRegistrationOpens() {
        val start = today.plusDays(3)
        val later = lottery(start, today.plusDays(7))
        assertEquals("Registration opens on $start", joinMessage(later))
    }

    @Test
    fun cantJoinAfterRegistrationCloses() {
        val end = today.minusDays(1)
        val closed = lottery(today.minusDays(10), end)
        assertEquals("Registration closed on $end", joinMessage(closed))
    }

    @Test
    fun registrationClosesOnItsEndDate() {
        // the end date is the first day it's closed, the same day it gets drawn
        val closed = lottery(today.minusDays(10), today)
        assertEquals("Registration closed on $today", joinMessage(closed))
    }
}
