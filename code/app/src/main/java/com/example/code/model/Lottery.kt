package com.example.code.model

import java.time.LocalDate
import java.time.format.DateTimeParseException

/**
 * a lottery an owner runs for a campsite
 *
 * entrants join the waitlist during the registration period
 * then winners get drawn and book a stay inside the booking period
 * the booking period is the only booking period in the app, campsites dont have their own, see [37.a] in Citation.md
 *
 * every param has a default so firestore can load it
 * dates are saved as strings like 2027-05-01 since firestore cant store LocalDate,
 * they are turned into LocalDate only to be checked and compared
 * a blank date means not set yet, and a period needs both its start and its end or neither
 * end days are exclusive like [DateRange]
 *@property name name of the lottery
 * @property id unique id for this lottery
 * @property ownerId device id of the owner running it
 * @property campsiteIds ids of the campsites this lottery is for
 * @property numWinners how many entrants get drawn
 * @property waitlistCapacity most entrants allowed on the waitlist, 0 means no limit
 * @property status where the lottery is in its lifecycle
 * @param registrationStart first day entrants can join the waitlist
 * @param registrationEnd day registration closes
 * @param bookingStart the first night winners can stay
 * @param bookingEnd the last check out day of the booking period
 * @param waitlist not used, entries live in the lottery's entrants subcollection
 * @throws IllegalArgumentException if a date isnt like 2027-05-01, a period ends before it starts
 * or registration doesnt end before booking starts
 */
