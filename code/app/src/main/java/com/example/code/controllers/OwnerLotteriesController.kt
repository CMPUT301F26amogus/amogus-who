package com.example.code.controllers

import Model
import androidx.navigation.NavController
import com.example.code.Routes // nat[5]
import com.example.code.Routes.ADD_EDIT_LOTTERY
import com.example.code.model.Lottery

class OwnerLotteriesController(
    private val model: Model
) {
    /**
     * Navigates to the owner lottery screen.
     */
    fun onEditLottery(navController: NavController, lotteryToDisplay: Lottery? = null) {  // Needs to take a NavController and Lottery object
        model.settTheLottery(lotteryToDisplay) { // nat[4]
            navController.navigate(ADD_EDIT_LOTTERY) // nat[4]
        } // nat[4]
    }

    fun onNewLottery(navController: NavController) {
        onEditLottery(navController, null)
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
        model.settTheLottery(lottery) { // nat[5]
            navController.navigate(Routes.LOTTERY_WAITLIST) // nat[5]
        } // nat[5]
    }
}