package com.example.code.controllers

import Model
import com.example.code.model.Campsite
import com.example.code.model.EntrantReservation
import com.example.code.model.Lottery
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle

class ReserveCampsiteController(
    private val model: Model
) {
    // see [15.a] in Citation.md
    /**
     * books the days a lottery winner picked on the calendar (US 01.04.01 01.04.02 01.05.01)
     *
     * winning a lottery is the only way to book, see [37.a] in Citation.md
     * the calendar only lets them tap free days but a stay can still run over a booked night
     * in between so the model checks the whole stay against the lotterys booking period
     * a win can only be used once and the model sends the confirmation notification once its saved
     *
     * @param campsite the campsite being reserved
     * @param lottery the lottery they won to get it
     * @param checkIn the first day they picked or null if they havent
     * @param checkOut the second day they picked or null if they havent
     * @param guests what was typed in the guests field
     * @param rulesAccepted true if the entrant agreed to the campsite rules
     * @param today the date to compare against so tests can pick one
     * @param onResult the saved reservation with its campsite or a failure saying whats wrong
     */
    fun makeLotteryReservation(
        campsite: Campsite?,
        lottery: Lottery?,
        checkIn: LocalDate?,
        checkOut: LocalDate?,
        guests: String,
        rulesAccepted: Boolean = false,
        today: LocalDate = LocalDate.now(),
        onResult: (Result<EntrantReservation>) -> Unit,
    ) {
        val error = when {
            lottery == null -> "There's no lottery win to reserve from"
            checkIn == null -> "Pick your check in day on the calendar"
            checkOut == null -> "Pick your check out day on the calendar"
            else -> validate(campsite, checkIn.toString(), checkOut.toString(), guests, today, rulesAccepted)
        }
        if (error != null || campsite == null || lottery == null || checkIn == null || checkOut == null) {
            onResult(Result.failure(IllegalArgumentException(error ?: "No campsite picked")))
            return
        }
        model.reserveLotteryWin(
            lottery = lottery,
            campsite = campsite,
            checkIn = checkIn.toString(),
            checkOut = checkOut.toString(),
            guests = guests.trim().toInt(),
            rulesAccepted = rulesAccepted,
            today = today,
        ) { result ->
            onResult(result.map { EntrantReservation(it, campsite) })
        }
    }

    // see [14.a] in Citation.md
    /**
     * says no to a lottery win eg none of the available dates work (US 01.04.03)
     *
     * @param lottery the lottery they won
     * @param onResult success once its declined or a failure saying why
     */
    fun declineLotteryWin(lottery: Lottery?, onResult: (Result<Unit>) -> Unit) {
        if (lottery == null) {
            onResult(Result.failure(IllegalArgumentException("There's no lottery win to decline")))
            return
        }
        model.declineLotteryWin(lottery, onResult)
    }

    /**
     * the csv text for a reservation so the entrant can download it (US 01.05.02)
     *
     * @param reservation the reservation with its campsite
     * @return the csv file contents
     */
    fun reservationCsv(reservation: EntrantReservation): String = reservation.toCsv()

    /**
     * checks the picked stay and guests without saving anything
     *
     * if the campsite has rules the entrant has to tick that they agree to them (US 02.11.01)
     *
     * @param rulesAccepted true if the entrant ticked the rules box
     * @return what to tell the entrant or null if its all fine
     */
    fun validate(
        campsite: Campsite?,
        arrival: String,
        departure: String,
        guests: String,
        today: LocalDate = LocalDate.now(),
        rulesAccepted: Boolean = false,
    ): String? {
        if (campsite == null || campsite.id.isBlank()) return "No campsite picked"
        val checkIn = parseDate(arrival) ?: return "Arrival date should look like MM/DD/YYYY"
        val checkOut = parseDate(departure) ?: return "Departure date should look like MM/DD/YYYY"
        if (checkIn.isBefore(today)) return "Arrival date can't be in the past"
        if (!checkOut.isAfter(checkIn)) return "Departure has to be after arrival"
        val count = guests.trim().toIntOrNull() ?: return "Number of guests has to be a number"
        if (count < 1) return "You need at least 1 guest"
        if (count > campsite.maxOccupancy) return "This campsite fits at most ${campsite.maxOccupancy} guests"
        if (campsite.hasRules() && !rulesAccepted) return "You have to agree to the campsite rules first"
        return null
    }

    // reads 2027-05-01 or 05012027 and gives null if its not a real date
    private fun parseDate(text: String): LocalDate? {
        val trimmed = text.trim()
        val pattern = if (trimmed.contains("-")) "uuuu-MM-dd" else "MMdduuuu"
        val formatter = DateTimeFormatter.ofPattern(pattern).withResolverStyle(ResolverStyle.STRICT)
        return runCatching { LocalDate.parse(trimmed.replace("/", ""), formatter) }.getOrNull()
    }
}
