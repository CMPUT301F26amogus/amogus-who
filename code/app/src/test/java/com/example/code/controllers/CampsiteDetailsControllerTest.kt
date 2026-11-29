package com.example.code.controllers

import Model
import com.example.code.model.Lottery
import com.example.code.model.LotteryStatus
import org.junit.Assert.assertEquals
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
