package com.example.code.controllers

import Model
import androidx.navigation.NavController
import com.example.code.model.Campsite
import com.example.code.model.EntryStatus
import com.example.code.model.Lottery
import com.example.code.Routes
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

class EntrantLotteriesController(
    private val model : Model
) {
    // see [14.a] in Citation.md
    /**
     * opens the reserve screen for one campsite of a lottery the user won (US 01.04.01 01.04.02)
     *
     * a lottery can have more than one campsite so the one whose row they tapped is the one they picked
     * the reserve screen shows its available dates and lets them pick theirs or decline
     *
     * @param lottery the lottery they won
     * @param campsite which of its campsites they picked
     * @param navController used to open the reserve screen
     */
    public fun reserveFromLottery(lottery: Lottery, campsite: Campsite, navController: NavController) {
        model.settLotteryReservation(lottery, campsite)
        navController.navigate(Routes.RESERVE_CAMPSITE)
    }

    // see [14.a] in Citation.md
    /**
     * says no to a lottery win eg they changed their mind (US 01.04.03)
     *
     * @param lottery the lottery they won
     * @param onResult a message to show the user
     */
    public fun declineLotteryWin(lottery: Lottery, onResult: (String) -> Unit) {
        model.declineLotteryWin(lottery) { result ->
            result
                .onSuccess { onResult("You declined the lottery") }
                .onFailure { onResult(it.message ?: "Couldn't decline the lottery") }
        }
    }

    /**
     * takes the current user off the lottery's waitlist
     *
     * @param lottery the lottery to leave
     * @param onResult a message to show the user
     */
    public fun cancelLottery(lottery: Lottery, onResult: (String) -> Unit = {}) {
        model.leaveWaitlist(lottery = lottery) { left ->
            onResult(if (left) "You left the lottery" else "Couldn't leave the lottery")
        }
    }

    /**
     * Sets the active site to view
     */
    public fun viewCampsite(cid: String, navController: NavController, onError: (String) -> Unit = {}) {
        if (cid.isBlank()) {
            onError("Campsite not found")
            return
        }
        // getCampsite is async so the campsite is only here inside the callback,
        // set it and navigate in there or the details screen opens with nothing
        model.getCampsite(cid){ result ->
            if (result != null) {
                model.settTempCampsite(result) // why are we even using 2 t's in this model func, idk man
                navController.navigate(Routes.CAMPSITE_DETAILS)
            } else {
                onError("Couldn't load that campsite")
            }
        }
    }

    // see [39.a] in Citation.md
    /**
     * what the chip on a lottery card says about where the camper stands
     *
     * @param status their entry in the lottery, null if it couldnt be found
     * @param lottery the lottery
     * @param today the day to compare against so tests can pick one
     * @return eg You won!, On the waitlist, Waiting for the draw, Reserved, Declined or Not picked
     */
    fun statusText(status: EntryStatus?, lottery: Lottery, today: LocalDate = LocalDate.now()): String = when (status) {
        EntryStatus.SELECTED -> "You won!"
        EntryStatus.RESERVED -> "Reserved"
        EntryStatus.DECLINED -> "Declined"
        EntryStatus.NOT_SELECTED -> "Not picked"
        EntryStatus.WAITING, null ->
            if (lottery.registrationEndedOn(today)) "Waiting for the draw" else "On the waitlist"
    }

    // see [39.a] in Citation.md
    /**
     * when the winners get picked, the day registration ends
     *
     * @param lottery the lottery
     * @param today the day to compare against so tests can pick one
     * @return eg Draws Dec 5, 2026 or Drawn Dec 5, 2026, blank if the lottery has no registration period
     */
    fun drawText(lottery: Lottery, today: LocalDate = LocalDate.now()): String {
        val day = runCatching { LocalDate.parse(lottery.registrationEnd) }.getOrNull() ?: return ""
        val shown = day.format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US))
        return if (day.isAfter(today)) "Draws $shown" else "Drawn $shown"
    }

    // see [39.a] in Citation.md
    /**
     * orders the lotteries the camper can still act on, wins first then the soonest draw
     *
     * @param lotteries the lotteries theyre waiting on or won
     * @param statuses their entry status in each by lottery id
     * @return the lotteries in the order the cards show
     */
    fun currentOrder(lotteries: List<Lottery>, statuses: Map<String, EntryStatus>): List<Lottery> =
        lotteries.sortedWith(
            compareBy<Lottery> { statuses[it.id] != EntryStatus.SELECTED }.thenBy { it.registrationEnd }
        )

    // see [39.a] in Citation.md
    /**
     * orders the lotteries that are over, the latest stay first
     *
     * @param lotteries lotteries they reserved, declined or werent picked in
     * @return the lotteries in the order the cards show
     */
    fun previousOrder(lotteries: List<Lottery>): List<Lottery> =
        lotteries.sortedByDescending { it.bookingStart }
}
