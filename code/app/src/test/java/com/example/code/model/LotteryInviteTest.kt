package com.example.code.model

import Model
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests the checks the lottery invite functions do before going to Firestore.
 * Saving and answering invites goes to Firestore, so it's tested in the app.
 */
class LotteryInviteTest {
    private val model = Model().apply { setDeviceInformation("owner-2") }

    @Test
    fun cantInviteYourself() {
        var result: Result<Notification>? = null
        model.inviteOwnerToLottery(lotteryId = "lottery-1", invitedOwnerId = "owner-2", campsiteId = "camp-1") { result = it }
        assertEquals("You cannot invite yourself", result!!.exceptionOrNull()?.message)
    }

    @Test
    fun inviteNeedsALotteryOwnerAndCampsite() {
        val bad = listOf(
            Triple("", "owner-3", "camp-1"),
            Triple("lottery-1", "", "camp-1"),
            Triple("lottery-1", "owner-3", ""),
        )
        for ((lotteryId, ownerId, campsiteId) in bad) {
            var result: Result<Notification>? = null
            model.inviteOwnerToLottery(lotteryId, ownerId, campsiteId) { result = it }
            assertEquals("Lottery ID, owner ID, and campsite ID are required", result!!.exceptionOrNull()?.message)
        }
    }

    @Test
    fun getInviteNeedsALotteryId() {
        var result: Result<Notification?>? = null
        model.getLotteryInvite(lotteryId = "") { result = it }
        assertTrue(result!!.isFailure)
    }

    @Test
    fun acceptingNeedsALotteryAndCampsite() {
        for ((lotteryId, campsiteId) in listOf("" to "camp-1", "lottery-1" to "")) {
            var result: Result<Unit>? = null
            model.acceptLotteryInvite(lotteryId, campsiteId) { result = it }
            assertEquals("Lottery ID and campsite ID are required", result!!.exceptionOrNull()?.message)
        }
    }

    @Test
    fun rejectingNeedsALotteryId() {
        var result: Result<Unit>? = null
        model.rejectLotteryInvite(lotteryId = "") { result = it }
        assertEquals("Lottery ID is required", result!!.exceptionOrNull()?.message)
    }

    @Test                                                                                                    // nat[17]
    fun rejectingNeedsACampsiteId() {                                                                        // nat[17]
        var result: Result<Unit>? = null                                                                     // nat[17]
        model.rejectLotteryInvite(lotteryId = "lottery-1") { result = it }                                   // nat[17]
        assertEquals("Campsite ID is required", result!!.exceptionOrNull()?.message)                         // nat[17]
    }                                                                                                        // nat[17]

    @Test                                                                                                    // nat[17]
    fun creatingRequiresAnOfficialCampsite() {                                                               // nat[17]
        var result: Result<Lottery>? = null                                                                  // nat[17]
        model.createLottery(                                                                                 // nat[17]
            campsiteIds = emptyList(),                                                                       // nat[17]
            pendingCampsiteIds = listOf("camp-1"),                                                           // nat[17]
            registrationStart = "2027-01-01",                                                                // nat[17]
            registrationEnd = "2027-01-02",                                                                  // nat[17]
            bookingStart = "2027-01-03",                                                                     // nat[17]
            bookingEnd = "2027-01-04",                                                                       // nat[17]
            numWinners = 1,                                                                                  // nat[17]
        ) { result = it }                                                                                    // nat[17]
        assertEquals("A lottery needs at least one official campsite", result!!.exceptionOrNull()?.message)  // nat[17]
    }                                                                                                        // nat[17]

    @Test
    fun rejectingNeedsADeviceId() {
        var result: Result<Unit>? = null
        Model().rejectLotteryInvite(lotteryId = "lottery-1") { result = it }
        assertEquals("No device id set", result!!.exceptionOrNull()?.message)
    }
}
