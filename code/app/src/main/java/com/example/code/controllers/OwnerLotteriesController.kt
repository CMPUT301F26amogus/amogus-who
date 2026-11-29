package com.example.code.controllers

import Model
import androidx.navigation.NavController
import com.example.code.Routes.ADD_EDIT_LOTTERY
import com.example.code.model.Lottery
import com.example.code.model.LotteryStatus

class OwnerLotteriesController(
    private val model: Model
) {
    /**
     * Navigates to the owner lottery screen.
     */
    fun onEditLottery(navController: NavController, lotteryToDisplay: Lottery? = null) {  // Needs to take a NavController and Lottery object
        model.settTheLottery(lotteryToDisplay) { // [4]
            navController.navigate(ADD_EDIT_LOTTERY) // [4]
        } // [4]
    }

    fun onNewLottery(navController: NavController) {
        onEditLottery(navController, null)
    }

    /**
     * Draw winner for a lottery
     */
    fun onLotteryActionClick(lottery: Lottery) {
        if (lottery.status == LotteryStatus.OPEN) {
            model.drawLotteryWinner(lottery.id) { }

        }
    }

    fun onDrawLottery() {

    }

    /**
     * Navigates to the Winners page for a given lottery
     *
     * @param navController NavController used to switch views in the app
     * @param lottery the lottery needed to call Lottery class methods
     */
    fun onViewWinners(navController: NavController, lottery: Lottery) {

    }

    /**
     * Navigates to the Waitlist page for a given lottery
     *
     * @param navController NavController used to switch views in the app
     * @param lottery the lottery needed to call Lottery class methods
     */
    fun onWaitlist(navController: NavController, lottery: Lottery) {

    }

    /**
     * sends a notification to everyone waiting on a lottery's waitlist (US 02.10.01)
     *
     * the model checks the owner owns the lottery, and it shows up in their sent notifications
     *
     * @param lottery the lottery whose waitlist gets the message
     * @param message what the owner typed
     * @param onResult a message saying how it went, to show the owner
     */
    fun onNotifyWaitlist(lottery: Lottery, message: String, onResult: (String) -> Unit) {
        if (message.isBlank()) {
            onResult("Please write a message first")
            return
        }
        if (lottery.id.isBlank()) {
            onResult("This lottery hasn't been saved yet")
            return
        }
        if (lottery.status != LotteryStatus.OPEN) {
            onResult("This lottery has already been drawn")
            return
        }
        model.notifyWaitlistEntrants(lottery.id, message) { result ->
            result.onSuccess { sent ->
                onResult(
                    when (sent) {
                        0 -> "Nobody is on the waitlist yet"
                        1 -> "Sent to 1 entrant"
                        else -> "Sent to $sent entrants"
                    }
                )
            }
            result.onFailure { onResult(it.message ?: "Couldn't send the notification") }
        }
    }
}