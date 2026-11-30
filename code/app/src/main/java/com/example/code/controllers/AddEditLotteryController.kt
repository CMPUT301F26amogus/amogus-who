package com.example.code.controllers

import Model
import androidx.navigation.NavController
import com.example.code.Routes // nat[14]
import com.example.code.model.Lottery
import com.example.code.model.Notification
import com.example.code.model.User

// The following controller updates are from Google, Gemini, "Fix AddEditLotteryController for multi-campsite and multi-owner lotteries", 2026-11-27

class AddEditLotteryController(
    private val model: Model
) {

    /**
     * A campsite owner presses the save button and creates/updates a lottery
     *
     * the model saves to firestore asynchronously, so the outcome (including any error message)
     * only arrives through [onResult], never as a return value
     *
     * @param navController to switch out of this page once saved
     * @param campsites a list of campsite IDs
     * @param numWinners the number of the winner cap
     * @param waitlistCapacity the number of the waitlist cap, defaults to 0
     * @param registrationStart the start date of registration
     * @param registrationEnd the end date of registration
     * @param bookingStart the start date of the booking period
     * @param bookingEnd the end date of the booking period
     * @param name optional name of the lottery
     * @param onResult callback with the created/updated lottery or the failure
     */
    fun onSave(
        navController: NavController? = null, // nat[4]
        campsites: List<String>,
        pendingCampsites: List<String> = emptyList(),  // nat[17]
        numWinners: String,
        waitlistCapacity: String,
        registrationStart: String,
        registrationEnd: String,
        bookingStart: String,
        bookingEnd: String,
        name: String = "Unnamed Lottery",
        onResult: (Result<Lottery>) -> Unit = {},
    ) {
        // blank or non-numeric input becomes 0, which the model rejects with a message
        val winners = numWinners.trim().toIntOrNull() ?: 0
        // a blank waitlist cap means no limit (0), anything else has to be a number
        val capacity = if (waitlistCapacity.isBlank()) 0 else waitlistCapacity.trim().toIntOrNull() ?: -1

        val existing = model.gettTheLottery()
        if (existing == null) {
            model.createLottery(
                campsiteIds = campsites,
                pendingCampsiteIds = pendingCampsites,  // nat[17]
                registrationStart = registrationStart,
                registrationEnd = registrationEnd,
                bookingStart = bookingStart,
                bookingEnd = bookingEnd,
                numWinners = winners,
                waitlistCapacity = capacity,
                name = name
            ) { result ->
                result.onSuccess {
                    // if registration already ended it gets drawn when saved (US 02.05.01) // nat[7]
                    model.drawEndedLotteries() // nat[7]
                    navController?.popBackStack() // nat[4]
                }
                onResult(result)
            }
        } else { // the following else block is AI-generated nat[3]
            model.updateLottery(
                lotteryId = existing.id,
                campsiteIds = campsites,
                pendingCampsiteIds = pendingCampsites,  // nat[17]
                registrationStart = registrationStart,
                registrationEnd = registrationEnd,
                bookingStart = bookingStart,
                bookingEnd = bookingEnd,
                numWinners = winners,
                waitlistCapacity = capacity,
                name = name,
            ) { result -> // START citation nat[4]
                result.onSuccess { updated ->  // nat[17]
                    model.theLottery = updated
                    // moving registration into the past draws it when saved (US 02.05.01) // nat[7]
                    model.drawEndedLotteries() // nat[7]
                    navController?.popBackStack()
                    onResult(Result.success(updated))
                }
                result.onFailure { onResult(Result.failure(it)) } // END citation nat[4]
            }
        }
    }

    fun onAddCollaborators(navController: NavController) {                            // nat[14]
        model.getAllCampsites { campsites ->                                         // nat[14]
            val ownerId = model.currentDeviceId                                      // nat[14]
            val currentLotteryId = model.gettTheLottery()?.id.orEmpty()                                     // nat[17]
            val collaborators = campsites.filter { campsite ->                                              // nat[17]
                campsite.ownerId != ownerId &&                                                              // nat[17]
                    (campsite.lotteryId.isBlank() || campsite.lotteryId == currentLotteryId) &&             // nat[17]
                    (campsite.pendingLotteryId.isBlank() || campsite.pendingLotteryId == currentLotteryId)  // nat[17]
            }                                                                                               // nat[17]
            model.settCampsiteList(ArrayList(collaborators))                        // nat[14]
            navController.navigate(Routes.SEARCH_RESULTS)                           // nat[14]
        }                                                                            // nat[14]
    }                                                                                // nat[14]

    /**
     * Loads all other campsite owners so the current owner can invite them to add campsites.
     */
    fun loadCampsiteOwners(onResult: (List<User>) -> Unit) {
        model.getAllCampsiteOwners(includeSelf = false, onResult = onResult)
    }

    /**
     * Invites another campsite owner to add their campsite to the lottery.
     * They get a LOTTERY_INVITE notification with the campsite on it.
     */
    fun onInviteOwner(
        lotteryId: String,
        invitedOwnerId: String,
        campsiteId: String,
        onResult: (Result<Notification>) -> Unit = {},
    ) {
        model.inviteOwnerToLottery(
            lotteryId = lotteryId,
            invitedOwnerId = invitedOwnerId,
            campsiteId = campsiteId,
            onResult = onResult,
        )
    }

    /**
     * Accepts a lottery invite for the current owner and attaches their campsite.
     *
     * @param lotteryId the invite notification's lotteryId
     * @param campsiteId the invite notification's campsiteId
     */
    fun onAcceptInvite(
        lotteryId: String,
        campsiteId: String,
        onResult: (Result<Unit>) -> Unit = {},
    ) {
        model.acceptLotteryInvite(lotteryId = lotteryId, campsiteId = campsiteId, onResult = onResult)
    }

    /**
     * Rejects a lottery invite for the current owner.
     *
     * @param lotteryId the invite notification's lotteryId
     */
    fun onRejectInvite(
        lotteryId: String,
        campsiteId: String,  // nat[17]
        onResult: (Result<Unit>) -> Unit = {},
    ) {
        model.rejectLotteryInvite(lotteryId = lotteryId, campsiteId = campsiteId, onResult = onResult)  // nat[17]
    }

    /**
     * Cancel lottery creation/update
     * @param navController to switch out of this page
     */
    fun onCancel(navController: NavController) {
        navController.popBackStack()
    }

    /**
     * Delete the lottery being edited
     * @param lottery to be deleted
     * @param navController to switch out of this page once deleted
     */
    fun onDelete(lottery: Lottery,navController: NavController) { // the following fn was modded nat[4]
        model.deleteLottery(lottery) { deleted ->
            if (deleted) navController.popBackStack()
        }
    }
}