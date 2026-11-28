package com.example.code.controllers

import Model

/** one line on the admin's ratings screen */
data class RatingRow(
    val campsiteId: String,
    val userId: String,
    val campsiteName: String,
    val raterName: String,
    val score: Int,
    val title: String,
    val review: String,
)

/** lets an admin browse every rating and delete the ones that break the app policy */
class AdminRatingsController(
    private val model: Model
) {
    /** loads every rating with the campsite name and the name of whoever wrote it */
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

    /** deletes one rating (and its review). The model refuses if the current user is not an admin */
    fun delete(row: RatingRow, onResult: (Boolean, String?) -> Unit) {
        model.deleteRating(row.campsiteId, row.userId, onResult)
    }
}