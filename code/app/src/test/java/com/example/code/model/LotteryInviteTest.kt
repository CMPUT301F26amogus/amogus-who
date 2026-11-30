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

    @Test
    fun rejectingNeedsADeviceId() {
        var result: Result<Unit>? = null
        Model().rejectLotteryInvite(lotteryId = "lottery-1") { result = it }
        assertEquals("No device id set", result!!.exceptionOrNull()?.message)
    }
}
