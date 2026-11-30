package com.example.code.controllers

import Model
import com.example.code.model.MessageLog
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * gets the admins message log and does the searching and grouping the message logs
 * screen shows (US 03.12.01), works like the notification logs (US 03.08.01)
 *
 * @param model the model to load the log from
 */
class MessageLogsController(private val model: Model) {
    val today = "Today"
    val earlier = "Earlier"

    /**
     * loads every message an owner sent to an entrant, newest first
     *
     * @param onResult gets the log or an empty list if it failed
     */
    fun onLogs(onResult: (List<MessageLog>) -> Unit) {
        model.getMessageLogs(onResult)
    }

    /**
     * what the search bar starts with, eg a users name when the admin came from their profile details
     *
     * it only applies once, after that the logs open blank again
     *
     * @return the search to start with, blank for none
     */
    fun startingSearch(): String {
        val search = model.messageLogsSearch
        model.messageLogsSearch = ""
        return search
    }

    /**
     * keeps the logs that match what was typed in the search bar
     *
     * @param logs every log row
     * @param query searches the owner, entrant, campsite and message, blank keeps everything
     * @return the matching rows in the same order
     */
    fun filter(logs: List<MessageLog>, query: String): List<MessageLog> =
        logs.filter { it.matches(query) }

    /**
     * splits the log into a today section and an earlier section like the notification logs
     *
     * rows with a time that cant be read go in earlier, empty sections are left out
     *
     * @param logs rows newest first
     * @param date the date to compare against so tests can pick one
     * @return section title and its rows in order
     */
    fun sections(logs: List<MessageLog>, date: LocalDate = LocalDate.now()): List<Pair<String, List<MessageLog>>> {
        val (todays, older) = logs.partition { it.sentAt?.toLocalDate() == date }
        return listOf(today to todays, earlier to older).filter { it.second.isNotEmpty() }
    }

    /**
     * the time in the corner of a row, eg 2:14 PM for today, Oct 18 this year, or Oct 18, 2025 before that
     *
     * @param log the row
     * @param date the date to compare against so tests can pick one
     * @return the label or blank if the saved time cant be read
     */
    fun timeLabel(log: MessageLog, date: LocalDate = LocalDate.now()): String {
        val sentAt = log.sentAt ?: return ""
        val pattern = when {
            sentAt.toLocalDate() == date -> "h:mm a"
            sentAt.year == date.year -> "MMM d"
            else -> "MMM d, yyyy"
        }
        return sentAt.format(DateTimeFormatter.ofPattern(pattern, Locale.ENGLISH))
    }
}
