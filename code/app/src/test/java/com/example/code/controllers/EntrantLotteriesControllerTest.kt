package com.example.code.controllers

import Model
import com.example.code.model.EntryStatus
import com.example.code.model.Lottery
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

// see [39.a] in Citation.md
/**
 * tests what the cards on the campers lotteries screen say and their order
 * loading the lotteries is from firestore so thats tested in the app
 */
class EntrantLotteriesControllerTest {
    // the model is lazy about firebase so this doesnt need it running
    private val controller = EntrantLotteriesController(Model())
    private val today = LocalDate.of(2027, 4, 15)

    private fun lottery(id: String, regEnd: String = "2027-04-20", bookStart: String = "2027-05-01") = Lottery(
        id = id,
        registrationStart = LocalDate.parse(regEnd).minusDays(10).toString(),
        registrationEnd = regEnd,
        bookingStart = bookStart,
        bookingEnd = LocalDate.parse(bookStart).plusDays(10).toString(),
    )

    @Test
    fun chipSaysWhereTheyStand() {
        val open = lottery("a")
        assertEquals("You won!", controller.statusText(EntryStatus.SELECTED, open, today))
        assertEquals("Reserved", controller.statusText(EntryStatus.RESERVED, open, today))
        assertEquals("Declined", controller.statusText(EntryStatus.DECLINED, open, today))
        assertEquals("Not picked", controller.statusText(EntryStatus.NOT_SELECTED, open, today))
    }

    @Test
    fun waitingChipChangesOnceRegistrationCloses() {
        assertEquals("On the waitlist", controller.statusText(EntryStatus.WAITING, lottery("a"), today))
        assertEquals("Waiting for the draw", controller.statusText(EntryStatus.WAITING, lottery("a", regEnd = "2027-04-15"), today))
    }

    @Test
    fun drawDateSaysIfItsComingOrDone() {
        assertEquals("Draws Apr 20, 2027", controller.drawText(lottery("a"), today))
        assertEquals("Drawn Apr 10, 2027", controller.drawText(lottery("a", regEnd = "2027-04-10"), today))
        assertEquals("", controller.drawText(Lottery(id = "blank"), today))
    }

    @Test
    fun winsComeFirstThenTheSoonestDraw() {
        val late = lottery("late", regEnd = "2027-04-28")
        val soon = lottery("soon", regEnd = "2027-04-18")
        val won = lottery("won", regEnd = "2027-04-30")
        val statuses = mapOf("late" to EntryStatus.WAITING, "soon" to EntryStatus.WAITING, "won" to EntryStatus.SELECTED)
        assertEquals(listOf("won", "soon", "late"), controller.currentOrder(listOf(late, soon, won), statuses).map { it.id })
    }

    @Test
    fun finishedLotteriesShowTheLatestStayFirst() {
        val old = lottery("old", regEnd = "2026-04-01", bookStart = "2026-05-01")
        val new = lottery("new", regEnd = "2027-04-01", bookStart = "2027-05-01")
        assertEquals(listOf("new", "old"), controller.previousOrder(listOf(old, new)).map { it.id })
    }
}
