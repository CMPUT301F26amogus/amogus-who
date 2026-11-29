package com.example.code.controllers

import Model
import com.example.code.model.Lottery
import com.example.code.model.LotteryStatus
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Tests the checks OwnerLotteriesController does before notifying a lottery's
 * waitlist (US 02.10.01). Sending goes to Firestore, so that's tested in the app.
 */
class OwnerLotteriesControllerTest {
    private val controller = OwnerLotteriesController(Model())

    @Test
    fun blankMessageIsNotSent() {
        var result: String? = null
        controller.onNotifyWaitlist(Lottery(id = "lot-1"), "   ") { result = it }
        assertEquals("Please write a message first", result)
    }

    @Test
    fun unsavedLotteryCantBeNotified() {
        var result: String? = null
        controller.onNotifyWaitlist(Lottery(), "Reminder: draw is Friday") { result = it }
        assertEquals("This lottery hasn't been saved yet", result)
    }

    @Test
    fun drawnLotteryCantBeNotified() {
        var result: String? = null
        val drawn = Lottery(id = "lot-1", status = LotteryStatus.DRAWN)
        controller.onNotifyWaitlist(drawn, "Reminder: draw is Friday") { result = it }
        assertEquals("This lottery has already been drawn", result)
    }
}
