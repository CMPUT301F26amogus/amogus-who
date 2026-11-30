package com.example.code.controllers

import Model

//See [20] in nat_citation.md
/**
 * Represents a single rating displayed on the administrator's ratings screen.
 *
 * Combines the rating information with the names of the campsite and
 * the user who submitted the rating, allowing administrators to view
 * ratings without needing to retrieve these details separately.
 *
 * @property campsiteId The ID of the campsite associated with the rating.
 * @property userId The ID of the user who submitted the rating.
 * @property campsiteName The name of the campsite being rated.
 * @property raterName The name of the user who submitted the rating.
 * @property score The numerical rating score.
 * @property title The title of the user's review.
 * @property review The written review submitted by the user.
 */
data class RatingRow(
    val campsiteId: String,
    val userId: String,
    val campsiteName: String,
    val raterName: String,
    val score: Int,
    val title: String,
    val review: String,
)

/**
 * Handles administrator operations related to campsite ratings.
 *
 * Provides functionality to retrieve all ratings along with their
 * associated campsite and user names, and to delete ratings.
 *
 * The [Model] handles the underlying data retrieval and deletion,
 * including checking whether the current user has administrator
 * permissions.
 *
 * @param model The application's model used to retrieve and manage ratings.
 */
class AdminRatingsController(
    private val model: Model
) {

    /**
     * Loads all ratings and their associated campsite and user names.
     *
     * First retrieves every rating from the model. If no ratings exist,
     * an empty list is immediately returned through [onResult].
     *
     * Otherwise, retrieves the names of all associated campsites and
     * users, then combines this information with each rating to create
     * a list of [RatingRow] objects.
     *
     * If a campsite or user name cannot be found, a default value is
     * displayed instead:
     * - "Deleted campsite" when the campsite name is unavailable.
     * - "Unknown user" when the user's name is unavailable.
     *
     * @param onResult Callback invoked with the completed list of rating
     * rows after the ratings and associated names have been retrieved.
     */
    fun load(onResult: (List<RatingRow>) -> Unit) {
        model.getAllRatings { ratings ->
            if (ratings.isEmpty()) {
                onResult(emptyList())
                return@getAllRatings
            }
            model.getCampsiteNames(ratings.map { it.campsiteId }.toSet()) { campsiteNames ->
                model.getUserNames(ratings.map { it.userId }.toSet()) { userNames ->
                    onResult(ratings.map {
                        RatingRow(
                            campsiteId = it.campsiteId,
                            userId = it.userId,
                            campsiteName = campsiteNames[it.campsiteId] ?: "Deleted campsite",
                            raterName = userNames[it.userId] ?: "Unknown user",
                            score = it.score,
                            title = it.title,
                            review = it.review,
                        )
                    })
                }
            }
        }
    }

    /**
     * Deletes a selected rating and its associated review.
     *
     * Uses the campsite ID and user ID stored in the [RatingRow] to
     * identify the rating that should be deleted.
     *
     * The model performs the deletion and checks whether the current
     * user has administrator permissions before allowing the operation.
     *
     * @param row The rating row containing the campsite and user IDs
     * needed to identify the rating.
     * @param onResult Callback invoked with the deletion result:
     * a Boolean indicating success or failure, and an optional error
     * message if the deletion fails.
     */
    fun delete(row: RatingRow, onResult: (Boolean, String?) -> Unit) {
        model.deleteRating(row.campsiteId, row.userId, onResult)
    }
}