package com.example.code.controllers

import Model
import androidx.navigation.NavController
import com.example.code.Routes
import com.example.code.model.Campsite

/** a campsite with the name of the person who owns it, for the admin's list */
data class AdminCampsiteRow(val campsite: Campsite, val ownerName: String)

class AdminController(private val model: Model) {
    fun loadCampsites(onResult: (List<AdminCampsiteRow>) -> Unit) {
        model.getAllCampsites { campsites ->
            model.getUserNames(campsites.map { it.ownerId }.filter { it.isNotBlank() }.toSet()) { names ->
                onResult(
                    campsites
                        .map { AdminCampsiteRow(it, names[it.ownerId] ?: "Unknown owner") }
                        .sortedBy { it.campsite.name.lowercase() }
                )
            }
        }
    }

    /** opens the same details screen the entrants see */
    fun openCampsite(campsiteId: String, navController: NavController) {
        model.getCampsite(campsiteId) { campsite ->
            if (campsite != null) {
                model.settTempCampsite(campsite)
                navController.navigate(Routes.CAMPSITE_DETAILS)
            }
        }
    }

    fun deleteCampsite(row: AdminCampsiteRow, onResult: (Boolean, String?) -> Unit) {
        model.adminDeleteCampsite(row.campsite.id, onResult)
    }
}