package com.example.code.controllers

import Model
import com.example.code.model.Notification
import com.example.code.model.NotificationType

class NotificationsController(
    private val model: Model
) {
    /**
     * loads the current users notifications newest first
     *
     * this is where reservation and cancellation confirmations show up (US 01.05.01 01.07.02)
     *
     * @param onResult gets the notifications or an empty list if it failed
     */
    fun onNotifications(onResult: (List<Notification>) -> Unit) {
        model.getNotifications(model.currentDeviceId) { onResult(it.reversed()) }
    }

    /**
     * accepts a lottery invite, which adds the owners campsite to the lottery,
     * then deletes the notification since its been answered
     *
     * @param notification the LOTTERY_INVITE notification
     * @param onResult null if it worked, otherwise a message saying why not
     */
    fun onAcceptInvite(notification: Notification, onResult: (String?) -> Unit) {
        if (notification.type != NotificationType.LOTTERY_INVITE) {
            onResult("This notification isn't an invite")
            return
        }
        if (notification.lotteryId.isBlank() || notification.campsiteId.isBlank()) {
            onResult("This invite is missing its lottery or campsite")
            return
        }
        model.acceptLotteryInvite(notification.lotteryId, notification.campsiteId) { result ->
            result.onSuccess {
                model.deleteNotification(notification)
                onResult(null)
            }
            result.onFailure { onResult("Couldn't accept the invite") }
        }
    }

    /**
     * declines a lottery invite then deletes the notification since its been answered
     *
     * @param notification the LOTTERY_INVITE notification
     * @param onResult null if it worked, otherwise a message saying why not
     */
    fun onDeclineInvite(notification: Notification, onResult: (String?) -> Unit) {
        if (notification.type != NotificationType.LOTTERY_INVITE) {
            onResult("This notification isn't an invite")
            return
        }
        if (notification.lotteryId.isBlank()) {
            onResult("This invite is missing its lottery")
            return
        }
        model.declineLotteryInvite(notification.lotteryId) { result ->
            result.onSuccess {
                model.deleteNotification(notification)
                onResult(null)
            }
            result.onFailure { onResult("Couldn't decline the invite") }
        }
    }
}
