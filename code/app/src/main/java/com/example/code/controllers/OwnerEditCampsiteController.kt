package com.example.code.controllers
import Model
import androidx.navigation.NavController
import com.example.code.model.AvailabilitySchedule
import com.example.code.model.Campsite
import com.example.code.model.DateInput
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class OwnerEditCampsiteController (
    private val model : Model
) {
    fun onCancel(navController: NavController){
        navController.popBackStack()
    }

    /**
     * saves changes to a campsite
     *
     * @return true if saved, false if the name, occupancy or price isnt valid
     */
    fun onEditCampsite(navController: NavController, old: Campsite, updates: Map<String, Any>, onResult: (Boolean, String?) -> Unit) {
        model.updateCampsite(
            old.id,
            model.currentDeviceId,
            updates
        ) { success, error ->
            onResult(success,error)
            if (success) navController.popBackStack() // TODO: Is this the right screen to go to after editing? idk
        }
    }

    /**
     * lists a new campsite for the current owner
     *
     * @param rules rules and policies entrants have to agree to before reserving or blank for none (US 02.11.01)
     * @param onResult true if it was saved
     */
    fun onAddCampsite (navController: NavController,campName: String, location: String, desc: String, maxOcc: Int,
                       price: Double, availability: AvailabilitySchedule, rules: String = "", onResult: (Boolean) -> Unit) {
        model.createCampsite(campName, location, desc, maxOcc, price, availability, rules) { success ->
            onResult(success)
            if (success) {
                navController.popBackStack()
            }
        }
    }

    private val dateInput = DateInput()

    // see [39] in Citation.md
    /**
     * checks the bookings open and end boxes before saving
     *
     * every campsite needs a booking period or lottery winners have no dates to pick
     * and searching by dates never finds it
     *
     * @param start what was typed in Bookings Open, eg 05012027 or 2027-05-01
     * @param end what was typed in Bookings End, the last check out day
     * @param today the date to compare against so tests can pick one
     * @return what to tell the owner or null if its fine
     */
    fun bookingPeriodError(start: String, end: String, today: LocalDate = LocalDate.now()): String? {
        if (start.isBlank()) return "Enter when bookings open"
        if (end.isBlank()) return "Enter when bookings end"
        val open = dateInput.toLocalDate(start) ?: return "Bookings Open should look like MM/DD/YYYY"
        val close = dateInput.toLocalDate(end) ?: return "Bookings End should look like MM/DD/YYYY"
        if (!close.isAfter(open)) return "Bookings End has to be after Bookings Open"
        if (!close.isAfter(today)) return "Bookings End has to be after today"
        return null
    }

    /**
     * the booking period the way its saved on the campsite
     *
     * @param start what was typed in Bookings Open
     * @param end what was typed in Bookings End
     * @return [first night, last check out day] like 2027-05-01, check [bookingPeriodError] first
     */
    fun bookingPeriod(start: String, end: String): List<String> =
        listOf(dateInput.toSaved(start), dateInput.toSaved(end))

    /**
     * turns a saved date into what the date box holds so editing shows the current period
     *
     * @param saved a date like 2027-05-01
     * @return the digits like 05012027 or blank if theres no date saved
     */
    fun toDateField(saved: String?): String =
        dateInput.toLocalDate(saved ?: "")?.format(DateTimeFormatter.ofPattern("MMddyyyy")) ?: ""
}
