package com.example.code.model

/**
 * a notification sent to one user
 *
 * admins can see all of them in the log (US 03.08.01) including ones held back because
 * the user turned notifications off, those are saved with delivered false and the user never sees them
 *
 * @property id unique id for this notification
 * @property entrantId device id of who gets it
 * @property ownerId device id of the owner who sent it or blank if the app sent it
 * @property content what it says
 * @property timestamp when it was sent as YYYY-MM-DDTHH:MM:SS eg 2020-06-07T17:38:21
 * @property lotteryId the lottery its about or blank if its not about one
 * @property type what its about so the log can be filtered, also decides if it has buttons, older ones are INFO
 * @property delivered false if the user had notifications off so it was only logged
 * @property campsiteName the campsite its about or blank if the sender didnt know one
 * @property campsiteId the campsite a lottery invite is for, blank for other types
 */
data class Notification(
    var id: String = "",
    var entrantId: String = "",
    var ownerId: String = "",
    var content: String = "",
    var timestamp: String = "",
    var lotteryId: String = "",
    // old notifications in firestore dont have these so they load as plain INFO ones
    var type: NotificationType = NotificationType.INFO, // see [22.a] in Citation.md
    var delivered: Boolean = true,
    var campsiteName: String = "",
    var campsiteId: String = "",
)
