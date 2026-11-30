package com.example.code.controllers

import Model
import androidx.navigation.NavController
import com.example.code.Routes
import com.example.code.model.Campsite
import com.example.code.model.Role
import com.example.code.model.UploadedImage
import com.example.code.model.User

/**
 * what an admin can do from someone's profile details: delete the profile, remove just their
 * picture, look at their messages, and open the campsites of an owner
 *
 * the model checks the signed in user is an admin before deleting or removing anything
 *
 * @param model the model to load and change profiles with
 */
class ProfileDetailsController(private val model: Model) {

    /**
     * deletes the user's profile and everything that belongs to it, then goes back to the list it came from
     *
     * an admin can't delete their own profile from here, they use their profile settings like everyone else
     * so they end up back at registration instead of on an admin screen they no longer have
     *
     * @param user the profile being looked at
     * @param navController goes back once it's deleted
     * @param onResult a message to show the admin
     */
    fun deleteProfile(user: User, navController: NavController, onResult: (String) -> Unit) {
        if (user.deviceId.isBlank()) {
            onResult("Couldn't find this profile")
            return
        }
        if (user.deviceId == model.currentDeviceId) {
            onResult("Delete your own profile from your profile settings")
            return
        }
        model.deleteProfile(user.deviceId) { deleted ->
            if (deleted) {
                onResult("${displayName(user)}'s profile was deleted")
                navController.popBackStack()
            } else {
                // the model doesnt say which, its either not allowed or a step failed and can be run again
                onResult("Couldn't delete everything, please try again")
            }
        }
    }

    /**
     * removes only the user's profile picture, the rest of the profile stays
     *
     * @param user the profile being looked at
     * @param onResult a message to show the admin
     */
    fun removeProfilePicture(user: User, onResult: (String) -> Unit) {
        val url = user.profileImageUrl
        if (user.deviceId.isBlank() || url.isNullOrBlank()) {
            onResult("${displayName(user)} has no profile picture")
            return
        }
        val picture = UploadedImage(url = url, kind = UploadedImage.Kind.PROFILE, ownerId = user.deviceId, name = user.name)
        model.removeImage(picture) { result ->
            result.onSuccess {
                // keep the user the screen is holding in step with what was saved
                user.profileImageUrl = null
                onResult("Picture removed")
            }
            result.onFailure { onResult(it.message ?: "Couldn't remove the picture") }
        }
    }

    /**
     * opens the admin Message Logs already searched for this user
     *
     * the logs search by name, so someone else with the same name shows up too
     *
     * @param user the profile being looked at
     * @param navController opens the logs
     */
    fun viewMessageLogs(user: User, navController: NavController) {
        model.messageLogsSearch = user.name.trim()
        navController.navigate(Routes.MESSAGE_LOGS)
    }

    /**
     * checks if the user owns campsites, so the screen knows to show them
     *
     * @param user the profile being looked at
     * @return true if they have the owner role
     */
    fun isOwner(user: User): Boolean = user.hasRole(Role.OWNER)

    /**
     * loads the campsites an owner has so the admin can pick one to look at
     *
     * @param user the profile being looked at
     * @param onResult gets their campsites, an empty list if they arent an owner or it failed
     */
    fun loadCampsites(user: User, onResult: (List<Campsite>) -> Unit) {
        if (!isOwner(user) || user.deviceId.isBlank()) {
            onResult(emptyList())
            return
        }
        model.getCampsitesByOwner(user.deviceId) { campsites -> onResult(campsites.sortedBy { it.name.lowercase() }) }
    }

    /**
     * opens the details page for one of the owner's campsites
     *
     * @param campsite the campsite the admin picked
     * @param navController opens the details page
     */
    fun viewCampsite(campsite: Campsite, navController: NavController) {
        // the details screen reads the campsite to show from the model
        model.settTempCampsite(campsite)
        navController.navigate(Routes.CAMPSITE_DETAILS)
    }

    // someone who never set a name still needs something to call them in a message
    private fun displayName(user: User): String = user.name.ifBlank { "This user" }
}
