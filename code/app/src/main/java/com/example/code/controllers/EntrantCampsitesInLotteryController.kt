package com.example.code.controllers

import Model
import androidx.navigation.NavController
import com.example.code.Routes

class EntrantCampsitesInLotteryController(
    private val model: Model
) : SearchResultsController(model){
    /**onDetails
     *
     * navigate to the campsite details page of the inputted campID*/
    fun onDetails(campID : String, navController: NavController) {
        super.viewCampsite(campID, navController)
    }

    /**onReserve
     *
     * navigate to the reserve campsite page of the inputted campID*/
    fun onReserve(campID : String, lotteryID: String, navController: NavController) {
        model.getLotteryById(lotteryID) { lotteryResult ->
            model.getCampsite(campID) { campResult ->
                model.settLotteryReservation(
                    lottery = lotteryResult,
                    campsite = campResult
                )
                navController.navigate((Routes.RESERVE_CAMPSITE))
            }
        }
    }
}