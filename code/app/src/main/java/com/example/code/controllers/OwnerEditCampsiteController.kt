package com.example.code.controllers
import Model
import android.net.Uri
import androidx.navigation.NavController
import com.example.code.model.Campsite

class OwnerEditCampsiteController (
    private val model : Model
) {
    fun onCancel(navController: NavController){
        navController.popBackStack()
    }

    /**
     * saves changes to a campsite
     *
     * the photo is changed after the rest saves, see [32.a] in Citation.md
     *
     * @param newPhoto a photo the owner picked to replace the current one, or null to leave it
     * @param removePhoto true if the owner took the photo off
     * @param onResult true if saved, false with what went wrong if the name, occupancy, price or photo didnt save
     */
    fun onEditCampsite(
        navController: NavController,
        old: Campsite,
        updates: Map<String, Any>,
        newPhoto: Uri? = null,
        removePhoto: Boolean = false,
        onResult: (Boolean, String?) -> Unit,
    ) {
        model.updateCampsite(
            old.id,
            model.currentDeviceId,
            updates
        ) { success, error ->
            if (!success) {
                onResult(false, error)
                return@updateCampsite
            }
            savePhoto(old.id, newPhoto, removePhoto) { photoError ->
                // the changes are saved either way so its back to the list, the message says if the photo didnt
                onResult(photoError == null, photoError?.let { "Changes saved but $it" })
                navController.popBackStack() // TODO: Is this the right screen to go to after editing? idk
            }
        }
    }

    /**
     * lists a new campsite for the current owner
     *
     * it has no booking period, the lotteries its put in say when it can be booked, see [37.a] in Citation.md
     *
     * @param rules rules and policies entrants have to agree to before reserving or blank for none (US 02.11.01)
     * @param photo the campsites photo or null for none, uploaded once the campsite saves (US 02.01.02)
     * @param tags search tags for the campsite, from [tagsFromField]
     * @param pin where the owner dropped the pin on the map as latitude to longitude, or null for none, see [33.a] in Citation.md
     * @param onResult true if it was saved, with a message if the photo didnt upload
     */
    fun onAddCampsite (navController: NavController,campName: String, location: String, desc: String, maxOcc: Int,
                       price: Double, rules: String = "", photo: Uri? = null,
                       tags: List<String> = emptyList(), // [12.h]
                       pin: Pair<Double, Double>? = null,
                       onResult: (Boolean, String?) -> Unit) {
        // the id is picked first so the photo can go with the campsite once its saved, see [32.a] in Citation.md
        val campsiteId = model.newCampsiteId()
        model.createCampsite(campName, location, desc, maxOcc, price, rules, campsiteId,
            tags = tags, latitude = pin?.first, longitude = pin?.second) { success ->
            if (!success) {
                onResult(false, null)
                return@createCampsite
            }
            savePhoto(campsiteId, photo, removePhoto = false) { photoError ->
                onResult(true, photoError?.let { "Campsite registered but $it" })
                navController.popBackStack()
            }
        }
    }

    // see [32.a] in Citation.md
    // uploads or removes the photo if the owner changed it, then says what went wrong or null if it worked
    private fun savePhoto(campsiteId: String, newPhoto: Uri?, removePhoto: Boolean, onDone: (String?) -> Unit) {
        when {
            newPhoto != null -> model.setCampsiteImage(campsiteId, newPhoto) { result ->
                onDone(if (result.isSuccess) null else "the photo couldn't be uploaded")
            }
            removePhoto -> model.removeCampsiteImage(campsiteId) { result ->
                onDone(if (result.isSuccess) null else "the photo couldn't be removed")
            }
            else -> onDone(null)
        }
    }

    // see [33.a] in Citation.md
    /**
     * the map pin as campsite changes so editing saves where it moved to
     *
     * @param pin latitude to longitude, or null if the owner never set one
     * @return the latitude and longitude to save, or nothing to leave the map location alone
     */
    fun pinUpdates(pin: Pair<Double, Double>?): Map<String, Any> =
        if (pin == null) emptyMap() else mapOf("latitude" to pin.first, "longitude" to pin.second)

    // see [32.a] in Citation.md
    /**
     * what photo the add or edit screen should show
     *
     * @param picked a photo the owner just picked that isnt saved yet
     * @param removed true if they took the photo off
     * @param saved the link to the campsites saved photo
     * @return the picked photo, or the saved link, or null if there shouldnt be one
     */
    fun photoToShow(picked: Any?, removed: Boolean, saved: String?): Any? = when {
        picked != null -> picked
        removed -> null
        else -> saved?.takeIf { it.isNotBlank() }
    }

    /**
     * turns what was typed in the Tags box into the campsites tags [12.h]
     *
     * tags go between commas and are cleaned the same way the campsite saves them
     *
     * @param typed eg "Lake, pets, fire pit"
     * @return the tags like ["lake", "pets", "fire pit"], empty if nothing was typed
     */
    fun tagsFromField(typed: String): List<String> = Campsite.cleanTags(typed.split(","))

    /**
     * turns the saved tags back into what the Tags box holds so editing shows them [12.h]
     *
     * @param tags the campsites tags
     * @return the tags with commas between them like "lake, pets"
     */
    fun toTagsField(tags: List<String>): String = tags.joinToString(", ")
}
