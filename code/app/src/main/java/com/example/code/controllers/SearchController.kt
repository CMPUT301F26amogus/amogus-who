package com.example.code.controllers

import Model
import androidx.navigation.NavController
import com.example.code.Routes
import com.example.code.model.Campsite
import com.example.code.model.DateInput
import com.example.code.model.DateRange
import com.example.code.model.Lottery
import java.time.LocalDate

class SearchController(
    private val model : Model
) {
    private val dateInput = DateInput()

    /**
     * Searches for campsites, filtered by location, number of guests and dates (US 01.01.02)
     *
     * every filter is optional, a blank one doesn't filter anything
     *
     * @param name campsite name, location or description to look for
     * @param location part of the campsite's location, eg "Edmonton"
     * @param guests how many people are staying
     * @param arrival first night, typed as mm/dd/yyyy
     * @param departure the day they leave, typed as mm/dd/yyyy
     * @param tags tags typed with commas between them, eg "lake, pets", the campsite needs all of them
     * @param onError called with a message to show if a filter isn't valid
     */
    public fun search( // tags filter added [11.h]
        name: String,
        navController: NavController,
        location: String = "",
        guests: String = "",
        arrival: String = "",
        departure: String = "",
        tags: String = "",
        onError: (String) -> Unit = {},
    ){
        // blank means any number of guests, and every campsite fits at least 1
        val guestCount = if (guests.isBlank()) 1 else guests.trim().toIntOrNull()
        if (guestCount == null || guestCount < 1) {
            onError("Number of guests must be a number of at least 1")
            return
        }

        // dates are both blank (no date filter) or both real dates
        val arrivalDate = dateInput.toLocalDate(arrival)
        val departureDate = dateInput.toLocalDate(departure)
        val noDates = arrival.isBlank() && departure.isBlank()
        if (!noDates) {
            if (arrivalDate == null || departureDate == null) {
                onError("Please enter both dates as mm/dd/yyyy")
                return
            }
            if (!departureDate.isAfter(arrivalDate)) {
                onError("Departure must be after arrival")
                return
            }
        }

        // filterCampsite checks location and guests, then we check name and dates
        val filter = Campsite(location = location.trim(), maxOccupancy = guestCount)
        // filterCampsite is async so the results are only here inside the callback,
        // save them and navigate in there or the results screen opens with an old list
        model.filterCampsite(filter) { filtered ->
            val named = filtered.filter { matchesName(it, name) && matchesTags(it, tags) }
            val showResults = { results: List<Campsite> ->
                model.settCampsiteList(ArrayList(results))
                navController.navigate(Routes.SEARCH_RESULTS)
            }
            if (noDates) {
                showResults(named)
                return@filterCampsite
            }
            // see [27.a] in Citation.md
            // reservations arent saved on the campsite so load them to hide campsites booked on those dates
            // and the booking periods are on the lotteries, see [37.a] in Citation.md
            model.getAllLotteries { lotteries ->
                model.getAllBookedDates { booked ->
                    showResults(named.filter {
                        isOpenFor(it, arrivalDate, departureDate, booked[it.id].orEmpty(), lotteries)
                    })
                }
            }
        }
    }

    /**
     * same rule as searchCampsite: blank matches everything, otherwise the
     * name, location or description has to contain it
     */
    fun matchesName(campsite: Campsite, name: String): Boolean {
        val query = name.trim()
        if (query.isEmpty()) return true
        return campsite.name.contains(query, ignoreCase = true) ||
                campsite.location.contains(query, ignoreCase = true) ||
                campsite.description.contains(query, ignoreCase = true)
    }

    /**
     * true if the campsite has every tag typed, blank matches everything
     *
     * tags are split on commas and cleaned the same way campsites save them,
     * so "Lake, PETS" finds a campsite tagged "lake" and "pets"
     *
     * @param tags tags typed with commas between them
     */
    fun matchesTags(campsite: Campsite, tags: String): Boolean { // [11.h]
        val wanted = Campsite.cleanTags(tags.split(","))
        return campsite.tags.containsAll(wanted)
    }

    // see [27.a] in Citation.md
    /**
     * true if the campsite can be booked for the whole stay
     *
     * bookings only happen through lotteries so the stay has to fit inside the booking period
     * of a lottery the campsite is in, see [37.a] in Citation.md
     * it can't be in the past and can't overlap a reservation.
     * no dates searched means every campsite is fine, but if dates are searched a campsite
     * that isn't in a lottery covering them doesn't show, since nobody could book it
     *
     * @param booked the campsite's active reservations, from [Model.getAllBookedDates]
     * @param lotteries every lottery, from [Model.getAllLotteries], the ones without this campsite are skipped
     * @param today nights before this can't be booked so tests can pick one
     */
    fun isOpenFor(
        campsite: Campsite,
        arrival: LocalDate?,
        departure: LocalDate?,
        booked: List<DateRange> = emptyList(),
        lotteries: List<Lottery> = emptyList(),
        today: LocalDate = LocalDate.now(),
    ): Boolean {
        if (arrival == null || departure == null) return true
        val stay = DateRange(arrival.toString(), departure.toString())
        // same check a lottery winner's booking goes through so they always agree
        return lotteries.any { campsite.id in it.campsiteIds && it.bookingSchedule().canBook(stay, booked, today) }
    }
}
