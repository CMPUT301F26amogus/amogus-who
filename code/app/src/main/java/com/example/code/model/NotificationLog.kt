package com.example.code.model

import java.time.LocalDateTime

// see [22.a] in Citation.md
/**
 * one row of the admins notification log (US 03.08.01)
 *
 * the notification only keeps ids so the model fills in the names when it loads the log
 *
 * @property notification the notification that was sent or held back
 * @property recipientName name of who it went to or their id if their profile is gone
 * @property about the campsite or lottery it was about or blank if it wasnt about one
 */
data class NotificationLog(
    val notification: Notification,
    val recipientName: String,
    val about: String,
) {
    /** when it was sent or null if the saved time cant be read */
    val sentAt: LocalDateTime?
        get() = runCatching { LocalDateTime.parse(notification.timestamp) }.getOrNull()

    /**
     * checks if a search matches who it went to or what campsite it was about
     *
     * @param query what the admin typed, blank matches everything
     * @return true if the recipient or campsite contains the query ignoring case
     */
    fun matches(query: String): Boolean {
        val q = query.trim()
        return q.isEmpty() || recipientName.contains(q, ignoreCase = true) || about.contains(q, ignoreCase = true)
    }
}
