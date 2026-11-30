package com.example.code.controllers

import Model
import androidx.navigation.NavController
import com.example.code.Routes // [14.n]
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
        navController: NavController? = null, // [4.n]
        campsites: List<String>,
        pendingCampsites: List<String> = emptyList(),  // [17.n]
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
                pendingCampsiteIds = pendingCampsites,  // [17.n]
                registrationStart = registrationStart,
                registrationEnd = registrationEnd,
                bookingStart = bookingStart,
                bookingEnd = bookingEnd,
                numWinners = winners,
                waitlistCapacity = capacity,
                name = name
            ) { result ->
                result.onSuccess {
                    // if registration already ended it gets drawn when saved (US 02.05.01) // [7.n]
                    model.drawEndedLotteries() // [7.n]
                    navController?.popBackStack() // [4.n]
                }
                onResult(result)
            }
        } else { // the following else block is AI-generated [3.n]
            model.updateLottery(
                lotteryId = existing.id,
                campsiteIds = campsites,
                pendingCampsiteIds = pendingCampsites,  // [17.n]
                registrationStart = registrationStart,
                registrationEnd = registrationEnd,
                bookingStart = bookingStart,
                bookingEnd = bookingEnd,
                numWinners = winners,
                waitlistCapacity = capacity,
                name = name,
            ) { result -> // START citation [4.n]
                result.onSuccess { updated ->  // [17.n]
                    model.theLottery = updated
                    // moving registration into the past draws it when saved (US 02.05.01) // [7.n]
                    model.drawEndedLotteries() // [7.n]
                    navController?.popBackStack()
                    onResult(Result.success(updated))
                }
                result.onFailure { onResult(Result.failure(it)) } // END citation [4.n]
            }
        }
    }

    fun onAddCollaborators(navController: NavController) {                            // [14.n]
        model.getAllCampsites { campsites ->                                         // [14.n]
            val ownerId = model.currentDeviceId                                      // [14.n]
            val currentLotteryId = model.gettTheLottery()?.id.orEmpty()                                     // [17.n]
            val collaborators = campsites.filter { campsite ->                                              // [17.n]
                campsite.ownerId != ownerId &&                                                              // [17.n]
                    (campsite.lotteryId.isBlank() || campsite.lotteryId == currentLotteryId) &&             // [17.n]
                    (campsite.pendingLotteryId.isBlank() || campsite.pendingLotteryId == currentLotteryId)  // [17.n]
            }                                                                                               // [17.n]
            model.settCampsiteList(ArrayList(collaborators))                        // [14.n]
            navController.navigate(Routes.SEARCH_RESULTS)                           // [14.n]
        }                                                                            // [14.n]
    }                                                                                // [14.n]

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
        campsiteId: String,  // [17.n]
        onResult: (Result<Unit>) -> Unit = {},
    ) {
        model.rejectLotteryInvite(lotteryId = lotteryId, campsiteId = campsiteId, onResult = onResult)  // [17.n]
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
    fun onDelete(lottery: Lottery,navController: NavController) { // the following fn was modded [4.n]
        model.deleteLottery(lottery) { deleted ->
            if (deleted) navController.popBackStack()
        }
    }
}