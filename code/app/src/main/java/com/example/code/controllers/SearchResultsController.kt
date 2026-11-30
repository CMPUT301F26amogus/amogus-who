package com.example.code.controllers

import Model
import androidx.navigation.NavController
import com.example.code.Routes                                                                          // [14.n]

class SearchResultsController(
    private val model : Model
) {
    companion object {                                                                                  // [14.n]
        const val SELECTED_CAMPSITE_IDS_KEY = "selected_campsite_ids"                                   // [14.n]
        const val PENDING_CAMPSITE_SELECTION_KEY = "pending_campsite_selection"                         // [15.n]
    }                                                                                                   // [14.n]

    /**
     * Sets the active campsite to view
     */
    fun viewCampsite(cid: String, navController: NavController){
        // the details screen reads the active campsite from the model, this never set it before
        model.getCampsite(cid){ result ->
            if (result != null) {
                model.settTempCampsite(result)
                navController.navigate(Routes.CAMPSITE_DETAILS)
            }
        }
    }

    fun onAddToSelection(                                                                               // [14.n]
        navController: NavController,                                                                   // [14.n]
        selectedCampsiteIds: Collection<String>                                                         // [14.n]
    ) {                                                                                                 // [14.n]
        val previousEntry = checkNotNull(value = navController.previousBackStackEntry) {                // [14.n]
            "Cannot return campsite selection without a previous page"                                  // [14.n]
        }                                                                                               // [14.n]
        check(value = previousEntry.destination.route == Routes.ADD_EDIT_LOTTERY) {                     // [14.n]
            "Campsite selection can only be returned to AddEditLottery"                                 // [14.n]
        }                                                                                               // [14.n]
        previousEntry.savedStateHandle[SELECTED_CAMPSITE_IDS_KEY] =                                     // [14.n]
            ArrayList(selectedCampsiteIds.distinct())                                               // [14.n]
        check(value = navController.popBackStack()) {                                                   // [14.n]
            "Could not return to AddEditLottery after selecting campsites"                              // [14.n]
        }                                                                                               // [14.n]
    }                                                                                                   // [14.n]
}