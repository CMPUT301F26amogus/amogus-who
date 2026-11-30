package com.example.code.controllers

import Model
import com.example.code.model.Campsite
import com.example.code.model.Rating

//See [20] in nat_citation.md
/**
 * Handles rating and reviewing operations for campsite entrants.
 *
 * This controller communicates with the [Model] to retrieve existing
 * ratings, validate rating submissions, and save new or updated ratings.
 * It also ensures that campsite owners cannot rate their own campsites.
 *
 * @property model The model responsible for retrieving campsite information
 * and managing ratings.
 */
class RatingController(private val model: Model) {

    /**
     * Defines the maximum allowed lengths for rating titles and reviews.
     */
    companion object {
        /** Maximum number of characters allowed in a rating title. */
        const val MAX_TITLE = 60

        /** Maximum number of characters allowed in a written review. */
        const val MAX_REVIEW = 500
    }

    /**
     * Checks whether the current user is allowed to rate a campsite.
     *
     * A user cannot rate a campsite if they are its owner. The comparison
     * is performed using the campsite's owner ID and the current device ID
     * stored in the model.
     *
     * @param campsite The campsite being checked.
     * @return True if the current user is not the campsite owner,
     * or false otherwise.
     */
    fun canRate(campsite: Campsite): Boolean = campsite.ownerId != model.currentDeviceId

    /**
     * Retrieves the current user's existing rating for a campsite.
     *
     * Delegates the retrieval operation to the model, which returns the
     * user's rating if one exists.
     *
     * @param campId The ID of the campsite whose rating should be retrieved.
     * @param onResult Callback invoked with the retrieved [Rating], or null
     * if the user has not rated the campsite.
     */
    fun loadMyRating(campId: String, onResult: (Rating?) -> Unit) {
        model.getMyRating(campId, onResult)
    }

    /**
     * Validates and submits a rating and review for a campsite.
     *
     * First validates the score, title length, and review length with
     * [whyCantSubmit]. It then waits for the campsite to load and checks
     * whether the current user is allowed to rate it.
     *
     * If all validation checks pass, the rating is saved through the model.
     * Submitting another rating replaces the user's previous rating rather
     * than creating a duplicate.
     *
     * After a successful save, the campsite is retrieved again and stored
     * as the temporary selected campsite so its updated rating information
     * can be reflected in the application.
     *
     * The result callback communicates whether the submission succeeded
     * and provides a corresponding message.
     *
     * @param campId The ID of the campsite being rated.
     * @param score The rating score, which must be between
     * [Rating.MIN_SCORE] and [Rating.MAX_SCORE].
     * @param title Optional title for the written review. Its trimmed
     * length must not exceed [MAX_TITLE] characters.
     * @param review Optional written review. Its trimmed length must not
     * exceed [MAX_REVIEW] characters.
     * @param onResult Callback invoked with a Boolean indicating whether
     * the submission succeeded and a String containing a success or
     * error message.
     */
    fun submit(campId: String, score: Int, title: String, review: String, onResult: (Boolean, String) -> Unit) {
        // see [38.a] in Citation.md
        // checks what was typed first so nothing waits on firestore for a mistake
        whyCantSubmit(score, title, review)?.let {
            onResult(false, it)
            return
        }
        // the campsite has to come back before its owner can be checked, it used to check a blank campsite
        // so every rating was saved to a campsite that doesnt exist and failed
        model.getCampsite(campId) { campsite ->
            if (campsite == null) {
                onResult(false, "That campsite couldn't be found")
                return@getCampsite
            }
            if (!canRate(campsite)) {
                onResult(false, "You can't rate your own campsite")
                return@getCampsite
            }
            model.createRating(campsite.id, title, review, score) { saved, error ->
                if (!saved) {
                    onResult(false, error ?: "Couldn't save your rating")
                    return@createRating
                }
                model.getCampsite(campsite.id) { fresh ->
                    if (fresh != null) model.settTempCampsite(fresh)
                    onResult(true, "Thanks for rating!")
                }
            }
        }
    }

    // see [38.a] in Citation.md
    /**
     * checks a rating before its sent (US 01.13.01)
     *
     * @param score the stars picked, 0 if none were
     * @param title the optional title
     * @param review the optional review
     * @return what to tell the entrant or null if its fine to send
     */
    fun whyCantSubmit(score: Int, title: String, review: String): String? = when {
        score !in Rating.MIN_SCORE..Rating.MAX_SCORE -> "Give a rating from ${Rating.MIN_SCORE} to ${Rating.MAX_SCORE} first"
        title.trim().length > MAX_TITLE -> "The title can be at most $MAX_TITLE characters"
        review.trim().length > MAX_REVIEW -> "The review can be at most $MAX_REVIEW characters"
        else -> null
    }

    // see [38.a] in Citation.md
    /**
     * the name to show on a review
     *
     * @param rating the review
     * @param names user ids to names, from [Model.getUserNames]
     * @return the reviewers name, or Camper if theirs couldnt be found
     */
    fun reviewerName(rating: Rating, names: Map<String, String>): String =
        names[rating.userId]?.takeIf { it.isNotBlank() } ?: "Camper"
}
