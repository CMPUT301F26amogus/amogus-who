package com.example.code.controllers

import Model
import com.example.code.model.Notification
import com.example.code.model.NotificationType
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Tests the notification types and the checks NotificationsController does
 * before answering a lottery invite. Accepting and declining go to Firestore,
 * so those are tested in the app.
 */
class NotificationsControllerTest {
    private val controller = NotificationsController(Model())

    @Test
    fun notificationsAreInfoByDefault() {
        // old notifications in firestore have no type so they have to load as INFO
        val notification = Notification(content = "Your reservation is confirmed")
        assertEquals(NotificationType.INFO, notification.type)
        assertEquals("", notification.campsiteId)
    }

    @Test
    fun cantAcceptAnInfoNotification() {
        var error: String? = null
        controller.onAcceptInvite(Notification(lotteryId = "lot-1", campsiteId = "site-1")) { error = it }
        assertEquals("This notification isn't an invite", error)
    }

    @Test
    fun cantDeclineAnInfoNotification() {
        var error: String? = null
        controller.onDeclineInvite(Notification(lotteryId = "lot-1")) { error = it }
        assertEquals("This notification isn't an invite", error)
    }

    @Test
    fun inviteNeedsItsCampsiteToAccept() {
        val invite = Notification(lotteryId = "lot-1", type = NotificationType.LOTTERY_INVITE)
        var error: String? = null
        controller.onAcceptInvite(invite) { error = it }
        assertEquals("This invite is missing its lottery or campsite", error)
    }

    @Test
    fun inviteNeedsItsCampsiteToDecline() {
        val invite = Notification(lotteryId = "lotto-1", type = NotificationType.LOTTERY_INVITE)
        var error: String? = null
        controller.onDeclineInvite(invite) { error = it }
        assertEquals("This invite is missing its lottery or campsite", error)
    }

    @Test
    fun inviteNeedsItsLotteryToAccept() {
        val invite = Notification(campsiteId = "site-1", type = NotificationType.LOTTERY_INVITE)
        var error: String? = null
        controller.onAcceptInvite(invite) { error = it }
        assertEquals("This invite is missing its lottery or campsite", error)
    }

    @Test
    fun inviteNeedsItsLotteryToDecline() {
        val invite = Notification(campsiteId = "site-1", type = NotificationType.LOTTERY_INVITE)
        var error: String? = null
        controller.onDeclineInvite(invite) { error = it }
        assertEquals("This invite is missing its lottery or campsite", error)
    }
}
