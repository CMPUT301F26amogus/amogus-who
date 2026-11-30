package com.example.code.controllers

import Model
import com.example.code.model.NotificationLog
import com.example.code.model.NotificationType
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

// see [22.a] in Citation.md
/**
 * gets the admins notification log and does the filtering searching and grouping
 * the notification logs screen shows (US 03.08.01)
 *
 * @param model the model to load the log from
 */
class NotificationLogsController(private val model: Model) {

    /**
     * loads every notification the app has sent newest first
     *
     * @param onResult gets the log or an empty list if it failed
     */
    fun onLogs(onResult: (List<NotificationLog>) -> Unit) {
        model.getNotificationLogs(onResult)
    }

    /**
     * keeps the logs that match the picked type and what was typed in the search bar
     *
     * @param logs every log row
     * @param type the picked filter chip or null for all
     * @param query searches the recipient and campsite names, blank keeps everything
     * @return the matching rows in the same order
     */
    fun filter(logs: List<NotificationLog>, type: NotificationType?, query: String): List<NotificationLog> =
        logs.filter { (type == null || it.notification.type == type) && it.matches(query) }

    /**
     * splits the log into a today section and an earlier section like the mockup
     *
     * rows with a time that cant be read go in earlier, empty sections are left out
     *
     * @param logs rows newest first
     * @param today the date to compare against so tests can pick one
     * @return section title and its rows in order
     */
    fun sections(logs: List<NotificationLog>, today: LocalDate = LocalDate.now()): List<Pair<String, List<NotificationLog>>> {
        val (todays, earlier) = logs.partition { it.sentAt?.toLocalDate() == today }
        return listOf(TODAY to todays, EARLIER to earlier).filter { it.second.isNotEmpty() }
    }

    /**
     * the time in the corner of a row, eg 2:14 PM for today, Oct 18 this year, or Oct 18, 2025 before that
     *
     * @param log the row
     * @param today the date to compare against so tests can pick one
     * @return the label or blank if the saved time cant be read
     */
    fun timeLabel(log: NotificationLog, today: LocalDate = LocalDate.now()): String {
        val sentAt = log.sentAt ?: return ""
        val pattern = when {
            sentAt.toLocalDate() == today -> "h:mm a"
            sentAt.year == today.year -> "MMM d"
            else -> "MMM d, yyyy"
        }
        return sentAt.format(DateTimeFormatter.ofPattern(pattern, Locale.ENGLISH))
    }

    /**
     * what the status pill on a row says
     *
     * @param log the row
     * @return delivered or why it wasnt sent
     */
    fun status(log: NotificationLog): String =
        if (log.notification.delivered) DELIVERED else NOT_SENT

    companion object {
        const val TODAY = "Today"
        const val EARLIER = "Earlier"
        const val DELIVERED = "Delivered"
        const val NOT_SENT = "Not sent: notifications off"
    }
}
