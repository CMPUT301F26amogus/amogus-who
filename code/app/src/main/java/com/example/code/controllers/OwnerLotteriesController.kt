package com.example.code.controllers

import Model
import androidx.navigation.NavController
import com.example.code.Routes // [5]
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
        model.settTheLottery(lottery) { // [5]
            navController.navigate(Routes.LOTTERY_WAITLIST) // [5]
        } // [5]
    }
}