class Lottery(
    var name: String = "",
    val id: String = "",
    var ownerId: List<String> = emptyList(), // a lottery can have multiple owners, so ownerId is a list.
    var campsiteIds: List<String> = emptyList(),
    registrationStart: String = "",
    registrationEnd: String = "",
    bookingStart: String = "",
    bookingEnd: String = "",
    var numWinners: Int = 0,
    var waitlistCapacity: Int = 0,
    var status: LotteryStatus = LotteryStatus.OPEN,
    val waitlist: List<WaitlistEntry> = emptyList(),     // nat[17]
    var pendingCampsiteIds: List<String> = emptyList(),  // nat[17]
) {
    //Methods are created using Claude Sonnet 5.5
    // Prompt: "I think we need functions to do the syntax checking on the temporary constructor variables? I think they should all be dates in the format: YYYY-MM-DD, which is of type LocalDate, maybe use the LocalDate type to do operations and checks on them but turn them back into strings for storage because firebase doesnt support LocalDate"
    // 2026-11-24

    /** first day of registration like 2027-05-01 and it only changes through [setRegistrationPeriod] */
    var registrationStart: String = registrationStart.trim()
        private set

    /** day registration closes and it only changes through [setRegistrationPeriod] */
    var registrationEnd: String = registrationEnd.trim()
        private set

    /** the first night winners can stay and it only changes through [setBookingPeriod] */
    var bookingStart: String = bookingStart.trim()
        private set

    /** the last check out day of the booking period and it only changes through [setBookingPeriod] */
    var bookingEnd: String = bookingEnd.trim()
        private set

    init {
        // blank dates are fine so firestore can make an empty lottery before filling it in
        checkPeriods(this.registrationStart, this.registrationEnd, this.bookingStart, this.bookingEnd)
    }

    /**
     * when entrants can join the waitlist
     *
     * its a function and not a property so firestore doesnt try to save it
     *
     * @return the registration period or null if it hasnt been set
     */
    fun registrationPeriod(): DateRange? = periodOrNull(registrationStart, registrationEnd)

    /**
     * the nights winners can stay at the lotterys campsites
     *
     * its a function and not a property so firestore doesnt try to save it
     *
     * @return the booking period or null if it hasnt been set
     */
    fun bookingPeriod(): DateRange? = periodOrNull(bookingStart, bookingEnd)

    // see [37.a] in Citation.md
    /**
     * the booking period as a schedule so the free stays can be worked out (US 01.04.01)
     *
     * its a function and not a property so firestore doesnt try to save it
     *
     * @return a schedule open from [bookingStart] to [bookingEnd], with no open nights if the period isnt set
     */
    fun bookingSchedule(): AvailabilitySchedule = AvailabilitySchedule(listOf(bookingStart, bookingEnd))

    /**
     * sets when entrants can join the waitlist
     *
     * @param period the new registration period
     * @throws IllegalArgumentException if a date isnt like 2027-05-01, it ends before it starts
     * or it ends after booking starts, to move both use [setPeriods]
     */
    fun setRegistrationPeriod(period: DateRange) {
        checkPeriods(period.start, period.end, bookingStart, bookingEnd)
        registrationStart = period.start.trim()
        registrationEnd = period.end.trim()
    }

    /**
     * sets the nights winners can stay
     *
     * @param period the new booking period
     * @throws IllegalArgumentException if a date isnt like 2027-05-01, it ends before it starts
     * or it starts before registration ends, to move both use [setPeriods]
     */
    fun setBookingPeriod(period: DateRange) {
        checkPeriods(registrationStart, registrationEnd, period.start, period.end)
        bookingStart = period.start.trim()
        bookingEnd = period.end.trim()
    }

    /**
     * sets both periods at once, for when moving one alone would clash with the other
     *
     * @param registration the new registration period
     * @param booking the new booking period
     * @throws IllegalArgumentException if either period is invalid or registration doesnt end before booking starts
     */
    fun setPeriods(registration: DateRange, booking: DateRange) {
        checkPeriods(registration.start, registration.end, booking.start, booking.end)
        registrationStart = registration.start.trim()
        registrationEnd = registration.end.trim()
        bookingStart = booking.start.trim()
        bookingEnd = booking.end.trim()
    }

    /**
     * checks if entrants can join the waitlist on a day
     *
     * @param date the day to check, today by default
     * @return true if the day is in the registration period, false if its over or not set
     */
    fun registrationOpenOn(date: LocalDate = LocalDate.now()): Boolean =
        isWithin(registrationStart, registrationEnd, date)

    // START nat[7]
    /** the registration status before the lottery is drawn; inactive before start, open on/after start */
    fun registrationStatusOn(date: LocalDate = LocalDate.now()): LotteryStatus {
        val start = dateOrNull(registrationStart)
            ?: throw IllegalStateException("Registration start is required")
        return if (date.isBefore(start)) LotteryStatus.INACTIVE else LotteryStatus.OPEN
    } // END nat[7]

    /**
     * checks if registration is over so the draw can happen
     *
     * @param date the day to check, today by default
     * @return true if the registration end day has come, false if it hasnt or isnt set
     */
    fun registrationEndedOn(date: LocalDate = LocalDate.now()): Boolean {
        val end = dateOrNull(registrationEnd) ?: return false
        return !date.isBefore(end)
    }

    /**
     * checks if a day is in the booking period
     *
     * @param date the day to check, today by default
     * @return true if the day is in the booking period, false if its over or not set
     */
    fun bookingOpenOn(date: LocalDate = LocalDate.now()): Boolean =
        isWithin(bookingStart, bookingEnd, date)

    // see [14.a] in Citation.md
    /**
     * finds an entrants spot on the waitlist eg to see if they won
     *
     * has a param so firestore doesnt try to save it
     *
     * @param deviceId device id of the entrant
     * @return their entry or null if theyre not on the waitlist
     */
    fun entryFor(deviceId: String): WaitlistEntry? = waitlist.firstOrNull { it.deviceId == deviceId }

    // see [14.a] in Citation.md
    /**
     * checks if an entrant won and hasnt reserved or declined yet (US 01.04.03)
     *
     * has a param so firestore doesnt try to save it
     *
     * @param deviceId device id of the entrant
     * @return what to tell the entrant or null if theyre a winner who hasnt answered yet
     */
    fun whyNotAWinner(deviceId: String): String? = when (entryFor(deviceId)?.status) {
        EntryStatus.SELECTED -> null
        EntryStatus.RESERVED -> "You already reserved a campsite from this lottery"
        EntryStatus.DECLINED -> "You already declined this lottery"
        else -> "Only lottery winners can do that"
    }

    // see [14.a] in Citation.md
    /**
     * checks if a winner can reserve on a day (US 01.04.01 01.04.02)
     *
     * they have to be a winner who hasnt answered yet
     * they can reserve as soon as theyre drawn, the booking period is when they stay not when they book,
     * see [37.a] in Citation.md
     * once its last check out day comes theres no night left to stay so booking has closed
     *
     * @param deviceId device id of the entrant
     * @param date the day to check, today by default
     * @return what to tell the entrant or null if they can go ahead
     */
    fun whyCantReserve(deviceId: String, date: LocalDate = LocalDate.now()): String? {
        whyNotAWinner(deviceId)?.let { return it }
        val booking = bookingPeriod() ?: return null
        if (!date.isBefore(LocalDate.parse(booking.end))) return "Booking for this lottery has closed"
        return null
    }

    // saved dates were checked when they were set so they parse
    private fun dateOrNull(value: String): LocalDate? =
        if (value.isBlank()) null else LocalDate.parse(value)

    private fun periodOrNull(start: String, end: String): DateRange? =
        if (start.isBlank() || end.isBlank()) null else DateRange(start, end)

    private fun isWithin(start: String, end: String, date: LocalDate): Boolean {
        val first = dateOrNull(start) ?: return false
        val last = dateOrNull(end) ?: return false
        return !date.isBefore(first) && date.isBefore(last)
    }

    private companion object {
        // blank counts as not set
        fun parseDate(label: String, value: String): LocalDate? {
            if (value.isBlank()) return null
            return try {
                LocalDate.parse(value.trim())
            } catch (e: DateTimeParseException) {
                throw IllegalArgumentException("$label must look like 2027-05-01, was $value")
            }
        }

        fun checkPeriods(regStart: String, regEnd: String, bookStart: String, bookEnd: String) {
            val rs = parseDate("Registration start", regStart)
            val re = parseDate("Registration end", regEnd)
            val bs = parseDate("Booking start", bookStart)
            val be = parseDate("Booking end", bookEnd)

            require((rs == null) == (re == null)) { "Registration needs both a start and an end date" }
            require((bs == null) == (be == null)) { "Booking needs both a start and an end date" }
            if (rs != null && re != null) {
                require(rs.isBefore(re)) { "Registration must end after it starts" }
            }
            if (bs != null && be != null) {
                require(bs.isBefore(be)) { "Booking must end after it starts" }
            }
            if (re != null && bs != null) {
                require(!bs.isBefore(re)) { "Registration period must end before the booking period starts" }
            }
        }
    }
}