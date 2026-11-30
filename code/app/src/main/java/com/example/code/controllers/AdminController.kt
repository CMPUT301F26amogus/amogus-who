package com.example.code.controllers

import Model
import androidx.navigation.NavController
import com.example.code.Routes
import com.example.code.model.Campsite

/**
 * Represents a campsite in the admin's campsite list, along with the name
 * of the user who owns it.
 *
 * @property campsite The campsite being displayed.
 * @property ownerName The name of the campsite's owner. If the owner's name
 * cannot be found, this defaults to "Unknown owner".
 */
data class AdminCampsiteRow(val campsite: Campsite, val ownerName: String)

/**
 * Handles administrative operations related to campsites.
 *
 * The controller communicates with the [Model] to retrieve campsite
 * information, look up owner names, open campsite details, and delete
 * campsites. It also coordinates navigation when an admin opens a campsite.
 *
 * @property model The model responsible for retrieving and modifying
 * campsite data.
 */
class AdminController(private val model: Model) {

    /**
     * Loads all campsites and retrieves the names of their owners.
     *
     * The owner IDs are collected from the retrieved campsites and passed
     * to the model to look up the corresponding user names. Each campsite
     * and its owner's name are then combined into an [AdminCampsiteRow].
     * The resulting list is sorted alphabetically by campsite name.
     *
     * If an owner's name cannot be found, "Unknown owner" is used.
     *
     * @param onResult Callback invoked with the list of campsite rows after
     * the campsite and owner information has been retrieved.
     */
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

    /**
     * Opens the details screen for a selected campsite.
     *
     * Retrieves the campsite from the model using its ID. If the campsite
     * exists, it is stored as the temporary selected campsite before
     * navigating to [Routes.CAMPSITE_DETAILS].
     *
     * @param campsiteId The ID of the campsite whose details should be opened.
     * @param navController The navigation controller used to navigate to
     * the campsite details screen.
     */
    fun openCampsite(campsiteId: String, navController: NavController) {
        model.getCampsite(campsiteId) { campsite ->
            if (campsite != null) {
                model.settTempCampsite(campsite)
                navController.navigate(Routes.CAMPSITE_DETAILS)
            }
        }
    }

    /**
     * Deletes the campsite represented by the selected admin list row.
     *
     * Delegates the deletion operation to the model using the campsite's ID.
     * The model reports whether the deletion succeeded and provides an
     * optional error message through the callback.
     *
     * @param row The admin list row containing the campsite to delete.
     * @param onResult Callback invoked with the deletion result. The Boolean
     * indicates success or failure, and the nullable String contains an
     * error message if one is provided.
     */
    fun deleteCampsite(row: AdminCampsiteRow, onResult: (Boolean, String?) -> Unit) {
        model.adminDeleteCampsite(row.campsite.id, onResult)
    }
}