package com.example.code.controllers

import Model
import androidx.navigation.NavController
import com.example.code.Routes
import com.example.code.model.Lottery
import com.example.code.model.LotteryStatus

class CampsiteDetailsController(
    private val model : Model
) {
    /**
     * Puts the current user on the lottery's waitlist (US 01.02.01).
     *
     * @param lottery the campsite's lottery
     * @param onResult called with a message to show the user
     */
    public fun joinLottery(lottery: Lottery, onResult: (String) -> Unit) {
        if (lottery.id.isBlank()) {
            onResult("This campsite has no lottery yet")
            return
        }
        // you can only join during the registration period, say which side of it we're on
        if (lottery.status != LotteryStatus.OPEN) {
            onResult("This lottery has already been drawn")
            return
        }
        if (lottery.registrationEndedOn()) {
            onResult("Registration closed on ${lottery.registrationEnd}")
            return
        }
        if (!lottery.registrationOpenOn()) {
            onResult(
                if (lottery.registrationStart.isBlank()) "Registration isn't open for this lottery"
                else "Registration opens on ${lottery.registrationStart}"
            )
            return
        }
        model.joinWaitlist(lottery = lottery) { joined ->
            if (joined) {
                onResult("You joined the lottery")
            } else {
                // the model doesn't say why, it's one of these
                onResult("Couldn't join. You may already be in it, or it's full.")
            }
        }
    }

    /**
     * Takes the current user off the lottery's waitlist (US 01.02.02).
     *
     * @param lottery the campsite's lottery
     * @param onResult called with a message to show the user
     */
    public fun leaveLottery(lottery: Lottery, onResult: (String) -> Unit) {
        if (lottery.id.isBlank()) {
            onResult("This campsite has no lottery yet")
            return
        }
        model.leaveWaitlist(lottery = lottery) { left ->
            if (left) {
                onResult("You left the lottery")
            } else {
                onResult("Couldn't leave the lottery")
            }
        }
    }

    /**
     * Sets up the campsite which review view will read for reviews
     *
     * @param campID        The id of the campsite being viewed
     * @param navController for navigation to views
     * */
    fun onReviews( campID : String, navController: NavController) {
        model.getCampsite(campID){
            model.settTempCampsite(it)
        }
        navController.navigate((Routes.REVIEWS))
    }
}
