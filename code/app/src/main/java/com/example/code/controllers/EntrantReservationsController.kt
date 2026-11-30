package com.example.code.controllers

import Model
import androidx.navigation.NavController
import com.example.code.model.Campsite
import com.example.code.model.EntrantReservation
import com.example.code.model.Location
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import com.example.code.model.Reservation
import com.example.code.model.ReservationStatus
import com.example.code.Routes

class EntrantReservationsController(
    private val model : Model
) {
    // see [35.a] in Citation.md
    /**
     * one stay on the reservation map
     *
     * @property entry the reservation with its campsite
     * @property upcoming true if its coming up or happening now, false if its over
     */
    data class StayOnMap(val entry: EntrantReservation, val upcoming: Boolean)

    // see [35.a] in Citation.md
    /**
     * every stay the camper has at one campsite, one pin on the reservation map
     *
     * @property campsite the campsite
     * @property stays their stays there, upcoming first
     */
    data class CampsiteStays(val campsite: Campsite, val stays: List<StayOnMap>) {
        /** true if any stay here is still to come, the pin shows as upcoming */
        val upcoming: Boolean get() = stays.any { it.upcoming }

        /** where the campsite is, or null if its owner hasnt dropped a pin */
        fun location(): Location? = runCatching { campsite.mapLocation() }.getOrNull()
    }

    // see [35.a] in Citation.md
    /**
     * groups the campers stays by campsite for the reservation map (wow factor reservation map)
     *
     * campsites with a stay coming up go first, soonest first, then ones with only past stays, latest first
     * stays whose campsite was deleted are left out since theres nowhere to put them
     *
     * @param current the stays from the Current tab
     * @param previous the stays from the Previous tab
     * @return one entry per campsite
     */
    fun staysByCampsite(current: List<EntrantReservation>, previous: List<EntrantReservation>): List<CampsiteStays> {
        val stays = current.map { StayOnMap(it, true) } + previous.map { StayOnMap(it, false) }
        return stays.filter { it.entry.campsite != null }
            .groupBy { it.entry.campsite!!.id }
            .map { (_, list) ->
                CampsiteStays(list.first().entry.campsite!!, list.sortedWith(
                    compareByDescending<StayOnMap> { it.upcoming }.thenBy { it.entry.reservation.checkIn }))
            }
            .sortedWith(
                compareByDescending<CampsiteStays> { it.upcoming }
                    .thenBy { group -> if (group.upcoming) group.stays.first().entry.reservation.checkIn else "" }
                    .thenByDescending { group -> group.stays.maxOf { it.entry.reservation.checkOut } }
            )
    }

    // see [35.a] in Citation.md
    /**
     * a stay written out for its card, eg Upcoming 05/01/27 to 05/03/27
     *
     * @param stay the stay
     * @return whether its coming up or over and its dates
     */
    fun stayText(stay: StayOnMap): String {
        val format = { date: String ->
            runCatching { LocalDate.parse(date).format(DateTimeFormatter.ofPattern("MM/dd/yy")) }.getOrDefault(date)
        }
        val r = stay.entry.reservation
        return "${if (stay.upcoming) "Upcoming" else "Past"} ${format(r.checkIn)} to ${format(r.checkOut)}"
    }

    // see [35.a] in Citation.md
    /**
     * the line under the reservation map
     *
     * @param onMap campsites with a pin
     * @param offMap campsites whose owner never dropped a pin
     * @return eg 2 campsites on the map, 1 without a map location
     */
    fun mapCountText(onMap: Int, offMap: Int): String {
        val shown = when (onMap) {
            0 -> if (offMap == 0) "No reservations to show yet" else "None of your campsites are on the map yet"
            1 -> "1 campsite on the map"
            else -> "$onMap campsites on the map"
        }
        return if (offMap == 0 || onMap == 0) shown else "$shown, $offMap without a map location"
    }

    /**
     * loads the current users reservations that are coming up or happening now
     *
     * @param onResult gets the reservations sorted by check in or an empty list if it failed
     */
    fun onActiveReservations(onResult: (List<EntrantReservation>) -> Unit) {
        model.getEntrantActiveReservations(model.currentDeviceId, onResult)
    }

    /**
     * loads the current users reservations that are over
     *
     * @param onResult gets the reservations newest first or an empty list if it failed
     */
    fun onPastReservations(onResult: (List<EntrantReservation>) -> Unit) {
        model.getEntrantPastReservations(model.currentDeviceId, onResult)
    }

    /**
     * cancels one of the current users reservations
     *
     * @param reservation the reservation to cancel
     * @param onResult success once its cancelled or a failure saying why it couldnt be
     */
    public fun cancelReservation(reservation: Reservation, onResult: (Result<Unit>) -> Unit = {}) {
        model.cancelReservation(reservation, onResult)
    }

    /**
     * cancels a reservation and hands back the cancelled copy for the confirmation (US 01.07.02)
     *
     * the model sends the cancellation notification
     * the copy has status cancelled so its csv says so
     *
     * @param reservation the reservation with its campsite
     * @param onResult the cancelled reservation or a failure saying why it couldnt be
     */
    fun cancelReservation(reservation: EntrantReservation, onResult: (Result<EntrantReservation>) -> Unit) {
        model.cancelReservation(reservation.reservation) { result ->
            onResult(result.map { reservation.copy(reservation = cancelledCopy(reservation.reservation)) })
        }
    }

    // a new reservation with the same fields but cancelled so the one in the list isnt changed
    private fun cancelledCopy(r: Reservation) = Reservation(
        id = r.id,
        campsiteId = r.campsiteId,
        entrantId = r.entrantId,
        checkIn = r.checkIn,
        checkOut = r.checkOut,
        numGuests = r.numGuests,
        status = ReservationStatus.CANCELLED,
        rulesAccepted = r.rulesAccepted,
        lotteryId = r.lotteryId,
    )

    /**
     * the csv text for a reservation or cancellation so the entrant can download it (US 01.05.02 01.07.02)
     *
     * @param reservation the reservation with its campsite
     * @return the csv file contents
     */
    fun reservationCsv(reservation: EntrantReservation): String = reservation.toCsv()

    /**
     * what to name the downloaded csv
     *
     * @param reservation the reservation with its campsite
     * @return something like reservation-abc123.csv
     */
    fun csvFileName(reservation: EntrantReservation): String = reservation.csvFileName()

    /**
     * Sets the active site to view
     */
    public fun viewCampsite(cid: String, navController: NavController){
        // getCampsite is async so the campsite is only here inside the callback,
        // set it and navigate in there or the details screen opens with nothing
        model.getCampsite(cid){ result ->
            if (result != null) {
                model.settTempCampsite(result)
                navController.navigate(Routes.CAMPSITE_DETAILS)
            }
        }
    }
}