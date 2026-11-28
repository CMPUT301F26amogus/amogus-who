package com.example.code.model

// see [32] in Citation.md
/**
 * what a notification is about so admins can filter the log by it (US 03.08.01)
 *
 * @property label what the filter chip and the tag on each log row say
 */
enum class NotificationType(val label: String) {
    /** lottery invites and draw results */
    LOTTERY("Lottery"),

    /** a reservation was made or confirmed */
    RESERVATION("Reservation"),

    /** a reservation was cancelled or rejected */
    CANCELLATION("Cancellation"),

    /** an owner messaged everyone on a lottery waitlist */
    WAITLIST("Waitlist"),

    /** someone sent a message about a reservation */
    MESSAGE("Message"),

    /** anything sent before notifications had a type */
    OTHER("Other"),
}
