package com.example.code.model

import java.time.LocalDateTime

/**
 * one row of the admins message log (US 03.12.01)
 *
 * a message only keeps ids so the model fills in the names when it loads the log
 *
 * @property message the message the owner sent
 * @property ownerName name of the campsite owner who sent it, or their id if their profile is gone
 * @property entrantName name of the entrant who reserved and got it, or their id if their profile is gone
 * @property campsiteName the campsite the reservation is at
 */
data class MessageLog(
    val message: Message,
    val ownerName: String,
    val entrantName: String,
    val campsiteName: String,
) {
    /** when it was sent or null if the saved time cant be read */
    val sentAt: LocalDateTime?
        get() = runCatching { LocalDateTime.parse(message.timestamp) }.getOrNull()

    /**
     * checks if a search matches the owner, the entrant, the campsite or what the message said
     *
     * @param query what the admin typed, blank matches everything
     * @return true if any of them contains the query ignoring case
     */
    fun matches(query: String): Boolean {
        val q = query.trim()
        return q.isEmpty() ||
            ownerName.contains(q, ignoreCase = true) ||
            entrantName.contains(q, ignoreCase = true) ||
            campsiteName.contains(q, ignoreCase = true) ||
            message.contents.contains(q, ignoreCase = true)
    }
}
