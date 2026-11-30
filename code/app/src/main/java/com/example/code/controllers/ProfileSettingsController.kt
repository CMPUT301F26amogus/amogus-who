package com.example.code.controllers

import Model
import android.net.Uri
import androidx.navigation.NavController
import com.example.code.model.User
import com.example.code.Routes

class ProfileSettingsController(
    private val model : Model
) {
    /**
     * Updates the active user's profile
     */
    fun updateProfile(name: String, email: String, number: String) {
        try {
            model.updateProfile(name = name, email = email, phoneNumber = number)
            // Optional: tell the View the update started/succeeded
        } catch (e: IllegalArgumentException) {
            // e.message holds the specific validation error from Model
            // (e.g., blank name, invalid phone number, or invalid email)
            print(e.message ?: "Invalid profile input")
        }
    }

    /**
     * Loads whether the current user allows notifications (US 01.10.01).
     *
     * @param onResult called with true if notifications are on; not called if there's no user
     */
    public fun loadNotificationsEnabled(onResult: (Boolean) -> Unit) {
        model.getUserObj { user ->
            if (user != null) {
                onResult(user.notificationsEnabled)
            }
        }
    }

    /**
     * Turns notifications on or off for the current user and saves it (US 01.10.01).
     *
     * @param enabled false to opt out of notifications
     */
    public fun setNotificationsEnabled(enabled: Boolean) {
        model.getUserObj { user ->
            if (user != null) {
                user.notificationsEnabled = enabled
                model.setUserObj(user)
            }
        }
    }

    /**
     * adds or changes the current users profile picture (US 01.08.02)
     *
     * uploads it to firebase storage and saves the link on the user
     *
     * @param imageUri the picture from the photo picker, null if they backed out without picking one
     * @param onResult a message to show the user
     */
    fun onChangePicture(imageUri: Uri?, onResult: (String) -> Unit) {
        if (imageUri == null) {
            onResult("No picture picked")
            return
        }
        model.setProfileImage(imageUri) { result ->
            result.onSuccess { onResult("Picture updated") }
            result.onFailure { onResult("Couldn't upload the picture") }
        }
    }

    /**
     * removes the current users profile picture (US 01.08.02)
     *
     * only the picture goes, the rest of the profile stays
     *
     * @param onResult a message to show the user
     */
    fun onRemovePicture(onResult: (String) -> Unit) {
        model.removeProfileImage { removed ->
            onResult(if (removed) "Picture removed" else "Couldn't remove the picture")
        }
    }

    /**
     * Deletes the active users profile
     */
    /**
     * deletes the profile and everything that belongs to it, then goes back to registration
     *
     * @param onError called with a message if something couldnt be deleted, pressing delete again picks up where it stopped
     */
    public fun deleteProfile(navController: NavController, onError: (String) -> Unit = {}) {
        model.deleteProfile { deleted ->
            if (deleted) {
                navController.navigate(Routes.REGISTRATION)
            } else {
                onError("Couldn't delete everything, please try again")
            }
        }
    }
}