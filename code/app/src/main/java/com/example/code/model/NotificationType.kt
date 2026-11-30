package com.example.code.model

// see [22.a] in Citation.md
/**
 * what a notification is about, admins filter the log by it (US 03.08.01)
 * and the notifications screen uses it to know which ones need buttons
 *
 * LOTTERY_INVITE is another owner asking you to add your campsite to their lottery, it has accept and deny buttons
 * everything else is just a message to read
 *
 * @property label what the filter chip and the tag on each log row say
 */
enum class NotificationType(val label: String) {
    /** lottery draw results and waitlist joins */
    LOTTERY("Lottery"),

    /** another owner inviting you to add your campsite to their lottery, has accept and deny buttons */
    LOTTERY_INVITE("Invite"),

    /** a reservation was made or confirmed */
    RESERVATION("Reservation"),

    /** a reservation was cancelled or rejected */
    CANCELLATION("Cancellation"),

    /** an owner messaged everyone on a lottery waitlist */
    WAITLIST("Waitlist"),

    /** someone sent a message about a reservation */
    MESSAGE("Message"),

    /** a plain message that isnt any of the above, also anything sent before notifications had a type */
    INFO("Other"),
}
