package com.example.code.model

import java.time.Instant

/**
 * a notification sent to one or more users
 *
 * admins can see all of them in the log
 *
 * @property id unique id for this notification
 * @property senderId device id of who sent it
 * @property recipientIds device ids of who gets it
 * @property message what it says
 * @property sentAt when it was sent
 * @property lotteryId the lottery its about or null if its not about one
 * @property notificationType what kind of notification it is, the view shows LOTTERY_INVITE with accept and reject buttons
 * @property campsiteId for a LOTTERY_INVITE, the invited owner's campsite to add to the lottery
 */
data class Notification(
    var id: String = "",
    var entrantId: String = "",
    var ownerId: String = "",
    var content: String = "",
    var timestamp: String = "", // Timestamp in format YYYY-MM-DDTHH:MM:SS, example: 2020-06-07T17:38:21
    var lotteryId: String = "",
    var notificationType: NotificationType = NotificationType.INFO,
    var campsiteId: String = "", // the campsite a LOTTERY_INVITE asks the owner to add, blank otherwise
){
    // maybe make timestamp into a temp constructor parameter to create a timestamp checker

}
