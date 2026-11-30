package com.example.code.controllers

import Model
import androidx.navigation.NavController
import com.example.code.Routes                                                                          // nat[14]

open class SearchResultsController(
    private val model : Model
) {
    companion object {                                                                                  // nat[14]
        const val SELECTED_CAMPSITE_IDS_KEY = "selected_campsite_ids"                                   // nat[14]
        const val PENDING_CAMPSITE_SELECTION_KEY = "pending_campsite_selection"                         // nat[15]
    }                                                                                                   // nat[14]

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

    fun onAddToSelection(                                                                               // nat[14]
        navController: NavController,                                                                   // nat[14]
        selectedCampsiteIds: Collection<String>                                                         // nat[14]
    ) {                                                                                                 // nat[14]
        val previousEntry = checkNotNull(value = navController.previousBackStackEntry) {                // nat[14]
            "Cannot return campsite selection without a previous page"                                  // nat[14]
        }                                                                                               // nat[14]
        check(value = previousEntry.destination.route == Routes.ADD_EDIT_LOTTERY) {                     // nat[14]
            "Campsite selection can only be returned to AddEditLottery"                                 // nat[14]
        }                                                                                               // nat[14]
        previousEntry.savedStateHandle[SELECTED_CAMPSITE_IDS_KEY] =                                     // nat[14]
            ArrayList(selectedCampsiteIds.distinct())                                               // nat[14]
        check(value = navController.popBackStack()) {                                                   // nat[14]
            "Could not return to AddEditLottery after selecting campsites"                              // nat[14]
        }                                                                                               // nat[14]
    }                                                                                                   // nat[14]
}